package com.campus.lostfound.controller;

import java.time.LocalDate;
import java.time.LocalDateTime;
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

import com.campus.lostfound.dto.ClaimCreateRequest;
import com.campus.lostfound.dto.ClaimResponse;
import com.campus.lostfound.dto.ClaimResponse.UserSummary;
import com.campus.lostfound.dto.ClaimReviewRequest;
import com.campus.lostfound.dto.FoundReportResponse;
import com.campus.lostfound.dto.LostReportResponse;
import com.campus.lostfound.entity.ClaimStatus;
import com.campus.lostfound.entity.FoundReportStatus;
import com.campus.lostfound.entity.ItemStatus;
import com.campus.lostfound.entity.LostReportStatus;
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
import com.campus.lostfound.service.ClaimService;

import static org.hamcrest.Matchers.containsString;
import static org.hamcrest.Matchers.not;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.doNothing;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.patch;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@WebMvcTest(ClaimController.class)
@Import({
        SecurityConfig.class,
        JwtService.class,
        JwtAuthenticationFilter.class,
        CustomUserDetailsService.class,
        RestAuthenticationEntryPoint.class,
        RestAccessDeniedHandler.class,
        GlobalExceptionHandler.class
})
class ClaimControllerSecurityTest {

    @Autowired
    private MockMvc mockMvc;
    @Autowired
    private JwtService jwtService;
    @Autowired
    private PasswordEncoder passwordEncoder;

    @MockBean
    private UserRepository userRepository;
    @MockBean
    private ClaimService claimService;

    private String studentToken;
    private String otherStudentToken;
    private String facultyToken;
    private String adminToken;

    @BeforeEach
    void setUp() {
        when(userRepository.findByUsernameIgnoreCase("stud_c")).thenReturn(Optional.of(user(10L, "stud_c", Role.STUDENT)));
        when(userRepository.findByUsernameIgnoreCase("other_c")).thenReturn(Optional.of(user(11L, "other_c", Role.STUDENT)));
        when(userRepository.findByUsernameIgnoreCase("fac_c")).thenReturn(Optional.of(user(20L, "fac_c", Role.FACULTY)));
        when(userRepository.findByUsernameIgnoreCase("adm_c")).thenReturn(Optional.of(user(1L, "adm_c", Role.ADMIN)));

        studentToken = "Bearer " + jwtService.generateToken("stud_c", Role.STUDENT);
        otherStudentToken = "Bearer " + jwtService.generateToken("other_c", Role.STUDENT);
        facultyToken = "Bearer " + jwtService.generateToken("fac_c", Role.FACULTY);
        adminToken = "Bearer " + jwtService.generateToken("adm_c", Role.ADMIN);
    }

    private User user(Long id, String username, Role role) {
        User u = new User();
        u.setId(id);
        u.setUsername(username);
        u.setEmail(username + "@private.campus.edu");
        u.setPhone("9777777777");
        u.setFullName(role.name() + " User");
        u.setRole(role);
        u.setActive(true);
        u.setPasswordHash(passwordEncoder.encode("StrongPass123"));
        return u;
    }

    private ClaimResponse sampleClaim(Long id, ClaimStatus status, UserSummary reviewer, String reviewNote,
                                      FoundReportStatus foundStatus, ItemStatus foundItemStatus) {
        FoundReportResponse fr = new FoundReportResponse(
                1L, 100L, "Black Backpack", "BAG", "Found in lab", "Black", "HP", null, null,
                foundItemStatus, "Computer Lab", LocalDate.of(2026, 12, 11), foundStatus,
                20L, "FACULTY User", "fac_c", null, null);
        LostReportResponse lr = new LostReportResponse(
                2L, 200L, "Black Backpack", "BAG", "Lost in lab", "Black", "HP", null, null,
                status == ClaimStatus.APPROVED ? ItemStatus.RETURNED : ItemStatus.LOST,
                "Computer Lab", LocalDate.of(2026, 12, 10),
                status == ClaimStatus.APPROVED ? LostReportStatus.RESOLVED : LostReportStatus.ACTIVE,
                10L, "STUDENT User", "stud_c", null, null);

        return new ClaimResponse(
                id,
                status,
                "Blue keychain on front zipper pocket.",
                reviewNote,
                reviewer != null ? LocalDateTime.of(2026, 12, 15, 10, 0) : null,
                LocalDateTime.of(2026, 12, 14, 9, 0),
                LocalDateTime.of(2026, 12, 14, 9, 0),
                new UserSummary(10L, "STUDENT User", "stud_c"),
                reviewer,
                fr,
                lr
        );
    }

