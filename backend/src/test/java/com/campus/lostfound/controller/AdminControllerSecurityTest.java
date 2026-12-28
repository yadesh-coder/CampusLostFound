package com.campus.lostfound.controller;

import java.lang.reflect.Method;
import java.time.LocalDateTime;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.WebMvcTest;
import org.springframework.boot.test.mock.mockito.MockBean;
import org.springframework.context.annotation.Import;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.test.web.servlet.MockMvc;

import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import com.campus.lostfound.dto.AdminActivityItemResponse;
import com.campus.lostfound.dto.AdminDashboardResponse;
import com.campus.lostfound.dto.AdminDashboardResponse.StatusStats;
import com.campus.lostfound.dto.AdminDashboardResponse.UserStats;
import com.campus.lostfound.dto.AdminUserDetailResponse;
import com.campus.lostfound.dto.AdminUserPageResponse;
import com.campus.lostfound.dto.AdminUserResponse;
import com.campus.lostfound.entity.Role;
import com.campus.lostfound.entity.User;
import com.campus.lostfound.exception.ConflictException;
import com.campus.lostfound.exception.GlobalExceptionHandler;
import com.campus.lostfound.exception.ResourceNotFoundException;
import com.campus.lostfound.repository.UserRepository;
import com.campus.lostfound.security.CustomUserDetailsService;
import com.campus.lostfound.security.JwtAuthenticationFilter;
import com.campus.lostfound.security.JwtService;
import com.campus.lostfound.security.RestAccessDeniedHandler;
import com.campus.lostfound.security.RestAuthenticationEntryPoint;
import com.campus.lostfound.security.SecurityConfig;
import com.campus.lostfound.service.AdminDashboardService;
import com.campus.lostfound.service.AdminUserService;

import static org.hamcrest.Matchers.containsString;
import static org.hamcrest.Matchers.not;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.ArgumentMatchers.isNull;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.patch;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@WebMvcTest(AdminController.class)
@Import({
        SecurityConfig.class,
        JwtService.class,
        JwtAuthenticationFilter.class,
        CustomUserDetailsService.class,
        RestAuthenticationEntryPoint.class,
        RestAccessDeniedHandler.class,
        GlobalExceptionHandler.class
})
class AdminControllerSecurityTest {

    @Autowired
    private MockMvc mockMvc;
    @Autowired
    private JwtService jwtService;
    @Autowired
    private PasswordEncoder passwordEncoder;

    @MockBean
    private UserRepository userRepository;
    @MockBean
    private AdminDashboardService adminDashboardService;
    @MockBean
    private AdminUserService adminUserService;

    private String studentToken;
    private String facultyToken;
    private String adminToken;

    @BeforeEach
    void setUp() {
        when(userRepository.findByUsernameIgnoreCase("stud_a")).thenReturn(Optional.of(user(10L, "stud_a", Role.STUDENT)));
        when(userRepository.findByUsernameIgnoreCase("fac_a")).thenReturn(Optional.of(user(20L, "fac_a", Role.FACULTY)));
        when(userRepository.findByUsernameIgnoreCase("adm_a")).thenReturn(Optional.of(user(1L, "adm_a", Role.ADMIN)));

        studentToken = "Bearer " + jwtService.generateToken("stud_a", Role.STUDENT);
        facultyToken = "Bearer " + jwtService.generateToken("fac_a", Role.FACULTY);
        adminToken = "Bearer " + jwtService.generateToken("adm_a", Role.ADMIN);
    }

    private User user(Long id, String username, Role role) {
        User u = new User();
        u.setId(id);
        u.setUsername(username);
        u.setEmail(username + "@campus.edu");
        u.setPhone("9888800001");
        u.setFullName(role.name() + " User");
        u.setRole(role);
        u.setActive(true);
        u.setPasswordHash(passwordEncoder.encode("StrongPass123"));
        return u;
    }

