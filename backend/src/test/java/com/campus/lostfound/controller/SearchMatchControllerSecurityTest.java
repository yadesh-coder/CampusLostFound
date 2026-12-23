package com.campus.lostfound.controller;

import java.time.LocalDate;
import java.util.List;
import java.util.Optional;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.WebMvcTest;
import org.springframework.boot.test.mock.mockito.MockBean;
import org.springframework.context.annotation.Import;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.test.web.servlet.MockMvc;

import com.campus.lostfound.dto.FoundReportResponse;
import com.campus.lostfound.dto.ItemMatchResponse;
import com.campus.lostfound.dto.LostReportResponse;
import com.campus.lostfound.dto.MatchScanSummaryResponse;
import com.campus.lostfound.dto.SearchPageResponse;
import com.campus.lostfound.dto.SearchResultItemResponse;
import com.campus.lostfound.entity.FoundReportStatus;
import com.campus.lostfound.entity.ItemStatus;
import com.campus.lostfound.entity.LostReportStatus;
import com.campus.lostfound.entity.MatchStatus;
import com.campus.lostfound.entity.Role;
import com.campus.lostfound.entity.User;
import com.campus.lostfound.exception.GlobalExceptionHandler;
import com.campus.lostfound.repository.UserRepository;
import com.campus.lostfound.security.CustomUserDetailsService;
import com.campus.lostfound.security.JwtAuthenticationFilter;
import com.campus.lostfound.security.JwtService;
import com.campus.lostfound.security.RestAccessDeniedHandler;
import com.campus.lostfound.security.RestAuthenticationEntryPoint;
import com.campus.lostfound.security.SecurityConfig;
import com.campus.lostfound.service.MatchingService;
import com.campus.lostfound.service.SearchService;

import static org.hamcrest.Matchers.containsString;
import static org.hamcrest.Matchers.not;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.patch;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@WebMvcTest({SearchController.class, MatchController.class})
@Import({
        SecurityConfig.class,
        JwtService.class,
        JwtAuthenticationFilter.class,
        CustomUserDetailsService.class,
        RestAuthenticationEntryPoint.class,
        RestAccessDeniedHandler.class,
        GlobalExceptionHandler.class
})
class SearchMatchControllerSecurityTest {

    @Autowired
    private MockMvc mockMvc;
    @Autowired
    private JwtService jwtService;
    @Autowired
    private PasswordEncoder passwordEncoder;

    @MockBean
    private UserRepository userRepository;
    @MockBean
    private SearchService searchService;
    @MockBean
    private MatchingService matchingService;

    private String studentToken;
    private String facultyToken;
    private String adminToken;

    @BeforeEach
    void setUp() {
        when(userRepository.findByUsernameIgnoreCase("stud_s")).thenReturn(Optional.of(user(10L, "stud_s", Role.STUDENT)));
        when(userRepository.findByUsernameIgnoreCase("fac_s")).thenReturn(Optional.of(user(20L, "fac_s", Role.FACULTY)));
        when(userRepository.findByUsernameIgnoreCase("adm_s")).thenReturn(Optional.of(user(1L, "adm_s", Role.ADMIN)));

        studentToken = "Bearer " + jwtService.generateToken("stud_s", Role.STUDENT);
        facultyToken = "Bearer " + jwtService.generateToken("fac_s", Role.FACULTY);
        adminToken = "Bearer " + jwtService.generateToken("adm_s", Role.ADMIN);
    }

    private User user(Long id, String username, Role role) {
        User u = new User();
        u.setId(id);
        u.setUsername(username);
        u.setEmail(username + "@private.campus.edu");
        u.setPhone("9888888888");
        u.setFullName(role.name() + " Name");
        u.setRole(role);
        u.setActive(true);
        u.setPasswordHash(passwordEncoder.encode("StrongPass123"));
        return u;
    }

    @Test
    void endpointsRequireAuthentication() throws Exception {
        mockMvc.perform(get("/api/search")).andExpect(status().isUnauthorized());
        mockMvc.perform(get("/api/matches")).andExpect(status().isUnauthorized());
        mockMvc.perform(post("/api/matches/scan")).andExpect(status().isUnauthorized());
    }

