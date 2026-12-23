package com.campus.lostfound.service;

import java.time.LocalDate;
import java.util.List;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import com.campus.lostfound.dto.SearchPageResponse;
import com.campus.lostfound.dto.SearchResultItemResponse;
import com.campus.lostfound.entity.FoundReportStatus;
import com.campus.lostfound.entity.ItemStatus;
import com.campus.lostfound.entity.LostReportStatus;
import com.campus.lostfound.repository.SearchQueryRepository;
import com.campus.lostfound.repository.SearchQueryRepository.SearchCriteria;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.clearInvocations;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class SearchServiceTest {

    @Mock
    private SearchQueryRepository searchQueryRepository;

    private SearchService service;

    @BeforeEach
    void setUp() {
        service = new SearchService(searchQueryRepository);
    }

    @Test
    void escapesWildcardsInLikePatterns() {
        assertNull(service.toLikePattern("   "));
        assertEquals("%100\\%\\_bag\\\\test%", service.toLikePattern("100%_BAG\\Test"));
    }

    @Test
    void delegatesCombinedPaginationAndCountsToDatabaseRepository() {
        SearchResultItemResponse r1 = new SearchResultItemResponse(
                "FOUND", 10L, 100L, "Found Dec 15", "BAG", "desc", null, null, null,
                ItemStatus.FOUND, "Lab", LocalDate.of(2026, 12, 15), "ACTIVE", 1L, "A", "a", null);
        SearchResultItemResponse r2 = new SearchResultItemResponse(
                "LOST", 2L, 101L, "Lost Dec 14", "BAG", "desc", null, null, null,
                ItemStatus.LOST, "Lab", LocalDate.of(2026, 12, 14), "ACTIVE", 2L, "B", "b", null);

        when(searchQueryRepository.count(any(SearchCriteria.class))).thenReturn(5L);
        when(searchQueryRepository.findPage(any(SearchCriteria.class), eq(0), eq(2))).thenReturn(List.of(r1, r2));

        SearchPageResponse page = service.search("bag", "ALL", "bag", "lab", null,
                LocalDate.of(2026, 12, 1), LocalDate.of(2026, 12, 20), 0, 2);

        assertEquals(5L, page.totalElements());
        assertEquals(3, page.totalPages());
        assertEquals(0, page.page());
        assertEquals(2, page.size());
        assertEquals(List.of("Found Dec 15", "Lost Dec 14"),
                page.items().stream().map(SearchResultItemResponse::itemName).toList());

        ArgumentCaptor<SearchCriteria> captor = ArgumentCaptor.forClass(SearchCriteria.class);
        verify(searchQueryRepository).count(captor.capture());
        SearchCriteria c = captor.getValue();
        assertTrue(c.includeLost());
        assertTrue(c.includeFound());
        assertEquals("%bag%", c.qPattern());
        assertEquals("BAG", c.category());
        assertEquals("%lab%", c.locPattern());
    }

    @Test
    void skipsDataQueryWhenEmptyOrOutOfRange() {
        when(searchQueryRepository.count(any(SearchCriteria.class))).thenReturn(4L);

        SearchPageResponse outOfRange = service.search(null, "ALL", null, null, null, null, null, 2, 2);
        assertEquals(4L, outOfRange.totalElements());
        assertEquals(2, outOfRange.totalPages());
        assertTrue(outOfRange.items().isEmpty());
        verify(searchQueryRepository, never()).findPage(any(), eq(2), eq(2));
    }

    @Test
    void matchedStatusOnlyIncludesLostBranchAndClaimedOnlyIncludesFoundBranch() {
        when(searchQueryRepository.count(any(SearchCriteria.class))).thenReturn(0L);

        service.search(null, "ALL", null, null, "MATCHED", null, null, 0, 12);
        ArgumentCaptor<SearchCriteria> matchedCap = ArgumentCaptor.forClass(SearchCriteria.class);
        verify(searchQueryRepository).count(matchedCap.capture());
        assertTrue(matchedCap.getValue().includeLost());
        assertFalse(matchedCap.getValue().includeFound());
        assertEquals(LostReportStatus.MATCHED, matchedCap.getValue().lostStatus());

        clearInvocations(searchQueryRepository);
        service.search(null, "ALL", null, null, "CLAIMED", null, null, 0, 12);
        ArgumentCaptor<SearchCriteria> claimedCap = ArgumentCaptor.forClass(SearchCriteria.class);
        verify(searchQueryRepository).count(claimedCap.capture());
        assertFalse(claimedCap.getValue().includeLost());
        assertTrue(claimedCap.getValue().includeFound());
        assertEquals(FoundReportStatus.CLAIMED, claimedCap.getValue().foundStatus());
    }

    @Test
    void capsPageSizeAndValidatesParameters() {
        when(searchQueryRepository.count(any(SearchCriteria.class))).thenReturn(0L);
        SearchPageResponse capped = service.search("bag", "LOST", "bag", "lab", "ACTIVE", null, null, 0, 999);
        assertEquals(SearchService.MAX_PAGE_SIZE, capped.size());

        assertThrows(IllegalArgumentException.class,
                () -> service.search(null, "ALL", null, null, null,
                        LocalDate.of(2026, 12, 20), LocalDate.of(2026, 12, 10), 0, 10));
        assertThrows(IllegalArgumentException.class,
                () -> service.search(null, "INVALID", null, null, null, null, null, 0, 10));
        assertThrows(IllegalArgumentException.class,
                () -> service.search(null, "ALL", null, null, "BOGUS", null, null, 0, 10));
        assertThrows(IllegalArgumentException.class,
                () -> service.search(null, "ALL", null, null, null, null, null, -1, 10));
    }
}
