/*
 * Copyright (c) 2026 IANEL Technologies. All rights reserved.
 * Designed and developed by IANEL Technologies.
 */
package com.ledgiq.backend.tools;

import io.zonky.test.db.postgres.embedded.EmbeddedPostgres;
import org.flywaydb.core.Flyway;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.springframework.core.io.Resource;
import org.springframework.core.io.support.PathMatchingResourcePatternResolver;

import java.nio.file.Path;
import java.sql.Connection;
import java.sql.Statement;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

import static org.junit.jupiter.api.Assertions.*;

/**
 * The database tools on a throwaway PostgreSQL: every migration (V1 included) has its undo script, the latest one
 * reverts cleanly and applies again, every undo in turn takes the schema back to empty and the migrations build it again,
 * and a backup restores into an empty schema with the same rows.
 */
class MigrationScriptsTest {

    @Test
    void everyMigrationHasAnUndoScript() throws Exception {
        PathMatchingResourcePatternResolver r = new PathMatchingResourcePatternResolver();
        Set<String> undo = new HashSet<>();
        for (Resource u : r.getResources("classpath:db/undo/U*__*.sql")) undo.add(version(u.getFilename(), "U"));
        for (Resource v : r.getResources("classpath:db/migration/V*__*.sql")) {
            String version = version(v.getFilename(), "V");
            assertTrue(undo.contains(version), v.getFilename() + " has no db/undo/U" + version + "__*.sql");
        }
    }

    @Test
    void latestMigrationRevertsAndBackupRestores(@TempDir Path dir) throws Exception {
        try (EmbeddedPostgres pg = EmbeddedPostgres.builder().start()) {
            String url = pg.getJdbcUrl("postgres", "postgres");
            Flyway.configure().dataSource(url, "postgres", "postgres").schemas("ledgiq").defaultSchema("ledgiq")
                    .createSchemas(true).locations("classpath:db/migration").load().migrate();
            try (Connection c = pg.getPostgresDatabase().getConnection(); Statement s = c.createStatement()) {
                s.execute("insert into ledgiq.brands (code, name, state_code) values ('HQ', 'Test Co', '32')");
                s.execute("insert into ledgiq.units (brand_id, symbol, name, decimals) values (1, 'Nos', 'Numbers', 0)");

                // revert the latest (V7) and apply it again
                String latest = DbBackupTool.latestVersion(c, "ledgiq");
                assertEquals("7", latest);
                c.setAutoCommit(true);
                FlywayRevertTool.revert(c, "ledgiq", latest);
                assertEquals("6", DbBackupTool.latestVersion(c, "ledgiq"));
                c.setAutoCommit(true);
                Flyway.configure().dataSource(url, "postgres", "postgres").schemas("ledgiq").defaultSchema("ledgiq")
                        .locations("classpath:db/migration").load().migrate();
                assertEquals("7", DbBackupTool.latestVersion(c, "ledgiq"));

                // back up, restore into another schema, same rows; and a new row there gets a fresh id
                Path backup = DbBackupTool.backupTo(c, "ledgiq", dir);
                c.setAutoCommit(true);
                DbBackupTool.restoreFrom(c, url, "postgres", "postgres", "ledgiq_copy", backup);
                List<String> tables = DbBackupTool.tables(c, "ledgiq");
                Map<String, Long> before = DbBackupTool.counts(c, "ledgiq", tables);
                Map<String, Long> after = DbBackupTool.counts(c, "ledgiq_copy", tables);
                assertEquals(before, after);
                c.setAutoCommit(true);
                s.execute("insert into ledgiq_copy.brands (code, name, state_code) values ('B2', 'Second', '29')");
                assertThrows(IllegalStateException.class,
                        () -> DbBackupTool.restoreFrom(c, url, "postgres", "postgres", "ledgiq_copy", backup),
                        "never restores over a schema that has tables");
            }
        }
    }

    @Test
    void everyUndoInTurnEmptiesTheSchemaAndTheMigrationsBuildItAgain() throws Exception {
        try (EmbeddedPostgres pg = EmbeddedPostgres.builder().start()) {
            String url = pg.getJdbcUrl("postgres", "postgres");
            Flyway.configure().dataSource(url, "postgres", "postgres").schemas("ledgiq").defaultSchema("ledgiq")
                    .createSchemas(true).locations("classpath:db/migration").load().migrate();
            try (Connection c = pg.getPostgresDatabase().getConnection(); Statement s = c.createStatement()) {
                s.execute("insert into ledgiq.brands (code, name, state_code) values ('HQ', 'Test Co', '32')");
                String latest = DbBackupTool.latestVersion(c, "ledgiq");
                for (int v = Integer.parseInt(latest); v >= 1; v--) {
                    c.setAutoCommit(true);
                    FlywayRevertTool.revert(c, "ledgiq", String.valueOf(v));
                }
                assertNull(DbBackupTool.latestVersion(c, "ledgiq"), "no migration left in the history");
                assertEquals(List.of("flyway_schema_history"), DbBackupTool.tables(c, "ledgiq"), "only Flyway's history is left");

                c.setAutoCommit(true);
                Flyway.configure().dataSource(url, "postgres", "postgres").schemas("ledgiq").defaultSchema("ledgiq")
                        .locations("classpath:db/migration").load().migrate();
                assertEquals(latest, DbBackupTool.latestVersion(c, "ledgiq"));
                s.execute("insert into ledgiq.brands (code, name, state_code) values ('HQ', 'Test Co', '32')");
            }
        }
    }

    private static String version(String file, String prefix) {
        Matcher m = Pattern.compile("^" + prefix + "(\\d+)__").matcher(file);
        assertTrue(m.find(), file);
        return m.group(1);
    }
}
