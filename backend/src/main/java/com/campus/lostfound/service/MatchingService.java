package com.campus.lostfound.service;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import java.util.TreeSet;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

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
import com.campus.lostfound.exception.ResourceNotFoundException;
import com.campus.lostfound.repository.FoundReportRepository;
import com.campus.lostfound.repository.ItemMatchRepository;
import com.campus.lostfound.repository.LostReportRepository;
import com.campus.lostfound.repository.UserRepository;

@Service
public class MatchingService {

    private static final Logger log = LoggerFactory.getLogger(MatchingService.class);

    public static final int MIN_MATCH_SCORE = 40;
    public static final int MAX_REASON_LENGTH = 500;
    public static final int MAX_SCAN_PAIRS = 50_000;

    private static final int WEIGHT_CATEGORY = 25;
    private static final int WEIGHT_NAME = 30;
    private static final int WEIGHT_DESCRIPTION = 20;
    private static final int WEIGHT_LOCATION = 15;
    private static final int WEIGHT_COLOR = 5;
    private static final int WEIGHT_BRAND = 5;

    private static final Set<String> STOP_WORDS = Set.of(
            "the", "and", "for", "with", "from", "that", "this", "have", "has",
            "was", "were", "are", "near", "left", "found", "lost", "item", "very",
            "small", "large", "big", "little", "inside", "outside", "into", "onto",
            "its", "his", "her", "our", "your", "their"
    );

    private final ItemMatchRepository itemMatchRepository;
    private final LostReportRepository lostReportRepository;
    private final FoundReportRepository foundReportRepository;
    private final UserRepository userRepository;

    public MatchingService(
            ItemMatchRepository itemMatchRepository,
            LostReportRepository lostReportRepository,
            FoundReportRepository foundReportRepository,
            UserRepository userRepository) {
        this.itemMatchRepository = itemMatchRepository;
        this.lostReportRepository = lostReportRepository;
        this.foundReportRepository = foundReportRepository;
        this.userRepository = userRepository;
    }

    public record MatchScoreResult(int score, String reason) {
    }

    public boolean isEligibleLost(LostReport report) {
        if (report == null || report.getItem() == null) {
            return false;
        }
        boolean validReportStatus = report.getReportStatus() == LostReportStatus.ACTIVE
                || report.getReportStatus() == LostReportStatus.MATCHED;
        return validReportStatus && report.getItem().getStatus() == ItemStatus.LOST;
    }

    public boolean isEligibleFound(FoundReport report) {
        if (report == null || report.getItem() == null) {
            return false;
        }
        return report.getReportStatus() == FoundReportStatus.ACTIVE
                && report.getItem().getStatus() == ItemStatus.FOUND;
    }

