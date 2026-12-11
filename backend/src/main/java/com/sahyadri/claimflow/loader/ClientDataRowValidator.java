
package com.sahyadri.claimflow.loader;

import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

import org.apache.commons.csv.CSVRecord;

public class ClientDataRowValidator {

    private static final List<String> EXPECTED_COLUMNS = List.of(
            "POL_NO",
            "INSURED",
            "MOBILE",
            "REG_NO",
            "MAKE_MODEL",
            "MFG_YR",
            "IDV",
            "COVER",
            "START_DT",
            "END_DT",
            "BRANCH",
            "NCB",
            "ADDON"
    );

    public Map<String, String> extractValues(CSVRecord record) {
        return extractValues(record, EXPECTED_COLUMNS);
    }

    public Map<String, String> extractValues(
            CSVRecord record,
            List<String> columns) {

        if (record == null) {
            throw new IllegalArgumentException(
                    "CSV record cannot be null"
            );
        }

        if (columns == null || columns.isEmpty()) {
            throw new IllegalArgumentException(
                    "CSV columns cannot be null or empty"
            );
        }

        if (record.size() != columns.size()) {
            throw new IllegalArgumentException(
                    "Record field count does not match header"
            );
        }

        Map<String, String> values = new LinkedHashMap<>();

        for (int i = 0; i < columns.size(); i++) {
            String value = record.get(i);
            values.put(normalizeColumnName(columns.get(i)),
                    value == null ? "" : value.strip());
        }

        return values;
    }

    private static String normalizeColumnName(String column) {
        return column == null ? "" : column.strip().toUpperCase();
    }

    public List<String> getExpectedColumns() {
        return EXPECTED_COLUMNS;
    }
}
