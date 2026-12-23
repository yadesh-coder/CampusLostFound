package com.campus.lostfound.controller;

import java.util.List;
import java.util.Locale;

import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import com.campus.lostfound.dto.ClaimCreateRequest;
import com.campus.lostfound.dto.ClaimResponse;
import com.campus.lostfound.dto.ClaimReviewRequest;
import com.campus.lostfound.entity.ClaimStatus;
import com.campus.lostfound.service.ClaimService;

import jakarta.validation.Valid;

@RestController
@RequestMapping("/api/claims")
public class ClaimController {

    private final ClaimService claimService;

    public ClaimController(ClaimService claimService) {
        this.claimService = claimService;
    }

    @PostMapping
    public ResponseEntity<ClaimResponse> submitClaim(
            @Valid @RequestBody ClaimCreateRequest request,
            Authentication authentication) {
        ClaimResponse created = claimService.submitClaim(request, authentication.getName());
        return ResponseEntity.status(HttpStatus.CREATED).body(created);
    }

    @GetMapping
    @PreAuthorize("hasRole('ADMIN')")
    public ResponseEntity<List<ClaimResponse>> listAllClaims(
            @RequestParam(required = false) String status,
            Authentication authentication) {
        ClaimStatus parsedStatus = parseOptionalStatus(status);
        return ResponseEntity.ok(claimService.listAllClaims(parsedStatus, authentication.getName()));
    }

    @GetMapping("/mine")
    public ResponseEntity<List<ClaimResponse>> listMyClaims(Authentication authentication) {
        return ResponseEntity.ok(claimService.listMyClaims(authentication.getName()));
    }

    @GetMapping("/{claimId}")
    public ResponseEntity<ClaimResponse> getClaimById(
            @PathVariable Long claimId,
            Authentication authentication) {
        return ResponseEntity.ok(claimService.getClaimById(claimId, authentication.getName()));
    }

    @GetMapping("/found/{foundId}")
    @PreAuthorize("hasRole('ADMIN')")
    public ResponseEntity<List<ClaimResponse>> listClaimsForFoundReport(
            @PathVariable Long foundId,
            Authentication authentication) {
        return ResponseEntity.ok(claimService.listClaimsForFoundReport(foundId, authentication.getName()));
    }

    @PatchMapping("/{claimId}/review")
    @PreAuthorize("hasRole('ADMIN')")
    public ResponseEntity<ClaimResponse> reviewClaim(
            @PathVariable Long claimId,
            @Valid @RequestBody ClaimReviewRequest request,
            Authentication authentication) {
        return ResponseEntity.ok(claimService.reviewClaim(claimId, request, authentication.getName()));
    }

    @DeleteMapping("/{claimId}")
    public ResponseEntity<Void> withdrawClaim(
            @PathVariable Long claimId,
            Authentication authentication) {
        claimService.withdrawClaim(claimId, authentication.getName());
        return ResponseEntity.noContent().build();
    }

    private ClaimStatus parseOptionalStatus(String rawStatus) {
        if (rawStatus == null || rawStatus.isBlank()) {
            return null;
        }
        try {
            return ClaimStatus.valueOf(rawStatus.trim().toUpperCase(Locale.ROOT));
        } catch (IllegalArgumentException ex) {
            throw new IllegalArgumentException("Claim status must be PENDING, APPROVED, or REJECTED.");
        }
    }
}
