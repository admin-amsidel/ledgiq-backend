-- Copyright (c) 2026 IANEL Technologies. All rights reserved.
-- Quotation lines priced by area and their costing:
--   * voucher_lines.pieces: how many doors / windows a line is for when it is billed by area (its qty is then the area).
--   * voucher_lines.costing: the internal costing of a drawn door or window as JSON (rows of item, qty, unit, rate and
--     amount; the margin; cost, unit price and area). Never printed.
-- (voucher_lines.unit, added by V4, now also keeps a quotation line's own measure: Sqft, Rft, Box...)
-- Undo: db/undo/U5__line_pieces_costing.sql (run by hand with db-tools/revert-last-migration.ps1).

alter table voucher_lines add column pieces numeric(18,3);
alter table voucher_lines add column costing text;
