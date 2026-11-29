-- Copyright (c) 2026 IANEL Technologies. All rights reserved.
-- Each company's colours on printed invoices and quotations (Table and Design styles): a dark colour (bars, headings)
-- and an accent colour (titles on the bars, shading, the rule under the letterhead), as #rrggbb. Null = black and gold.
-- Undo: db/undo/U7__brand_document_colours.sql (run by hand with db-tools/revert-last-migration.ps1).

alter table brands add column doc_color_dark varchar(7);
alter table brands add column doc_color_accent varchar(7);