    private AdminDashboardResponse sampleDashboard() {
        Map<String, Long> byRole = new LinkedHashMap<>();
        byRole.put("STUDENT", 4L);
        byRole.put("FACULTY", 1L);
        byRole.put("ADMIN", 1L);

        AdminActivityItemResponse event = new AdminActivityItemResponse(
                "USER_REGISTERED", 10L, "Registered as STUDENT", "stud_a", "STUDENT User",
                LocalDateTime.of(2026, 12, 20, 10, 0)
        );
        return new AdminDashboardResponse(
                new UserStats(6L, 6L, 0L, byRole),
                new StatusStats(2L, Map.of("ACTIVE", 2L, "MATCHED", 0L, "RESOLVED", 0L, "CLOSED", 0L)),
                new StatusStats(2L, Map.of("ACTIVE", 2L, "CLAIMED", 0L, "CLOSED", 0L)),
                new StatusStats(4L, Map.of("LOST", 2L, "FOUND", 2L, "CLAIMED", 0L, "RETURNED", 0L, "CLOSED", 0L)),
                new StatusStats(1L, Map.of("PENDING", 1L, "APPROVED", 0L, "REJECTED", 0L)),
                new StatusStats(2L, Map.of("SUGGESTED", 2L, "CONFIRMED", 0L, "DISMISSED", 0L)),
                List.of(event)
        );
    }

    private AdminUserResponse sampleAdminUser(Long id, String username, Role role, boolean active) {
        return new AdminUserResponse(
                id,
                role.name() + " User",
                username,
                username + "@campus.edu",
                "9888800002",
                "Computer Science",
                role == Role.STUDENT ? 3 : null,
                role,
                active,
                LocalDateTime.of(2026, 12, 10, 9, 0)
        );
    }

