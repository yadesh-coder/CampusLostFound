-- ============================================================================
-- Campus Lost & Found — Sample Test Data (Oracle 11g XE Compatible)
-- Run ONCE as user: campus_lf, AFTER database/schema.sql.
-- Security note:
--   PASSWORD_HASH values are intentionally non-functional placeholders so no
--   default weak passwords exist in Git. Real BCrypt-hashed accounts will be
--   created via registration / secure seeding in Milestone 4.
-- ============================================================================

-- 1. Sample Users (1 admin, 3 students)
INSERT INTO USERS (
    USER_ID, FULL_NAME, EMAIL, PHONE, DEPARTMENT, ACADEMIC_YEAR,
    USERNAME, PASSWORD_HASH, ROLE, IS_ACTIVE
) VALUES (
    SEQ_USERS_ID.NEXTVAL, 'Campus Admin', 'admin.demo@campus.edu', '9000000001',
    'Administration', NULL, 'campus_admin', '!DISABLED_SEED_HASH_M4!', 'ADMIN', 1
);

INSERT INTO USERS (
    USER_ID, FULL_NAME, EMAIL, PHONE, DEPARTMENT, ACADEMIC_YEAR,
    USERNAME, PASSWORD_HASH, ROLE, IS_ACTIVE
) VALUES (
    SEQ_USERS_ID.NEXTVAL, 'Aarav Kumar', 'aarav.demo@campus.edu', '9000000002',
    'Computer Science', 3, 'aarav_k', '!DISABLED_SEED_HASH_M4!', 'STUDENT', 1
);

INSERT INTO USERS (
    USER_ID, FULL_NAME, EMAIL, PHONE, DEPARTMENT, ACADEMIC_YEAR,
    USERNAME, PASSWORD_HASH, ROLE, IS_ACTIVE
) VALUES (
    SEQ_USERS_ID.NEXTVAL, 'Diya Nair', 'diya.demo@campus.edu', '9000000003',
    'Electronics', 2, 'diya_n', '!DISABLED_SEED_HASH_M4!', 'STUDENT', 1
);

INSERT INTO USERS (
    USER_ID, FULL_NAME, EMAIL, PHONE, DEPARTMENT, ACADEMIC_YEAR,
    USERNAME, PASSWORD_HASH, ROLE, IS_ACTIVE
) VALUES (
    SEQ_USERS_ID.NEXTVAL, 'Rohan Verma', 'rohan.demo@campus.edu', '9000000004',
    'Mechanical', 4, 'rohan_v', '!DISABLED_SEED_HASH_M4!', 'STUDENT', 1
);

-- 2. Lost Items + LOST_REPORTS
INSERT INTO ITEMS (
    ITEM_ID, ITEM_NAME, CATEGORY, DESCRIPTION, COLOR, BRAND,
    IDENTIFICATION_DETAILS, STATUS
) VALUES (
    SEQ_ITEMS_ID.NEXTVAL, 'Black Backpack', 'BAG',
    'Black laptop backpack with two zippered compartments',
    'Black', 'American Tourister', 'Small blue keychain attached to front zip', 'LOST'
);

INSERT INTO LOST_REPORTS (
    LOST_ID, ITEM_ID, REPORTER_ID, LOST_LOCATION, LOST_DATE, REPORT_STATUS
) VALUES (
    SEQ_LOST_REPORTS_ID.NEXTVAL,
    SEQ_ITEMS_ID.CURRVAL,
    (SELECT USER_ID FROM USERS WHERE USERNAME = 'aarav_k'),
    'Computer Lab',
    DATE '2026-12-10',
    'ACTIVE'
);

INSERT INTO ITEMS (
    ITEM_ID, ITEM_NAME, CATEGORY, DESCRIPTION, COLOR, BRAND,
    IDENTIFICATION_DETAILS, STATUS
) VALUES (
    SEQ_ITEMS_ID.NEXTVAL, 'College ID Card', 'ID_CARD',
    'Blue laminated student identity card with lanyard',
    'Blue', 'Campus Press', 'Initials DN written on back corner', 'LOST'
);

INSERT INTO LOST_REPORTS (
    LOST_ID, ITEM_ID, REPORTER_ID, LOST_LOCATION, LOST_DATE, REPORT_STATUS
) VALUES (
    SEQ_LOST_REPORTS_ID.NEXTVAL,
    SEQ_ITEMS_ID.CURRVAL,
    (SELECT USER_ID FROM USERS WHERE USERNAME = 'diya_n'),
    'Main Block',
    DATE '2026-12-12',
    'ACTIVE'
);

