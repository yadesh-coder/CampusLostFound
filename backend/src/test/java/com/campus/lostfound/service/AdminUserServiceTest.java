package com.campus.lostfound.service;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.InOrder;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.security.access.AccessDeniedException;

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

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.inOrder;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class AdminUserServiceTest {

    @Mock
    private UserRepository userRepository;
    @Mock
    private AdminQueryRepository adminQueryRepository;
    @Mock
    private LostReportRepository lostReportRepository;
    @Mock
    private FoundReportRepository foundReportRepository;
    @Mock
    private ClaimRepository claimRepository;

    private AdminUserService service;
    private User admin1;
    private User admin2;
    private User student;

    @BeforeEach
    void setUp() {
        service = new AdminUserService(
                userRepository, adminQueryRepository, lostReportRepository,
                foundReportRepository, claimRepository
        );
        admin1 = makeUser(1L, "campus_admin", "Campus Admin", "admin@campus.edu", Role.ADMIN, true);
        admin2 = makeUser(2L, "second_admin", "Second Admin", "admin2@campus.edu", Role.ADMIN, true);
        student = makeUser(10L, "alice_s", "Alice Student", "alice@campus.edu", Role.STUDENT, true);
    }

    private User makeUser(Long id, String username, String fullName, String email, Role role, boolean active) {
        User u = new User();
        u.setId(id);
        u.setUsername(username);
        u.setFullName(fullName);
        u.setEmail(email);
        u.setPhone("900000000" + (id % 10));
        u.setDepartment("Computer Science");
        u.setAcademicYear(role == Role.STUDENT ? 3 : null);
        u.setPasswordHash("$2a$10$secretHashNeverExpose");
        u.setRole(role);
        u.setActive(active);
        u.setCreatedAt(LocalDateTime.of(2026, 12, 10, 10, 0));
        return u;
    }

    @Test
    void escapesWildcardsAndAppliesCaseInsensitiveSearchAndFilters() {
        when(userRepository.findByUsernameIgnoreCase("campus_admin")).thenReturn(Optional.of(admin1));
        when(adminQueryRepository.countUsers(any(UserSearchCriteria.class))).thenReturn(1L);
        when(adminQueryRepository.findUsersPage(any(UserSearchCriteria.class), eq(0), eq(12)))
                .thenReturn(List.of(AdminUserResponse.from(student)));

        AdminUserPageResponse page = service.searchUsers("100%_Alice\\Test", "student", true, 0, 12, "campus_admin");
        assertEquals(1L, page.totalElements());
        assertEquals(1, page.totalPages());
        assertEquals(1, page.items().size());
        assertEquals("alice@campus.edu", page.items().get(0).email());
        assertFalse(page.toString().contains("secretHashNeverExpose"));

        ArgumentCaptor<UserSearchCriteria> cap = ArgumentCaptor.forClass(UserSearchCriteria.class);
        verify(adminQueryRepository).countUsers(cap.capture());
        assertEquals("%100\\%\\_alice\\\\test%", cap.getValue().qPattern());
        assertEquals(Role.STUDENT, cap.getValue().role());
        assertEquals(1, cap.getValue().activeFlag());
    }

    @Test
    void capsPageSizeSkipsOutOfRangeAndValidatesInputs() {
        when(userRepository.findByUsernameIgnoreCase("campus_admin")).thenReturn(Optional.of(admin1));
        when(adminQueryRepository.countUsers(any(UserSearchCriteria.class))).thenReturn(5L);

        AdminUserPageResponse capped = service.searchUsers(null, null, false, 0, 999, "campus_admin");
        assertEquals(AdminUserService.MAX_PAGE_SIZE, capped.size());

        AdminUserPageResponse outOfRange = service.searchUsers(null, null, null, 2, 5, "campus_admin");
        assertEquals(5L, outOfRange.totalElements());
        assertEquals(1, outOfRange.totalPages());
        assertTrue(outOfRange.items().isEmpty());
        verify(adminQueryRepository, never()).findUsersPage(any(), eq(2), eq(5));

        assertThrows(IllegalArgumentException.class,
                () -> service.searchUsers(null, "INVALID", null, 0, 12, "campus_admin"));
        assertThrows(IllegalArgumentException.class,
                () -> service.searchUsers(null, null, null, -1, 12, "campus_admin"));
    }

    @Test
    void returnsUserDetailWithCountsAndHidesPasswordHash() {
        when(userRepository.findByUsernameIgnoreCase("campus_admin")).thenReturn(Optional.of(admin1));
        when(userRepository.findById(10L)).thenReturn(Optional.of(student));
        when(lostReportRepository.countByReporterId(10L)).thenReturn(2L);
        when(foundReportRepository.countByReporterId(10L)).thenReturn(1L);
        when(claimRepository.countByClaimantId(10L)).thenReturn(3L);
        when(claimRepository.countByReviewedById(10L)).thenReturn(0L);

        AdminUserDetailResponse detail = service.getUserDetail(10L, "campus_admin");
        assertEquals(10L, detail.user().userId());
        assertEquals(2L, detail.lostReportCount());
        assertEquals(1L, detail.foundReportCount());
        assertEquals(3L, detail.claimsSubmittedCount());
        assertEquals(0L, detail.claimsReviewedCount());
        assertFalse(detail.toString().contains("secretHashNeverExpose"));

        when(userRepository.findById(999L)).thenReturn(Optional.empty());
        assertThrows(ResourceNotFoundException.class, () -> service.getUserDetail(999L, "campus_admin"));
    }

    @Test
    void activatesAndDeactivatesStudentSafely() {
        User inactiveStudent = makeUser(11L, "bob_s", "Bob Student", "bob@campus.edu", Role.STUDENT, false);
        when(userRepository.findByUsernameIgnoreCase("campus_admin")).thenReturn(Optional.of(admin1));
        when(userRepository.findRoleByUserId(11L)).thenReturn(Optional.of(Role.STUDENT));
        when(userRepository.findByIdForUpdate(11L)).thenReturn(Optional.of(inactiveStudent));
        when(userRepository.saveAndFlush(any(User.class))).thenAnswer(inv -> inv.getArgument(0));

        AdminUserResponse activated = service.updateUserStatus(11L, true, "campus_admin");
        assertTrue(activated.active());
        assertFalse(activated.toString().contains("secretHashNeverExpose"));

        AdminUserResponse deactivated = service.updateUserStatus(11L, false, "campus_admin");
        assertFalse(deactivated.active());
        verify(userRepository, never()).findActiveAdminsForUpdate();
    }

    @Test
    void blocksSelfDeactivationAndLastActiveAdminDeactivation() {
        when(userRepository.findByUsernameIgnoreCase("campus_admin")).thenReturn(Optional.of(admin1));
        when(userRepository.findRoleByUserId(1L)).thenReturn(Optional.of(Role.ADMIN));
        when(userRepository.findActiveAdminsForUpdate()).thenReturn(List.of(admin1));
        when(userRepository.findByIdForUpdate(1L)).thenReturn(Optional.of(admin1));

        assertThrows(ConflictException.class, () -> service.updateUserStatus(1L, false, "campus_admin"));
        verify(userRepository, never()).saveAndFlush(any());

        // Simulate concurrent state where target admin2 is the ONLY active admin left in DB under lock
        when(userRepository.findRoleByUserId(2L)).thenReturn(Optional.of(Role.ADMIN));
        when(userRepository.findActiveAdminsForUpdate()).thenReturn(List.of(admin2));
        when(userRepository.findByIdForUpdate(2L)).thenReturn(Optional.of(admin2));

        assertThrows(ConflictException.class, () -> service.updateUserStatus(2L, false, "campus_admin"));
        verify(userRepository, never()).saveAndFlush(any());
    }

    @Test
    void allowsDeactivatingOtherAdminWhenMultipleActiveAdminsExistWithLockOrder() {
        when(userRepository.findByUsernameIgnoreCase("campus_admin")).thenReturn(Optional.of(admin1));
        when(userRepository.findRoleByUserId(2L)).thenReturn(Optional.of(Role.ADMIN));
        when(userRepository.findActiveAdminsForUpdate()).thenReturn(List.of(admin1, admin2));
        when(userRepository.findByIdForUpdate(2L)).thenReturn(Optional.of(admin2));
        when(userRepository.saveAndFlush(any(User.class))).thenAnswer(inv -> inv.getArgument(0));

        AdminUserResponse resp = service.updateUserStatus(2L, false, "campus_admin");
        assertFalse(resp.active());

        // Verify deterministic lock-first order: scalar role -> lock active admins -> lock target -> saveAndFlush
        InOrder order = inOrder(userRepository);
        order.verify(userRepository).findRoleByUserId(2L);
        order.verify(userRepository).findActiveAdminsForUpdate();
        order.verify(userRepository).findByIdForUpdate(2L);
        order.verify(userRepository).saveAndFlush(admin2);
    }

    @Test
    void rejectsNonAdminUsersFromAllAdminUserOperations() {
        when(userRepository.findByUsernameIgnoreCase("alice_s")).thenReturn(Optional.of(student));
        assertThrows(AccessDeniedException.class,
                () -> service.searchUsers(null, null, null, 0, 12, "alice_s"));
        assertThrows(AccessDeniedException.class,
                () -> service.getUserDetail(1L, "alice_s"));
        assertThrows(AccessDeniedException.class,
                () -> service.updateUserStatus(1L, false, "alice_s"));
    }
}
