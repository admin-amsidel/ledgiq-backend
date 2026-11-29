/*
 * Copyright (c) 2026 IANEL Technologies. All rights reserved.
 * Designed and developed by IANEL Technologies.
 */
package com.ledgiq.backend.tools;

import org.flywaydb.core.Flyway;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.condition.EnabledIfSystemProperty;
import org.postgresql.PGConnection;
import org.postgresql.copy.CopyManager;

import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;
import java.io.Reader;
import java.io.Writer;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.sql.Connection;
import java.sql.DriverManager;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Statement;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Properties;

/**
 * Backs up, inspects and restores Ledgiq's schema, by hand; never runs in a normal build. No pg_dump needed: each table
 * is copied as CSV with PostgreSQL's COPY, plus a manifest (Flyway version, row counts). Run through the scripts in
 * ../db-tools (backup.ps1, restore.ps1, inspect.ps1), which pass these properties:
 * <pre>
 * -Ddb.inspect=true                       what is there (read only)
 * -Ddb.backup=../db-backups              back up the schema (read only) into ../db-backups/ledgiq-&lt;time&gt;
 * -Ddb.restore=../db-backups/&lt;folder&gt;     restore into a schema with no tables (all or nothing)
 * -Ddb.url=jdbc:postgresql://... -Ddb.user=... [-Ddb.schema=ledgiq] [-Ddb.password=...]
 * </pre>
 * The password comes from -Ddb.password, else spring.datasource.password in secrets.properties.
 * Restore: Flyway makes the tables up to the backup's version, then every row goes in, in one transaction, and every
 * table's row count is checked; anything wrong and nothing is kept. Backups hold business data: keep them private.
 */
public class DbBackupTool {

    public static final String DEFAULT_SCHEMA = "ledgiq";
    static final String MANIFEST = "manifest.properties";

    @Test
    @EnabledIfSystemProperty(named = "db.inspect", matches = "true")
    void inspect() throws Exception {
        try (Connection c = connect()) {
            String schema = schema();
            System.out.println("Schema " + schema + ", Flyway version " + latestVersion(c, schema));
            for (Map.Entry<String, Long> e : counts(c, schema, tables(c, schema)).entrySet()) {
                System.out.printf("  %-24s %,d rows%n", e.getKey(), e.getValue());
            }
        }
    }

    @Test
    @EnabledIfSystemProperty(named = "db.backup", matches = ".+")
    void backup() throws Exception {
        try (Connection c = connect()) {
            Path dir = backupTo(c, schema(), Path.of(System.getProperty("db.backup")));
            System.out.println("Backed up into " + dir.toAbsolutePath());
        }
    }

    @Test
    @EnabledIfSystemProperty(named = "db.restore", matches = ".+")
    void restore() throws Exception {
        Path dir = Path.of(System.getProperty("db.restore")).toAbsolutePath();
        try (Connection c = connect()) {
            restoreFrom(c, System.getProperty("db.url"), System.getProperty("db.user", "postgres"), password(), schema(), dir);
            System.out.println("Restored " + dir + " into " + schema());
        }
    }

    // ------------------------------------------------------------------ backup

    /** Copies every table of the schema (Flyway's history included) to CSV files in a new folder; read only. */
    static Path backupTo(Connection c, String schema, Path parent) throws SQLException, IOException {
        List<String> tables = tables(c, schema);
        if (tables.isEmpty()) throw new IllegalStateException("Schema " + schema + " has no tables to back up");
        Path dir = parent.resolve("ledgiq-" + LocalDateTime.now().format(DateTimeFormatter.ofPattern("yyyyMMdd-HHmmss")));
        Files.createDirectories(dir);
        c.setAutoCommit(false);
        c.setReadOnly(true);
        // one snapshot: every table as of the same moment
        try (Statement s = c.createStatement()) {
            s.execute("set transaction isolation level repeatable read");
        }
        CopyManager copy = c.unwrap(PGConnection.class).getCopyAPI();
        Properties manifest = new Properties();
        manifest.setProperty("schema", schema);
        manifest.setProperty("flywayVersion", String.valueOf(latestVersion(c, schema)));
        manifest.setProperty("takenAt", LocalDateTime.now().toString());
        manifest.setProperty("tables", String.join(",", tables));
        for (String t : tables) {
            String order = hasIdColumn(c, schema, t) ? " order by id" : "";
            try (Writer w = Files.newBufferedWriter(dir.resolve(t + ".csv"), StandardCharsets.UTF_8)) {
                long rows = copy.copyOut("copy (select * from " + q(schema) + "." + q(t) + order + ") to stdout with (format csv, header true)", w);
                manifest.setProperty("rows." + t, String.valueOf(rows));
            }
        }
        c.commit();
        c.setReadOnly(false);
        try (OutputStream out = Files.newOutputStream(dir.resolve(MANIFEST))) {
            manifest.store(out, "Ledgiq backup: keep private");
        }
        return dir;
    }

    // ------------------------------------------------------------------ restore