    /**
     * Deterministic 0-100 scoring across category (25), item name (30),
     * description keywords (20), location (15), color (5), and brand (5).
     */
    public MatchScoreResult computeScore(LostReport lost, FoundReport found) {
        if (lost == null || found == null || lost.getItem() == null || found.getItem() == null) {
            return new MatchScoreResult(0, "");
        }
        Item li = lost.getItem();
        Item fi = found.getItem();
        if (li.getId() != null && li.getId().equals(fi.getId())) {
            return new MatchScoreResult(0, "");
        }

        int score = 0;
        List<String> reasons = new ArrayList<>();

        // 1. Category (25 pts)
        String lCat = normalize(li.getCategory());
        String fCat = normalize(fi.getCategory());
        if (!lCat.isEmpty() && lCat.equals(fCat)) {
            score += WEIGHT_CATEGORY;
            reasons.add("Category matched (" + li.getCategory().trim() + ")");
        }

        // 2. Item name (30 pts)
        int namePts = scoreTextSimilarity(li.getItemName(), fi.getItemName(), WEIGHT_NAME, 22);
        if (namePts > 0) {
            score += namePts;
            reasons.add(namePts == WEIGHT_NAME ? "Item name matched exactly" : "Item name similar");
        }

        // 3. Description keywords (20 pts)
        Set<String> sharedDesc = sharedKeywords(li.getDescription(), fi.getDescription());
        if (!sharedDesc.isEmpty()) {
            Set<String> lTokens = tokenizeKeywords(li.getDescription());
            Set<String> fTokens = tokenizeKeywords(fi.getDescription());
            int minSize = Math.min(lTokens.size(), fTokens.size());
            if (minSize > 0) {
                int descPts = (int) Math.round(((double) sharedDesc.size() / minSize) * WEIGHT_DESCRIPTION);
                if (descPts > 0) {
                    score += Math.min(descPts, WEIGHT_DESCRIPTION);
                    reasons.add("Description keywords (" + String.join(", ", sharedDesc) + ")");
                }
            }
        }

        // 4. Location (15 pts)
        int locPts = scoreTextSimilarity(lost.getLostLocation(), found.getFoundLocation(), WEIGHT_LOCATION, 10);
        if (locPts > 0) {
            score += locPts;
            reasons.add(locPts == WEIGHT_LOCATION ? "Location matched exactly" : "Location similar");
        }

        // 5. Color bonus (5 pts)
        String lColor = normalize(li.getColor());
        String fColor = normalize(fi.getColor());
        if (!lColor.isEmpty() && lColor.equals(fColor)) {
            score += WEIGHT_COLOR;
            reasons.add("Color matched (" + li.getColor().trim() + ")");
        }

        // 6. Brand bonus (5 pts)
        String lBrand = normalize(li.getBrand());
        String fBrand = normalize(fi.getBrand());
        if (!lBrand.isEmpty() && lBrand.equals(fBrand)) {
            score += WEIGHT_BRAND;
            reasons.add("Brand matched (" + li.getBrand().trim() + ")");
        }

        int capped = Math.min(100, Math.max(0, score));
        String reason = truncate(String.join("; ", reasons), MAX_REASON_LENGTH);
        return new MatchScoreResult(capped, reason);
    }

    @Transactional(readOnly = true)
    public List<ItemMatchResponse> findMatches(MatchStatus status, Integer minScore) {
        return itemMatchRepository.findFilteredWithDetails(status, minScore).stream()
                .map(ItemMatchResponse::from)
                .toList();
    }

    @Transactional(readOnly = true)
    public List<ItemMatchResponse> findByLostReport(Long lostId) {
        if (!lostReportRepository.existsById(lostId)) {
            throw new ResourceNotFoundException("Lost report not found.");
        }
        return itemMatchRepository.findByLostIdWithDetails(lostId).stream()
                .map(ItemMatchResponse::from)
                .toList();
    }

    @Transactional(readOnly = true)
    public List<ItemMatchResponse> findByFoundReport(Long foundId) {
        if (!foundReportRepository.existsById(foundId)) {
            throw new ResourceNotFoundException("Found report not found.");
        }
        return itemMatchRepository.findByFoundIdWithDetails(foundId).stream()
                .map(ItemMatchResponse::from)
                .toList();
    }

    @Transactional
    public MatchScanSummaryResponse refreshForLostReport(Long lostId, String authenticatedUsername) {
        User currentUser = getCurrentUser(authenticatedUsername);
        LostReport lost = lostReportRepository.findByIdWithDetails(lostId)
                .orElseThrow(() -> new ResourceNotFoundException("Lost report not found."));
        ensureOwnerOrAdmin(lost.getReporter().getId(), currentUser);

        if (!isEligibleLost(lost)) {
            return new MatchScanSummaryResponse(0, 0, 0, 0, 0, 0, false);
        }
        List<FoundReport> candidates = foundReportRepository.findEligibleForMatching();
        Map<String, ItemMatch> existingByPair = indexExisting(itemMatchRepository.findByLostIdWithDetails(lostId));
        return processPairs(List.of(lost), candidates, existingByPair);
    }

