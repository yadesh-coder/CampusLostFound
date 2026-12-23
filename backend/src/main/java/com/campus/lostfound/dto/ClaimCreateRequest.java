package com.campus.lostfound.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

public class ClaimCreateRequest {

    @NotNull(message = "Found report ID is required.")
    private Long foundId;

    private Long lostId;

    @NotBlank(message = "Ownership details are required.")
    @Size(min = 10, max = 1000, message = "Ownership details must be between 10 and 1000 characters.")
    private String claimDescription;

    public Long getFoundId() { return foundId; }
    public void setFoundId(Long foundId) { this.foundId = foundId; }

    public Long getLostId() { return lostId; }
    public void setLostId(Long lostId) { this.lostId = lostId; }

    public String getClaimDescription() { return claimDescription; }
    public void setClaimDescription(String claimDescription) { this.claimDescription = claimDescription; }
}
