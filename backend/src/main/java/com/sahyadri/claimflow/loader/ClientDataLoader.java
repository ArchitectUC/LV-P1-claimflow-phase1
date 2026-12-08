
package com.sahyadri.claimflow.loader;

import java.io.BufferedReader;
import java.io.IOException;
import java.nio.charset.CharacterCodingException;
import java.nio.charset.Charset;
import java.nio.file.AccessDeniedException;
import java.nio.file.Files;
import java.nio.file.NoSuchFileException;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Iterator;
import java.util.List;

import org.apache.commons.csv.CSVFormat;
import org.apache.commons.csv.CSVParser;
import org.apache.commons.csv.CSVRecord;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

/**
 * Phase 1 CSV reader.
 *
 * Validates CSV structure, extracts row values and counts data rows.
 * Database persistence is not implemented in this class.
 */
public class ClientDataLoader {

    private static final Logger log =
            LoggerFactory.getLogger(ClientDataLoader.class);

    private static final int MAX_REPORTED_BAD_LINES = 10;

    private final Charset charset;
    private final List<String> requiredColumns;
    private final long expectedRows;

    private final ClientDataRowValidator rowValidator =
            new ClientDataRowValidator();

    /**
     * @param requiredColumns names the header must contain
     *                        (case-insensitive)
     * @param expectedRows expected data row count;
     *                     negative disables the check
     */
    public ClientDataLoader(
            Charset charset,
            List<String> requiredColumns,
            long expectedRows) {

        this.charset = charset;
        this.requiredColumns = List.copyOf(requiredColumns);
        this.expectedRows = expectedRows;
    }

    public record Result(
            List<String> columns,
            long dataRows,
            long blankLines,
            long emptyValueRows) {
    }

    public Result load(Path file) {

        log.info("ClaimFlow Client Data Loader Started");
        log.info("Input file: {}", file.getFileName());

        checkFile(file);

        try (BufferedReader reader =
                     Files.newBufferedReader(file, charset)) {

            skipByteOrderMark(reader);

            CSVFormat format = CSVFormat.DEFAULT.builder()
                    .setIgnoreEmptyLines(false)
                    .build();

            try (CSVParser parser = new CSVParser(reader, format)) {
                return read(parser);
            }

        } catch (NoSuchFileException e) {

            throw new ClientDataLoadException(
                    "Input file does not exist: "
                            + file.toAbsolutePath(),
                    e
            );

        } catch (AccessDeniedException e) {

            throw new ClientDataLoadException(
                    "Input file cannot be accessed: "
                            + file.toAbsolutePath(),
                    e
            );

        } catch (IOException e) {

            throw readFailure(e);

        } catch (RuntimeException e) {

            if (e.getCause() instanceof IOException cause) {
                throw readFailure(cause);
            }

            throw e;
        }
    }

    private Result read(CSVParser parser) {

        Iterator<CSVRecord> records = parser.iterator();

        List<String> columns = null;

        long dataRows = 0;
        long blankLines = 0;
        long emptyValueRows = 0;
        long malformed = 0;

        List<Long> badLines = new ArrayList<>();

        long previousEndLine = 0;

        while (records.hasNext()) {

            CSVRecord record = records.next();

            long startLine = previousEndLine + 1;

            previousEndLine = parser.getCurrentLineNumber();

            if (record.size() == 1 && record.get(0).isBlank()) {

                blankLines++;

            } else if (columns == null) {

                columns = header(record);

            } else if (record.size() != columns.size()) {

                malformed++;

                if (badLines.size() < MAX_REPORTED_BAD_LINES) {
                    badLines.add(startLine);
                }

            } else {

                // Extract values using the detected header positions.
                // Customer values are never written to logs.
                var values = rowValidator.extractValues(record, columns);

                dataRows++;

                if (values.values().stream()
                        .allMatch(String::isBlank)) {
                    emptyValueRows++;
                }
            }
        }

        if (columns == null) {

            throw new ClientDataLoadException(
                    "CSV file is empty: no header row found"
            );
        }

        if (malformed > 0) {

            throw new ClientDataLoadException(
                    "Malformed CSV: " + malformed
                            + " record(s) do not have "
                            + columns.size()
                            + " fields; first affected line(s): "
                            + badLines
            );
        }

        log.info("Total data rows: {}", dataRows);
        log.info("Blank lines ignored: {}", blankLines);

        log.info(
                "Rows with every field empty (included in total): {}",
                emptyValueRows
        );

        if (expectedRows >= 0 && dataRows != expectedRows) {

            log.warn(
                    "ROW COUNT DISCREPANCY: expected {}, found {} "
                            + "(difference {})",
                    expectedRows,
                    dataRows,
                    dataRows - expectedRows
            );
        }

        log.info("Database persistence: DISABLED");
        log.info("CSV reading completed successfully.");

        return new Result(
                List.copyOf(columns),
                dataRows,
                blankLines,
                emptyValueRows
        );
    }

    private List<String> header(CSVRecord record) {

        List<String> columns = new ArrayList<>();

        record.forEach(columns::add);

        List<String> missing = requiredColumns.stream()
                .filter(required ->
                        columns.stream().noneMatch(
                                column ->
                                        column.strip()
                                                .equalsIgnoreCase(required)
                        )
                )
                .toList();

        if (!missing.isEmpty()) {

            throw new ClientDataLoadException(
                    "CSV header is missing or unexpected: "
                            + "required column(s) "
                            + missing
                            + " not found in the first row"
            );
        }

        log.info("Header detected successfully.");
        log.info("Total columns: {}", columns.size());

        for (int i = 0; i < columns.size(); i++) {

            log.info(
                    "Column {}: [{}]",
                    i + 1,
                    columns.get(i)
            );
        }

        return List.copyOf(columns);
    }

    private static void checkFile(Path file) {

        if (Files.notExists(file)) {

            throw new ClientDataLoadException(
                    "Input file does not exist: "
                            + file.toAbsolutePath()
            );
        }

        if (!Files.isRegularFile(file) || !Files.isReadable(file)) {

            throw new ClientDataLoadException(
                    "Input file cannot be accessed: "
                            + file.toAbsolutePath()
            );
        }
    }

    private static void skipByteOrderMark(
            BufferedReader reader) throws IOException {

        reader.mark(1);

        if (reader.read() != '\uFEFF') {
            reader.reset();
        }
    }

    private ClientDataLoadException readFailure(IOException e) {

        if (e instanceof CharacterCodingException) {

            return new ClientDataLoadException(
                    "Unexpected file encoding: the file is not valid "
                            + charset.name()
                            + ". Set claimflow.loader.charset "
                            + "to the file's real encoding",
                    e
            );
        }

        return new ClientDataLoadException(
                "Malformed CSV or read error: " + e.getMessage(),
                e
        );
    }
}
