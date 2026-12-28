package com.campus.lostfound.controller;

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
import com.campus.lostfound.service.AuthService;

import static org.hamcrest.Matchers.containsString;
import static org.hamcrest.Matchers.not;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@WebMvcTest({AuthController.class, HealthController.class})
@Import({
        SecurityConfig.class,
        JwtService.class,
        JwtAuthenticationFilter.class,
        CustomUserDetailsService.class,
        RestAuthenticationEntryPoint.class,
        RestAccessDeniedHandler.class,
        GlobalExceptionHandler.class,
        AuthService.class
})
class AuthSecurityIntegrationTest {

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private JwtService jwtService;

    @Autowired
    private PasswordEncoder passwordEncoder;

    @MockBean
    private UserRepository userRepository;

    private User student;
    private User faculty;
    private User admin;

    @BeforeEach
    void setUp() {
        student = makeUser(1L, "stud_one", "stud@campus.edu", Role.STUDENT, "PassWord123");
        faculty = makeUser(2L, "fac_one", "fac@campus.edu", Role.FACULTY, "PassWord123");
        admin = makeUser(3L, "adm_one", "adm@campus.edu", Role.ADMIN, "PassWord123");
    }

    private User makeUser(Long id, String username, String email, Role role, String rawPassword) {
        User u = new User();
        u.setId(id);
        u.setUsername(username);
        u.setEmail(email);
        u.setFullName(role.name() + " User");
        u.setPhone("9876543210");
        u.setDepartment("CS");
        u.setAcademicYear(role == Role.STUDENT ? 2 : null);
        u.setRole(role);
        u.setActive(true);
        u.setPasswordHash(passwordEncoder.encode(rawPassword));
        return u;
    }

