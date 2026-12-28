-- ============================================================================
-- Campus Lost & Found — Oracle 11g XE Schema (11.2.0.2 Compatible)
-- Run as user: campus_lf (NEVER run as SYSTEM)
-- Notes:
--   - Uses Oracle SEQUENCE objects (no 12c+ IDENTITY columns).
--   - Uses NUMBER(1) for boolean flags (Oracle 11g has no BOOLEAN column type).
--   - All identifiers are <= 30 characters (Oracle 11g limit).
--   - No triggers required (DEFAULT SYSTIMESTAMP + JPA @PreUpdate).
--   - No DROP statements are included to prevent accidental data loss.
-- ============================================================================

-- ============================================================================
-- 1. SEQUENCES
-- ============================================================================
CREATE SEQUENCE SEQ_USERS_ID         START WITH 1 INCREMENT BY 1 NOCACHE NOCYCLE;
CREATE SEQUENCE SEQ_ITEMS_ID         START WITH 1 INCREMENT BY 1 NOCACHE NOCYCLE;
CREATE SEQUENCE SEQ_LOST_REPORTS_ID  START WITH 1 INCREMENT BY 1 NOCACHE NOCYCLE;
CREATE SEQUENCE SEQ_FOUND_REPORTS_ID START WITH 1 INCREMENT BY 1 NOCACHE NOCYCLE;
CREATE SEQUENCE SEQ_CLAIMS_ID        START WITH 1 INCREMENT BY 1 NOCACHE NOCYCLE;
CREATE SEQUENCE SEQ_ITEM_MATCHES_ID  START WITH 1 INCREMENT BY 1 NOCACHE NOCYCLE;

-- ============================================================================
-- 2. USERS
-- ============================================================================
CREATE TABLE USERS (
    USER_ID       NUMBER(19)                   NOT NULL,
    FULL_NAME     VARCHAR2(100)                NOT NULL,
    EMAIL         VARCHAR2(150)                NOT NULL,
    PHONE         VARCHAR2(15)                 NOT NULL,
    DEPARTMENT    VARCHAR2(100),
    ACADEMIC_YEAR NUMBER(1),
    USERNAME      VARCHAR2(50)                 NOT NULL,
    PASSWORD_HASH VARCHAR2(255)                NOT NULL,
    ROLE          VARCHAR2(20)  DEFAULT 'STUDENT' NOT NULL,
    IS_ACTIVE     NUMBER(1)     DEFAULT 1      NOT NULL,
    CREATED_AT    TIMESTAMP     DEFAULT SYSTIMESTAMP NOT NULL,
    UPDATED_AT    TIMESTAMP     DEFAULT SYSTIMESTAMP NOT NULL,
    CONSTRAINT PK_USERS          PRIMARY KEY (USER_ID),
    CONSTRAINT UQ_USERS_EMAIL    UNIQUE (EMAIL),
    CONSTRAINT UQ_USERS_USERNAME UNIQUE (USERNAME),
    CONSTRAINT CK_USERS_ROLE     CHECK (ROLE IN ('STUDENT', 'FACULTY', 'ADMIN')),
    CONSTRAINT CK_USERS_YEAR     CHECK (ACADEMIC_YEAR IS NULL OR ACADEMIC_YEAR BETWEEN 1 AND 5),
    CONSTRAINT CK_USERS_ACTIVE   CHECK (IS_ACTIVE IN (0, 1))
);

-- ============================================================================
-- 3. ITEMS
-- Shared catalog of reported item details (referenced by LOST/FOUND reports)
-- ============================================================================
CREATE TABLE ITEMS (
    ITEM_ID                NUMBER(19)                    NOT NULL,
    ITEM_NAME              VARCHAR2(120)                 NOT NULL,
    CATEGORY               VARCHAR2(50)                  NOT NULL,
    DESCRIPTION            VARCHAR2(1000)                NOT NULL,
    COLOR                  VARCHAR2(40),
    BRAND                  VARCHAR2(60),
    IDENTIFICATION_DETAILS VARCHAR2(500),
    IMAGE_PATH             VARCHAR2(300),
    STATUS                 VARCHAR2(20)  DEFAULT 'LOST'  NOT NULL,
    CREATED_AT             TIMESTAMP     DEFAULT SYSTIMESTAMP NOT NULL,
    UPDATED_AT             TIMESTAMP     DEFAULT SYSTIMESTAMP NOT NULL,
    CONSTRAINT PK_ITEMS        PRIMARY KEY (ITEM_ID),
    CONSTRAINT CK_ITEMS_STATUS CHECK (STATUS IN ('LOST', 'FOUND', 'CLAIMED', 'RETURNED', 'CLOSED'))
);

