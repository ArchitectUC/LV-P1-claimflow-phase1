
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
 * Phase 1 CSV reader and loader.
 *
 * <p>Parses with Apache Commons CSV (quoted fields containing commas are
 * preserved; the file is never split on commas). Each data row is classified
 * as LOADED, LOADED_WITH_CORRECTION, or SKIPPED and accounted for in the
 * returned {@link Summary}. When a writer is configured, rows are persisted
 * idempotently; otherwise the load is a counting-only dry run.
 *
 * <p>STRICT PII RULE: {@code INSURED}, {@code MOBILE} and {@code REG_NO} are
 * PII. Field values are never written to logs, exceptions, or reports.
 */
public class ClientDataLoader {

    private static final Logger log =
            LoggerFactory.getLogger(ClientDataLoader.class);

    private static final int MAX_REPORTED_BAD_LINES = 10;

    static final List<String> KNOWN_COLUMNS = List.of(
            "POL_NO", "INSURED", "MOBILE", "REG_NO", "MAKE_MODEL", "MFG_YR",
            "IDV", "COVER", "START_DT", "END_DT", "BRANCH", "NCB", "ADDON");

    static final String REASON_EMPTY_ROW = "EMPTY_ROW";
    static final String REASON_DUPLICATE_OF_EARLIER_ROW = "DUPLICATE_OF_EARLIER_ROW";
    static final String REASON_ALREADY_LOADED = "ALREADY_LOADED";

    /** Persists one extracted row; returns 1 if inserted, 0 if it already existed. */
    @FunctionalInterface
    interface RowWriter {
        int insertIfAbsent(String rowContentHash, java.util.Map<String, String> values);
    }

