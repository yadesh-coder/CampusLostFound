package com.campus.lostfound.dto;

/**
 * Admin-only user detail projection with activity counts (no PASSWORD_HASH).
 */
public record AdminUserDetailResponse(
        AdminUserResponse user,
        long lostReportCount,
        long foundReportCount,
        long claimsSubmittedCount,
        long claimsReviewedCount
) {
}