-- ============================================================================
-- 4. LOST_REPORTS
-- ============================================================================
CREATE TABLE LOST_REPORTS (
    LOST_ID       NUMBER(19)                     NOT NULL,
    ITEM_ID       NUMBER(19)                     NOT NULL,
    REPORTER_ID   NUMBER(19)                     NOT NULL,
    LOST_LOCATION VARCHAR2(150)                  NOT NULL,
    LOST_DATE     DATE                           NOT NULL,
    REPORT_STATUS VARCHAR2(20)  DEFAULT 'ACTIVE' NOT NULL,
    CREATED_AT    TIMESTAMP     DEFAULT SYSTIMESTAMP NOT NULL,
    UPDATED_AT    TIMESTAMP     DEFAULT SYSTIMESTAMP NOT NULL,
    CONSTRAINT PK_LOST_REPORTS  PRIMARY KEY (LOST_ID),
    CONSTRAINT UQ_LOST_ITEM_ID  UNIQUE (ITEM_ID),
    CONSTRAINT FK_LOST_ITEM     FOREIGN KEY (ITEM_ID)     REFERENCES ITEMS (ITEM_ID),
    CONSTRAINT FK_LOST_REPORTER FOREIGN KEY (REPORTER_ID) REFERENCES USERS (USER_ID),
    CONSTRAINT CK_LOST_STATUS   CHECK (REPORT_STATUS IN ('ACTIVE', 'MATCHED', 'RESOLVED', 'CLOSED'))
);

-- ============================================================================
-- 5. FOUND_REPORTS
-- ============================================================================
CREATE TABLE FOUND_REPORTS (
    FOUND_ID       NUMBER(19)                     NOT NULL,
    ITEM_ID        NUMBER(19)                     NOT NULL,
    REPORTER_ID    NUMBER(19)                     NOT NULL,
    FOUND_LOCATION VARCHAR2(150)                  NOT NULL,
    FOUND_DATE     DATE                           NOT NULL,
    REPORT_STATUS  VARCHAR2(20)  DEFAULT 'ACTIVE' NOT NULL,
    CREATED_AT     TIMESTAMP     DEFAULT SYSTIMESTAMP NOT NULL,
    UPDATED_AT     TIMESTAMP     DEFAULT SYSTIMESTAMP NOT NULL,
    CONSTRAINT PK_FOUND_REPORTS  PRIMARY KEY (FOUND_ID),
    CONSTRAINT UQ_FOUND_ITEM_ID  UNIQUE (ITEM_ID),
    CONSTRAINT FK_FOUND_ITEM     FOREIGN KEY (ITEM_ID)     REFERENCES ITEMS (ITEM_ID),
    CONSTRAINT FK_FOUND_REPORTER FOREIGN KEY (REPORTER_ID) REFERENCES USERS (USER_ID),
    CONSTRAINT CK_FOUND_STATUS   CHECK (REPORT_STATUS IN ('ACTIVE', 'CLAIMED', 'CLOSED'))
);

