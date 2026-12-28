package com.campus.lostfound.service;

import java.time.LocalDate;
import java.util.List;
import java.util.Locale;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.campus.lostfound.dto.SearchPageResponse;
import com.campus.lostfound.dto.SearchResultItemResponse;
import com.campus.lostfound.entity.FoundReportStatus;
import com.campus.lostfound.entity.LostReportStatus;
import com.campus.lostfound.repository.SearchQueryRepository;
import com.campus.lostfound.repository.SearchQueryRepository.SearchCriteria;

@Service
public class SearchService {

    public static final int DEFAULT_PAGE_SIZE = 12;
    public static final int MAX_PAGE_SIZE = 50;

    private final SearchQueryRepository searchQueryRepository;

    public SearchService(SearchQueryRepository searchQueryRepository) {
        this.searchQueryRepository = searchQueryRepository;
    }

    @Transactional(readOnly = true)
    public SearchPageResponse search(
            String q,
            String type,
            String category,
            String location,
            String status,
            LocalDate fromDate,
            LocalDate toDate,
            int page,
            int size) {

        if (page < 0) {
            throw new IllegalArgumentException("Page index must be 0 or greater.");
        }
        int boundedSize = size <= 0 ? DEFAULT_PAGE_SIZE : Math.min(size, MAX_PAGE_SIZE);
        if (fromDate != null && toDate != null && fromDate.isAfter(toDate)) {
            throw new IllegalArgumentException("From date cannot be after to date.");
        }

        String normalizedType = (type == null || type.isBlank())
                ? "ALL"
                : type.trim().toUpperCase(Locale.ROOT);
        if (!normalizedType.equals("ALL") && !normalizedType.equals("LOST") && !normalizedType.equals("FOUND")) {
            throw new IllegalArgumentException("Report type must be ALL, LOST, or FOUND.");
        }

        String normalizedStatus = (status == null || status.isBlank())
                ? null
                : status.trim().toUpperCase(Locale.ROOT);

        LostReportStatus lostStatus = parseOptionalEnum(LostReportStatus.class, normalizedStatus);
        FoundReportStatus foundStatus = parseOptionalEnum(FoundReportStatus.class, normalizedStatus);

        if (normalizedStatus != null) {
            if (normalizedType.equals("LOST") && lostStatus == null) {
                throw new IllegalArgumentException("Invalid lost report status: " + normalizedStatus);
            }
            if (normalizedType.equals("FOUND") && foundStatus == null) {
                throw new IllegalArgumentException("Invalid found report status: " + normalizedStatus);
            }
            if (normalizedType.equals("ALL") && lostStatus == null && foundStatus == null) {
                throw new IllegalArgumentException("Invalid report status: " + normalizedStatus);
            }
        }

        boolean includeLost = (normalizedType.equals("ALL") || normalizedType.equals("LOST"))
                && (normalizedStatus == null || lostStatus != null);
        boolean includeFound = (normalizedType.equals("ALL") || normalizedType.equals("FOUND"))
                && (normalizedStatus == null || foundStatus != null);

        SearchCriteria criteria = new SearchCriteria(
                includeLost,
                includeFound,
                toLikePattern(q),
                blankToUpper(category),
                toLikePattern(location),
                lostStatus,
                foundStatus,
                fromDate,
                toDate
        );

        long totalElements = searchQueryRepository.count(criteria);
        int totalPages = totalElements == 0 ? 0 : (int) Math.ceil((double) totalElements / boundedSize);

        long startRow = (long) page * boundedSize;
        List<SearchResultItemResponse> items = (totalElements == 0 || startRow >= totalElements)
                ? List.of()
                : searchQueryRepository.findPage(criteria, page, boundedSize);

        return new SearchPageResponse(items, page, boundedSize, totalElements, totalPages);
    }

    /**
     * Escapes LIKE wildcard characters (\, %, _) so user input matches literally.
     */
    String toLikePattern(String raw) {
        if (raw == null || raw.isBlank()) {
            return null;
        }
        String escaped = raw.trim().toLowerCase(Locale.ROOT)
                .replace("\\", "\\\\")
                .replace("%", "\\%")
                .replace("_", "\\_");
        return "%" + escaped + "%";
    }

    private String blankToUpper(String raw) {
        return (raw == null || raw.isBlank()) ? null : raw.trim().toUpperCase(Locale.ROOT);
    }

    private <E extends Enum<E>> E parseOptionalEnum(Class<E> type, String value) {
        if (value == null) {
            return null;
        }
        try {
            return Enum.valueOf(type, value);
        } catch (IllegalArgumentException ex) {
            return null;
        }
    }
}
