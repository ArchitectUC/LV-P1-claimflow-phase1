package com.sahyadri.claimflow.loader;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

/** All data here is made up. Never copy client rows into tests. */
class ClientDataLoaderTest {

    private static final String HEADER = "POL_NO,REG_NO,MOBILE,NOTE\n";

    @TempDir
    Path dir;

    private final ClientDataLoader loader = new ClientDataLoader(
            StandardCharsets.UTF_8, List.of("POL_NO", "REG_NO", "MOBILE"), -1);

    private Path csv(String content) throws IOException {
        return Files.writeString(dir.resolve("test.csv"), content);
    }

    private ClientDataLoader.Result load(String content) throws IOException {
        return loader.load(csv(content));
    }

    private String failure(Path file) {
        return assertThrows(ClientDataLoadException.class, () -> loader.load(file)).getMessage();
    }

    @Test
    void countsRecordsExcludingHeader() throws IOException {
        var result = load(HEADER + "P1,R1,M1,a\nP2,R2,M2,b\nP3,R3,M3,c\n");

        assertEquals(3, result.dataRows());
        assertEquals(List.of("POL_NO", "REG_NO", "MOBILE", "NOTE"), result.columns());
    }

    @Test
    void countsLastRecordWithoutTrailingNewlineAndWithCrlf() throws IOException {
        assertEquals(2, load("POL_NO,REG_NO,MOBILE\r\nP1,R1,M1\r\nP2,R2,M2").dataRows());
    }

    @Test
    void headerOnlyFileHasZeroRows() throws IOException {
        assertEquals(0, load(HEADER).dataRows());
    }

    @Test
    void emptyFileFails() throws IOException {
        assertTrue(failure(csv("")).contains("empty"));
        assertTrue(failure(csv("\n\n")).contains("empty"));
    }

    @Test
    void missingFileFails() {
        assertTrue(failure(dir.resolve("absent.csv")).contains("does not exist"));
    }

    @Test
    void directoryCannotBeRead() {
        assertTrue(failure(dir).contains("cannot be accessed"));
    }

    @Test
    void quotedCommasAndQuotesDoNotSplitFieldsOrRecords() throws IOException {
        var result = load(HEADER + "P1,R1,M1,\"one, two, \"\"three\"\"\"\n");

        assertEquals(1, result.dataRows());
        assertEquals(4, result.columns().size());
    }

    @Test
    void emptyFieldsAndDelimiterOnlyRowsAreCounted() throws IOException {
        var result = load(HEADER + "P1,,,\n,,,\n");

        assertEquals(2, result.dataRows());
        assertEquals(1, result.emptyValueRows());
    }

    @Test
    void blankLinesAreReportedButNotCounted() throws IOException {
        var result = load(HEADER + "\nP1,R1,M1,a\n   \n\n");

        assertEquals(1, result.dataRows());
        assertEquals(3, result.blankLines());
    }

    @Test
    void quotedMultilineValueIsOneRecord() throws IOException {
        assertEquals(2, load(HEADER + "P1,R1,M1,\"line one\n\nline three\"\nP2,R2,M2,b\n").dataRows());
    }

    @Test
    void byteOrderMarkIsRemovedFromFirstColumn() throws IOException {
        assertEquals("POL_NO", load("﻿" + HEADER).columns().get(0));
    }

    @Test
    void wrongFieldCountFailsWithLineNumbersAndNoValues() throws IOException {
        String message = failure(csv(HEADER + "P1,R1,M1,a\nSECRET,R2\nP3,R3,M3,c,extra\n"));

        assertTrue(message.contains("2 record(s)"), message);
        assertTrue(message.contains("[3, 4]"), message);
        assertFalse(message.contains("SECRET"), message);
    }

    @Test
    void unterminatedQuoteFails() throws IOException {
        assertTrue(failure(csv(HEADER + "P1,R1,M1,\"never closed\nP2,R2,M2,b\n")).contains("Malformed"));
    }

    @Test
    void textAfterClosingQuoteFails() throws IOException {
        assertTrue(failure(csv(HEADER + "P1,R1,M1,\"a\"b\n")).contains("Malformed"));
    }

    @Test
    void missingHeaderFailsWithoutEchoingTheRow() throws IOException {
        String message = failure(csv("P1,SECRET-REG,9999999999,a\n"));

        assertTrue(message.contains("header is missing"), message);
        assertFalse(message.contains("SECRET-REG"), message);
        assertFalse(message.contains("9999999999"), message);
    }

    @Test
    void invalidEncodingFails() throws IOException {
        Path file = dir.resolve("latin1.csv");
        Files.write(file, (HEADER + "P1,R1,M1,café\n").getBytes(StandardCharsets.ISO_8859_1));

        assertTrue(failure(file).contains("encoding"));
    }

    @Test
    void rowCountDiscrepancyDoesNotAlterTheCount() throws IOException {
        var strict = new ClientDataLoader(StandardCharsets.UTF_8, List.of("POL_NO"), 22132);

        assertEquals(1, strict.load(csv(HEADER + "P1,R1,M1,a\n")).dataRows());
    }

    @Test
    void inputFileIsNotModified() throws IOException {
        Path file = csv(HEADER + "P1,R1,M1,a\n");
        byte[] before = Files.readAllBytes(file);

        loader.load(file);

        assertEquals(new String(before), Files.readString(file));
    }
}