-- ============================================================================
-- 6. CLAIMS
-- Tracks student ownership claims and admin review decisions / history
-- ============================================================================
CREATE TABLE CLAIMS (
    CLAIM_ID          NUMBER(19)                      NOT NULL,
    FOUND_ID          NUMBER(19)                      NOT NULL,
    CLAIMANT_ID       NUMBER(19)                      NOT NULL,
    LOST_ID           NUMBER(19),
    CLAIM_DESCRIPTION VARCHAR2(1000)                  NOT NULL,
    STATUS            VARCHAR2(20)  DEFAULT 'PENDING' NOT NULL,
    REVIEWED_BY       NUMBER(19),
    REVIEW_NOTE       VARCHAR2(500),
    REVIEWED_AT       TIMESTAMP,
    CREATED_AT        TIMESTAMP     DEFAULT SYSTIMESTAMP NOT NULL,
    UPDATED_AT        TIMESTAMP     DEFAULT SYSTIMESTAMP NOT NULL,
    CONSTRAINT PK_CLAIMS         PRIMARY KEY (CLAIM_ID),
    CONSTRAINT FK_CLAIM_FOUND    FOREIGN KEY (FOUND_ID)    REFERENCES FOUND_REPORTS (FOUND_ID),
    CONSTRAINT FK_CLAIM_CLAIMANT FOREIGN KEY (CLAIMANT_ID) REFERENCES USERS (USER_ID),
    CONSTRAINT FK_CLAIM_LOST     FOREIGN KEY (LOST_ID)     REFERENCES LOST_REPORTS (LOST_ID),
    CONSTRAINT FK_CLAIM_REVIEWER FOREIGN KEY (REVIEWED_BY) REFERENCES USERS (USER_ID),
    CONSTRAINT CK_CLAIMS_STATUS  CHECK (STATUS IN ('PENDING', 'APPROVED', 'REJECTED'))
);

-- ============================================================================
-- 7. ITEM_MATCHES
-- Advisory possible matches between LOST_REPORTS and FOUND_REPORTS
-- (A match NEVER automatically grants ownership; admin claim review required.)
-- ============================================================================
CREATE TABLE ITEM_MATCHES (
    MATCH_ID     NUMBER(19)                        NOT NULL,
    LOST_ID      NUMBER(19)                        NOT NULL,
    FOUND_ID     NUMBER(19)                        NOT NULL,
    MATCH_SCORE  NUMBER(3)                         NOT NULL,
    MATCH_REASON VARCHAR2(500),
    MATCH_STATUS VARCHAR2(20)  DEFAULT 'SUGGESTED' NOT NULL,
    CREATED_AT   TIMESTAMP     DEFAULT SYSTIMESTAMP NOT NULL,
    UPDATED_AT   TIMESTAMP     DEFAULT SYSTIMESTAMP NOT NULL,
    CONSTRAINT PK_ITEM_MATCHES PRIMARY KEY (MATCH_ID),
    CONSTRAINT UQ_MATCH_PAIR   UNIQUE (LOST_ID, FOUND_ID),
    CONSTRAINT FK_MATCH_LOST   FOREIGN KEY (LOST_ID)  REFERENCES LOST_REPORTS (LOST_ID),
    CONSTRAINT FK_MATCH_FOUND  FOREIGN KEY (FOUND_ID) REFERENCES FOUND_REPORTS (FOUND_ID),
    CONSTRAINT CK_MATCH_SCORE  CHECK (MATCH_SCORE BETWEEN 0 AND 100),
    CONSTRAINT CK_MATCH_STATUS CHECK (MATCH_STATUS IN ('SUGGESTED', 'CONFIRMED', 'DISMISSED'))
);

-- ============================================================================
-- 8. INDEXES (for frequent search, filter, and join queries)
-- ============================================================================
CREATE INDEX IDX_ITEMS_NAME_CAT  ON ITEMS (ITEM_NAME, CATEGORY);
CREATE INDEX IDX_ITEMS_STATUS    ON ITEMS (STATUS);

CREATE INDEX IDX_LOST_LOC_DATE   ON LOST_REPORTS (LOST_LOCATION, LOST_DATE);
CREATE INDEX IDX_LOST_REPORTER   ON LOST_REPORTS (REPORTER_ID);

CREATE INDEX IDX_FOUND_LOC_DATE  ON FOUND_REPORTS (FOUND_LOCATION, FOUND_DATE);
CREATE INDEX IDX_FOUND_REPORTER  ON FOUND_REPORTS (REPORTER_ID);

CREATE INDEX IDX_CLAIMS_STATUS   ON CLAIMS (STATUS);
CREATE INDEX IDX_CLAIMS_CLAIMANT ON CLAIMS (CLAIMANT_ID);
CREATE INDEX IDX_CLAIMS_FOUND    ON CLAIMS (FOUND_ID);

CREATE INDEX IDX_MATCHES_LOST    ON ITEM_MATCHES (LOST_ID);
CREATE INDEX IDX_MATCHES_FOUND   ON ITEM_MATCHES (FOUND_ID);
