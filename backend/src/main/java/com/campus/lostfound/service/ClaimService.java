package com.campus.lostfound.service;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Locale;
import java.util.Objects;

import org.springframework.security.access.AccessDeniedException;
import org.springframework.security.core.userdetails.UsernameNotFoundException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.campus.lostfound.dto.ClaimCreateRequest;
import com.campus.lostfound.dto.ClaimResponse;
import com.campus.lostfound.dto.ClaimReviewRequest;
import com.campus.lostfound.entity.Claim;
import com.campus.lostfound.entity.ClaimStatus;
import com.campus.lostfound.entity.FoundReport;
import com.campus.lostfound.entity.FoundReportStatus;
import com.campus.lostfound.entity.ItemStatus;
import com.campus.lostfound.entity.LostReport;
import com.campus.lostfound.entity.LostReportStatus;
import com.campus.lostfound.entity.Role;
import com.campus.lostfound.entity.User;
import com.campus.lostfound.exception.ConflictException;
import com.campus.lostfound.exception.ResourceNotFoundException;
import com.campus.lostfound.repository.ClaimRepository;
import com.campus.lostfound.repository.FoundReportRepository;
import com.campus.lostfound.repository.LostReportRepository;
import com.campus.lostfound.repository.UserRepository;

@Service
public class ClaimService {

    public static final String COMPETING_CLAIM_REJECTION_NOTE =
            "Another claim for this item was approved.";

    private final ClaimRepository claimRepository;
    private final FoundReportRepository foundReportRepository;
    private final LostReportRepository lostReportRepository;
    private final UserRepository userRepository;

    public ClaimService(
            ClaimRepository claimRepository,
            FoundReportRepository foundReportRepository,
            LostReportRepository lostReportRepository,
            UserRepository userRepository) {
        this.claimRepository = claimRepository;
        this.foundReportRepository = foundReportRepository;
        this.lostReportRepository = lostReportRepository;
        this.userRepository = userRepository;
    }

    @Transactional
    public ClaimResponse submitClaim(ClaimCreateRequest request, String authenticatedUsername) {
        User claimant = getCurrentUser(authenticatedUsername);

        if (request == null || request.getFoundId() == null) {
            throw new IllegalArgumentException("Found report ID is required.");
        }
        String description = request.getClaimDescription() == null ? "" : request.getClaimDescription().trim();
        if (description.length() < 10 || description.length() > 1000) {
            throw new IllegalArgumentException("Ownership details must be between 10 and 1000 characters.");
        }

        // Lock FOUND_REPORT row to coordinate with concurrent admin approval on the same item.
        FoundReport foundReport = foundReportRepository.findByIdForUpdate(request.getFoundId())
                .orElseThrow(() -> new ResourceNotFoundException("Found report not found."));

        if (foundReport.getReporter().getId().equals(claimant.getId())) {
            throw new ConflictException("You cannot submit a claim for a found report you created.");
        }
        if (!isFoundReportEligible(foundReport)) {
            throw new ConflictException("This found report is no longer available for claims.");
        }

        if (claimRepository.existsByClaimantIdAndFoundReportIdAndStatus(
                claimant.getId(), foundReport.getId(), ClaimStatus.PENDING)) {
            throw new ConflictException("You already have a pending claim for this found report.");
        }

        LostReport linkedLost = null;
        if (request.getLostId() != null) {
            // Deterministic global lock order: FOUND_REPORTS first (above), LOST_REPORTS second.
            linkedLost = lostReportRepository.findByIdForUpdate(request.getLostId())
                    .orElseThrow(() -> new ResourceNotFoundException("Linked lost report not found."));
            if (!linkedLost.getReporter().getId().equals(claimant.getId())) {
                throw new AccessDeniedException("You can only link your own lost report to a claim.");
            }
            if (!isLostReportEligible(linkedLost)) {
                throw new ConflictException("The linked lost report is no longer active.");
            }
        }

        Claim claim = new Claim();
        claim.setFoundReport(foundReport);
        claim.setClaimant(claimant);
        claim.setLostReport(linkedLost);
        claim.setClaimDescription(description);
        claim.setStatus(ClaimStatus.PENDING);

        Claim saved = claimRepository.save(claim);
        return ClaimResponse.from(saved);
    }

    @Transactional(readOnly = true)
    public List<ClaimResponse> listMyClaims(String authenticatedUsername) {
        User user = getCurrentUser(authenticatedUsername);
        return claimRepository.findByClaimantIdWithDetails(user.getId())
                .stream()
                .map(ClaimResponse::from)
                .toList();
    }

