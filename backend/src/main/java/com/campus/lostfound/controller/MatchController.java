package com.campus.lostfound.controller;

import java.util.List;
import java.util.Locale;

import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import com.campus.lostfound.dto.ItemMatchResponse;
import com.campus.lostfound.dto.MatchScanSummaryResponse;
import com.campus.lostfound.dto.MatchStatusUpdateRequest;
import com.campus.lostfound.entity.MatchStatus;
import com.campus.lostfound.service.MatchingService;

import jakarta.validation.Valid;

@RestController
@RequestMapping("/api/matches")
public class MatchController {

    private final MatchingService matchingService;

    public MatchController(MatchingService matchingService) {
        this.matchingService = matchingService;
    }

    @GetMapping
    public ResponseEntity<List<ItemMatchResponse>> listMatches(
            @RequestParam(required = false) String status,
            @RequestParam(required = false) Integer minScore) {

        MatchStatus parsedStatus = null;
        if (status != null && !status.isBlank()) {
            try {
                parsedStatus = MatchStatus.valueOf(status.trim().toUpperCase(Locale.ROOT));
            } catch (IllegalArgumentException ex) {
                throw new IllegalArgumentException("Match status must be SUGGESTED, CONFIRMED, or DISMISSED.");
            }
        }
        if (minScore != null && (minScore < 0 || minScore > 100)) {
            throw new IllegalArgumentException("Minimum score must be between 0 and 100.");
        }
        return ResponseEntity.ok(matchingService.findMatches(parsedStatus, minScore));
    }

    @GetMapping("/lost/{lostId}")
    public ResponseEntity<List<ItemMatchResponse>> matchesForLost(@PathVariable Long lostId) {
        return ResponseEntity.ok(matchingService.findByLostReport(lostId));
    }

    @GetMapping("/found/{foundId}")
    public ResponseEntity<List<ItemMatchResponse>> matchesForFound(@PathVariable Long foundId) {
        return ResponseEntity.ok(matchingService.findByFoundReport(foundId));
    }

    @PostMapping("/lost/{lostId}/refresh")
    public ResponseEntity<MatchScanSummaryResponse> refreshLost(
            @PathVariable Long lostId,
            Authentication authentication) {
        return ResponseEntity.ok(matchingService.refreshForLostReport(lostId, authentication.getName()));
    }

    @PostMapping("/found/{foundId}/refresh")
    public ResponseEntity<MatchScanSummaryResponse> refreshFound(
            @PathVariable Long foundId,
            Authentication authentication) {
        return ResponseEntity.ok(matchingService.refreshForFoundReport(foundId, authentication.getName()));
    }

    @PostMapping("/scan")
    @PreAuthorize("hasRole('ADMIN')")
    public ResponseEntity<MatchScanSummaryResponse> runFullScan(Authentication authentication) {
        return ResponseEntity.ok(matchingService.runFullScan(authentication.getName()));
    }

    @PatchMapping("/{matchId}/status")
    @PreAuthorize("hasRole('ADMIN')")
    public ResponseEntity<ItemMatchResponse> updateStatus(
            @PathVariable Long matchId,
            @Valid @RequestBody MatchStatusUpdateRequest request,
            Authentication authentication) {
        return ResponseEntity.ok(
                matchingService.updateMatchStatus(matchId, request.getMatchStatus(), authentication.getName()));
    }
}