    @Transactional
    public MatchScanSummaryResponse refreshForFoundReport(Long foundId, String authenticatedUsername) {
        User currentUser = getCurrentUser(authenticatedUsername);
        FoundReport found = foundReportRepository.findByIdWithDetails(foundId)
                .orElseThrow(() -> new ResourceNotFoundException("Found report not found."));
        ensureOwnerOrAdmin(found.getReporter().getId(), currentUser);

        if (!isEligibleFound(found)) {
            return new MatchScanSummaryResponse(0, 0, 0, 0, 0, 0, false);
        }
        List<LostReport> candidates = lostReportRepository.findEligibleForMatching();
        Map<String, ItemMatch> existingByPair = indexExisting(itemMatchRepository.findByFoundIdWithDetails(foundId));
        return processPairs(candidates, List.of(found), existingByPair);
    }

    @Transactional
    public MatchScanSummaryResponse runFullScan(String authenticatedUsername) {
        User currentUser = getCurrentUser(authenticatedUsername);
        if (currentUser.getRole() != Role.ADMIN) {
            throw new AccessDeniedException("Only administrators can run a full match scan.");
        }
        List<LostReport> lostReports = lostReportRepository.findEligibleForMatching();
        List<FoundReport> foundReports = foundReportRepository.findEligibleForMatching();
        Map<String, ItemMatch> existingByPair = indexExisting(itemMatchRepository.findAllWithDetails());

        return processPairs(lostReports, foundReports, existingByPair);
    }

    @Transactional
    public ItemMatchResponse updateMatchStatus(Long matchId, String rawStatus, String authenticatedUsername) {
        User currentUser = getCurrentUser(authenticatedUsername);
        if (currentUser.getRole() != Role.ADMIN) {
            throw new AccessDeniedException("Only administrators can update match status.");
        }
        ItemMatch match = itemMatchRepository.findByIdWithDetails(matchId)
                .orElseThrow(() -> new ResourceNotFoundException("Match record not found."));

        MatchStatus newStatus = parseMatchStatus(rawStatus);
        match.setMatchStatus(newStatus);
        return ItemMatchResponse.from(itemMatchRepository.save(match));
    }

    private MatchScanSummaryResponse processPairs(
            List<LostReport> lostList,
            List<FoundReport> foundList,
            Map<String, ItemMatch> existingByPair) {

        int evaluated = 0;
        int created = 0;
        int updated = 0;
        int skipped = 0;
        boolean truncated = false;

        outer:
        for (LostReport lost : lostList) {
            if (!isEligibleLost(lost)) {
                continue;
            }
            for (FoundReport found : foundList) {
                if (!isEligibleFound(found)) {
                    continue;
                }
                if (lost.getItem().getId() != null && lost.getItem().getId().equals(found.getItem().getId())) {
                    continue;
                }
                if (evaluated >= MAX_SCAN_PAIRS) {
                    truncated = true;
                    break outer;
                }
                evaluated++;

                String pairKey = pairKey(lost.getId(), found.getId());
                ItemMatch existing = existingByPair.get(pairKey);

                // Never overwrite human admin decisions (CONFIRMED or DISMISSED).
                if (existing != null && existing.getMatchStatus() != MatchStatus.SUGGESTED) {
                    skipped++;
                    continue;
                }

                MatchScoreResult result = computeScore(lost, found);
                if (result.score() < MIN_MATCH_SCORE) {
                    skipped++;
                    continue;
                }

                if (existing != null) {
                    boolean changed = !Objects.equals(existing.getMatchScore(), result.score())
                            || !Objects.equals(existing.getMatchReason(), result.reason());
                    if (changed) {
                        existing.setMatchScore(result.score());
                        existing.setMatchReason(result.reason());
                        itemMatchRepository.save(existing);
                        updated++;
                    } else {
                        skipped++;
                    }
                    continue;
                }

                ItemMatch match = new ItemMatch();
                match.setLostReport(lost);
                match.setFoundReport(found);
                match.setMatchScore(result.score());
                match.setMatchReason(result.reason());
                match.setMatchStatus(MatchStatus.SUGGESTED);
                try {
                    ItemMatch saved = itemMatchRepository.saveAndFlush(match);
                    existingByPair.put(pairKey, saved);
                    created++;
                } catch (DataIntegrityViolationException ex) {
                    // Concurrent duplicate prevented cleanly by Oracle UQ_MATCH_PAIR constraint.
                    log.debug("Skipped duplicate match pair {} due to unique constraint", pairKey);
                    skipped++;
                }
            }
        }

        return new MatchScanSummaryResponse(
                lostList.size(),
                foundList.size(),
                evaluated,
                created,
                updated,
                skipped,
                truncated
        );
    }

