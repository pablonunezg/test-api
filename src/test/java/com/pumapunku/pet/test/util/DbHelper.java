package com.pumapunku.pet.test.util;

import java.sql.*;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * Lightweight JDBC helper for database validation steps.
 *
 * <p>Connection parameters are read from system properties set in {@code build.gradle}:</p>
 * <ul>
 *   <li>{@code DB_URL}  — e.g. {@code jdbc:postgresql://localhost:5432/petsdb}</li>
 *   <li>{@code DB_USER} — database username</li>
 *   <li>{@code DB_PASS} — database password</li>
 * </ul>
 */
public final class DbHelper {

    private DbHelper() {}

    // ── Connection factory ────────────────────────────────────────────────────

    public static Connection openConnection() throws SQLException {
        String url  = System.getProperty("DB_URL",  "jdbc:postgresql://localhost:5432/petsdb");
        String user = System.getProperty("DB_USER", "postgres");
        String pass = System.getProperty("DB_PASS", "postgres");
        return DriverManager.getConnection(url, user, pass);
    }

    // ── Query helpers ─────────────────────────────────────────────────────────

    /**
     * Executes a free-form SQL script (e.g. test-data setup).
     */
    public static void executeSqlScript(String sql) throws SQLException {
        try (Connection conn = openConnection();
             Statement  stmt = conn.createStatement()) {
            // Split on semicolons; skip empty statements
            for (String part : sql.split(";")) {
                String trimmed = part.strip();
                if (!trimmed.isEmpty()) {
                    stmt.execute(trimmed);
                }
            }
        }
    }

    /**
     * Returns all rows of {@code SELECT * FROM <table> WHERE <conditions>}
     * as a list of column→value maps.
     */
    public static List<Map<String, Object>> queryTable(String table,
                                                       Map<String, String> conditions)
            throws SQLException {
        StringBuilder sql = new StringBuilder("SELECT * FROM ").append(table);
        List<String> values = new ArrayList<>();

        if (!conditions.isEmpty()) {
            sql.append(" WHERE ");
            List<String> clauses = new ArrayList<>();
            for (Map.Entry<String, String> e : conditions.entrySet()) {
                clauses.add(e.getKey() + " = ?");
                values.add(e.getValue());
            }
            sql.append(String.join(" AND ", clauses));
        }

        List<Map<String, Object>> rows = new ArrayList<>();
        try (Connection conn = openConnection();
             PreparedStatement ps = conn.prepareStatement(sql.toString())) {
            for (int i = 0; i < values.size(); i++) {
                ps.setString(i + 1, values.get(i));
            }
            try (ResultSet rs = ps.executeQuery()) {
                ResultSetMetaData meta = rs.getMetaData();
                while (rs.next()) {
                    Map<String, Object> row = new LinkedHashMap<>();
                    for (int c = 1; c <= meta.getColumnCount(); c++) {
                        row.put(meta.getColumnName(c), rs.getObject(c));
                    }
                    rows.add(row);
                }
            }
        }
        return rows;
    }
}
