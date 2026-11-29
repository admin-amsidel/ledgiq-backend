-- Copyright (c) 2026 IANEL Technologies. All rights reserved.
--
-- UNDO of V7__brand_document_colours.sql. Never run at start-up: run by hand with db-tools/revert-last-migration.ps1 -Version 7
-- (after a backup, and after deploying a backend without V7). In the Supabase SQL editor instead: run
-- "set search_path to ledgiq;" first.
-- LOSES DATA: each company's document colours (printouts go back to black and gold).

alter table brands drop column if exists doc_color_accent;
alter table brands drop column if exists doc_color_dark;

delete from flyway_schema_history where version = '7';