    /**
     * Into a schema with no tables: Flyway makes them up to the backup's version, then the rows go in table by table
     * (parents first, in the backup's order), the id counters move past the restored ids, and every count is checked.
     */
    static void restoreFrom(Connection c, String url, String user, String password, String schema, Path dir) throws SQLException, IOException {
        Properties manifest = new Properties();
        try (InputStream in = Files.newInputStream(dir.resolve(MANIFEST))) {
            manifest.load(in);
        }
        if (!tables(c, schema).isEmpty()) {
            throw new IllegalStateException("Schema " + schema + " already has tables: restore only into an empty schema "
                    + "(or choose another one with -Ddb.schema=...)");
        }
        String version = manifest.getProperty("flywayVersion");
        Flyway.configure().dataSource(url, user, password).schemas(schema).defaultSchema(schema).createSchemas(true)
                .locations("classpath:db/migration").target(version).load().migrate();

        List<String> order = new ArrayList<>(List.of(manifest.getProperty("tables").split(",")));
        order.remove("flyway_schema_history");
        order.sort((a, b) -> Integer.compare(rank(a), rank(b)));
        c.setAutoCommit(false);
        CopyManager copy = c.unwrap(PGConnection.class).getCopyAPI();
        try {
            for (String t : order) {
                try (Reader r = Files.newBufferedReader(dir.resolve(t + ".csv"), StandardCharsets.UTF_8)) {
                    long rows = copy.copyIn("copy " + q(schema) + "." + q(t) + " from stdin with (format csv, header true)", r);
                    long expected = Long.parseLong(manifest.getProperty("rows." + t, "0"));
                    if (rows != expected) {
                        throw new IllegalStateException(t + ": " + rows + " rows restored, the backup has " + expected);
                    }
                }
                if (hasIdColumn(c, schema, t)) {
                    try (Statement s = c.createStatement()) {
                        s.execute("select setval(pg_get_serial_sequence('" + schema + "." + t + "', 'id'), "
                                + "coalesce((select max(id) from " + q(schema) + "." + q(t) + "), 0) + 1, false)");
                    }
                }
            }
            c.commit();
        } catch (SQLException | IOException | RuntimeException e) {
            c.rollback();
            throw e;
        }
    }

    /** Parents before the tables that point at them. */
    private static int rank(String table) {
        List<String> parents = List.of("brands", "app_users", "menus", "menu_access", "account_groups", "ledgers", "units",
                "stock_items", "voucher_types", "vouchers", "voucher_lines", "postings", "stock_moves", "audit_log");
        int i = parents.indexOf(table);
        return i < 0 ? parents.size() : i;
    }

    // ------------------------------------------------------------------ helpers

    static List<String> tables(Connection c, String schema) throws SQLException {
        List<String> out = new ArrayList<>();
        try (ResultSet r = c.getMetaData().getTables(null, schema, "%", new String[]{"TABLE"})) {
            while (r.next()) out.add(r.getString("TABLE_NAME"));
        }
        out.sort(String::compareTo);
        return out;
    }

    static Map<String, Long> counts(Connection c, String schema, List<String> tables) throws SQLException {
        Map<String, Long> out = new LinkedHashMap<>();
        try (Statement s = c.createStatement()) {
            for (String t : tables) {
                try (ResultSet r = s.executeQuery("select count(*) from " + q(schema) + "." + q(t))) {
                    r.next();
                    out.put(t, r.getLong(1));
                }
            }
        }
        return out;
    }

    static String latestVersion(Connection c, String schema) throws SQLException {
        if (!tables(c, schema).contains("flyway_schema_history")) return null;
        try (Statement s = c.createStatement(); ResultSet r = s.executeQuery("select version from " + q(schema)
                + ".flyway_schema_history where success and version is not null order by installed_rank desc limit 1")) {
            return r.next() ? r.getString(1) : null;
        }
    }

    private static boolean hasIdColumn(Connection c, String schema, String table) throws SQLException {
        try (ResultSet r = c.getMetaData().getColumns(null, schema, table, "id")) {
            return r.next();
        }
    }

    static String q(String name) {
        return "\"" + name.replace("\"", "\"\"") + "\"";
    }

    static String schema() {
        return System.getProperty("db.schema", DEFAULT_SCHEMA);
    }

    static Connection connect() throws IOException, SQLException {
        String url = System.getProperty("db.url");
        if (url == null) throw new IllegalArgumentException("Give -Ddb.url=jdbc:postgresql://...");
        Properties p = new Properties();
        p.setProperty("user", System.getProperty("db.user", "postgres"));
        p.setProperty("password", password());
        return DriverManager.getConnection(url, p);
    }

    static String password() throws IOException {
        String given = System.getProperty("db.password");
        if (given != null) return given;
        Path secrets = Path.of("secrets.properties");
        if (Files.exists(secrets)) {
            Properties p = new Properties();
            try (InputStream in = Files.newInputStream(secrets)) {
                p.load(in);
            }
            String v = p.getProperty("spring.datasource.password");
            if (v != null && !v.isBlank()) return v;
        }
        throw new IllegalArgumentException("No password: give -Ddb.password=... or set spring.datasource.password in secrets.properties");
    }
}
