package com.campus.lostfound.dto;

import java.util.List;
import java.util.Map;

public record AdminDashboardResponse(
        UserStats users,
        StatusStats lostReports,
        StatusStats foundReports,
        StatusStats items,
        StatusStats claims,
        StatusStats matches,
        List<AdminActivityItemResponse> recentActivity
) {
    public record UserStats(
            long total,
            long active,
            long inactive,
            Map<String, Long> byRole
    ) {
    }

    public record StatusStats(
            long total,
            Map<String, Long> byStatus
    ) {
    }
}