    @Test
    void allClaimEndpointsRequireAuthentication() throws Exception {
        mockMvc.perform(post("/api/claims")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"foundId\":1,\"claimDescription\":\"Valid ownership details text\"}"))
                .andExpect(status().isUnauthorized());
        mockMvc.perform(get("/api/claims")).andExpect(status().isUnauthorized());
        mockMvc.perform(get("/api/claims/mine")).andExpect(status().isUnauthorized());
        mockMvc.perform(get("/api/claims/1")).andExpect(status().isUnauthorized());
        mockMvc.perform(get("/api/claims/found/1")).andExpect(status().isUnauthorized());
        mockMvc.perform(patch("/api/claims/1/review")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"decision\":\"APPROVED\"}"))
                .andExpect(status().isUnauthorized());
        mockMvc.perform(delete("/api/claims/1")).andExpect(status().isUnauthorized());
    }

    @Test
    void studentSubmitsValidClaimAndResponseHidesPrivateFields() throws Exception {
        ClaimResponse created = sampleClaim(5L, ClaimStatus.PENDING, null, null,
                FoundReportStatus.ACTIVE, ItemStatus.FOUND);
        when(claimService.submitClaim(any(ClaimCreateRequest.class), eq("stud_c"))).thenReturn(created);

        // Even if payload contains spoofed fields like claimantId, server uses JWT username ("stud_c").
        mockMvc.perform(post("/api/claims")
                        .header(HttpHeaders.AUTHORIZATION, studentToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"foundId\":1,\"lostId\":2,\"claimDescription\":\"Blue keychain on front zipper pocket.\",\"claimantId\":999}"))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.claimId").value(5))
                .andExpect(jsonPath("$.status").value("PENDING"))
                .andExpect(jsonPath("$.claimant.username").value("stud_c"))
                .andExpect(content().string(not(containsString("passwordHash"))))
                .andExpect(content().string(not(containsString("private.campus.edu"))))
                .andExpect(content().string(not(containsString("9777777777"))));

        verify(claimService).submitClaim(any(ClaimCreateRequest.class), eq("stud_c"));
    }

    @Test
    void rejectsInvalidClaimSubmissionAndReviewValidation() throws Exception {
        mockMvc.perform(post("/api/claims")
                        .header(HttpHeaders.AUTHORIZATION, studentToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"claimDescription\":\"short\"}"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.fieldErrors.foundId").exists())
                .andExpect(jsonPath("$.fieldErrors.claimDescription").exists());

        mockMvc.perform(patch("/api/claims/1/review")
                        .header(HttpHeaders.AUTHORIZATION, adminToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"decision\":\"\"}"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.fieldErrors.decision").exists());

        mockMvc.perform(get("/api/claims?status=INVALID")
                        .header(HttpHeaders.AUTHORIZATION, adminToken))
                .andExpect(status().isBadRequest());
    }

    @Test
    void selfClaimAndDuplicatePendingClaimReturnConflict409() throws Exception {
        when(claimService.submitClaim(any(ClaimCreateRequest.class), eq("stud_c")))
                .thenThrow(new ConflictException("You cannot submit a claim for a found report you created."));
        mockMvc.perform(post("/api/claims")
                        .header(HttpHeaders.AUTHORIZATION, studentToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"foundId\":1,\"claimDescription\":\"Valid ownership details for self claim\"}"))
                .andExpect(status().isConflict());

        when(claimService.submitClaim(any(ClaimCreateRequest.class), eq("stud_c")))
                .thenThrow(new ConflictException("You already have a pending claim for this found report."));
        mockMvc.perform(post("/api/claims")
                        .header(HttpHeaders.AUTHORIZATION, studentToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"foundId\":1,\"claimDescription\":\"Valid ownership details for duplicate claim\"}"))
                .andExpect(status().isConflict());
    }

    @Test
    void studentAndFacultyBlockedFromAdminClaimEndpoints() throws Exception {
        for (String token : List.of(studentToken, facultyToken)) {
            mockMvc.perform(get("/api/claims").header(HttpHeaders.AUTHORIZATION, token))
                    .andExpect(status().isForbidden());
            mockMvc.perform(get("/api/claims/found/1").header(HttpHeaders.AUTHORIZATION, token))
                    .andExpect(status().isForbidden());
            mockMvc.perform(patch("/api/claims/1/review")
                            .header(HttpHeaders.AUTHORIZATION, token)
                            .contentType(MediaType.APPLICATION_JSON)
                            .content("{\"decision\":\"APPROVED\"}"))
                    .andExpect(status().isForbidden());
        }
    }

    @Test
    void viewingAndWithdrawalEnforceOwnerAndPendingRules() throws Exception {
        ClaimResponse pending = sampleClaim(5L, ClaimStatus.PENDING, null, null,
                FoundReportStatus.ACTIVE, ItemStatus.FOUND);
        when(claimService.listMyClaims("stud_c")).thenReturn(List.of(pending));
        when(claimService.getClaimById(5L, "stud_c")).thenReturn(pending);
        when(claimService.getClaimById(5L, "adm_c")).thenReturn(pending);
        when(claimService.getClaimById(5L, "other_c"))
                .thenThrow(new AccessDeniedException("You do not have permission to view this claim."));
        when(claimService.getClaimById(999L, "stud_c"))
                .thenThrow(new ResourceNotFoundException("Claim not found."));

        mockMvc.perform(get("/api/claims/mine").header(HttpHeaders.AUTHORIZATION, studentToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[0].claimId").value(5));

        mockMvc.perform(get("/api/claims/5").header(HttpHeaders.AUTHORIZATION, studentToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.claimId").value(5));

        mockMvc.perform(get("/api/claims/5").header(HttpHeaders.AUTHORIZATION, adminToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.claimId").value(5));

        mockMvc.perform(get("/api/claims/5").header(HttpHeaders.AUTHORIZATION, otherStudentToken))
                .andExpect(status().isForbidden());

        mockMvc.perform(get("/api/claims/999").header(HttpHeaders.AUTHORIZATION, studentToken))
                .andExpect(status().isNotFound());

        // Withdraw allowed for owner PENDING -> 204
        doNothing().when(claimService).withdrawClaim(5L, "stud_c");
        mockMvc.perform(delete("/api/claims/5").header(HttpHeaders.AUTHORIZATION, studentToken))
                .andExpect(status().isNoContent());

        // Withdraw denied for non-owner -> 403
        doThrow(new AccessDeniedException("You can only withdraw your own claims."))
                .when(claimService).withdrawClaim(5L, "other_c");
        mockMvc.perform(delete("/api/claims/5").header(HttpHeaders.AUTHORIZATION, otherStudentToken))
                .andExpect(status().isForbidden());

        // Withdraw denied for finalized claim -> 409
        doThrow(new ConflictException("Only pending claims can be withdrawn."))
                .when(claimService).withdrawClaim(6L, "stud_c");
        mockMvc.perform(delete("/api/claims/6").header(HttpHeaders.AUTHORIZATION, studentToken))
                .andExpect(status().isConflict());
    }

    @Test
    void adminListsApprovesRejectsHandlesCompetingAndBlocksSelfReview() throws Exception {
        UserSummary reviewer = new UserSummary(1L, "ADMIN User", "adm_c");
        ClaimResponse approved = sampleClaim(10L, ClaimStatus.APPROVED, reviewer, "Serial verified",
                FoundReportStatus.CLAIMED, ItemStatus.CLAIMED);
        ClaimResponse rejectedCompeting = sampleClaim(11L, ClaimStatus.REJECTED, reviewer,
                ClaimService.COMPETING_CLAIM_REJECTION_NOTE, FoundReportStatus.CLAIMED, ItemStatus.CLAIMED);

        when(claimService.listAllClaims(ClaimStatus.PENDING, "adm_c")).thenReturn(List.of(approved));
        when(claimService.listClaimsForFoundReport(1L, "adm_c")).thenReturn(List.of(approved, rejectedCompeting));

        mockMvc.perform(get("/api/claims?status=PENDING").header(HttpHeaders.AUTHORIZATION, adminToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[0].claimId").value(10))
                .andExpect(content().string(not(containsString("private.campus.edu"))))
                .andExpect(content().string(not(containsString("9777777777"))))
                .andExpect(content().string(not(containsString("passwordHash"))));

        mockMvc.perform(get("/api/claims/found/1").header(HttpHeaders.AUTHORIZATION, adminToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[0].status").value("APPROVED"))
                .andExpect(jsonPath("$[1].status").value("REJECTED"))
                .andExpect(jsonPath("$[1].reviewNote").value(ClaimService.COMPETING_CLAIM_REJECTION_NOTE))
                .andExpect(content().string(not(containsString("private.campus.edu"))))
                .andExpect(content().string(not(containsString("9777777777"))));

        when(claimService.reviewClaim(eq(10L), any(ClaimReviewRequest.class), eq("adm_c"))).thenReturn(approved);
        mockMvc.perform(patch("/api/claims/10/review")
                        .header(HttpHeaders.AUTHORIZATION, adminToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"decision\":\"APPROVED\",\"reviewNote\":\"Serial verified\"}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("APPROVED"))
                .andExpect(jsonPath("$.reviewedBy.username").value("adm_c"))
                .andExpect(jsonPath("$.foundReport.reportStatus").value("CLAIMED"))
                .andExpect(jsonPath("$.lostReport.reportStatus").value("RESOLVED"))
                .andExpect(content().string(not(containsString("private.campus.edu"))))
                .andExpect(content().string(not(containsString("9777777777"))))
                .andExpect(content().string(not(containsString("passwordHash"))));

        // Admin self-review blocked -> 403
        when(claimService.reviewClaim(eq(15L), any(ClaimReviewRequest.class), eq("adm_c")))
                .thenThrow(new AccessDeniedException("Administrators cannot review their own claims."));
        mockMvc.perform(patch("/api/claims/15/review")
                        .header(HttpHeaders.AUTHORIZATION, adminToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"decision\":\"APPROVED\"}"))
                .andExpect(status().isForbidden());

        // Re-reviewing finalized claim -> 409
        when(claimService.reviewClaim(eq(11L), any(ClaimReviewRequest.class), eq("adm_c")))
                .thenThrow(new ConflictException("Only pending claims can be reviewed."));
        mockMvc.perform(patch("/api/claims/11/review")
                        .header(HttpHeaders.AUTHORIZATION, adminToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"decision\":\"REJECTED\"}"))
                .andExpect(status().isConflict());
    }
}
