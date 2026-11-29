-- Copyright (c) 2026 IANEL Technologies. All rights reserved.
--
-- UNDO of V5__line_pieces_costing.sql. Never run at start-up: run by hand with db-tools/revert-last-migration.ps1 -Version 5
-- (after a backup, and after deploying a backend without V5). In the Supabase SQL editor instead: run
-- "set search_path to ledgiq;" first.
-- LOSES DATA: the costings of drawn lines and the piece counts of lines billed by area (their area, rate and totals stay).

alter table voucher_lines drop column if exists costing;
alter table voucher_lines drop column if exists pieces;

delete from flyway_schema_history where version = '5';
