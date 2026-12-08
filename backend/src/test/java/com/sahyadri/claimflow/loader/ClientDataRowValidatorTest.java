
package com.sahyadri.claimflow.loader;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

import java.util.List;

import org.apache.commons.csv.CSVFormat;
import org.apache.commons.csv.CSVParser;
import org.apache.commons.csv.CSVRecord;
import org.junit.jupiter.api.Test;

class ClientDataRowValidatorTest {

    private final ClientDataRowValidator validator =
            new ClientDataRowValidator();

    private static final String HEADER =
            "POL_NO,INSURED,MOBILE,REG_NO,MAKE_MODEL,MFG_YR,IDV,COVER,"
            + "START_DT,END_DT,BRANCH,NCB,ADDON";

    @Test
    void returnsExpectedColumns() {
        assertEquals(13, validator.getExpectedColumns().size());
    }

    @Test
    void extractsAllThirteenFields() throws Exception {

        String csv = HEADER
                + "\nTEST/001,TEST USER,9876543210,MH12AB1234,"
                + "TEST MODEL,2020,50000,COMP,01-01-2026,"
                + "31-12-2026,PUNE,20%,ZD";

        try (CSVParser parser = CSVParser.parse(
                csv,
                CSVFormat.DEFAULT.withFirstRecordAsHeader())) {

            CSVRecord record = parser.getRecords().get(0);

            var values = validator.extractValues(record);

            assertEquals(13, values.size());
            assertEquals("TEST/001", values.get("POL_NO"));
            assertEquals("50000", values.get("IDV"));
            assertEquals("ZD", values.get("ADDON"));
        }
    }

    @Test
    void preservesQuotedCommaInsideAddonField() throws Exception {

        String csv = HEADER
                + "\nTEST/002,TEST USER,9876543210,MH12AB1234,"
                + "TEST MODEL,2020,50000,COMP,01-01-2026,"
                + "31-12-2026,PUNE,20%,\"RSA,ENG\"";

        try (CSVParser parser = CSVParser.parse(
                csv,
                CSVFormat.DEFAULT.withFirstRecordAsHeader())) {

            CSVRecord record = parser.getRecords().get(0);

            var values = validator.extractValues(record);

            assertEquals(13, values.size());
            assertEquals("RSA,ENG", values.get("ADDON"));
        }
    }

    @Test
    void preservesOriginalValuesWithoutNormalization() throws Exception {

        String csv = HEADER
                + "\nTEST/003,TEST USER,9876543210,mh 12 ab 1234,"
                + "TEST MODEL,2020,\"Rs. 50,000\",COMP,01-01-2026,"
                + "31-12-2026,Pune,20%,ZD";

        try (CSVParser parser = CSVParser.parse(
                csv,
                CSVFormat.DEFAULT.withFirstRecordAsHeader())) {

            CSVRecord record = parser.getRecords().get(0);

            var values = validator.extractValues(record);

            assertEquals("mh 12 ab 1234", values.get("REG_NO"));
            assertEquals("Rs. 50,000", values.get("IDV"));
            assertEquals("Pune", values.get("BRANCH"));
        }
    }

    @Test
    void rejectsRecordWithWrongNumberOfFields() throws Exception {

        String csv = HEADER + "\nTEST/001,TEST USER";

        try (CSVParser parser = CSVParser.parse(
                csv,
                CSVFormat.DEFAULT.withFirstRecordAsHeader())) {

            CSVRecord record = parser.getRecords().get(0);

            assertThrows(
                    IllegalArgumentException.class,
                    () -> validator.extractValues(record)
            );
        }
    }

    @Test
    void rejectsNullRecord() {

        assertThrows(
                IllegalArgumentException.class,
                () -> validator.extractValues(null)
        );
    }

    @Test
    void expectedColumnsAreInCorrectOrder() {

        assertEquals(
                List.of(
                        "POL_NO", "INSURED", "MOBILE", "REG_NO",
                        "MAKE_MODEL", "MFG_YR", "IDV", "COVER",
                        "START_DT", "END_DT", "BRANCH", "NCB", "ADDON"
                ),
                validator.getExpectedColumns()
        );
    }
}