    @Test
    void healthEndpointIsPublic() throws Exception {
        mockMvc.perform(get("/api/health"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("UP"));
    }

    @Test
    void registerSucceedsAndNeverExposesPasswordHash() throws Exception {
        when(userRepository.existsByEmailIgnoreCase("new@campus.edu")).thenReturn(false);
        when(userRepository.existsByUsernameIgnoreCase("new_user")).thenReturn(false);
        when(userRepository.save(any(User.class))).thenAnswer(inv -> {
            User u = inv.getArgument(0);
            u.setId(50L);
            return u;
        });

        String body = """
                {
                  "fullName": "New Student",
                  "email": "new@campus.edu",
                  "phone": "9876543210",
                  "department": "CSE",
                  "academicYear": 3,
                  "username": "new_user",
                  "password": "StrongPassword123",
                  "role": "STUDENT"
                }
                """;

        mockMvc.perform(post("/api/auth/register")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(body))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.tokenType").value("Bearer"))
                .andExpect(jsonPath("$.user.username").value("new_user"))
                .andExpect(jsonPath("$.user.role").value("STUDENT"))
                .andExpect(content().string(not(containsString("passwordHash"))))
                .andExpect(content().string(not(containsString("StrongPassword123"))));
    }

    @Test
    void registerRejectsAdminSelfRegistration() throws Exception {
        String body = """
                {
                  "fullName": "Sneaky Admin",
                  "email": "admin2@campus.edu",
                  "phone": "9876543210",
                  "username": "sneaky_admin",
                  "password": "StrongPassword123",
                  "role": "ADMIN"
                }
                """;

        mockMvc.perform(post("/api/auth/register")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(body))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.message").value(containsString("ADMIN")));
    }

    @Test
    void registerRejectsDuplicateEmailAndUsernameWith409() throws Exception {
        when(userRepository.existsByEmailIgnoreCase("stud@campus.edu")).thenReturn(true);

        String body = """
                {
                  "fullName": "Dup User",
                  "email": "stud@campus.edu",
                  "phone": "9876543210",
                  "username": "dup_user",
                  "password": "StrongPassword123",
                  "role": "STUDENT"
                }
                """;

        mockMvc.perform(post("/api/auth/register")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(body))
                .andExpect(status().isConflict());
    }

    @Test
    void loginSuccessAndInvalidPasswordRejected() throws Exception {
        when(userRepository.findByUsernameIgnoreCase("stud_one")).thenReturn(Optional.of(student));

        mockMvc.perform(post("/api/auth/login")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"username\":\"stud_one\",\"password\":\"PassWord123\"}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.token").isNotEmpty())
                .andExpect(jsonPath("$.user.role").value("STUDENT"))
                .andExpect(content().string(not(containsString("passwordHash"))));

        mockMvc.perform(post("/api/auth/login")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"username\":\"stud_one\",\"password\":\"WrongPass999\"}"))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.status").value(401));
    }

    @Test
    void meEndpointEnforcesValidJwt() throws Exception {
        when(userRepository.findByUsernameIgnoreCase("stud_one")).thenReturn(Optional.of(student));

        // No token
        mockMvc.perform(get("/api/auth/me"))
                .andExpect(status().isUnauthorized());

        // Expired token
        String expired = jwtService.generateToken("stud_one", Role.STUDENT, -5_000L);
        mockMvc.perform(get("/api/auth/me")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + expired))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.message").value(containsString("expired")));

        // Invalid token
        mockMvc.perform(get("/api/auth/me")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer not.a.real.jwt"))
                .andExpect(status().isUnauthorized());

        // Valid token
        String valid = jwtService.generateToken("stud_one", Role.STUDENT);
        mockMvc.perform(get("/api/auth/me")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + valid))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.username").value("stud_one"))
                .andExpect(jsonPath("$.role").value("STUDENT"))
                .andExpect(content().string(not(containsString("passwordHash"))));
    }

    @Test
    void logoutRequiresAuthentication() throws Exception {
        when(userRepository.findByUsernameIgnoreCase("stud_one")).thenReturn(Optional.of(student));
        String valid = jwtService.generateToken("stud_one", Role.STUDENT);

        mockMvc.perform(post("/api/auth/logout"))
                .andExpect(status().isUnauthorized());

        mockMvc.perform(post("/api/auth/logout")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + valid))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.message").isNotEmpty());
    }

    @Test
    void roleBasedAuthorizationMatrixAcrossAllThreeRoles() throws Exception {
        when(userRepository.findByUsernameIgnoreCase("stud_one")).thenReturn(Optional.of(student));
        when(userRepository.findByUsernameIgnoreCase("fac_one")).thenReturn(Optional.of(faculty));
        when(userRepository.findByUsernameIgnoreCase("adm_one")).thenReturn(Optional.of(admin));

        String studentToken = "Bearer " + jwtService.generateToken("stud_one", Role.STUDENT);
        String facultyToken = "Bearer " + jwtService.generateToken("fac_one", Role.FACULTY);
        String adminToken = "Bearer " + jwtService.generateToken("adm_one", Role.ADMIN);

        // STUDENT
        mockMvc.perform(get("/api/auth/access/faculty").header(HttpHeaders.AUTHORIZATION, studentToken))
                .andExpect(status().isForbidden());
        mockMvc.perform(get("/api/auth/access/admin").header(HttpHeaders.AUTHORIZATION, studentToken))
                .andExpect(status().isForbidden());

        // FACULTY
        mockMvc.perform(get("/api/auth/access/faculty").header(HttpHeaders.AUTHORIZATION, facultyToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.access").value("GRANTED"));
        mockMvc.perform(get("/api/auth/access/admin").header(HttpHeaders.AUTHORIZATION, facultyToken))
                .andExpect(status().isForbidden());

        // ADMIN
        mockMvc.perform(get("/api/auth/access/faculty").header(HttpHeaders.AUTHORIZATION, adminToken))
                .andExpect(status().isOk());
        mockMvc.perform(get("/api/auth/access/admin").header(HttpHeaders.AUTHORIZATION, adminToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.area").value("ADMIN"));
    }
}
