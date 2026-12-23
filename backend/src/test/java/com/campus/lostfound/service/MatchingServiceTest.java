package com.campus.lostfound.service;

import java.time.LocalDate;
import java.util.List;
import java.util.Optional;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.security.access.AccessDeniedException;

import com.campus.lostfound.dto.ItemMatchResponse;
import com.campus.lostfound.dto.MatchScanSummaryResponse;
import com.campus.lostfound.entity.FoundReport;
import com.campus.lostfound.entity.FoundReportStatus;
import com.campus.lostfound.entity.Item;
import com.campus.lostfound.entity.ItemMatch;
import com.campus.lostfound.entity.ItemStatus;
import com.campus.lostfound.entity.LostReport;
import com.campus.lostfound.entity.LostReportStatus;
import com.campus.lostfound.entity.MatchStatus;
import com.campus.lostfound.entity.Role;
import com.campus.lostfound.entity.User;
import com.campus.lostfound.repository.FoundReportRepository;
import com.campus.lostfound.repository.ItemMatchRepository;
import com.campus.lostfound.repository.LostReportRepository;
import com.campus.lostfound.repository.UserRepository;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class MatchingServiceTest {

    @Mock
    private ItemMatchRepository itemMatchRepository;
    @Mock
    private LostReportRepository lostReportRepository;
    @Mock
    private FoundReportRepository foundReportRepository;
    @Mock
    private UserRepository userRepository;

    private MatchingService service;
    private User student;
    private User otherStudent;
    private User admin;

    @BeforeEach
    void setUp() {
        service = new MatchingService(itemMatchRepository, lostReportRepository, foundReportRepository, userRepository);
        student = makeUser(10L, "stud_a", Role.STUDENT);
        otherStudent = makeUser(20L, "stud_b", Role.STUDENT);
        admin = makeUser(1L, "campus_admin", Role.ADMIN);
    }

    private User makeUser(Long id, String username, Role role) {
        User u = new User();
        u.setId(id);
        u.setUsername(username);
        u.setFullName(username + " Full");
        u.setRole(role);
        u.setActive(true);
        return u;
    }

    private LostReport makeLost(Long lostId, Long itemId, String name, String cat, String desc,
                                String color, String brand, String loc,
                                LostReportStatus repStatus, ItemStatus itemStatus) {
        Item item = new Item();
        item.setId(itemId);
        item.setItemName(name);
        item.setCategory(cat);
        item.setDescription(desc);
        item.setColor(color);
        item.setBrand(brand);
        item.setStatus(itemStatus);

        LostReport lr = new LostReport();
        lr.setId(lostId);
        lr.setItem(item);
        lr.setReporter(student);
        lr.setLostLocation(loc);
        lr.setLostDate(LocalDate.now().minusDays(1));
        lr.setReportStatus(repStatus);
        return lr;
    }

    private FoundReport makeFound(Long foundId, Long itemId, String name, String cat, String desc,
                                  String color, String brand, String loc,
                                  FoundReportStatus repStatus, ItemStatus itemStatus) {
        Item item = new Item();
        item.setId(itemId);
        item.setItemName(name);
        item.setCategory(cat);
        item.setDescription(desc);
        item.setColor(color);
        item.setBrand(brand);
        item.setStatus(itemStatus);

        FoundReport fr = new FoundReport();
        fr.setId(foundId);
        fr.setItem(item);
        fr.setReporter(otherStudent);
        fr.setFoundLocation(loc);
        fr.setFoundDate(LocalDate.now());
        fr.setReportStatus(repStatus);
        return fr;
    }

    @Test
    void exactMatchScores100AndIsDeterministic() {
        LostReport lost = makeLost(1L, 101L, "Black Backpack", "BAG",
                "Black laptop backpack with keychain", "Black", "American Tourister", "Computer Lab",
                LostReportStatus.ACTIVE, ItemStatus.LOST);
        FoundReport found = makeFound(2L, 102L, "Black Backpack", "BAG",
                "Black laptop backpack with keychain", "Black", "American Tourister", "Computer Lab",
                FoundReportStatus.ACTIVE, ItemStatus.FOUND);

        MatchingService.MatchScoreResult r1 = service.computeScore(lost, found);
        MatchingService.MatchScoreResult r2 = service.computeScore(lost, found);
        assertEquals(100, r1.score());
        assertEquals(r1, r2);
        assertTrue(r1.reason().contains("Category matched"));
        assertTrue(r1.reason().contains("Item name matched exactly"));
    }

    @Test
    void partialMatchExceedsThresholdAndNullFieldsDoNotCrash() {
        LostReport lost = makeLost(1L, 101L, "College ID Card", "ID_CARD",
                "Blue laminated student card", null, null, "Main Block",
                LostReportStatus.ACTIVE, ItemStatus.LOST);
        FoundReport found = makeFound(2L, 102L, "Blue College ID Card", "ID_CARD",
                "Student card near steps", null, null, "Main Block",
                FoundReportStatus.ACTIVE, ItemStatus.FOUND);

        MatchingService.MatchScoreResult res = service.computeScore(lost, found);
        assertTrue(res.score() >= MatchingService.MIN_MATCH_SCORE);
        assertTrue(res.reason().contains("Item name similar"));
        assertTrue(res.reason().contains("Location matched exactly"));
    }

    @Test
    void sameItemIdNeverMatchesItself() {
        LostReport lost = makeLost(1L, 999L, "Same Item", "KEYS", "Brass keys", "Gold", "Yale", "Lab",
                LostReportStatus.ACTIVE, ItemStatus.LOST);
        FoundReport found = makeFound(2L, 999L, "Same Item", "KEYS", "Brass keys", "Gold", "Yale", "Lab",
                FoundReportStatus.ACTIVE, ItemStatus.FOUND);

        assertEquals(0, service.computeScore(lost, found).score());
    }

    @Test
    void eligibilityExcludesClosedAndResolvedReports() {
        assertTrue(service.isEligibleLost(makeLost(1L, 10L, "A", "BAG", "desc", null, null, "Loc",
                LostReportStatus.ACTIVE, ItemStatus.LOST)));
        assertTrue(service.isEligibleLost(makeLost(2L, 11L, "A", "BAG", "desc", null, null, "Loc",
                LostReportStatus.MATCHED, ItemStatus.LOST)));
        assertFalse(service.isEligibleLost(makeLost(3L, 12L, "A", "BAG", "desc", null, null, "Loc",
                LostReportStatus.CLOSED, ItemStatus.LOST)));
        assertFalse(service.isEligibleLost(makeLost(4L, 13L, "A", "BAG", "desc", null, null, "Loc",
                LostReportStatus.RESOLVED, ItemStatus.RETURNED)));

        assertTrue(service.isEligibleFound(makeFound(1L, 20L, "A", "BAG", "desc", null, null, "Loc",
                FoundReportStatus.ACTIVE, ItemStatus.FOUND)));
        assertFalse(service.isEligibleFound(makeFound(2L, 21L, "A", "BAG", "desc", null, null, "Loc",
                FoundReportStatus.CLAIMED, ItemStatus.CLAIMED)));
        assertFalse(service.isEligibleFound(makeFound(3L, 22L, "A", "BAG", "desc", null, null, "Loc",
                FoundReportStatus.CLOSED, ItemStatus.CLOSED)));
    }

    @Test
    void fullScanNeverOverwritesConfirmedOrDismissedAndSkipsLowScores() {
        LostReport lost = makeLost(1L, 101L, "Black Backpack", "BAG", "Laptop backpack", "Black", "HP", "Lab",
                LostReportStatus.ACTIVE, ItemStatus.LOST);
        FoundReport confirmedFound = makeFound(2L, 102L, "Black Backpack", "BAG", "Laptop backpack", "Black", "HP", "Lab",
                FoundReportStatus.ACTIVE, ItemStatus.FOUND);
        FoundReport dismissedFound = makeFound(3L, 103L, "Black Backpack", "BAG", "Laptop backpack", "Black", "HP", "Lab",
                FoundReportStatus.ACTIVE, ItemStatus.FOUND);
        FoundReport lowMatchFound = makeFound(4L, 104L, "Red Umbrella", "CLOTHING", "Foldable rain cover", "Red", "Nike", "Gate",
                FoundReportStatus.ACTIVE, ItemStatus.FOUND);

        ItemMatch confirmed = new ItemMatch();
        confirmed.setId(10L);
        confirmed.setLostReport(lost);
        confirmed.setFoundReport(confirmedFound);
        confirmed.setMatchScore(60);
        confirmed.setMatchReason("Old reason");
        confirmed.setMatchStatus(MatchStatus.CONFIRMED);

        ItemMatch dismissed = new ItemMatch();
        dismissed.setId(11L);
        dismissed.setLostReport(lost);
        dismissed.setFoundReport(dismissedFound);
        dismissed.setMatchScore(55);
        dismissed.setMatchReason("Old reason");
        dismissed.setMatchStatus(MatchStatus.DISMISSED);

        when(userRepository.findByUsernameIgnoreCase("campus_admin")).thenReturn(Optional.of(admin));
        when(lostReportRepository.findEligibleForMatching()).thenReturn(List.of(lost));
        when(foundReportRepository.findEligibleForMatching()).thenReturn(List.of(confirmedFound, dismissedFound, lowMatchFound));
        when(itemMatchRepository.findAllWithDetails()).thenReturn(List.of(confirmed, dismissed));

        MatchScanSummaryResponse summary = service.runFullScan("campus_admin");
        assertEquals(3, summary.evaluatedPairs());
        assertEquals(0, summary.createdCount());
        assertEquals(0, summary.updatedCount());
        assertEquals(3, summary.skippedCount());
        assertEquals(MatchStatus.CONFIRMED, confirmed.getMatchStatus());
        assertEquals(60, confirmed.getMatchScore());
        assertEquals(MatchStatus.DISMISSED, dismissed.getMatchStatus());
        verify(itemMatchRepository, never()).save(any());
        verify(itemMatchRepository, never()).saveAndFlush(any());
    }

    @Test
    void fullScanCreatesNewMatchAndUpdatesSuggestedMatchSafely() {
        LostReport lost = makeLost(1L, 101L, "Black Backpack", "BAG", "Laptop backpack", "Black", "HP", "Lab",
                LostReportStatus.ACTIVE, ItemStatus.LOST);
        FoundReport existingFound = makeFound(2L, 102L, "Black Backpack", "BAG", "Laptop backpack", "Black", "HP", "Lab",
                FoundReportStatus.ACTIVE, ItemStatus.FOUND);
        FoundReport newFound = makeFound(3L, 103L, "Black Backpack", "BAG", "Laptop backpack", "Black", "HP", "Lab",
                FoundReportStatus.ACTIVE, ItemStatus.FOUND);

        ItemMatch suggested = new ItemMatch();
        suggested.setId(20L);
        suggested.setLostReport(lost);
        suggested.setFoundReport(existingFound);
        suggested.setMatchScore(45);
        suggested.setMatchReason("Outdated");
        suggested.setMatchStatus(MatchStatus.SUGGESTED);

        when(userRepository.findByUsernameIgnoreCase("campus_admin")).thenReturn(Optional.of(admin));
        when(lostReportRepository.findEligibleForMatching()).thenReturn(List.of(lost));
        when(foundReportRepository.findEligibleForMatching()).thenReturn(List.of(existingFound, newFound));
        when(itemMatchRepository.findAllWithDetails()).thenReturn(List.of(suggested));
        when(itemMatchRepository.save(any(ItemMatch.class))).thenAnswer(inv -> inv.getArgument(0));
        when(itemMatchRepository.saveAndFlush(any(ItemMatch.class))).thenAnswer(inv -> {
            ItemMatch m = inv.getArgument(0);
            m.setId(21L);
            return m;
        });

        MatchScanSummaryResponse summary = service.runFullScan("campus_admin");
        assertEquals(1, summary.createdCount());
        assertEquals(1, summary.updatedCount());
        assertEquals(100, suggested.getMatchScore());
    }

    @Test
    void fullScanHandlesDuplicateKeyRaceGracefully() {
        LostReport lost = makeLost(1L, 101L, "Black Backpack", "BAG", "Laptop backpack", "Black", "HP", "Lab",
                LostReportStatus.ACTIVE, ItemStatus.LOST);
        FoundReport found = makeFound(2L, 102L, "Black Backpack", "BAG", "Laptop backpack", "Black", "HP", "Lab",
                FoundReportStatus.ACTIVE, ItemStatus.FOUND);

        when(userRepository.findByUsernameIgnoreCase("campus_admin")).thenReturn(Optional.of(admin));
        when(lostReportRepository.findEligibleForMatching()).thenReturn(List.of(lost));
        when(foundReportRepository.findEligibleForMatching()).thenReturn(List.of(found));
        when(itemMatchRepository.findAllWithDetails()).thenReturn(List.of());
        when(itemMatchRepository.saveAndFlush(any(ItemMatch.class)))
                .thenThrow(new DataIntegrityViolationException("UQ_MATCH_PAIR"));

        MatchScanSummaryResponse summary = service.runFullScan("campus_admin");
        assertEquals(0, summary.createdCount());
        assertEquals(1, summary.skippedCount());
    }

    @Test
    void enforcesRoleAndOwnershipForScanStatusAndRefresh() {
        when(userRepository.findByUsernameIgnoreCase("stud_a")).thenReturn(Optional.of(student));
        assertThrows(AccessDeniedException.class, () -> service.runFullScan("stud_a"));
        assertThrows(AccessDeniedException.class, () -> service.updateMatchStatus(1L, "CONFIRMED", "stud_a"));

        LostReport lostOwnedByA = makeLost(1L, 101L, "Watch", "ACCESSORIES", "Silver watch", "Silver", "Casio", "Gym",
                LostReportStatus.ACTIVE, ItemStatus.LOST);
        when(userRepository.findByUsernameIgnoreCase("stud_b")).thenReturn(Optional.of(otherStudent));
        when(lostReportRepository.findByIdWithDetails(1L)).thenReturn(Optional.of(lostOwnedByA));
        assertThrows(AccessDeniedException.class, () -> service.refreshForLostReport(1L, "stud_b"));

        ItemMatch m = new ItemMatch();
        m.setId(5L);
        m.setLostReport(lostOwnedByA);
        m.setFoundReport(makeFound(2L, 102L, "Watch", "ACCESSORIES", "Silver watch", "Silver", "Casio", "Gym",
                FoundReportStatus.ACTIVE, ItemStatus.FOUND));
        m.setMatchScore(100);
        m.setMatchStatus(MatchStatus.SUGGESTED);

        when(userRepository.findByUsernameIgnoreCase("campus_admin")).thenReturn(Optional.of(admin));
        when(itemMatchRepository.findByIdWithDetails(5L)).thenReturn(Optional.of(m));
        when(itemMatchRepository.save(any(ItemMatch.class))).thenAnswer(inv -> inv.getArgument(0));

        ItemMatchResponse updated = service.updateMatchStatus(5L, "CONFIRMED", "campus_admin");
        assertEquals(MatchStatus.CONFIRMED, updated.matchStatus());
    }
}