    @Test
    void unauthenticatedRequestsReturn401() throws Exception {
        mockMvc.perform(get("/api/admin/dashboard")).andExpect(status().isUnauthorized());
        mockMvc.perform(get("/api/admin/users")).andExpect(status().isUnauthorized());
        mockMvc.perform(get("/api/admin/users/10")).andExpect(status().isUnauthorized());
        mockMvc.perform(patch("/api/admin/users/10/status")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"active\":false}"))
                .andExpect(status().isUnauthorized());
        verifyNoInteractions(adminDashboardService, adminUserService);
    }

    @Test
    void studentAndFacultyBlockedFromAllAdminEndpointsWith403() throws Exception {
        for (String token : List.of(studentToken, facultyToken)) {
            mockMvc.perform(get("/api/admin/dashboard").header(HttpHeaders.AUTHORIZATION, token))
                    .andExpect(status().isForbidden());
            mockMvc.perform(get("/api/admin/users").header(HttpHeaders.AUTHORIZATION, token))
                    .andExpect(status().isForbidden());
            mockMvc.perform(get("/api/admin/users/10").header(HttpHeaders.AUTHORIZATION, token))
                    .andExpect(status().isForbidden());
            mockMvc.perform(patch("/api/admin/users/10/status")
                            .header(HttpHeaders.AUTHORIZATION, token)
                            .contentType(MediaType.APPLICATION_JSON)
                            .content("{\"active\":false}"))
                    .andExpect(status().isForbidden());
        }
        verifyNoInteractions(adminDashboardService, adminUserService);
    }

    @Test
    void adminGetsDashboardAndActivityExcludesEmailPhoneAndPasswordHash() throws Exception {
        when(adminDashboardService.getDashboard(isNull(), eq("adm_a"))).thenReturn(sampleDashboard());
        when(adminDashboardService.getDashboard(eq(15), eq("adm_a"))).thenReturn(sampleDashboard());

        mockMvc.perform(get("/api/admin/dashboard").header(HttpHeaders.AUTHORIZATION, adminToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.users.total").value(6))
                .andExpect(jsonPath("$.users.byRole.STUDENT").value(4))
                .andExpect(jsonPath("$.claims.byStatus.PENDING").value(1))
                .andExpect(jsonPath("$.recentActivity[0].eventType").value("USER_REGISTERED"))
                .andExpect(content().string(not(containsString("passwordHash"))))
                .andExpect(content().string(not(containsString("campus.edu"))))
                .andExpect(content().string(not(containsString("9888800001"))));

        mockMvc.perform(get("/api/admin/dashboard?activityLimit=15").header(HttpHeaders.AUTHORIZATION, adminToken))
                .andExpect(status().isOk());
    }

    @Test
    void rejectsInvalidActivityLimitRolePaginationAndUserIdWith400() throws Exception {
        mockMvc.perform(get("/api/admin/dashboard?activityLimit=0").header(HttpHeaders.AUTHORIZATION, adminToken))
                .andExpect(status().isBadRequest());
        mockMvc.perform(get("/api/admin/dashboard?activityLimit=31").header(HttpHeaders.AUTHORIZATION, adminToken))
                .andExpect(status().isBadRequest());
        mockMvc.perform(get("/api/admin/users?page=-1").header(HttpHeaders.AUTHORIZATION, adminToken))
                .andExpect(status().isBadRequest());
        mockMvc.perform(get("/api/admin/users?size=0").header(HttpHeaders.AUTHORIZATION, adminToken))
                .andExpect(status().isBadRequest());
        mockMvc.perform(get("/api/admin/users?size=51").header(HttpHeaders.AUTHORIZATION, adminToken))
                .andExpect(status().isBadRequest());
        mockMvc.perform(get("/api/admin/users/0").header(HttpHeaders.AUTHORIZATION, adminToken))
                .andExpect(status().isBadRequest());
        mockMvc.perform(get("/api/admin/users/not-a-number").header(HttpHeaders.AUTHORIZATION, adminToken))
                .andExpect(status().isBadRequest());
        mockMvc.perform(patch("/api/admin/users/0/status")
                        .header(HttpHeaders.AUTHORIZATION, adminToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"active\":false}"))
                .andExpect(status().isBadRequest());

        when(adminUserService.searchUsers(isNull(), eq("SUPERADMIN"), isNull(), eq(0), eq(12), eq("adm_a")))
                .thenThrow(new IllegalArgumentException("Role must be STUDENT, FACULTY, or ADMIN."));
        mockMvc.perform(get("/api/admin/users?role=SUPERADMIN").header(HttpHeaders.AUTHORIZATION, adminToken))
                .andExpect(status().isBadRequest());
    }

    @Test
    void adminListsUsersViewsDetailAndNeverExposesPasswordHash() throws Exception {
        AdminUserResponse studentResp = sampleAdminUser(10L, "stud_a", Role.STUDENT, true);
        AdminUserPageResponse page = new AdminUserPageResponse(List.of(studentResp), 0, 12, 1, 1);
        AdminUserDetailResponse detail = new AdminUserDetailResponse(studentResp, 2, 1, 3, 0);

        when(adminUserService.searchUsers(eq("stud"), eq("STUDENT"), eq(true), eq(0), eq(12), eq("adm_a")))
                .thenReturn(page);
        when(adminUserService.getUserDetail(10L, "adm_a")).thenReturn(detail);
        when(adminUserService.getUserDetail(999L, "adm_a"))
                .thenThrow(new ResourceNotFoundException("User not found."));

        mockMvc.perform(get("/api/admin/users?q=stud&role=STUDENT&active=true&page=0&size=12")
                        .header(HttpHeaders.AUTHORIZATION, adminToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.totalElements").value(1))
                .andExpect(jsonPath("$.items[0].username").value("stud_a"))
                .andExpect(jsonPath("$.items[0].email").value("stud_a@campus.edu"))
                .andExpect(jsonPath("$.items[0].phone").value("9888800002"))
                .andExpect(content().string(not(containsString("passwordHash"))));

        mockMvc.perform(get("/api/admin/users/10").header(HttpHeaders.AUTHORIZATION, adminToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.user.userId").value(10))
                .andExpect(jsonPath("$.lostReportCount").value(2))
                .andExpect(jsonPath("$.claimsSubmittedCount").value(3))
                .andExpect(content().string(not(containsString("passwordHash"))));

        mockMvc.perform(get("/api/admin/users/999").header(HttpHeaders.AUTHORIZATION, adminToken))
                .andExpect(status().isNotFound());
    }

    @Test
    void adminUpdatesUserStatusValidatesBodyAndEnforcesSelfAndLastAdminConflicts() throws Exception {
        // Invalid body (missing active field) -> 400
        mockMvc.perform(patch("/api/admin/users/10/status")
                        .header(HttpHeaders.AUTHORIZATION, adminToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{}"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.fieldErrors.active").exists());

        // Valid deactivation (spoofed actingAdminId ignored; uses JWT username "adm_a")
        AdminUserResponse deactivated = sampleAdminUser(10L, "stud_a", Role.STUDENT, false);
        when(adminUserService.updateUserStatus(10L, false, "adm_a")).thenReturn(deactivated);
        mockMvc.perform(patch("/api/admin/users/10/status")
                        .header(HttpHeaders.AUTHORIZATION, adminToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"active\":false,\"actingAdminId\":999}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.active").value(false))
                .andExpect(content().string(not(containsString("passwordHash"))));
        verify(adminUserService).updateUserStatus(10L, false, "adm_a");

        // Self-deactivation conflict -> 409
        when(adminUserService.updateUserStatus(1L, false, "adm_a"))
                .thenThrow(new ConflictException("You cannot deactivate your own administrator account."));
        mockMvc.perform(patch("/api/admin/users/1/status")
                        .header(HttpHeaders.AUTHORIZATION, adminToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"active\":false}"))
                .andExpect(status().isConflict());

        // Last active admin conflict -> 409
        when(adminUserService.updateUserStatus(2L, false, "adm_a"))
                .thenThrow(new ConflictException("Cannot deactivate the last active administrator account."));
        mockMvc.perform(patch("/api/admin/users/2/status")
                        .header(HttpHeaders.AUTHORIZATION, adminToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"active\":false}"))
                .andExpect(status().isConflict());
    }

    @Test
    void roleUpdateAndHardDeleteEndpointsAreNotImplemented() throws Exception {
        // Confirm AdminController declares zero DELETE mappings and zero role-update mappings
        for (Method m : AdminController.class.getDeclaredMethods()) {
            assertTrue(!m.isAnnotationPresent(DeleteMapping.class),
                    "Unexpected DELETE mapping on AdminController: " + m.getName());
            if (m.isAnnotationPresent(PatchMapping.class)) {
                String[] paths = m.getAnnotation(PatchMapping.class).value();
                for (String p : paths) {
                    assertTrue(!p.toLowerCase().contains("role"),
                            "Unexpected role PATCH mapping on AdminController: " + p);
                }
            }
            if (m.isAnnotationPresent(RequestMapping.class)) {
                String[] paths = m.getAnnotation(RequestMapping.class).value();
                for (String p : paths) {
                    assertTrue(!p.toLowerCase().contains("role"),
                            "Unexpected role mapping on AdminController: " + p);
                }
            }
        }

        // DELETE /api/admin/users/{userId} matches path (GET exists) but method is unsupported -> 405
        mockMvc.perform(delete("/api/admin/users/10")
                        .header(HttpHeaders.AUTHORIZATION, adminToken))
                .andExpect(status().isMethodNotAllowed())
                .andExpect(jsonPath("$.status").value(405))
                .andExpect(jsonPath("$.error").value("Method Not Allowed"))
                .andExpect(content().string(not(containsString("passwordHash"))));

        // PATCH /api/admin/users/10/role has no handler for that path -> 404 (not 500)
        mockMvc.perform(patch("/api/admin/users/10/role")
                        .header(HttpHeaders.AUTHORIZATION, adminToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"role\":\"ADMIN\"}"))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.status").value(404))
                .andExpect(jsonPath("$.error").value("Not Found"))
                .andExpect(content().string(not(containsString("passwordHash"))));

        // Genuinely unmapped endpoint -> 404 (not 500)
        mockMvc.perform(get("/api/admin/does-not-exist")
                        .header(HttpHeaders.AUTHORIZATION, adminToken))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.status").value(404))
                .andExpect(jsonPath("$.error").value("Not Found"));

        verifyNoInteractions(adminDashboardService, adminUserService);
    }
}
