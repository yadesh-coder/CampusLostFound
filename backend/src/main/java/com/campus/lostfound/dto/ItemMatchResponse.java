package com.campus.lostfound.dto;

import java.time.LocalDateTime;

import com.campus.lostfound.entity.ItemMatch;
import com.campus.lostfound.entity.MatchStatus;

public record ItemMatchResponse(
        Long matchId,
        Integer matchScore,
        String matchReason,
        MatchStatus matchStatus,
        LostReportResponse lostReport,
        FoundReportResponse foundReport,
        LocalDateTime createdAt,
        LocalDateTime updatedAt
) {
    public static ItemMatchResponse from(ItemMatch match) {
        return new ItemMatchResponse(
                match.getId(),
                match.getMatchScore(),
                match.getMatchReason(),
                match.getMatchStatus(),
                LostReportResponse.from(match.getLostReport()),
                FoundReportResponse.from(match.getFoundReport()),
                match.getCreatedAt(),
                match.getUpdatedAt()
        );
    }
}
