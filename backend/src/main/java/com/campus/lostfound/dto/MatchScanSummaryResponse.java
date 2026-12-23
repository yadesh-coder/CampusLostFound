package com.campus.lostfound.dto;

public record MatchScanSummaryResponse(
        int eligibleLostReports,
        int eligibleFoundReports,
        int evaluatedPairs,
        int createdCount,
        int updatedCount,
        int skippedCount,
        boolean truncated
) {
}
