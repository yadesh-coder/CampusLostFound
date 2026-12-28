package com.campus.lostfound.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

public class ClaimReviewRequest {

    @NotBlank(message = "Review decision is required.")
    private String decision;

    @Size(max = 500, message = "Review note must not exceed 500 characters.")
    private String reviewNote;

    public String getDecision() { return decision; }
    public void setDecision(String decision) { this.decision = decision; }

    public String getReviewNote() { return reviewNote; }
    public void setReviewNote(String reviewNote) { this.reviewNote = reviewNote; }
}
