package com.campus.lostfound.service;

import java.time.LocalDate;
import java.util.List;
import java.util.Optional;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InOrder;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.security.access.AccessDeniedException;

import com.campus.lostfound.dto.ClaimCreateRequest;
import com.campus.lostfound.dto.ClaimResponse;
import com.campus.lostfound.dto.ClaimReviewRequest;
import com.campus.lostfound.entity.Claim;
import com.campus.lostfound.entity.ClaimStatus;
import com.campus.lostfound.entity.FoundReport;
import com.campus.lostfound.entity.FoundReportStatus;
import com.campus.lostfound.entity.Item;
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

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.inOrder;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class ClaimServiceTest {

    @Mock
    private ClaimRepository claimRepository;
    @Mock
    private FoundReportRepository foundReportRepository;
    @Mock
    private LostReportRepository lostReportRepository;
    @Mock
    private UserRepository userRepository;

    private ClaimService service;
    private User studentA;
    private User studentB;
    private User admin;

    @BeforeEach
    void setUp() {
        service = new ClaimService(claimRepository, foundReportRepository, lostReportRepository, userRepository);
        studentA = makeUser(10L, "alice_s", "Alice Student", Role.STUDENT);
        studentB = makeUser(20L, "bob_s", "Bob Student", Role.STUDENT);
        admin = makeUser(1L, "campus_admin", "Campus Admin", Role.ADMIN);
    }

    private User makeUser(Long id, String username, String fullName, Role role) {
        User u = new User();
        u.setId(id);
        u.setUsername(username);
        u.setFullName(fullName);
        u.setEmail(username + "@private.campus.edu");
        u.setPhone("9990001111");
        u.setPasswordHash("$2a$10$secretHashValue");
        u.setRole(role);
        u.setActive(true);
        return u;
    }

    private FoundReport makeFound(Long foundId, Long itemId, User reporter,
                                  FoundReportStatus repStatus, ItemStatus itemStatus) {
        Item item = new Item();
        item.setId(itemId);
        item.setItemName("Black Backpack");
        item.setCategory("BAG");
        item.setDescription("Laptop backpack found in lab");
        item.setStatus(itemStatus);

        FoundReport fr = new FoundReport();
        fr.setId(foundId);
        fr.setItem(item);
        fr.setReporter(reporter);
        fr.setFoundLocation("Computer Lab");
        fr.setFoundDate(LocalDate.now());
        fr.setReportStatus(repStatus);
        return fr;
    }

    private LostReport makeLost(Long lostId, Long itemId, User reporter,
                                LostReportStatus repStatus, ItemStatus itemStatus) {
        Item item = new Item();
        item.setId(itemId);
        item.setItemName("Black Backpack");
        item.setCategory("BAG");
        item.setDescription("Lost laptop backpack");
        item.setStatus(itemStatus);

        LostReport lr = new LostReport();
        lr.setId(lostId);
        lr.setItem(item);
        lr.setReporter(reporter);
        lr.setLostLocation("Computer Lab");
        lr.setLostDate(LocalDate.now().minusDays(1));
        lr.setReportStatus(repStatus);
        return lr;
    }

    private Claim makeClaim(Long claimId, FoundReport found, User claimant, LostReport lost, ClaimStatus status) {
        Claim c = new Claim();
        c.setId(claimId);
        c.setFoundReport(found);
        c.setClaimant(claimant);
        c.setLostReport(lost);
        c.setClaimDescription("It has a blue keychain and my notebook inside.");
        c.setStatus(status);
        return c;
    }

    @Test
    void submitClaimSucceedsWithOptionalLostReportAndHidesPrivateUserFields() {
        FoundReport found = makeFound(1L, 100L, studentB, FoundReportStatus.ACTIVE, ItemStatus.FOUND);
        LostReport lost = makeLost(2L, 200L, studentA, LostReportStatus.ACTIVE, ItemStatus.LOST);

        when(userRepository.findByUsernameIgnoreCase("alice_s")).thenReturn(Optional.of(studentA));
        when(foundReportRepository.findByIdForUpdate(1L)).thenReturn(Optional.of(found));
        when(claimRepository.existsByClaimantIdAndFoundReportIdAndStatus(10L, 1L, ClaimStatus.PENDING)).thenReturn(false);
        when(lostReportRepository.findByIdForUpdate(2L)).thenReturn(Optional.of(lost));
        when(claimRepository.save(any(Claim.class))).thenAnswer(inv -> {
            Claim saved = inv.getArgument(0);
            saved.setId(55L);
            return saved;
        });

        ClaimCreateRequest req = new ClaimCreateRequest();
        req.setFoundId(1L);
        req.setLostId(2L);
        req.setClaimDescription("  Blue keychain attached to front zipper pocket.  ");

        ClaimResponse resp = service.submitClaim(req, "alice_s");
        assertEquals(55L, resp.claimId());
        assertEquals(ClaimStatus.PENDING, resp.status());
        assertEquals("Blue keychain attached to front zipper pocket.", resp.claimDescription());
        assertEquals("Alice Student", resp.claimant().fullName());
        assertEquals("alice_s", resp.claimant().username());
        assertNull(resp.reviewedBy());
        assertEquals(2L, resp.lostReport().lostId());

        // Privacy check: UserSummary record has only userId, fullName, username
        String summaryStr = resp.claimant().toString();
        assertTrue(!summaryStr.contains("private.campus.edu"));
        assertTrue(!summaryStr.contains("9990001111"));
        assertTrue(!summaryStr.contains("secretHashValue"));
    }

    @Test
    void submitClaimBlocksSelfClaimDuplicateAndInactiveFoundReport() {
        FoundReport ownFound = makeFound(1L, 100L, studentA, FoundReportStatus.ACTIVE, ItemStatus.FOUND);
        when(userRepository.findByUsernameIgnoreCase("alice_s")).thenReturn(Optional.of(studentA));
        when(foundReportRepository.findByIdForUpdate(1L)).thenReturn(Optional.of(ownFound));

        ClaimCreateRequest req = new ClaimCreateRequest();
        req.setFoundId(1L);
        req.setClaimDescription("This is my own found report test claim.");
        assertThrows(ConflictException.class, () -> service.submitClaim(req, "alice_s"));

        // Duplicate pending claim
        FoundReport otherFound = makeFound(2L, 101L, studentB, FoundReportStatus.ACTIVE, ItemStatus.FOUND);
        req.setFoundId(2L);
        when(foundReportRepository.findByIdForUpdate(2L)).thenReturn(Optional.of(otherFound));
        when(claimRepository.existsByClaimantIdAndFoundReportIdAndStatus(10L, 2L, ClaimStatus.PENDING)).thenReturn(true);
        assertThrows(ConflictException.class, () -> service.submitClaim(req, "alice_s"));

        // Already claimed found report
        FoundReport claimedFound = makeFound(3L, 102L, studentB, FoundReportStatus.CLAIMED, ItemStatus.CLAIMED);
        req.setFoundId(3L);
        when(foundReportRepository.findByIdForUpdate(3L)).thenReturn(Optional.of(claimedFound));
        assertThrows(ConflictException.class, () -> service.submitClaim(req, "alice_s"));
    }

    @Test
    void submitClaimValidatesLinkedLostReportOwnershipAndStatus() {
        FoundReport found = makeFound(1L, 100L, studentB, FoundReportStatus.ACTIVE, ItemStatus.FOUND);
        LostReport someoneElsesLost = makeLost(9L, 209L, studentB, LostReportStatus.ACTIVE, ItemStatus.LOST);
        LostReport closedLost = makeLost(10L, 210L, studentA, LostReportStatus.CLOSED, ItemStatus.CLOSED);

        when(userRepository.findByUsernameIgnoreCase("alice_s")).thenReturn(Optional.of(studentA));
        when(foundReportRepository.findByIdForUpdate(1L)).thenReturn(Optional.of(found));
        when(claimRepository.existsByClaimantIdAndFoundReportIdAndStatus(10L, 1L, ClaimStatus.PENDING)).thenReturn(false);

        ClaimCreateRequest req = new ClaimCreateRequest();
        req.setFoundId(1L);
        req.setLostId(9L);
        req.setClaimDescription("Attaching another user's lost report should fail.");
        when(lostReportRepository.findByIdForUpdate(9L)).thenReturn(Optional.of(someoneElsesLost));
        assertThrows(AccessDeniedException.class, () -> service.submitClaim(req, "alice_s"));

        req.setLostId(10L);
        when(lostReportRepository.findByIdForUpdate(10L)).thenReturn(Optional.of(closedLost));
        assertThrows(ConflictException.class, () -> service.submitClaim(req, "alice_s"));
    }

    @Test
    void getClaimByIdRestrictsAccessToOwnerOrAdmin() {
        FoundReport found = makeFound(1L, 100L, studentB, FoundReportStatus.ACTIVE, ItemStatus.FOUND);
        Claim claim = makeClaim(5L, found, studentA, null, ClaimStatus.PENDING);

        when(claimRepository.findByIdWithDetails(5L)).thenReturn(Optional.of(claim));
        when(userRepository.findByUsernameIgnoreCase("alice_s")).thenReturn(Optional.of(studentA));
        when(userRepository.findByUsernameIgnoreCase("bob_s")).thenReturn(Optional.of(studentB));
        when(userRepository.findByUsernameIgnoreCase("campus_admin")).thenReturn(Optional.of(admin));

        assertEquals(5L, service.getClaimById(5L, "alice_s").claimId());
        assertEquals(5L, service.getClaimById(5L, "campus_admin").claimId());
        assertThrows(AccessDeniedException.class, () -> service.getClaimById(5L, "bob_s"));
    }

    @Test
    void withdrawClaimDeletesOwnPendingOnlyAndLocksBeforeLoadingClaim() {
        FoundReport found = makeFound(1L, 100L, studentB, FoundReportStatus.ACTIVE, ItemStatus.FOUND);
        Claim pending = makeClaim(5L, found, studentA, null, ClaimStatus.PENDING);
        Claim approved = makeClaim(6L, found, studentA, null, ClaimStatus.APPROVED);
        Claim rejected = makeClaim(7L, found, studentA, null, ClaimStatus.REJECTED);

        when(userRepository.findByUsernameIgnoreCase("alice_s")).thenReturn(Optional.of(studentA));
        when(userRepository.findByUsernameIgnoreCase("bob_s")).thenReturn(Optional.of(studentB));
        when(claimRepository.findFoundReportIdByClaimId(5L)).thenReturn(Optional.of(1L));
        when(claimRepository.findFoundReportIdByClaimId(6L)).thenReturn(Optional.of(1L));
        when(claimRepository.findFoundReportIdByClaimId(7L)).thenReturn(Optional.of(1L));
        when(foundReportRepository.findByIdForUpdate(1L)).thenReturn(Optional.of(found));
        when(claimRepository.findByIdWithDetails(5L)).thenReturn(Optional.of(pending));
        when(claimRepository.findByIdWithDetails(6L)).thenReturn(Optional.of(approved));
        when(claimRepository.findByIdWithDetails(7L)).thenReturn(Optional.of(rejected));

        // Non-owner blocked
        assertThrows(AccessDeniedException.class, () -> service.withdrawClaim(5L, "bob_s"));
        // Finalized claims (APPROVED and REJECTED) blocked
        assertThrows(ConflictException.class, () -> service.withdrawClaim(6L, "alice_s"));
        assertThrows(ConflictException.class, () -> service.withdrawClaim(7L, "alice_s"));
        // Owner withdraws pending claim
        service.withdrawClaim(5L, "alice_s");
        verify(claimRepository).delete(pending);

        // Verify strict lock-first ordering: scalar foundId -> row lock -> load Claim details
        InOrder order = inOrder(claimRepository, foundReportRepository);
        order.verify(claimRepository).findFoundReportIdByClaimId(5L);
        order.verify(foundReportRepository).findByIdForUpdate(1L);
        order.verify(claimRepository).findByIdWithDetails(5L);
    }

    @Test
    void approveClaimUpdatesReportsAutoRejectsCompetingAndLocksBeforeLoadingClaim() {
        FoundReport found = makeFound(1L, 100L, studentB, FoundReportStatus.ACTIVE, ItemStatus.FOUND);
        LostReport lost = makeLost(2L, 200L, studentA, LostReportStatus.MATCHED, ItemStatus.LOST);
        Claim winner = makeClaim(10L, found, studentA, lost, ClaimStatus.PENDING);
        Claim competing = makeClaim(11L, found, studentB, null, ClaimStatus.PENDING);

        when(userRepository.findByUsernameIgnoreCase("campus_admin")).thenReturn(Optional.of(admin));
        when(claimRepository.findFoundReportIdByClaimId(10L)).thenReturn(Optional.of(1L));
        when(foundReportRepository.findByIdForUpdate(1L)).thenReturn(Optional.of(found));
        when(claimRepository.findLostReportIdByClaimId(10L)).thenReturn(Optional.of(2L));
        when(lostReportRepository.findByIdForUpdate(2L)).thenReturn(Optional.of(lost));
        when(claimRepository.findByIdWithDetails(10L)).thenReturn(Optional.of(winner));
        when(claimRepository.save(any(Claim.class))).thenAnswer(inv -> inv.getArgument(0));
        when(claimRepository.findPendingByFoundId(1L)).thenReturn(List.of(winner, competing));

        ClaimReviewRequest req = new ClaimReviewRequest();
        req.setDecision("APPROVED");
        req.setReviewNote("Verified serial number and keychain.");

        ClaimResponse resp = service.reviewClaim(10L, req, "campus_admin");
        assertEquals(ClaimStatus.APPROVED, resp.status());
        assertEquals("Verified serial number and keychain.", resp.reviewNote());
        assertEquals("campus_admin", resp.reviewedBy().username());
        assertNotNull(resp.reviewedAt());

        // Atomic status updates
        assertEquals(FoundReportStatus.CLAIMED, found.getReportStatus());
        assertEquals(ItemStatus.CLAIMED, found.getItem().getStatus());
        assertEquals(LostReportStatus.RESOLVED, lost.getReportStatus());
        assertEquals(ItemStatus.RETURNED, lost.getItem().getStatus());

        // Competing claim auto-rejected with exact policy note
        assertEquals(ClaimStatus.REJECTED, competing.getStatus());
        assertEquals(ClaimService.COMPETING_CLAIM_REJECTION_NOTE, competing.getReviewNote());
        assertEquals(admin, competing.getReviewedBy());
        assertNotNull(competing.getReviewedAt());

        // Privacy check across full response (claimant, reviewer, nested found & lost reports)
        String full = resp.toString();
        assertTrue(!full.contains("private.campus.edu"));
        assertTrue(!full.contains("9990001111"));
        assertTrue(!full.contains("secretHashValue"));

        // Verify strict deterministic lock-first ordering:
        // scalar foundId -> FOUND_REPORT lock -> scalar lostId -> LOST_REPORT lock -> load Claim details
        InOrder order = inOrder(claimRepository, foundReportRepository, lostReportRepository);
        order.verify(claimRepository).findFoundReportIdByClaimId(10L);
        order.verify(foundReportRepository).findByIdForUpdate(1L);
        order.verify(claimRepository).findLostReportIdByClaimId(10L);
        order.verify(lostReportRepository).findByIdForUpdate(2L);
        order.verify(claimRepository).findByIdWithDetails(10L);
        verify(foundReportRepository).save(found);
        verify(lostReportRepository).save(lost);
        verify(claimRepository, times(2)).save(any(Claim.class));
    }

    @Test
    void approveClaimRejectsWhenFoundOrLostReportNoLongerEligibleUnderLock() {
        FoundReport alreadyClaimed = makeFound(1L, 100L, studentB, FoundReportStatus.CLAIMED, ItemStatus.CLAIMED);
        Claim claim1 = makeClaim(10L, alreadyClaimed, studentA, null, ClaimStatus.PENDING);

        when(userRepository.findByUsernameIgnoreCase("campus_admin")).thenReturn(Optional.of(admin));
        when(claimRepository.findFoundReportIdByClaimId(10L)).thenReturn(Optional.of(1L));
        when(foundReportRepository.findByIdForUpdate(1L)).thenReturn(Optional.of(alreadyClaimed));
        when(claimRepository.findByIdWithDetails(10L)).thenReturn(Optional.of(claim1));

        ClaimReviewRequest req = new ClaimReviewRequest();
        req.setDecision("APPROVED");
        assertThrows(ConflictException.class, () -> service.reviewClaim(10L, req, "campus_admin"));
        verify(claimRepository, never()).save(any());

        // Active found report (different FOUND_ID=2), but linked lost report (LOST_ID=3) was already resolved under lock
        FoundReport activeFound = makeFound(2L, 101L, studentB, FoundReportStatus.ACTIVE, ItemStatus.FOUND);
        LostReport resolvedLost = makeLost(3L, 203L, studentA, LostReportStatus.RESOLVED, ItemStatus.RETURNED);
        Claim claim2 = makeClaim(11L, activeFound, studentA, resolvedLost, ClaimStatus.PENDING);
        when(claimRepository.findFoundReportIdByClaimId(11L)).thenReturn(Optional.of(2L));
        when(foundReportRepository.findByIdForUpdate(2L)).thenReturn(Optional.of(activeFound));
        when(claimRepository.findLostReportIdByClaimId(11L)).thenReturn(Optional.of(3L));
        when(lostReportRepository.findByIdForUpdate(3L)).thenReturn(Optional.of(resolvedLost));
        when(claimRepository.findByIdWithDetails(11L)).thenReturn(Optional.of(claim2));

        assertThrows(ConflictException.class, () -> service.reviewClaim(11L, req, "campus_admin"));
        InOrder lostLockOrder = inOrder(claimRepository, foundReportRepository, lostReportRepository);
        lostLockOrder.verify(claimRepository).findFoundReportIdByClaimId(11L);
        lostLockOrder.verify(foundReportRepository).findByIdForUpdate(2L);
        lostLockOrder.verify(claimRepository).findLostReportIdByClaimId(11L);
        lostLockOrder.verify(lostReportRepository).findByIdForUpdate(3L);
        lostLockOrder.verify(claimRepository).findByIdWithDetails(11L);
        verify(foundReportRepository, never()).save(any());
        verify(lostReportRepository, never()).save(any());
    }

    @Test
    void rejectClaimLeavesReportsAndCompetingClaimsUnchanged() {
        FoundReport found = makeFound(1L, 100L, studentB, FoundReportStatus.ACTIVE, ItemStatus.FOUND);
        LostReport lost = makeLost(2L, 200L, studentA, LostReportStatus.ACTIVE, ItemStatus.LOST);
        Claim claim = makeClaim(10L, found, studentA, lost, ClaimStatus.PENDING);

        when(userRepository.findByUsernameIgnoreCase("campus_admin")).thenReturn(Optional.of(admin));
        when(claimRepository.findFoundReportIdByClaimId(10L)).thenReturn(Optional.of(1L));
        when(foundReportRepository.findByIdForUpdate(1L)).thenReturn(Optional.of(found));
        when(claimRepository.findByIdWithDetails(10L)).thenReturn(Optional.of(claim));
        when(claimRepository.save(any(Claim.class))).thenAnswer(inv -> inv.getArgument(0));

        ClaimReviewRequest req = new ClaimReviewRequest();
        req.setDecision("REJECTED");
        req.setReviewNote("Ownership details did not match.");

        ClaimResponse resp = service.reviewClaim(10L, req, "campus_admin");
        assertEquals(ClaimStatus.REJECTED, resp.status());
        assertEquals(FoundReportStatus.ACTIVE, found.getReportStatus());
        assertEquals(ItemStatus.FOUND, found.getItem().getStatus());
        assertEquals(LostReportStatus.ACTIVE, lost.getReportStatus());
        verify(claimRepository, never()).findPendingByFoundId(any());
        verify(foundReportRepository, never()).save(any());
        verify(lostReportRepository, never()).save(any());
    }

    @Test
    void reviewClaimBlocksNonAdminSelfReviewFinalizedClaimAndInvalidDecision() {
        FoundReport found = makeFound(1L, 100L, studentB, FoundReportStatus.ACTIVE, ItemStatus.FOUND);
        Claim adminOwnClaim = makeClaim(15L, found, admin, null, ClaimStatus.PENDING);
        Claim finalizedClaim = makeClaim(16L, found, studentA, null, ClaimStatus.REJECTED);

        ClaimReviewRequest approveReq = new ClaimReviewRequest();
        approveReq.setDecision("APPROVED");

        when(userRepository.findByUsernameIgnoreCase("alice_s")).thenReturn(Optional.of(studentA));
        assertThrows(AccessDeniedException.class, () -> service.reviewClaim(15L, approveReq, "alice_s"));

        when(userRepository.findByUsernameIgnoreCase("campus_admin")).thenReturn(Optional.of(admin));
        when(claimRepository.findFoundReportIdByClaimId(15L)).thenReturn(Optional.of(1L));
        when(foundReportRepository.findByIdForUpdate(1L)).thenReturn(Optional.of(found));
        when(claimRepository.findByIdWithDetails(15L)).thenReturn(Optional.of(adminOwnClaim));
        assertThrows(AccessDeniedException.class, () -> service.reviewClaim(15L, approveReq, "campus_admin"));

        when(claimRepository.findFoundReportIdByClaimId(16L)).thenReturn(Optional.of(1L));
        when(claimRepository.findByIdWithDetails(16L)).thenReturn(Optional.of(finalizedClaim));
        assertThrows(ConflictException.class, () -> service.reviewClaim(16L, approveReq, "campus_admin"));

        ClaimReviewRequest badDecision = new ClaimReviewRequest();
        badDecision.setDecision("PENDING");
        assertThrows(IllegalArgumentException.class, () -> service.reviewClaim(16L, badDecision, "campus_admin"));

        when(claimRepository.findFoundReportIdByClaimId(999L)).thenReturn(Optional.empty());
        assertThrows(ResourceNotFoundException.class, () -> service.reviewClaim(999L, approveReq, "campus_admin"));
    }

    @Test
    void submitClaimWithoutLostIdAndAgainstClosedFoundReport() {
        FoundReport activeFound = makeFound(1L, 100L, studentB, FoundReportStatus.ACTIVE, ItemStatus.FOUND);
        FoundReport closedFound = makeFound(2L, 101L, studentB, FoundReportStatus.CLOSED, ItemStatus.CLOSED);

        when(userRepository.findByUsernameIgnoreCase("alice_s")).thenReturn(Optional.of(studentA));
        when(foundReportRepository.findByIdForUpdate(1L)).thenReturn(Optional.of(activeFound));
        when(claimRepository.existsByClaimantIdAndFoundReportIdAndStatus(10L, 1L, ClaimStatus.PENDING)).thenReturn(false);
        when(claimRepository.save(any(Claim.class))).thenAnswer(inv -> {
            Claim saved = inv.getArgument(0);
            saved.setId(77L);
            return saved;
        });

        ClaimCreateRequest req = new ClaimCreateRequest();
        req.setFoundId(1L);
        req.setLostId(null);
        req.setClaimDescription("Found item matches the exact scratches on my bag.");

        ClaimResponse resp = service.submitClaim(req, "alice_s");
        assertEquals(77L, resp.claimId());
        assertNull(resp.lostReport());
        verify(lostReportRepository, never()).findByIdForUpdate(any());
        verify(lostReportRepository, never()).findByIdWithDetails(any());

        // CLOSED found report rejected
        req.setFoundId(2L);
        when(foundReportRepository.findByIdForUpdate(2L)).thenReturn(Optional.of(closedFound));
        assertThrows(ConflictException.class, () -> service.submitClaim(req, "alice_s"));
    }

    @Test
    void adminListEndpointsRejectNonAdminUsers() {
        when(userRepository.findByUsernameIgnoreCase("alice_s")).thenReturn(Optional.of(studentA));
        assertThrows(AccessDeniedException.class, () -> service.listAllClaims(null, "alice_s"));
        assertThrows(AccessDeniedException.class, () -> service.listClaimsForFoundReport(1L, "alice_s"));
    }
}