    private Map<String, ItemMatch> indexExisting(List<ItemMatch> matches) {
        Map<String, ItemMatch> map = new HashMap<>();
        for (ItemMatch m : matches) {
            if (m.getLostReport() != null && m.getFoundReport() != null) {
                map.put(pairKey(m.getLostReport().getId(), m.getFoundReport().getId()), m);
            }
        }
        return map;
    }

    private String pairKey(Long lostId, Long foundId) {
        return lostId + ":" + foundId;
    }

    private int scoreTextSimilarity(String rawA, String rawB, int exactPts, int substringPts) {
        String a = normalize(rawA);
        String b = normalize(rawB);
        if (a.isEmpty() || b.isEmpty()) {
            return 0;
        }
        if (a.equals(b)) {
            return exactPts;
        }
        if (a.contains(b) || b.contains(a)) {
            return substringPts;
        }
        Set<String> tokensA = tokenizeKeywords(rawA);
        Set<String> tokensB = tokenizeKeywords(rawB);
        int minSize = Math.min(tokensA.size(), tokensB.size());
        if (minSize == 0) {
            return 0;
        }
        int overlap = 0;
        for (String t : tokensA) {
            if (tokensB.contains(t)) {
                overlap++;
            }
        }
        if (overlap == 0) {
            return 0;
        }
        return (int) Math.round(((double) overlap / minSize) * exactPts);
    }

    private Set<String> sharedKeywords(String rawA, String rawB) {
        Set<String> a = tokenizeKeywords(rawA);
        Set<String> b = tokenizeKeywords(rawB);
        Set<String> shared = new TreeSet<>();
        for (String token : a) {
            if (b.contains(token)) {
                shared.add(token);
            }
        }
        return shared;
    }

    private Set<String> tokenizeKeywords(String raw) {
        Set<String> tokens = new TreeSet<>();
        if (raw == null || raw.isBlank()) {
            return tokens;
        }
        String cleaned = raw.toLowerCase(Locale.ROOT).replaceAll("[^a-z0-9\\s]", " ");
        for (String part : cleaned.split("\\s+")) {
            if (part.length() >= 3 && !STOP_WORDS.contains(part)) {
                tokens.add(part);
            }
        }
        return tokens;
    }

    private String normalize(String raw) {
        if (raw == null) {
            return "";
        }
        return raw.trim().toLowerCase(Locale.ROOT).replaceAll("\\s+", " ");
    }

    private String truncate(String text, int maxLen) {
        if (text.length() <= maxLen) {
            return text;
        }
        return text.substring(0, maxLen - 3) + "...";
    }

    private User getCurrentUser(String username) {
        return userRepository.findByUsernameIgnoreCase(username)
                .orElseThrow(() -> new AccessDeniedException("Authenticated user account not found."));
    }

    private void ensureOwnerOrAdmin(Long ownerId, User currentUser) {
        boolean isOwner = ownerId != null && ownerId.equals(currentUser.getId());
        boolean isAdmin = currentUser.getRole() == Role.ADMIN;
        if (!isOwner && !isAdmin) {
            throw new AccessDeniedException("You can only refresh matches for your own reports.");
        }
    }

    private MatchStatus parseMatchStatus(String raw) {
        try {
            return MatchStatus.valueOf(raw.trim().toUpperCase(Locale.ROOT));
        } catch (Exception ex) {
            throw new IllegalArgumentException("Match status must be SUGGESTED, CONFIRMED, or DISMISSED.");
        }
    }
}
