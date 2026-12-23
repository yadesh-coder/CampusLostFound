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
import org.springframework.mock.web.MockMultipartFile;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.test.web.servlet.MockMvc;

import com.campus.lostfound.dto.LostReportResponse;
import com.campus.lostfound.entity.ItemStatus;
import com.campus.lostfound.entity.LostReportStatus;
import com.campus.lostfound.entity.Role;
import com.campus.lostfound.entity.User;
import com.campus.lostfound.exception.ConflictException;
import com.campus.lostfound.exception.FileTooLargeException;
import com.campus.lostfound.exception.GlobalExceptionHandler;
import com.campus.lostfound.exception.ResourceNotFoundException;
import com.campus.lostfound.repository.UserRepository;
import com.campus.lostfound.security.CustomUserDetailsService;
import com.campus.lostfound.security.JwtAuthenticationFilter;
import com.campus.lostfound.security.JwtService;
import com.campus.lostfound.security.RestAccessDeniedHandler;
import com.campus.lostfound.security.RestAuthenticationEntryPoint;
import com.campus.lostfound.security.SecurityConfig;
import com.campus.lostfound.service.FileStorageService;
import com.campus.lostfound.service.FoundReportService;
import com.campus.lostfound.service.LostReportService;

import static org.hamcrest.Matchers.containsString;
import static org.hamcrest.Matchers.not;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.multipart;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.patch;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@WebMvcTest({LostReportController.class, FoundReportController.class, FileController.class})
@Import({
        SecurityConfig.class,
        JwtService.class,
        JwtAuthenticationFilter.class,
        CustomUserDetailsService.class,
        RestAuthenticationEntryPoint.class,
        RestAccessDeniedHandler.class,
        GlobalExceptionHandler.class
})
class ReportControllerSecurityTest {

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private JwtService jwtService;

    @Autowired
    private PasswordEncoder passwordEncoder;

    @MockBean
    private UserRepository userRepository;
    @MockBean
    private LostReportService lostReportService;
    @MockBean
    private FoundReportService foundReportService;
    @MockBean
    private FileStorageService fileStorageService;

    private String studentToken;
    private String adminToken;
    private LostReportResponse sampleLost;

    @BeforeEach
    void setUp() {
        User student = makeUser(10L, "stud_r", Role.STUDENT);
        User admin = makeUser(1L, "adm_r", Role.ADMIN);
        when(userRepository.findByUsernameIgnoreCase("stud_r")).thenReturn(Optional.of(student));
        when(userRepository.findByUsernameIgnoreCase("adm_r")).thenReturn(Optional.of(admin));

        studentToken = "Bearer " + jwtService.generateToken("stud_r", Role.STUDENT);
        adminToken = "Bearer " + jwtService.generateToken("adm_r", Role.ADMIN);

        sampleLost = new LostReportResponse(
                5L, 10L, "Silver Watch", "ACCESSORIES", "Casio digital watch",
                "Silver", "Casio", "Scratched clasp", null, ItemStatus.LOST,
                "Canteen", LocalDate.now().minusDays(1), LostReportStatus.ACTIVE,
                10L, "Student Name", "stud_r", null, null
        );
    }

    private User makeUser(Long id, String username, Role role) {
        User u = new User();
        u.setId(id);
        u.setUsername(username);
        u.setEmail(username + "@private.campus.edu");
        u.setPhone("9999999999");
        u.setFullName(role.name() + " Name");
        u.setRole(role);
        u.setActive(true);
        u.setPasswordHash(passwordEncoder.encode("StrongPass123"));
        return u;
    }

    @Test
    void endpointsRequireAuthentication() throws Exception {
        mockMvc.perform(get("/api/lost-reports")).andExpect(status().isUnauthorized());
        mockMvc.perform(get("/api/found-reports")).andExpect(status().isUnauthorized());
    }

    @Test
    void createListAndHideSensitiveReporterInfo() throws Exception {
        when(lostReportService.create(any(), eq("stud_r"))).thenReturn(sampleLost);
        when(lostReportService.findAll()).thenReturn(List.of(sampleLost));

        String body = """
                {
                  "itemName": "Silver Watch",
                  "category": "ACCESSORIES",
                  "description": "Casio digital watch",
                  "lostLocation": "Canteen",
                  "lostDate": "%s"
                }
                """.formatted(LocalDate.now().minusDays(1));

        mockMvc.perform(post("/api/lost-reports")
                        .header(HttpHeaders.AUTHORIZATION, studentToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(body))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.lostId").value(5))
                .andExpect(content().string(not(containsString("passwordHash"))))
                .andExpect(content().string(not(containsString("private.campus.edu"))))
                .andExpect(content().string(not(containsString("9999999999"))));

        mockMvc.perform(get("/api/lost-reports")
                        .header(HttpHeaders.AUTHORIZATION, studentToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[0].itemName").value("Silver Watch"));
    }

    @Test
    void validationRejectsFutureDateWith400() throws Exception {
        String body = """
                {
                  "itemName": "Watch",
                  "category": "ACCESSORIES",
                  "description": "Silver watch",
                  "lostLocation": "Canteen",
                  "lostDate": "%s"
                }
                """.formatted(LocalDate.now().plusDays(3));

        mockMvc.perform(post("/api/lost-reports")
                        .header(HttpHeaders.AUTHORIZATION, studentToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(body))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.fieldErrors.lostDate").exists());
    }

    @Test
    void consistentJsonErrorsFor403_404_409_413() throws Exception {
        // 403 on ADMIN-only status patch by STUDENT
        mockMvc.perform(patch("/api/lost-reports/5/status")
                        .header(HttpHeaders.AUTHORIZATION, studentToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"reportStatus\":\"CLOSED\"}"))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.status").value(403));

        // 403 on non-owner edit
        when(lostReportService.update(eq(9L), any(), eq("stud_r")))
                .thenThrow(new AccessDeniedException("You can only modify your own reports."));
        mockMvc.perform(put("/api/lost-reports/9")
                        .header(HttpHeaders.AUTHORIZATION, studentToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "itemName": "Watch",
                                  "category": "ACCESSORIES",
                                  "description": "Silver watch",
                                  "lostLocation": "Canteen",
                                  "lostDate": "%s"
                                }
                                """.formatted(LocalDate.now())))
                .andExpect(status().isForbidden());

        // 404
        when(lostReportService.findById(999L)).thenThrow(new ResourceNotFoundException("Lost report not found."));
        mockMvc.perform(get("/api/lost-reports/999")
                        .header(HttpHeaders.AUTHORIZATION, studentToken))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.status").value(404));

        // 409
        doThrow(new ConflictException("Referenced by claims")).when(lostReportService).delete(5L, "adm_r");
        mockMvc.perform(delete("/api/lost-reports/5")
                        .header(HttpHeaders.AUTHORIZATION, adminToken))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.status").value(409));

        // 413
        MockMultipartFile big = new MockMultipartFile("file", "big.png", "image/png", new byte[]{1, 2, 3});
        when(lostReportService.uploadImage(eq(5L), any(), eq("stud_r")))
                .thenThrow(new FileTooLargeException("Image file must not exceed 5 MB."));
        mockMvc.perform(multipart("/api/lost-reports/5/image")
                        .file(big)
                        .header(HttpHeaders.AUTHORIZATION, studentToken))
                .andExpect(status().isPayloadTooLarge())
                .andExpect(jsonPath("$.status").value(413));
    }
}
