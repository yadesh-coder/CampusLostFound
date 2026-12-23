package com.campus.lostfound.repository;

import org.junit.jupiter.api.Test;

import com.campus.lostfound.entity.Role;
import com.campus.lostfound.repository.AdminQueryRepository.BuiltQuery;
import com.campus.lostfound.repository.AdminQueryRepository.UserSearchCriteria;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class AdminQueryRepositoryTest {

    private final AdminQueryRepository repo = new AdminQueryRepository();

    @Test
    void buildsOracle11gRecentActivityQueryWithoutSensitiveFields() {
        BuiltQuery built = repo.buildRecentActivityQuery(15);
        String sql = built.sql();
        String upper = sql.toUpperCase();

        // Oracle 11g UNION ALL + ROW_NUMBER() (no OFFSET/FETCH)
        assertTrue(upper.contains("UNION ALL"));
        assertTrue(upper.contains("ROW_NUMBER() OVER (ORDER BY ACTIVITY_AT DESC, EVENT_TYPE ASC, ENTITY_ID DESC)"));
        assertTrue(upper.contains("WHERE PAGED.RN <= :LIMIT"));
        assertFalse(upper.contains("OFFSET "));
        assertFalse(upper.contains("FETCH FIRST"));

        // Covers all 6 required sources
        assertTrue(upper.contains("'USER_REGISTERED'"));
        assertTrue(upper.contains("'LOST_REPORT_CREATED'"));
        assertTrue(upper.contains("'FOUND_REPORT_CREATED'"));
        assertTrue(upper.contains("'CLAIM_SUBMITTED'"));
        assertTrue(upper.contains("'CLAIM_REVIEWED'"));
        assertTrue(upper.contains("'MATCH_UPDATED'"));

        // Privacy: never selects password hash, email, or phone in activity feed
        assertFalse(upper.contains("PASSWORD_HASH"));
        assertFalse(upper.contains("EMAIL"));
        assertFalse(upper.contains("PHONE"));

        assertEquals(15, built.params().get("limit"));
    }

    @Test
    void buildsOracle11gUserSearchAndPaginationQueryWithoutPasswordHash() {
        UserSearchCriteria criteria = new UserSearchCriteria("%alice%", Role.STUDENT, 1);
        BuiltQuery built = repo.buildUsersPagedQuery(criteria, 2, 10);
        String sql = built.sql();
        String upper = sql.toUpperCase();

        assertTrue(upper.contains("LOWER(U.FULL_NAME) LIKE :QPATTERN ESCAPE '\\'"));
        assertTrue(upper.contains("LOWER(U.USERNAME) LIKE :QPATTERN ESCAPE '\\'"));
        assertTrue(upper.contains("LOWER(U.EMAIL) LIKE :QPATTERN ESCAPE '\\'"));
        assertTrue(upper.contains("U.ROLE = :ROLE"));
        assertTrue(upper.contains("U.IS_ACTIVE = :ACTIVEFLAG"));
        assertTrue(upper.contains("ROW_NUMBER() OVER (ORDER BY CREATED_AT DESC, USER_ID DESC)"));
        assertTrue(upper.contains("WHERE PAGED.RN > :STARTROW AND PAGED.RN <= :ENDROW"));
        assertFalse(upper.contains("OFFSET "));
        assertFalse(upper.contains("FETCH FIRST"));

        // Never exposes PASSWORD_HASH and never uses SELECT * on USERS
        assertFalse(upper.contains("PASSWORD_HASH"));
        assertFalse(sql.contains("alice"));
        assertTrue(upper.contains("U.EMAIL"));
        assertTrue(upper.contains("U.PHONE"));

        assertEquals("%alice%", built.params().get("qPattern"));
        assertEquals("STUDENT", built.params().get("role"));
        assertEquals(1, built.params().get("activeFlag"));
        assertEquals(20, built.params().get("startRow"));
        assertEquals(30, built.params().get("endRow"));
    }

    @Test
    void omitsWhereClauseWhenNoUserFiltersProvided() {
        BuiltQuery built = repo.buildUsersBaseQuery(new UserSearchCriteria(null, null, null));
        assertFalse(built.sql().toUpperCase().contains("WHERE "));
        assertTrue(built.params().isEmpty());
    }
}
