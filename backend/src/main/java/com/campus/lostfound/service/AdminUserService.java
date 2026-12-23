package com.campus.lostfound.service;

import java.util.List;
import java.util.Locale;

import org.springframework.security.access.AccessDeniedException;
import org.springframework.security.core.userdetails.UsernameNotFoundException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.campus.lostfound.dto.AdminUserDetailResponse;
import com.campus.lostfound.dto.AdminUserPageResponse;
import com.campus.lostfound.dto.AdminUserResponse;
import com.campus.lostfound.entity.Role;
import com.campus.lostfound.entity.User;
import com.campus.lostfound.exception.ConflictException;
import com.campus.lostfound.exception.ResourceNotFoundException;
import com.campus.lostfound.repository.AdminQueryRepository;
import com.campus.lostfound.repository.AdminQueryRepository.UserSearchCriteria;
import com.campus.lostfound.repository.ClaimRepository;
import com.campus.lostfound.repository.FoundReportRepository;
import com.campus.lostfound.repository.LostReportRepository;
import com.campus.lostfound.repository.UserRepository;

@Service
public class AdminUserService {

    public static final int DEFAULT_PAGE_SIZE = 12;
    public static final int MAX_PAGE_SIZE = 50;

    private final UserRepository userRepository;
    private final AdminQueryRepository adminQueryRepository;
    private final LostReportRepository lostReportRepository;
    private final FoundReportRepository foundReportRepository;
    private final ClaimRepository claimRepository;

    public AdminUserService(
            UserRepository userRepository,
            AdminQueryRepository adminQueryRepository,
            LostReportRepository lostReportRepository,
            FoundReportRepository foundReportRepository,
            ClaimRepository claimRepository) {
        this.userRepository = userRepository;
        this.adminQueryRepository = adminQueryRepository;
        this.lostReportRepository = lostReportRepository;
        this.foundReportRepository = foundReportRepository;
        this.claimRepository = claimRepository;
    }

    @Transactional(readOnly = true)
    public AdminUserPageResponse searchUsers(
            String q,
            String role,
            Boolean active,
            int page,
            int size,
            String authenticatedUsername) {

        ensureAdmin(authenticatedUsername, "Only administrators can list users.");

        if (page < 0) {
            throw new IllegalArgumentException("Page index must be 0 or greater.");
        }
        int boundedSize = size <= 0 ? DEFAULT_PAGE_SIZE : Math.min(size, MAX_PAGE_SIZE);
        Role parsedRole = parseOptionalRole(role);
        Integer activeFlag = active == null ? null : (active ? 1 : 0);

        UserSearchCriteria criteria = new UserSearchCriteria(toLikePattern(q), parsedRole, activeFlag);
        long totalElements = adminQueryRepository.countUsers(criteria);
        int totalPages = totalElements == 0 ? 0 : (int) Math.ceil((double) totalElements / boundedSize);

        long startRow = (long) page * boundedSize;
        List<AdminUserResponse> items = (totalElements == 0 || startRow >= totalElements)
                ? List.of()
                : adminQueryRepository.findUsersPage(criteria, page, boundedSize);

        return new AdminUserPageResponse(items, page, boundedSize, totalElements, totalPages);
    }

    @Transactional(readOnly = true)
    public AdminUserDetailResponse getUserDetail(Long userId, String authenticatedUsername) {
        ensureAdmin(authenticatedUsername, "Only administrators can view user details.");

        User user = userRepository.findById(userId)
                .orElseThrow(() -> new ResourceNotFoundException("User not found."));

        return new AdminUserDetailResponse(
                AdminUserResponse.from(user),
                lostReportRepository.countByReporterId(userId),
                foundReportRepository.countByReporterId(userId),
                claimRepository.countByClaimantId(userId),
                claimRepository.countByReviewedById(userId)
        );
    }

    /**
     * Activates or deactivates a user account transactionally.
     * Safeguards:
     * - Only ADMIN may update account status.
     * - Admin cannot deactivate their own account.
     * - Last active ADMIN cannot be deactivated.
     * - Concurrent admin deactivations serialize via deterministic ascending USER_ID row locking
     *   (scalar role lookup -> lock active ADMIN rows -> lock/load target user).
     */
    @Transactional
    public AdminUserResponse updateUserStatus(Long userId, Boolean active, String authenticatedUsername) {
        User actingAdmin = ensureAdmin(authenticatedUsername, "Only administrators can update user status.");

        if (active == null) {
            throw new IllegalArgumentException("Active status is required.");
        }

        // Scalar role lookup avoids caching stale User state before acquiring row locks.
        Role targetRole = userRepository.findRoleByUserId(userId)
                .orElseThrow(() -> new ResourceNotFoundException("User not found."));

        List<User> activeAdmins = null;
        if (!active && targetRole == Role.ADMIN) {
            // Lock ALL active ADMIN rows in ascending USER_ID order so concurrent deactivations
            // serialize cleanly with zero deadlocks and see committed IS_ACTIVE state.
            activeAdmins = userRepository.findActiveAdminsForUpdate();
        }

        User target = userRepository.findByIdForUpdate(userId)
                .orElseThrow(() -> new ResourceNotFoundException("User not found."));

        if (!active) {
            if (target.getId().equals(actingAdmin.getId())) {
                throw new ConflictException("You cannot deactivate your own administrator account.");
            }
            if (target.getRole() == Role.ADMIN && target.isActive()) {
                if (activeAdmins == null || activeAdmins.size() <= 1) {
                    throw new ConflictException("Cannot deactivate the last active administrator account.");
                }
            }
        }

        target.setActive(active);
        User saved = userRepository.saveAndFlush(target);
        return AdminUserResponse.from(saved);
    }

    /**
     * Escapes LIKE wildcard characters (\, %, _) so user input matches literally.
     */
    String toLikePattern(String raw) {
        if (raw == null || raw.isBlank()) {
            return null;
        }
        String escaped = raw.trim().toLowerCase(Locale.ROOT)
                .replace("\\", "\\\\")
                .replace("%", "\\%")
                .replace("_", "\\_");
        return "%" + escaped + "%";
    }

    private Role parseOptionalRole(String rawRole) {
        if (rawRole == null || rawRole.isBlank()) {
            return null;
        }
        try {
            return Role.valueOf(rawRole.trim().toUpperCase(Locale.ROOT));
        } catch (IllegalArgumentException ex) {
            throw new IllegalArgumentException("Role must be STUDENT, FACULTY, or ADMIN.");
        }
    }

    private User ensureAdmin(String username, String message) {
        User user = userRepository.findByUsernameIgnoreCase(username)
                .orElseThrow(() -> new UsernameNotFoundException("User not found."));
        if (user.getRole() != Role.ADMIN) {
            throw new AccessDeniedException(message);
        }
        return user;
    }
}
