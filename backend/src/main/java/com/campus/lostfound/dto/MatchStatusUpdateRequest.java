package com.campus.lostfound.dto;

import jakarta.validation.constraints.NotBlank;

public class MatchStatusUpdateRequest {

    @NotBlank(message = "Match status is required.")
    private String matchStatus;

    public String getMatchStatus() { return matchStatus; }
    public void setMatchStatus(String matchStatus) { this.matchStatus = matchStatus; }
}