-- 3. Found Items + FOUND_REPORTS
INSERT INTO ITEMS (
    ITEM_ID, ITEM_NAME, CATEGORY, DESCRIPTION, COLOR, BRAND,
    IDENTIFICATION_DETAILS, STATUS
) VALUES (
    SEQ_ITEMS_ID.NEXTVAL, 'Black Backpack', 'BAG',
    'Laptop backpack left near row 3 desk',
    'Black', 'American Tourister', 'Blue rubber keychain on zipper', 'FOUND'
);

INSERT INTO FOUND_REPORTS (
    FOUND_ID, ITEM_ID, REPORTER_ID, FOUND_LOCATION, FOUND_DATE, REPORT_STATUS
) VALUES (
    SEQ_FOUND_REPORTS_ID.NEXTVAL,
    SEQ_ITEMS_ID.CURRVAL,
    (SELECT USER_ID FROM USERS WHERE USERNAME = 'rohan_v'),
    'Computer Lab',
    DATE '2026-12-11',
    'ACTIVE'
);

INSERT INTO ITEMS (
    ITEM_ID, ITEM_NAME, CATEGORY, DESCRIPTION, COLOR, BRAND,
    IDENTIFICATION_DETAILS, STATUS
) VALUES (
    SEQ_ITEMS_ID.NEXTVAL, 'Blue College ID Card', 'ID_CARD',
    'Student ID card picked up near entrance steps',
    'Blue', 'Campus Press', 'Blue strap, slightly worn edge', 'FOUND'
);

INSERT INTO FOUND_REPORTS (
    FOUND_ID, ITEM_ID, REPORTER_ID, FOUND_LOCATION, FOUND_DATE, REPORT_STATUS
) VALUES (
    SEQ_FOUND_REPORTS_ID.NEXTVAL,
    SEQ_ITEMS_ID.CURRVAL,
    (SELECT USER_ID FROM USERS WHERE USERNAME = 'aarav_k'),
    'Main Block',
    DATE '2026-12-13',
    'ACTIVE'
);

-- 4. Advisory Possible Matches (ITEM_MATCHES)
INSERT INTO ITEM_MATCHES (
    MATCH_ID, LOST_ID, FOUND_ID, MATCH_SCORE, MATCH_REASON, MATCH_STATUS
) VALUES (
    SEQ_ITEM_MATCHES_ID.NEXTVAL,
    (SELECT l.LOST_ID FROM LOST_REPORTS l JOIN ITEMS i ON l.ITEM_ID = i.ITEM_ID
      WHERE i.ITEM_NAME = 'Black Backpack' AND ROWNUM = 1),
    (SELECT f.FOUND_ID FROM FOUND_REPORTS f JOIN ITEMS i ON f.ITEM_ID = i.ITEM_ID
      WHERE i.ITEM_NAME = 'Black Backpack' AND ROWNUM = 1),
    100,
    'Category, Item Name, Color, Brand, Location matched',
    'SUGGESTED'
);

INSERT INTO ITEM_MATCHES (
    MATCH_ID, LOST_ID, FOUND_ID, MATCH_SCORE, MATCH_REASON, MATCH_STATUS
) VALUES (
    SEQ_ITEM_MATCHES_ID.NEXTVAL,
    (SELECT l.LOST_ID FROM LOST_REPORTS l JOIN ITEMS i ON l.ITEM_ID = i.ITEM_ID
      WHERE i.ITEM_NAME = 'College ID Card' AND ROWNUM = 1),
    (SELECT f.FOUND_ID FROM FOUND_REPORTS f JOIN ITEMS i ON f.ITEM_ID = i.ITEM_ID
      WHERE i.ITEM_NAME = 'Blue College ID Card' AND ROWNUM = 1),
    75,
    'Category, Color, Brand, Location matched',
    'SUGGESTED'
);

-- 5. Sample Pending Claim
INSERT INTO CLAIMS (
    CLAIM_ID, FOUND_ID, CLAIMANT_ID, LOST_ID, CLAIM_DESCRIPTION, STATUS
) VALUES (
    SEQ_CLAIMS_ID.NEXTVAL,
    (SELECT f.FOUND_ID FROM FOUND_REPORTS f JOIN ITEMS i ON f.ITEM_ID = i.ITEM_ID
      WHERE i.ITEM_NAME = 'Black Backpack' AND ROWNUM = 1),
    (SELECT USER_ID FROM USERS WHERE USERNAME = 'aarav_k'),
    (SELECT l.LOST_ID FROM LOST_REPORTS l JOIN ITEMS i ON l.ITEM_ID = i.ITEM_ID
      WHERE i.ITEM_NAME = 'Black Backpack' AND ROWNUM = 1),
    'My backpack has a small blue keychain on the front zip and a notebook inside.',
    'PENDING'
);

COMMIT;
