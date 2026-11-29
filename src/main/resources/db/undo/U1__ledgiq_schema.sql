-- Copyright (c) 2026 IANEL Technologies. All rights reserved.
--
-- UNDO of V1__ledgiq_schema.sql: takes away the whole starting schema. Never run at start-up: run by hand with
-- db-tools/revert-last-migration.ps1 -Version 1, and only once V2 and every later change have been reverted (the tool
-- refuses unless V1 is the latest applied). In the Supabase SQL editor instead: run "set search_path to ledgiq;" first.
--
-- LOSES EVERYTHING: every company, user, menu tick, ledger, item, voucher, posting, stock move and the edit log.
-- Back up first (db-tools/backup.ps1; the revert tool does it unless -SkipBackup). It drops only V1's tables, in the
-- reverse order of their foreign keys; the schema itself and flyway_schema_history stay, so the next backend start
-- makes V1 again on an empty schema. Their indexes go with the tables.

drop table if exists audit_log;
drop table if exists stock_moves;
drop table if exists postings;
drop table if exists voucher_lines;
drop table if exists vouchers;
drop table if exists voucher_types;
drop table if exists stock_items;
drop table if exists units;
drop table if exists ledgers;
drop table if exists account_groups;
drop table if exists menu_access;
drop table if exists menus;
drop table if exists app_users;
drop table if exists brands;

delete from flyway_schema_history where version = '1';
