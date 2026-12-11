package com.sahyadri.claimflow.loader;

import java.nio.charset.Charset;
import java.nio.file.Path;
import java.util.List;
import java.util.TimeZone;

import javax.sql.DataSource;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.context.annotation.Profile;
import org.springframework.stereotype.Component;

/**
 * Runs the loader once at startup under the "loader" profile.
 *
 * <p>Writes a per-row report (line, status, reason codes, row hash, IST
 * timestamp) with no PII. Persistence is enabled only when a DataSource bean
 * is present; the read-only {@code loader-check} profile has none.
 */
@Component
@Profile({"loader", "loader-check"})
public class ClientDataLoaderRunner implements ApplicationRunner {

    private static final Logger log =
            LoggerFactory.getLogger(ClientDataLoaderRunner.class);

    private final Path inputFile;
    private final Path reportFile;
    private final ClientDataLoader loader;
    private final ClientDataReportWriter reportWriter = new ClientDataReportWriter();

    public ClientDataLoaderRunner(
            @Value("${claimflow.loader.input-file}") String inputFile,
            @Value("${claimflow.loader.report-file:}") String reportFile,
            @Value("${claimflow.loader.charset}") String charset,
            @Value("${claimflow.loader.required-columns}") String[] requiredColumns,
            @Value("${claimflow.loader.expected-rows}") long expectedRows,
            ObjectProvider<DataSource> dataSourceProvider) {
        TimeZone.setDefault(TimeZone.getTimeZone("Asia/Kolkata"));
        this.inputFile = Path.of(inputFile);
        this.reportFile = reportFile == null || reportFile.isBlank()
                ? null : Path.of(reportFile);
        DataSource dataSource = dataSourceProvider.getIfAvailable();
        ClientDataLoader.RowWriter rowWriter = dataSource == null
                ? null
                : new ImportedPolicyWriter(dataSource)::insertIfAbsent;
        this.loader = new ClientDataLoader(
                Charset.forName(charset), List.of(requiredColumns), expectedRows, rowWriter);
    }

    @Override
    public void run(ApplicationArguments args) {
        ClientDataLoader.Summary summary = loader.loadWithSummary(inputFile);
        log.info("Total input rows: {}", summary.totalInputRows());
        log.info("Loaded rows: {}", summary.loadedRows());
        log.info("Loaded with correction rows: {}", summary.loadedWithCorrectionRows());
        log.info("Skipped rows: {}", summary.skippedRows());
        if (reportFile != null) {
            reportWriter.write(reportFile, summary.rowResults());
            log.info("Load report written: {}", reportFile.getFileName());
        }
    }
}
