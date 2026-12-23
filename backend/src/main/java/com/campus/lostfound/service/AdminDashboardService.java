package com.campus.lostfound.service;

import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

import org.springframework.security.access.AccessDeniedException;
import org.springframework.security.core.userdetails.UsernameNotFoundException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.campus.lostfound.dto.AdminActivityItemResponse;
import com.campus.lostfound.dto.AdminDashboardResponse;
import com.campus.lostfound.dto.AdminDashboardResponse.StatusStats;
import com.campus.lostfound.dto.AdminDashboardResponse.UserStats;
import com.campus.lostfound.entity.ClaimStatus;
import com.campus.lostfound.entity.FoundReportStatus;
import com.campus.lostfound.entity.ItemStatus;
import com.campus.lostfound.entity.LostReportStatus;
import com.campus.lostfound.entity.MatchStatus;
import com.campus.lostfound.entity.Role;
import com.campus.lostfound.entity.User;
import com.campus.lostfound.repository.AdminQueryRepository;
import com.campus.lostfound.repository.ClaimRepository;
import com.campus.lostfound.repository.FoundReportRepository;
import com.campus.lostfound.repository.ItemMatchRepository;
import com.campus.lostfound.repository.ItemRepository;
import com.campus.lostfound.repository.LostReportRepository;
import com.campus.lostfound.repository.UserRepository;

@Service
public class AdminDashboardService {

    public static final int DEFAULT_ACTIVITY_LIMIT = 10;
    public static final int MAX_ACTIVITY_LIMIT = 30;

    private final UserRepository userRepository;
    private final LostReportRepository lostReportRepository;
    private final FoundReportRepository foundReportRepository;
    private final ItemRepository itemRepository;
    private final ClaimRepository claimRepository;
    private final ItemMatchRepository itemMatchRepository;
    private final AdminQueryRepository adminQueryRepository;

    public AdminDashboardService(
            UserRepository userRepository,
            LostReportRepository lostReportRepository,
            FoundReportRepository foundReportRepository,
            ItemRepository itemRepository,
            ClaimRepository claimRepository,
            ItemMatchRepository itemMatchRepository,
            AdminQueryRepository adminQueryRepository) {
        this.userRepository = userRepository;
        this.lostReportRepository = lostReportRepository;
        this.foundReportRepository = foundReportRepository;
        this.itemRepository = itemRepository;
        this.claimRepository = claimRepository;
        this.itemMatchRepository = itemMatchRepository;
        this.adminQueryRepository = adminQueryRepository;
    }

    @Transactional(readOnly = true)
    public AdminDashboardResponse getDashboard(Integer activityLimit, String authenticatedUsername) {
        ensureAdmin(authenticatedUsername);

        int boundedLimit = normalizeActivityLimit(activityLimit);

        // Users stats (zero-safe across all actual Role values)
        Map<String, Long> usersByRole = new LinkedHashMap<>();
        for (Role role : Role.values()) {
            usersByRole.put(role.name(), userRepository.countByRole(role));
        }
        long activeUsers = userRepository.countByActiveFlag(1);
        long inactiveUsers = userRepository.countByActiveFlag(0);
        UserStats userStats = new UserStats(activeUsers + inactiveUsers, activeUsers, inactiveUsers, usersByRole);

        // Lost reports stats
        Map<String, Long> lostByStatus = new LinkedHashMap<>();
        long lostTotal = 0;
        for (LostReportStatus s : LostReportStatus.values()) {
            long count = lostReportRepository.countByReportStatus(s);
            lostByStatus.put(s.name(), count);
            lostTotal += count;
        }

        // Found reports stats
        Map<String, Long> foundByStatus = new LinkedHashMap<>();
        long foundTotal = 0;
        for (FoundReportStatus s : FoundReportStatus.values()) {
            long count = foundReportRepository.countByReportStatus(s);
            foundByStatus.put(s.name(), count);
            foundTotal += count;
        }

        // Items stats
        Map<String, Long> itemsByStatus = new LinkedHashMap<>();
        long itemsTotal = 0;
        for (ItemStatus s : ItemStatus.values()) {
            long count = itemRepository.countByStatus(s);
            itemsByStatus.put(s.name(), count);
            itemsTotal += count;
        }

        // Claims stats
        Map<String, Long> claimsByStatus = new LinkedHashMap<>();
        long claimsTotal = 0;
        for (ClaimStatus s : ClaimStatus.values()) {
            long count = claimRepository.countByStatus(s);
            claimsByStatus.put(s.name(), count);
            claimsTotal += count;
        }

        // Matches stats
        Map<String, Long> matchesByStatus = new LinkedHashMap<>();
        long matchesTotal = 0;
        for (MatchStatus s : MatchStatus.values()) {
            long count = itemMatchRepository.countByMatchStatus(s);
            matchesByStatus.put(s.name(), count);
            matchesTotal += count;
        }

        List<AdminActivityItemResponse> recentActivity = adminQueryRepository.findRecentActivity(boundedLimit);

        return new AdminDashboardResponse(
                userStats,
                new StatusStats(lostTotal, lostByStatus),
                new StatusStats(foundTotal, foundByStatus),
                new StatusStats(itemsTotal, itemsByStatus),
                new StatusStats(claimsTotal, claimsByStatus),
                new StatusStats(matchesTotal, matchesByStatus),
                recentActivity
        );
    }

    int normalizeActivityLimit(Integer rawLimit) {
        if (rawLimit == null || rawLimit <= 0) {
            return DEFAULT_ACTIVITY_LIMIT;
        }
        return Math.min(rawLimit, MAX_ACTIVITY_LIMIT);
    }

    private void ensureAdmin(String username) {
        User user = userRepository.findByUsernameIgnoreCase(username)
                .orElseThrow(() -> new UsernameNotFoundException("User not found."));
        if (user.getRole() != Role.ADMIN) {
            throw new AccessDeniedException("Only administrators can access the admin dashboard.");
        }
    }
}
