/*
 * Copyright (c) 2026 IANEL Technologies. All rights reserved.
 * Designed and developed by IANEL Technologies.
 */
package com.ledgiq.backend.tools;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.condition.EnabledIfSystemProperty;
import org.springframework.core.io.Resource;
import org.springframework.core.io.support.PathMatchingResourcePatternResolver;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.sql.Connection;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Statement;

/**
 * Reverts the LATEST Flyway migration with its undo script, by hand and on purpose (db-tools/revert-last-migration.ps1);
 * never runs in a normal build, and the backend never runs undo scripts (db/undo is not one of Flyway's locations).
 * <p>
 * Every V&lt;n&gt;__what.sql has its undo, db/undo/U&lt;n&gt;__what.sql (MigrationScriptsTest checks it); U1 takes the whole
 * starting schema away, so it can only run once every later change has been reverted. The undo
 * takes the change back AND deletes V&lt;n&gt; from flyway_schema_history. This refuses unless that version is the latest
 * applied, runs the script in one transaction, and keeps it only if the history then ends below it.
 * <p>
 * Order: back up (db-tools/backup.ps1); deploy a backend without the change; revert; take V&lt;n&gt; (and U&lt;n&gt;) out of
 * the code, or the next start applies it again.
 */
class FlywayRevertTool {

    @Test
    @EnabledIfSystemProperty(named = "db.revert", matches = "\\d+")
    void revert() throws Exception {
        try (Connection c = DbBackupTool.connect()) {
            revert(c, DbBackupTool.schema(), System.getProperty("db.revert"));
        }
    }

    static void revert(Connection c, String schema, String version) throws SQLException, IOException {
        c.setAutoCommit(false);
        try (Statement s = c.createStatement()) {
            s.execute("set local search_path to " + DbBackupTool.q(schema));
            String latest = latest(s);
            if (!version.equals(latest)) {
                throw new IllegalStateException("V" + version + " is not the latest migration applied in " + schema
                        + " (the latest is V" + latest + "): only the latest can be reverted, one at a time");
            }
            s.execute(undoScript(version));
            String now = latest(s);
            if (now != null && Integer.parseInt(now) >= Integer.parseInt(version)) {
                c.rollback();
                throw new IllegalStateException("After U" + version + " Flyway's history still ends at V" + now
                        + ": the undo script must delete its version's row; nothing was changed");
            }
            c.commit();
            System.out.println("Reverted V" + version + " in " + schema + "; Flyway's history now ends at V" + now
                    + ". Take V" + version + " out of db/migration before the next start, or it is applied again.");
        } catch (SQLException | RuntimeException e) {
            c.rollback();
            throw e;
        }
    }

    static String undoScript(String version) throws IOException {
        Resource[] found = new PathMatchingResourcePatternResolver().getResources("classpath:db/undo/U" + version + "__*.sql");
        if (found.length != 1) {
            throw new IllegalStateException("Expected one db/undo/U" + version + "__*.sql, found " + found.length);
        }
        return found[0].getContentAsString(StandardCharsets.UTF_8);
    }

    private static String latest(Statement s) throws SQLException {
        try (ResultSet r = s.executeQuery("select version from flyway_schema_history where success and version is not null"
                + " order by installed_rank desc limit 1")) {
            return r.next() ? r.getString(1) : null;
        }
    }
}
