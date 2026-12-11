package com.sahyadri.claimflow.loader;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.Clock;
import java.time.Instant;
import java.time.ZoneId;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

/**
 * Synthetic-only verification of row-count reconciliation and two-load
 * idempotency. No client PII appears in this file.
 */
class ClientDataIdempotencyTest {

    private static final String HEADER =
            "POL_NO,INSURED,MOBILE,REG_NO,MAKE_MODEL,MFG_YR,IDV,COVER,"
                    + "START_DT,END_DT,BRANCH,NCB,ADDON\n";

    private static final List<String> REQUIRED = List.of(
            "POL_NO", "INSURED", "MOBILE", "REG_NO", "MAKE_MODEL", "MFG_YR",
            "IDV", "COVER", "START_DT", "END_DT", "BRANCH", "NCB", "ADDON");

    private static String row(String polNo, String startDt, String addon) {
        return polNo + ",TEST PERSON,,TESTREG," + "TEST MODEL,2020,50000,COMP,"
                + startDt + ",31-12-2026,PUNE,20%," + addon + "\n";
    }

    @TempDir
    Path dir;

    private Path csv(String content) throws IOException {
        return Files.writeString(dir.resolve("synthetic.csv"), content);
    }

    private static final class FakeStore implements ClientDataLoader.RowWriter {
        private final Map<String, Map<String, String>> store = new HashMap<>();

        @Override
        public int insertIfAbsent(String hash, Map<String, String> values) {
            return store.putIfAbsent(hash, Map.copyOf(values)) == null ? 1 : 0;
        }
    }

    @Test
    void reconciliationAndStatusesFromSummary() throws IOException {
        String content = HEADER
                + row("TEST/001", "01-01-2026", "\"RSA,ENG\"")
                + row("TEST/001", "01-01-2026", "\"RSA,ENG\"")
                + row("TEST/001", "01-01-2025", "\"RSA,ENG\"")
                + ",,,,,,,,,,,,\n";
        Path file = csv(content);
        var loader = new ClientDataLoader(StandardCharsets.UTF_8, REQUIRED, -1);

        var summary = loader.loadWithSummary(file);

        assertEquals(4, summary.totalInputRows());
        assertEquals(2, summary.loadedRows());
        assertEquals(0, summary.loadedWithCorrectionRows());
        assertEquals(2, summary.skippedRows());
        assertEquals(summary.totalInputRows() - summary.skippedRows(), summary.loadedRows());
        assertTrue(summary.reconciles());
        assertEquals(List.of(
                        ClientDataRowResult.Status.LOADED,
                        ClientDataRowResult.Status.SKIPPED,
                        ClientDataRowResult.Status.LOADED,
                        ClientDataRowResult.Status.SKIPPED),
                summary.rowResults().stream().map(ClientDataRowResult::status).toList());
        assertEquals(List.of("DUPLICATE_OF_EARLIER_ROW"),
                summary.rowResults().get(1).reasons());
        assertEquals(List.of("EMPTY_ROW"), summary.rowResults().get(3).reasons());
        assertEquals("RSA,ENG", summary.rowResults().get(0).values().get("ADDON"));
        assertEquals(4, loader.load(file).dataRows());
    }

    @Test
    void secondLoadInsertsNothing() throws IOException {
        String content = HEADER
                + row("TEST/001", "01-01-2026", "ZD")
                + row("TEST/002", "01-01-2026", "ZD")
                + row("TEST/002", "01-01-2026", "ZD");
        Path file = csv(content);
        var store = new FakeStore();
        var loader = new ClientDataLoader(
                StandardCharsets.UTF_8, REQUIRED, 3, store);

        var first = loader.loadWithSummary(file);
        assertEquals(3, first.totalInputRows());
        assertEquals(2, first.loadedRows());
        assertEquals(1, first.skippedRows());
        assertEquals(first.totalInputRows() - first.skippedRows(), first.loadedRows());
        assertTrue(first.reconciles());
        assertEquals(2, store.store.size());

        var second = loader.loadWithSummary(file);
        assertEquals(0, second.loadedRows());
        assertEquals(3, second.skippedRows());
        assertEquals(second.totalInputRows() - second.skippedRows(), second.loadedRows());
        assertTrue(second.reconciles());
        assertEquals(2, store.store.size());
        assertTrue(second.rowResults().stream()
                .filter(result -> result.reasons().contains("ALREADY_LOADED"))
                .count() >= 2);
    }

    @Test
    void quotedCommasAreNeverSplit() throws IOException {
        Path file = csv(HEADER + row("TEST/009", "01-01-2026", "\"RSA,ENG\""));
        var loader = new ClientDataLoader(StandardCharsets.UTF_8, REQUIRED, -1);

        var summary = loader.loadWithSummary(file);

        assertEquals(1, summary.totalInputRows());
        assertEquals("RSA,ENG", summary.rowResults().get(0).values().get("ADDON"));
        assertEquals(13, summary.rowResults().get(0).values().size());
    }

    @Test
    void reportContainsNoPiiAndUsesKolkataTime() throws IOException {
        Path file = csv(HEADER
                + "TEST/001,SECRET PERSON,9999999999,SECRETREG,TEST MODEL,2020,"
                + "50000,COMP,01-01-2026,31-12-2026,PUNE,20%,ZD\n");
        var loader = new ClientDataLoader(StandardCharsets.UTF_8, REQUIRED, -1);
        var summary = loader.loadWithSummary(file);

        Path report = dir.resolve("report.csv");
        var writer = new ClientDataReportWriter(Clock.fixed(
                Instant.parse("2026-12-11T00:00:00Z"), ZoneId.of("Asia/Kolkata")));
        writer.write(report, summary.rowResults());

        String text = Files.readString(report);
        assertFalse(text.contains("SECRET"), text);
        assertFalse(text.contains("9999999999"), text);
        assertTrue(text.contains("input_line,status,loaded_at,row_content_hash,reasons"), text);
        assertTrue(text.contains(",LOADED,"), text);
        assertTrue(text.contains("2026-12-11T05:30:00+05:30"), text);
    }
}
