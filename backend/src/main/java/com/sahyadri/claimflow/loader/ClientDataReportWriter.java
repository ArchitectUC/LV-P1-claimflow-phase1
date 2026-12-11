package com.sahyadri.claimflow.loader;

import java.io.BufferedWriter;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.Clock;
import java.time.ZoneId;
import java.time.ZonedDateTime;
import java.time.format.DateTimeFormatter;
import java.util.List;
import java.util.Locale;

import org.apache.commons.csv.CSVFormat;
import org.apache.commons.csv.CSVPrinter;

/**
 * Writes the per-row load report.
 *
 * <p>STRICT PII RULE: the report contains only the input line number, the
 * outcome status, reason codes, the row-content hash, and the load timestamp
 * in {@code Asia/Kolkata}. It never contains {@code INSURED}, {@code MOBILE},
 * {@code REG_NO}, or any other field value from the input file.
 */
public class ClientDataReportWriter {

    static final ZoneId REPORT_ZONE = ZoneId.of("Asia/Kolkata");

    private static final DateTimeFormatter TIMESTAMP_FORMAT =
            DateTimeFormatter.ofPattern("yyyy-MM-dd'T'HH:mm:ssXXX", Locale.ROOT);

    private static final String[] HEADER = {
            "input_line", "status", "loaded_at", "row_content_hash", "reasons"
    };

    private final Clock clock;

    public ClientDataReportWriter() {
        this(Clock.system(REPORT_ZONE));
    }

    public ClientDataReportWriter(Clock clock) {
        this.clock = clock;
    }

    public void write(Path reportFile, List<ClientDataRowResult> results) {
        Path parent = reportFile.toAbsolutePath().getParent();
        try {
            if (parent != null) {
                Files.createDirectories(parent);
            }
            try (BufferedWriter writer = Files.newBufferedWriter(
                    reportFile, StandardCharsets.UTF_8);
                 CSVPrinter printer = new CSVPrinter(writer,
                         CSVFormat.DEFAULT.builder()
                                 .setHeader(HEADER)
                                 .build())) {
                for (ClientDataRowResult result : results) {
                    printer.printRecord(
                            result.rowNumber(),
                            result.status().name(),
                            ZonedDateTime.ofInstant(clock.instant(), REPORT_ZONE)
                                    .format(TIMESTAMP_FORMAT),
                            result.rowContentHash(),
                            String.join(";", result.reasons()));
                }
                printer.flush();
            }
        } catch (IOException e) {
            throw new ClientDataLoadException(
                    "Could not write load report: " + reportFile.toAbsolutePath(), e);
        }
    }
}
