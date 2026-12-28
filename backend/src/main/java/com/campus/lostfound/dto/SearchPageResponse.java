package com.campus.lostfound.dto;

import java.util.List;

public record SearchPageResponse(
        List<SearchResultItemResponse> items,
        int page,
        int size,
        long totalElements,
        int totalPages
) {
}