    @Transactional(readOnly = true)
    public ClaimResponse getClaimById(Long claimId, String authenticatedUsername) {
        User user = getCurrentUser(authenticatedUsername);
        Claim claim = claimRepository.findByIdWithDetails(claimId)
                .orElseThrow(() -> new ResourceNotFoundException("Claim not found."));
        boolean isOwner = claim.getClaimant().getId().equals(user.getId());
        if (!isOwner && user.getRole() != Role.ADMIN) {
            throw new AccessDeniedException("You do not have permission to view this claim.");
        }
        return ClaimResponse.from(claim);
    }

    @Transactional(readOnly = true)
    public List<ClaimResponse> listAllClaims(ClaimStatus statusFilter, String authenticatedUsername) {
        ensureAdmin(getCurrentUser(authenticatedUsername), "Only administrators can view all claims.");
        List<Claim> claims = (statusFilter == null)
                ? claimRepository.findAllWithDetails()
                : claimRepository.findByStatusWithDetails(statusFilter);
        return claims.stream().map(ClaimResponse::from).toList();
    }

    @Transactional(readOnly = true)
    public List<ClaimResponse> listClaimsForFoundReport(Long foundId, String authenticatedUsername) {
        ensureAdmin(getCurrentUser(authenticatedUsername), "Only administrators can view claims for a report.");
        if (!foundReportRepository.existsById(foundId)) {
            throw new ResourceNotFoundException("Found report not found.");
        }
        return claimRepository.findByFoundIdWithDetails(foundId)
                .stream()
                .map(ClaimResponse::from)
                .toList();
    }

    @Transactional
    public void withdrawClaim(Long claimId, String authenticatedUsername) {
        User user = getCurrentUser(authenticatedUsername);

        // Fetch scalar FOUND_ID first so no Claim/FoundReport entity enters L1 cache before locking.
        Long foundId = claimRepository.findFoundReportIdByClaimId(claimId)
                .orElseThrow(() -> new ResourceNotFoundException("Claim not found."));
        foundReportRepository.findByIdForUpdate(foundId)
                .orElseThrow(() -> new ResourceNotFoundException("Found report not found."));

        // Load Claim only after acquiring the FOUND_REPORT row lock so status is fresh.
        Claim claim = claimRepository.findByIdWithDetails(claimId)
                .orElseThrow(() -> new ResourceNotFoundException("Claim not found."));
        if (!claim.getClaimant().getId().equals(user.getId())) {
            throw new AccessDeniedException("You can only withdraw your own claims.");
        }
        if (claim.getStatus() != ClaimStatus.PENDING) {
            throw new ConflictException("Only pending claims can be withdrawn.");
        }
        claimRepository.delete(claim);
    }