    private final Charset charset;
    private final List<String> requiredColumns;
    private final long expectedRows;
    private final RowWriter rowWriter;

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
        this(charset, requiredColumns, expectedRows, null);
    }

    ClientDataLoader(
            Charset charset,
            List<String> requiredColumns,
            long expectedRows,
            RowWriter rowWriter) {

        this.charset = charset;
        this.requiredColumns = List.copyOf(requiredColumns);
        this.expectedRows = expectedRows;
        this.rowWriter = rowWriter;
    }

    public record Result(
            List<String> columns,
            long dataRows,
            long blankLines,
            long emptyValueRows) {
    }

    /**
     * Reconciliation summary. Invariant:
     * {@code loadedRows == totalInputRows - skippedRows} and
     * {@code loadedRows + loadedWithCorrectionRows + skippedRows == totalInputRows}.
     */
    public record Summary(
            List<String> columns,
            long totalInputRows,
            long loadedRows,
            long loadedWithCorrectionRows,
            long skippedRows,
            long blankLines,
            List<ClientDataRowResult> rowResults) {

        public Summary {
            columns = List.copyOf(columns);
            rowResults = List.copyOf(rowResults);
        }

        public long accountedRows() {
            return loadedRows + loadedWithCorrectionRows + skippedRows;
        }

        public boolean reconciles() {
            return accountedRows() == totalInputRows
                    && loadedRows + loadedWithCorrectionRows == totalInputRows - skippedRows;
        }
    }

    public Result load(Path file) {
        Summary summary = loadWithSummary(file);
        return new Result(summary.columns(), summary.totalInputRows(),
                summary.blankLines(), countAllEmpty(summary.rowResults()));
    }

    public Summary loadWithSummary(Path file) {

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

    private static long countAllEmpty(List<ClientDataRowResult> results) {
        return results.stream()
                .filter(result -> result.reasons().contains(REASON_EMPTY_ROW))
                .count();
    }

    private Summary read(CSVParser parser) {

        Iterator<CSVRecord> records = parser.iterator();

        List<String> columns = null;
        List<String> normalizedColumns = null;

        long blankLines = 0;
        long malformed = 0;

        List<Long> badLines = new ArrayList<>();
        List<ClientDataRowResult> rowResults = new ArrayList<>();
        java.util.Set<String> seenHashes = new java.util.HashSet<>();

        long previousEndLine = 0;

        while (records.hasNext()) {

            CSVRecord record = records.next();

            long startLine = previousEndLine + 1;

            previousEndLine = parser.getCurrentLineNumber();

            if (record.size() == 1 && record.get(0).isBlank()) {

                blankLines++;

            } else if (columns == null) {

                columns = header(record);
                normalizedColumns = columns.stream()
                        .map(column -> column.strip().toUpperCase())
                        .toList();

            } else if (record.size() != columns.size()) {

                malformed++;

                if (badLines.size() < MAX_REPORTED_BAD_LINES) {
                    badLines.add(startLine);
                }

            } else {

                // Extract values using the detected header positions.
                // Customer values are never written to logs or reports.
                var values = rowValidator.extractValues(record, columns);
                String hash = RowContentHasher.hash(values, normalizedColumns);

                boolean allEmpty = values.values().stream().allMatch(String::isBlank);

                ClientDataRowResult.Status status;
                List<String> reasons;
                if (allEmpty) {
                    status = ClientDataRowResult.Status.SKIPPED;
                    reasons = List.of(REASON_EMPTY_ROW);
                } else if (!seenHashes.add(hash)) {
                    status = ClientDataRowResult.Status.SKIPPED;
                    reasons = List.of(REASON_DUPLICATE_OF_EARLIER_ROW);
                } else if (rowWriter == null) {
                    status = ClientDataRowResult.Status.LOADED;
                    reasons = List.of();
                } else if (rowWriter.insertIfAbsent(hash, values) == 1) {
                    status = ClientDataRowResult.Status.LOADED;
                    reasons = List.of();
                } else {
                    status = ClientDataRowResult.Status.SKIPPED;
                    reasons = List.of(REASON_ALREADY_LOADED);
                }

                rowResults.add(new ClientDataRowResult(
                        startLine, status, values, reasons, hash));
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

        long loadedRows = rowResults.stream()
                .filter(result -> result.status() == ClientDataRowResult.Status.LOADED)
                .count();
        long loadedWithCorrectionRows = rowResults.stream()
                .filter(result -> result.status()
                        == ClientDataRowResult.Status.LOADED_WITH_CORRECTION)
                .count();
        long skippedRows = rowResults.stream()
                .filter(result -> result.status() == ClientDataRowResult.Status.SKIPPED)
                .count();
        long totalInputRows = rowResults.size();

        log.info("Total data rows: {}", totalInputRows);
        log.info("Blank lines ignored: {}", blankLines);
        log.info("Loaded rows: {}", loadedRows);
        log.info("Loaded with correction rows: {}", loadedWithCorrectionRows);
        log.info("Skipped rows: {}", skippedRows);
        log.info(
                "Rows with every field empty (included in total): {}",
                countAllEmpty(rowResults)
        );

        if (loadedRows != totalInputRows - skippedRows) {
            throw new ClientDataLoadException(
                    "Row-count reconciliation failed: loadedRows (" + loadedRows
                            + ") != totalInputRows (" + totalInputRows
                            + ") - skippedRows (" + skippedRows + ")");
        }

        if (expectedRows >= 0 && totalInputRows != expectedRows) {

            log.warn(
                    "ROW COUNT DISCREPANCY: expected {}, found {} "
                            + "(difference {})",
                    expectedRows,
                    totalInputRows,
                    totalInputRows - expectedRows
            );
        }

        if (rowWriter == null) {
            log.info("Database persistence: DISABLED");
        } else {
            log.info("Database persistence: ENABLED");
        }
        log.info("CSV reading completed successfully.");

        return new Summary(
                List.copyOf(columns),
                totalInputRows,
                loadedRows,
                loadedWithCorrectionRows,
                skippedRows,
                blankLines,
                rowResults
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
