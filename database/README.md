# Database Setup — Oracle 11g XE (`campus_lf`)

This directory contains Oracle Database 11g XE (`11.2.0.2`) SQL scripts for the **Campus Lost & Found** web application.

## Files

- `schema.sql` — Creates 6 sequences, 6 normalized tables (`USERS`, `ITEMS`, `LOST_REPORTS`, `FOUND_REPORTS`, `CLAIMS`, `ITEM_MATCHES`), primary/foreign/unique/check constraints, and 11 search/join indexes.
- `sample_data.sql` — Inserts sample demo data using Oracle sequences (with non-login placeholder password hashes until Milestone 4 adds BCrypt authentication).

## Oracle 11g XE Compatibility Notes

- Uses Oracle `SEQUENCE` objects (`SEQ_*_ID`) instead of 12c+ `GENERATED AS IDENTITY`.
- Uses `NUMBER(1)` for boolean flags (`IS_ACTIVE`).
- Uses `VARCHAR2`, `NUMBER`, `DATE`, and `TIMESTAMP` (`DEFAULT SYSTIMESTAMP`).
- All table, column, sequence, constraint, and index names stay well within Oracle 11g's **30-character** identifier limit (longest is `IDENTIFICATION_DETAILS`, 22 characters).
- Requires only `CREATE SESSION`, `CREATE TABLE`, and `CREATE SEQUENCE` (no `CREATE TRIGGER`, `DBA`, or `SYSDBA` privileges).

## Tables Overview

| Table | Purpose | Sequence |
| :--- | :--- | :--- |
| `USERS` | Registered `STUDENT` and `ADMIN` accounts (BCrypt password hash stored in `PASSWORD_HASH`). | `SEQ_USERS_ID` |
| `ITEMS` | Shared item details (`ITEM_NAME`, `CATEGORY`, `DESCRIPTION`, `COLOR`, `BRAND`, `IDENTIFICATION_DETAILS`, `IMAGE_PATH`, `STATUS`). | `SEQ_ITEMS_ID` |
| `LOST_REPORTS` | Lost item report linked 1:1 to `ITEMS` and N:1 to `USERS`. | `SEQ_LOST_REPORTS_ID` |
| `FOUND_REPORTS` | Found item report linked 1:1 to `ITEMS` and N:1 to `USERS`. | `SEQ_FOUND_REPORTS_ID` |
| `CLAIMS` | Student ownership claims for found items, optional linked lost report, and admin review history. | `SEQ_CLAIMS_ID` |
| `ITEM_MATCHES` | Advisory lost-to-found possible match records with `MATCH_SCORE` (`0–100`) and `MATCH_REASON`. | `SEQ_ITEM_MATCHES_ID` |

See [docs/er-diagram.md](../docs/er-diagram.md) for the entity-relationship diagram and detailed relationship explanation.

## Setup Instructions (Run as `campus_lf`, NOT `SYSTEM`)

1. Connect as `campus_lf` in Command Prompt / SQL*Plus (or SQL Developer):
   ```cmd
   sqlplus campus_lf@XE
   ```
2. Run the schema script:
   ```sql
   @C:\Users\Yadesh\antigravity\CampusLostFound-Web\database\schema.sql
   ```
3. *(Optional)* Load sample test data:
   ```sql
   @C:\Users\Yadesh\antigravity\CampusLostFound-Web\database\sample_data.sql
   ```
4. Verify created tables and row counts:
   ```sql
   SELECT TABLE_NAME FROM USER_TABLES ORDER BY TABLE_NAME;
   SELECT SEQUENCE_NAME FROM USER_SEQUENCES ORDER BY SEQUENCE_NAME;
   ```
