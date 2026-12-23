# Entity-Relationship Diagram — Campus Lost & Found

Normalized Oracle 11g XE schema designed for the full-stack Campus Lost & Found application, improving on the original console repository by unifying table naming (`USERS`, `ITEMS`, `LOST_REPORTS`, `FOUND_REPORTS`, `CLAIMS`) and adding `ITEM_MATCHES` plus Oracle sequences, audit timestamps, BCrypt hash storage, and claim review history.

```mermaid
erDiagram
    USERS {
        NUMBER_19 USER_ID PK
        VARCHAR2_100 FULL_NAME
        VARCHAR2_150 EMAIL UK
        VARCHAR2_15 PHONE
        VARCHAR2_100 DEPARTMENT
        NUMBER_1 ACADEMIC_YEAR
        VARCHAR2_50 USERNAME UK
        VARCHAR2_255 PASSWORD_HASH
        VARCHAR2_20 ROLE
        NUMBER_1 IS_ACTIVE
        TIMESTAMP CREATED_AT
        TIMESTAMP UPDATED_AT
    }

    ITEMS {
        NUMBER_19 ITEM_ID PK
        VARCHAR2_120 ITEM_NAME
        VARCHAR2_50 CATEGORY
        VARCHAR2_1000 DESCRIPTION
        VARCHAR2_40 COLOR
        VARCHAR2_60 BRAND
        VARCHAR2_500 IDENTIFICATION_DETAILS
        VARCHAR2_300 IMAGE_PATH
        VARCHAR2_20 STATUS
        TIMESTAMP CREATED_AT
        TIMESTAMP UPDATED_AT
    }

    LOST_REPORTS {
        NUMBER_19 LOST_ID PK
        NUMBER_19 ITEM_ID FK "UK"
        NUMBER_19 REPORTER_ID FK
        VARCHAR2_150 LOST_LOCATION
        DATE LOST_DATE
        VARCHAR2_20 REPORT_STATUS
        TIMESTAMP CREATED_AT
        TIMESTAMP UPDATED_AT
    }

    FOUND_REPORTS {
        NUMBER_19 FOUND_ID PK
        NUMBER_19 ITEM_ID FK "UK"
        NUMBER_19 REPORTER_ID FK
        VARCHAR2_150 FOUND_LOCATION
        DATE FOUND_DATE
        VARCHAR2_20 REPORT_STATUS
        TIMESTAMP CREATED_AT
        TIMESTAMP UPDATED_AT
    }

    CLAIMS {
        NUMBER_19 CLAIM_ID PK
        NUMBER_19 FOUND_ID FK
        NUMBER_19 CLAIMANT_ID FK
        NUMBER_19 LOST_ID FK "nullable"
        VARCHAR2_1000 CLAIM_DESCRIPTION
        VARCHAR2_20 STATUS
        NUMBER_19 REVIEWED_BY FK "nullable"
        VARCHAR2_500 REVIEW_NOTE
        TIMESTAMP REVIEWED_AT
        TIMESTAMP CREATED_AT
        TIMESTAMP UPDATED_AT
    }

    ITEM_MATCHES {
        NUMBER_19 MATCH_ID PK
        NUMBER_19 LOST_ID FK "UK pair"
        NUMBER_19 FOUND_ID FK "UK pair"
        NUMBER_3 MATCH_SCORE
        VARCHAR2_500 MATCH_REASON
        VARCHAR2_20 MATCH_STATUS
        TIMESTAMP CREATED_AT
        TIMESTAMP UPDATED_AT
    }

    ITEMS ||--o| LOST_REPORTS : "described by"
    ITEMS ||--o| FOUND_REPORTS : "described by"
    USERS ||--o{ LOST_REPORTS : "reports lost"
    USERS ||--o{ FOUND_REPORTS : "reports found"
    FOUND_REPORTS ||--o{ CLAIMS : "receives"
    USERS ||--o{ CLAIMS : "submits"
    USERS ||--o{ CLAIMS : "reviews (admin)"
    LOST_REPORTS ||--o{ CLAIMS : "optional reference"
    LOST_REPORTS ||--o{ ITEM_MATCHES : "candidate"
    FOUND_REPORTS ||--o{ ITEM_MATCHES : "candidate"
```

## Relationships Explained

1. **`ITEMS` ↔ `LOST_REPORTS` / `FOUND_REPORTS` (1 : 0..1):** Each report references its own `ITEMS` record (`UNIQUE (ITEM_ID)`), keeping item attributes (`ITEM_NAME`, `CATEGORY`, `DESCRIPTION`, `COLOR`, `BRAND`, `IDENTIFICATION_DETAILS`, `IMAGE_PATH`) in one normalized place instead of duplicating columns.
2. **`USERS` → `LOST_REPORTS` / `FOUND_REPORTS` (1 : N):** One student or admin can submit many lost or found reports.
3. **`FOUND_REPORTS` → `CLAIMS` (1 : N):** Multiple claims can be submitted against a found item over time while preserving claim history (e.g., if a claim is rejected).
4. **`USERS` → `CLAIMS` (1 : N, claimant & reviewer):** `CLAIMANT_ID` identifies the student claiming the item; `REVIEWED_BY` records which admin approved or rejected the claim.
5. **`LOST_REPORTS` → `CLAIMS` (0..1 : N, optional):** Lets a claim link back to the claimant's original lost report when available.
6. **`LOST_REPORTS` ↔ `FOUND_REPORTS` via `ITEM_MATCHES` (M : N):** Stores advisory possible matches with a `0–100` score and reason. A unique pair constraint (`UQ_MATCH_PAIR`) prevents duplicate match rows. A match never automatically grants ownership.
