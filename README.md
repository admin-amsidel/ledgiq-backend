# ledgiq-backend

Ledgiq's API: companies, users and menu access, masters, vouchers with GST, and reports.
Spring Boot 4.1 · Java 21 · PostgreSQL (schema `ledgiq`) · Spring Security with JWT access tokens.

## Run

```sh
./mvnw spring-boot:run                              # http://localhost:8090 against DB_URL (default: the shared Supabase pooler)
./mvnw test                                         # throwaway PostgreSQL, never the live database
./mvnw test -Dtest=DemoServer -Ddemo.minutes=30     # the whole API on a throwaway PostgreSQL, for trying it out
```

| Variable | Default | Production |
|---|---|---|
| `DB_URL`, `DB_USERNAME` | the Company Portal's Supabase session pooler | same project, or another |
| `DB_PASSWORD` | `spring.datasource.password` in `secrets.properties` | **set it** |
| `DB_SCHEMA` | `ledgiq` | keep; the Company Portal uses `portal` |
| `DB_POOL_SIZE` | `8` | both apps together must fit in the Supabase session pool |
| `JWT_SECRET` | a development key | **set it** (base64, 32+ bytes) |
| `CORS_ORIGINS` | amsidel.com, its sub-domains, localhost | add the web app's address |
| `OWNER_USER_ID`, `OWNER_PASSWORD` | `owner`, `Ldg@2026` | first start only |
| `BRAND_CODE`, `BRAND_NAME`, `BRAND_STATE_CODE` | `HQ`, `My Company`, `32` | first start only |

## Schema (Flyway) and going back

`src/main/resources/db/migration`: `V1__ledgiq_schema.sql` (the whole schema), `V2__report_indexes.sql`, and
`afterMigrate.sql` (row level security on every table, so Supabase's Data API cannot read them). Hibernate only
validates. Every change is a new `V<n>` with its undo `db/undo/U<n>` (checked by `MigrationScriptsTest`); undo scripts
never run at start-up. Backup, restore and revert are in `../db-tools` (README there).

## How the books are kept

- `VoucherService` is the only place that makes postings. A voucher's postings add up to zero or nothing is saved.
  Sales: party Dr total; sales account Cr taxable; output CGST/SGST or IGST Cr; round-off. Purchase is the mirror with
  input tax. Credit and debit notes reverse them. Receipts, payments, contras and journals post their Dr / Cr lines.
- `GstCalculator`: line value after discount, then CGST and SGST at half the rate each (same state as the company) or
  IGST at the full rate, each rounded to paise; the total is rounded to the rupee when the company asks for it.
- Stock moves with every item voucher; it is valued at weighted average cost. Returned goods come back at that cost.
  Selling below zero is refused unless the company allows it.
- Changing a voucher re-makes its postings; cancelling removes them and keeps the number. Every change is in `audit_log`.

## Access

`POST /api/auth/login {userId, password}` returns a token; send `Authorization: asd <token>` and the company as
`X-Brand-Id`. `security/Menus.java` lists every menu with its checkpoint and shortcut; `MenuBootstrap` keeps the `menus`
table in step and gives each role its defaults on the first start; each API carries `@Checkpoint`. Owners have every menu.

| Area | Endpoints |
|---|---|
| Auth | `POST /api/auth/login`, `GET /api/auth/me`, `POST /api/auth/change-pin`, `GET /api/auth/access` |
| Admin | `/api/brands`, `/api/users`, `POST /api/users/{id}/reset-pin`, `/api/menu-access/menus`, `/api/menu-access/{ROLE\|USER}/{key}`, `GET /api/audit` |
| Masters | `/api/groups`, `/api/ledgers`, `/api/units`, `/api/items` (GET, POST, PUT /{id}, DELETE /{id}) |
| Vouchers | `GET /api/vouchers?from&to&type`, `GET /api/vouchers/{id}`, `POST /api/vouchers`, `PUT /api/vouchers/{id}`, `POST /api/vouchers/{id}/cancel`, `POST /api/vouchers/preview` |
| Reports | `/api/reports/dashboard`, `trial-balance?asOf`, `profit-loss?from&to`, `balance-sheet?asOf`, `ledger/{id}?from&to`, `stock?from&to`, `outstanding?asOf`, `gst?from&to` |
