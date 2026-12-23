package com.campus.lostfound.dto;

import java.time.LocalDateTime;

import com.campus.lostfound.entity.Claim;
import com.campus.lostfound.entity.ClaimStatus;
import com.campus.lostfound.entity.User;

public record ClaimResponse(
        Long claimId,
        ClaimStatus status,
        String claimDescription,
        String reviewNote,
        LocalDateTime reviewedAt,
        LocalDateTime createdAt,
        LocalDateTime updatedAt,
        UserSummary claimant,
        UserSummary reviewedBy,
        FoundReportResponse foundReport,
        LostReportResponse lostReport
) {
    /**
     * Privacy-safe user reference exposing only fullName and username (never email, phone, or passwordHash).
     */
    public record UserSummary(Long userId, String fullName, String username) {
        public static UserSummary from(User user) {
            if (user == null) {
                return null;
            }
            return new UserSummary(user.getId(), user.getFullName(), user.getUsername());
        }
    }

    public static ClaimResponse from(Claim claim) {
        return new ClaimResponse(
                claim.getId(),
                claim.getStatus(),
                claim.getClaimDescription(),
                claim.getReviewNote(),
                claim.getReviewedAt(),
                claim.getCreatedAt(),
                claim.getUpdatedAt(),
                UserSummary.from(claim.getClaimant()),
                UserSummary.from(claim.getReviewedBy()),
                FoundReportResponse.from(claim.getFoundReport()),
                claim.getLostReport() != null ? LostReportResponse.from(claim.getLostReport()) : null
        );
    }
}
