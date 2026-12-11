package com.sahyadri.claimflow.loader;

import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.SQLException;
import java.util.Map;

import javax.sql.DataSource;

/**
 * Idempotent persistence for extracted rows.
 *
 * <p>Each insert uses {@code ON CONFLICT (row_content_hash) DO NOTHING}, so a
 * second run of the same file inserts no duplicates and never fails on a
 * unique-constraint violation. STRICT PII RULE: field values are bound as
 * statement parameters only; they are never written to logs or exceptions.
 */
class ImportedPolicyWriter {

    static final String INSERT_SQL = """
            INSERT INTO imported_policy (
                row_content_hash, pol_no, insured, mobile, reg_no,
                make_model, mfg_yr, idv, cover, start_dt, end_dt,
                branch, ncb, addon)
            VALUES (?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?)
            ON CONFLICT (row_content_hash) DO NOTHING
            """;

    private final DataSource dataSource;

    ImportedPolicyWriter(DataSource dataSource) {
        this.dataSource = dataSource;
    }

    /**
     * @return 1 if the row was inserted, 0 if an identical row already existed
     */
    int insertIfAbsent(String rowContentHash, Map<String, String> values) {
        try (Connection connection = dataSource.getConnection();
             PreparedStatement statement = connection.prepareStatement(INSERT_SQL)) {
            statement.setString(1, rowContentHash);
            statement.setString(2, blankToNull(values.get("POL_NO")));
            statement.setString(3, blankToNull(values.get("INSURED")));
            statement.setString(4, blankToNull(values.get("MOBILE")));
            statement.setString(5, blankToNull(values.get("REG_NO")));
            statement.setString(6, blankToNull(values.get("MAKE_MODEL")));
            statement.setString(7, blankToNull(values.get("MFG_YR")));
            statement.setString(8, blankToNull(values.get("IDV")));
            statement.setString(9, blankToNull(values.get("COVER")));
            statement.setString(10, blankToNull(values.get("START_DT")));
            statement.setString(11, blankToNull(values.get("END_DT")));
            statement.setString(12, blankToNull(values.get("BRANCH")));
            statement.setString(13, blankToNull(values.get("NCB")));
            statement.setString(14, blankToNull(values.get("ADDON")));
            return statement.executeUpdate();
        } catch (SQLException e) {
            throw new ClientDataLoadException(
                    "Database write failed during client data load "
                            + "(SQLState: " + e.getSQLState() + ")", e);
        }
    }

    private static String blankToNull(String value) {
        return value == null || value.isBlank() ? null : value;
    }
}
