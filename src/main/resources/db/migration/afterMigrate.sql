-- Copyright (c) 2026 IANEL Technologies. All rights reserved.
--
-- Runs after every Flyway migrate (each backend start), so it also covers tables added by later migrations.
-- Row Level Security on every table of Ledgiq's schema (${flyway:defaultSchema}) with NO policies: Supabase's Data API
-- (anon / authenticated keys) can read and change nothing here. The backend connects as the tables' owner, which RLS
-- does not hold back (it is not FORCEd). A table this login does not own is reported and skipped.
do $$
declare
    t record;
begin
    for t in
        select c.relname
        from pg_class c
        join pg_namespace n on n.oid = c.relnamespace
        where n.nspname = '${flyway:defaultSchema}'
          and c.relkind in ('r', 'p')
          and not c.relrowsecurity
    loop
        begin
            execute format('alter table %I.%I enable row level security', '${flyway:defaultSchema}', t.relname);
            raise notice 'Row level security switched on for %', t.relname;
        exception when insufficient_privilege then
            raise warning 'Row level security NOT switched on for % (not owned by this login)', t.relname;
        end;
    end loop;
end $$;