    @Test
    void searchReturnsPageAndHidesSensitiveFields() throws Exception {
        SearchResultItemResponse item = new SearchResultItemResponse(
                "LOST", 1L, 1L, "Black Backpack", "BAG", "Laptop bag", "Black", "AT",
                null, ItemStatus.LOST, "Computer Lab", LocalDate.of(2026, 12, 10), "ACTIVE",
                10L, "Aarav Kumar", "aarav_k", null
        );
        when(searchService.search(eq("bag"), eq("ALL"), any(), any(), any(), any(), any(), eq(0), eq(12)))
                .thenReturn(new SearchPageResponse(List.of(item), 0, 12, 1, 1));

        mockMvc.perform(get("/api/search?q=bag")
                        .header(HttpHeaders.AUTHORIZATION, studentToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.totalElements").value(1))
                .andExpect(jsonPath("$.items[0].itemName").value("Black Backpack"))
                .andExpect(content().string(not(containsString("passwordHash"))))
                .andExpect(content().string(not(containsString("private.campus.edu"))))
                .andExpect(content().string(not(containsString("9888888888"))));
    }

    @Test
    void matchAdminEndpointsEnforceRbacAndReportTruncation() throws Exception {
        // STUDENT & FACULTY blocked from /scan and PATCH /status
        mockMvc.perform(post("/api/matches/scan").header(HttpHeaders.AUTHORIZATION, studentToken))
                .andExpect(status().isForbidden());
        mockMvc.perform(post("/api/matches/scan").header(HttpHeaders.AUTHORIZATION, facultyToken))
                .andExpect(status().isForbidden());
        mockMvc.perform(patch("/api/matches/1/status")
                        .header(HttpHeaders.AUTHORIZATION, studentToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"matchStatus\":\"CONFIRMED\"}"))
                .andExpect(status().isForbidden());

        // Non-owner blocked from refresh
        when(matchingService.refreshForLostReport(5L, "stud_s"))
                .thenThrow(new AccessDeniedException("You can only refresh matches for your own reports."));
        mockMvc.perform(post("/api/matches/lost/5/refresh").header(HttpHeaders.AUTHORIZATION, studentToken))
                .andExpect(status().isForbidden());

        // ADMIN allowed on /scan (includes truncated flag)
        when(matchingService.runFullScan("adm_s"))
                .thenReturn(new MatchScanSummaryResponse(10, 10, 100, 3, 1, 96, false));
        mockMvc.perform(post("/api/matches/scan").header(HttpHeaders.AUTHORIZATION, adminToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.createdCount").value(3))
                .andExpect(jsonPath("$.truncated").value(false));

        // ADMIN allowed on PATCH /status
        LostReportResponse lr = new LostReportResponse(
                1L, 1L, "Bag", "BAG", "desc", null, null, null, null, ItemStatus.LOST,
                "Lab", LocalDate.now(), LostReportStatus.ACTIVE, 10L, "A", "a", null, null);
        FoundReportResponse fr = new FoundReportResponse(
                1L, 2L, "Bag", "BAG", "desc", null, null, null, null, ItemStatus.FOUND,
                "Lab", LocalDate.now(), FoundReportStatus.ACTIVE, 20L, "B", "b", null, null);
        when(matchingService.updateMatchStatus(1L, "CONFIRMED", "adm_s"))
                .thenReturn(new ItemMatchResponse(1L, 100, "Exact", MatchStatus.CONFIRMED, lr, fr, null, null));

        mockMvc.perform(patch("/api/matches/1/status")
                        .header(HttpHeaders.AUTHORIZATION, adminToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"matchStatus\":\"CONFIRMED\"}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.matchStatus").value("CONFIRMED"));
    }

    @Test
    void rejectsInvalidMatchQueryParamsWith400() throws Exception {
        mockMvc.perform(get("/api/matches?minScore=150").header(HttpHeaders.AUTHORIZATION, studentToken))
                .andExpect(status().isBadRequest());
        mockMvc.perform(get("/api/matches?status=UNKNOWN").header(HttpHeaders.AUTHORIZATION, studentToken))
                .andExpect(status().isBadRequest());
    }
}
