package com.campus.lostfound.repository;

import java.time.LocalDate;

import org.junit.jupiter.api.Test;

import com.campus.lostfound.entity.FoundReportStatus;
import com.campus.lostfound.entity.LostReportStatus;
import com.campus.lostfound.repository.SearchQueryRepository.BuiltQuery;
import com.campus.lostfound.repository.SearchQueryRepository.SearchCriteria;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

class SearchQueryRepositoryTest {

    private final SearchQueryRepository repo = new SearchQueryRepository();

    @Test
    void buildsOracle11gUnionAllQueryWithRowNumberAndGlobalOrder() {
        SearchCriteria criteria = new SearchCriteria(
                true, true,
                "%backpack%", "BAG", "%lab%",
                LostReportStatus.ACTIVE, FoundReportStatus.ACTIVE,
                LocalDate.of(2026, 12, 1), LocalDate.of(2026, 12, 31)
        );

        BuiltQuery built = repo.buildPagedQuery(criteria, 1, 10);
        assertNotNull(built);
        String sql = built.sql();

        // Oracle 11g compatible UNION ALL + ROW_NUMBER() (no OFFSET/FETCH)
        assertTrue(sql.contains("UNION ALL"));
        assertTrue(sql.contains("ROW_NUMBER() OVER (ORDER BY REPORT_DATE DESC, CREATED_AT DESC, REPORT_TYPE ASC, REPORT_ID DESC)"));
        assertTrue(sql.contains("WHERE PAGED.RN > :startRow AND PAGED.RN <= :endRow"));
        assertTrue(sql.contains("ESCAPE '\\'"));
        assertFalse(sql.toUpperCase().contains("FETCH FIRST"));
        assertFalse(sql.toUpperCase().contains("OFFSET "));

        // Privacy: never select email, phone, or password hash
        assertFalse(sql.toUpperCase().contains("PASSWORD_HASH"));
        assertFalse(sql.toUpperCase().contains("U.EMAIL"));
        assertFalse(sql.toUpperCase().contains("U.PHONE"));

        // Bound parameters (no raw user input concatenated into SQL)
        assertFalse(sql.contains("backpack"));
        assertFalse(sql.contains("lab"));
        assertEquals(10, built.params().get("startRow"));
        assertEquals(20, built.params().get("endRow"));
        assertEquals("%backpack%", built.params().get("qPattern"));
        assertEquals("BAG", built.params().get("category"));
        assertEquals("%lab%", built.params().get("locPattern"));
        assertEquals("ACTIVE", built.params().get("lostStatus"));
        assertEquals("ACTIVE", built.params().get("foundStatus"));
    }

    @Test
    void buildsSingleBranchQueryWhenFilteredToLostOrFoundOnly() {
        SearchCriteria lostOnly = new SearchCriteria(
                true, false, null, null, null, null, null, null, null
        );
        BuiltQuery builtLost = repo.buildUnionQuery(lostOnly);
        assertNotNull(builtLost);
        assertFalse(builtLost.sql().contains("UNION ALL"));
        assertTrue(builtLost.sql().contains("FROM LOST_REPORTS lr"));
        assertFalse(builtLost.sql().contains("FROM FOUND_REPORTS fr"));

        SearchCriteria none = new SearchCriteria(
                false, false, null, null, null, null, null, null, null
        );
        assertNull(repo.buildUnionQuery(none));
        assertNull(repo.buildPagedQuery(none, 0, 12));
    }
}
