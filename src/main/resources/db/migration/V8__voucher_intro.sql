-- Copyright (c) 2026 IANEL Technologies. All rights reserved.
-- vouchers.intro: text printed before the items on a quotation or invoice (a covering note, the scope of work, site
-- details...), in every print style. Null = nothing printed there.
-- Undo: db/undo/U8__voucher_intro.sql (run by hand with db-tools/revert-last-migration.ps1).

alter table vouchers add column intro varchar(4000);
