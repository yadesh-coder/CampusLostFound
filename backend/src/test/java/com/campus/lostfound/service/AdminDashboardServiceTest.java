package com.campus.lostfound.service;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.security.access.AccessDeniedException;

import com.campus.lostfound.dto.AdminActivityItemResponse;
import com.campus.lostfound.dto.AdminDashboardResponse;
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

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class AdminDashboardServiceTest {

    @Mock
    private UserRepository userRepository;
    @Mock
    private LostReportRepository lostReportRepository;
    @Mock
    private FoundReportRepository foundReportRepository;
    @Mock
    private ItemRepository itemRepository;
    @Mock
    private ClaimRepository claimRepository;
    @Mock
    private ItemMatchRepository itemMatchRepository;
    @Mock
    private AdminQueryRepository adminQueryRepository;

    private AdminDashboardService service;
    private User admin;
    private User student;

    @BeforeEach
    void setUp() {
        service = new AdminDashboardService(
                userRepository, lostReportRepository, foundReportRepository,
                itemRepository, claimRepository, itemMatchRepository, adminQueryRepository
        );
        admin = new User();
        admin.setId(1L);
        admin.setUsername("campus_admin");
        admin.setRole(Role.ADMIN);
        admin.setActive(true);

        student = new User();
        student.setId(2L);
        student.setUsername("stud_a");
        student.setRole(Role.STUDENT);
        student.setActive(true);
    }

    @Test
    void aggregatesAllRoleAndStatusCountsAndRecentActivity() {
        when(userRepository.findByUsernameIgnoreCase("campus_admin")).thenReturn(Optional.of(admin));
        when(userRepository.countByRole(Role.STUDENT)).thenReturn(4L);
        when(userRepository.countByRole(Role.FACULTY)).thenReturn(1L);
        when(userRepository.countByRole(Role.ADMIN)).thenReturn(1L);
        when(userRepository.countByActiveFlag(1)).thenReturn(5L);
        when(userRepository.countByActiveFlag(0)).thenReturn(1L);

        when(lostReportRepository.countByReportStatus(LostReportStatus.ACTIVE)).thenReturn(2L);
        when(lostReportRepository.countByReportStatus(LostReportStatus.MATCHED)).thenReturn(1L);
        when(foundReportRepository.countByReportStatus(FoundReportStatus.ACTIVE)).thenReturn(3L);
        when(itemRepository.countByStatus(ItemStatus.LOST)).thenReturn(3L);
        when(itemRepository.countByStatus(ItemStatus.FOUND)).thenReturn(3L);
        when(claimRepository.countByStatus(ClaimStatus.PENDING)).thenReturn(2L);
        when(claimRepository.countByStatus(ClaimStatus.APPROVED)).thenReturn(1L);
        when(itemMatchRepository.countByMatchStatus(MatchStatus.SUGGESTED)).thenReturn(2L);

        AdminActivityItemResponse newest = new AdminActivityItemResponse(
                "CLAIM_SUBMITTED", 5L, "Submitted claim for: Backpack", "stud_a", "Student A",
                LocalDateTime.of(2026, 12, 20, 12, 0));
        AdminActivityItemResponse older = new AdminActivityItemResponse(
                "USER_REGISTERED", 2L, "Registered as STUDENT", "stud_a", "Student A",
                LocalDateTime.of(2026, 12, 19, 9, 0));
        when(adminQueryRepository.findRecentActivity(10)).thenReturn(List.of(newest, older));

        AdminDashboardResponse resp = service.getDashboard(null, "campus_admin");

        assertEquals(6L, resp.users().total());
        assertEquals(5L, resp.users().active());
        assertEquals(1L, resp.users().inactive());
        assertEquals(4L, resp.users().byRole().get("STUDENT"));
        assertEquals(1L, resp.users().byRole().get("FACULTY"));
        assertEquals(1L, resp.users().byRole().get("ADMIN"));

        assertEquals(3L, resp.lostReports().total());
        assertEquals(0L, resp.lostReports().byStatus().get("CLOSED"));
        assertEquals(3L, resp.foundReports().total());
        assertEquals(6L, resp.items().total());
        assertEquals(3L, resp.claims().total());
        assertEquals(0L, resp.claims().byStatus().get("REJECTED"));
        assertEquals(2L, resp.matches().total());

        assertEquals(2, resp.recentActivity().size());
        assertEquals("CLAIM_SUBMITTED", resp.recentActivity().get(0).eventType());
        assertEquals("USER_REGISTERED", resp.recentActivity().get(1).eventType());

        String actText = resp.recentActivity().toString().toLowerCase();
        assertFalse(actText.contains("password"));
        assertFalse(actText.contains("@"));
    }

    @Test
    void handlesZeroCountsSafelyAndCapsActivityLimit() {
        when(userRepository.findByUsernameIgnoreCase("campus_admin")).thenReturn(Optional.of(admin));
        when(adminQueryRepository.findRecentActivity(30)).thenReturn(List.of());

        AdminDashboardResponse resp = service.getDashboard(999, "campus_admin");

        assertEquals(0L, resp.users().total());
        assertEquals(0L, resp.lostReports().total());
        assertEquals(0L, resp.foundReports().total());
        assertEquals(0L, resp.items().total());
        assertEquals(0L, resp.claims().total());
        assertEquals(0L, resp.matches().total());
        assertEquals(Role.values().length, resp.users().byRole().size());
        assertEquals(LostReportStatus.values().length, resp.lostReports().byStatus().size());
        assertEquals(FoundReportStatus.values().length, resp.foundReports().byStatus().size());
        assertEquals(ItemStatus.values().length, resp.items().byStatus().size());
        assertEquals(ClaimStatus.values().length, resp.claims().byStatus().size());
        assertEquals(MatchStatus.values().length, resp.matches().byStatus().size());
        assertTrue(resp.recentActivity().isEmpty());

        verify(adminQueryRepository).findRecentActivity(AdminDashboardService.MAX_ACTIVITY_LIMIT);
        assertEquals(AdminDashboardService.DEFAULT_ACTIVITY_LIMIT, service.normalizeActivityLimit(null));
        assertEquals(AdminDashboardService.DEFAULT_ACTIVITY_LIMIT, service.normalizeActivityLimit(0));
        assertEquals(AdminDashboardService.DEFAULT_ACTIVITY_LIMIT, service.normalizeActivityLimit(-5));
        assertEquals(AdminDashboardService.MAX_ACTIVITY_LIMIT, service.normalizeActivityLimit(50));
    }

    @Test
    void rejectsNonAdminAccessToDashboard() {
        when(userRepository.findByUsernameIgnoreCase("stud_a")).thenReturn(Optional.of(student));
        assertThrows(AccessDeniedException.class, () -> service.getDashboard(10, "stud_a"));
    }
}