    @Transactional
    public ClaimResponse reviewClaim(Long claimId, ClaimReviewRequest request, String authenticatedUsername) {
        User reviewer = getCurrentUser(authenticatedUsername);
        ensureAdmin(reviewer, "Only administrators can review claims.");

        ClaimStatus decision = parseDecision(request != null ? request.getDecision() : null);
        String note = blankToNull(request != null ? request.getReviewNote() : null);
        if (note != null && note.length() > 500) {
            throw new IllegalArgumentException("Review note must not exceed 500 characters.");
        }

        // Deterministic global lock order to prevent deadlocks and stale L1 cache:
        // 1) Scalar FOUND_ID lookup (no entities cached)
        // 2) Lock FOUND_REPORTS row (SELECT ... FOR UPDATE)
        // 3) On APPROVED, scalar LOST_ID lookup + lock LOST_REPORTS row (SELECT ... FOR UPDATE)
        // 4) Only after all required locks are held, load Claim with details (fresh committed state)
        Long foundId = claimRepository.findFoundReportIdByClaimId(claimId)
                .orElseThrow(() -> new ResourceNotFoundException("Claim not found."));

        FoundReport lockedFound = foundReportRepository.findByIdForUpdate(foundId)
                .orElseThrow(() -> new ResourceNotFoundException("Found report not found."));

        if (decision == ClaimStatus.APPROVED) {
            Long lostId = claimRepository.findLostReportIdByClaimId(claimId).orElse(null);
            if (lostId != null) {
                lostReportRepository.findByIdForUpdate(lostId)
                        .orElseThrow(() -> new ResourceNotFoundException("Linked lost report not found."));
            }
        }

        // Load Claim with details only after all required row locks are held so all statuses reflect committed DB state.
        Claim claim = claimRepository.findByIdWithDetails(claimId)
                .orElseThrow(() -> new ResourceNotFoundException("Claim not found."));

        // Enforce no self-approval / self-review even for ADMIN users.
        if (claim.getClaimant().getId().equals(reviewer.getId())) {
            throw new AccessDeniedException("Administrators cannot review their own claims.");
        }

        if (claim.getStatus() != ClaimStatus.PENDING) {
            throw new ConflictException("Only pending claims can be reviewed.");
        }

        LocalDateTime now = LocalDateTime.now();

        if (decision == ClaimStatus.REJECTED) {
            claim.setStatus(ClaimStatus.REJECTED);
            claim.setReviewedBy(reviewer);
            claim.setReviewNote(note);
            claim.setReviewedAt(now);
            return ClaimResponse.from(claimRepository.save(claim));
        }

        // Validate found report and optional lost report statuses before approving.
        if (!isFoundReportEligible(lockedFound)) {
            throw new ConflictException("This found report is no longer active and cannot be approved.");
        }

        LostReport linkedLost = claim.getLostReport();
        if (linkedLost != null && !isLostReportEligible(linkedLost)) {
            throw new ConflictException("The linked lost report is no longer active and cannot be resolved.");
        }

        claim.setStatus(ClaimStatus.APPROVED);
        claim.setReviewedBy(reviewer);
        claim.setReviewNote(note);
        claim.setReviewedAt(now);

        lockedFound.setReportStatus(FoundReportStatus.CLAIMED);
        lockedFound.getItem().setStatus(ItemStatus.CLAIMED);
        foundReportRepository.save(lockedFound);

        if (linkedLost != null) {
            linkedLost.setReportStatus(LostReportStatus.RESOLVED);
            linkedLost.getItem().setStatus(ItemStatus.RETURNED);
            lostReportRepository.save(linkedLost);
        }

        Claim savedApproved = claimRepository.save(claim);

        // Automatically reject all other PENDING claims for the same FOUND_ID.
        List<Claim> pendingClaims = claimRepository.findPendingByFoundId(foundId);
        for (Claim other : pendingClaims) {
            if (!Objects.equals(other.getId(), savedApproved.getId())) {
                other.setStatus(ClaimStatus.REJECTED);
                other.setReviewedBy(reviewer);
                other.setReviewNote(COMPETING_CLAIM_REJECTION_NOTE);
                other.setReviewedAt(now);
                claimRepository.save(other);
            }
        }

        return ClaimResponse.from(savedApproved);
    }

    private boolean isFoundReportEligible(FoundReport foundReport) {
        return foundReport != null
                && foundReport.getItem() != null
                && foundReport.getReportStatus() == FoundReportStatus.ACTIVE
                && foundReport.getItem().getStatus() == ItemStatus.FOUND;
    }

    private boolean isLostReportEligible(LostReport lostReport) {
        if (lostReport == null || lostReport.getItem() == null) {
            return false;
        }
        boolean validReportStatus = lostReport.getReportStatus() == LostReportStatus.ACTIVE
                || lostReport.getReportStatus() == LostReportStatus.MATCHED;
        return validReportStatus && lostReport.getItem().getStatus() == ItemStatus.LOST;
    }

    private ClaimStatus parseDecision(String rawDecision) {
        if (rawDecision == null || rawDecision.isBlank()) {
            throw new IllegalArgumentException("Review decision must be APPROVED or REJECTED.");
        }
        String normalized = rawDecision.trim().toUpperCase(Locale.ROOT);
        if ("APPROVED".equals(normalized)) {
            return ClaimStatus.APPROVED;
        }
        if ("REJECTED".equals(normalized)) {
            return ClaimStatus.REJECTED;
        }
        throw new IllegalArgumentException("Review decision must be APPROVED or REJECTED.");
    }

    private void ensureAdmin(User user, String message) {
        if (user.getRole() != Role.ADMIN) {
            throw new AccessDeniedException(message);
        }
    }

    private User getCurrentUser(String username) {
        return userRepository.findByUsernameIgnoreCase(username)
                .orElseThrow(() -> new UsernameNotFoundException("User not found."));
    }

    private String blankToNull(String value) {
        if (value == null || value.isBlank()) {
            return null;
        }
        return value.trim();
    }
}
