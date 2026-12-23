package com.campus.lostfound.service;

import java.util.Optional;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.security.authentication.AuthenticationManager;
import org.springframework.security.authentication.BadCredentialsException;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.security.crypto.password.PasswordEncoder;

import com.campus.lostfound.dto.AuthResponse;
import com.campus.lostfound.dto.LoginRequest;
import com.campus.lostfound.dto.RegisterRequest;
import com.campus.lostfound.entity.Role;
import com.campus.lostfound.entity.User;
import com.campus.lostfound.exception.DuplicateResourceException;
import com.campus.lostfound.exception.InvalidRoleException;
import com.campus.lostfound.repository.UserRepository;
import com.campus.lostfound.security.JwtService;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class AuthServiceTest {

    @Mock
    private UserRepository userRepository;

    @Mock
    private AuthenticationManager authenticationManager;

    private PasswordEncoder passwordEncoder;
    private JwtService jwtService;
    private AuthService authService;

    @BeforeEach
    void setUp() {
        passwordEncoder = new BCryptPasswordEncoder();
        jwtService = new JwtService("TestOnlyJwtSecretKeyForUnitTestsMustBeAtLeast32BytesLong!", 3_600_000L);
        authService = new AuthService(userRepository, passwordEncoder, authenticationManager, jwtService);
    }

    private RegisterRequest buildRequest(String role) {
        RegisterRequest req = new RegisterRequest();
        req.setFullName("Test Student");
        req.setEmail("Test.Student@Campus.Edu");
        req.setPhone("9876543210");
        req.setDepartment("Computer Science");
        req.setAcademicYear(2);
        req.setUsername("test_student");
        req.setPassword("StrongPass123");
        req.setRole(role);
        return req;
    }

    @Test
    void registersStudentWithBcryptHashAndLowercaseEmail() {
        when(userRepository.existsByEmailIgnoreCase("test.student@campus.edu")).thenReturn(false);
        when(userRepository.existsByUsernameIgnoreCase("test_student")).thenReturn(false);
        when(userRepository.save(any(User.class))).thenAnswer(inv -> {
            User u = inv.getArgument(0);
            u.setId(101L);
            return u;
        });

        AuthResponse res = authService.register(buildRequest("STUDENT"));

        ArgumentCaptor<User> captor = ArgumentCaptor.forClass(User.class);
        verify(userRepository).save(captor.capture());
        User saved = captor.getValue();

        assertEquals("test.student@campus.edu", saved.getEmail());
        assertEquals(Role.STUDENT, saved.getRole());
        assertEquals(2, saved.getAcademicYear());
        assertNotEquals("StrongPass123", saved.getPasswordHash());
        assertTrue(passwordEncoder.matches("StrongPass123", saved.getPasswordHash()));
        assertNotNull(res.token());
        assertEquals("Bearer", res.tokenType());
        assertEquals(101L, res.user().userId());
    }

    @Test
    void registersFacultyWithNullAcademicYear() {
        when(userRepository.existsByEmailIgnoreCase("test.student@campus.edu")).thenReturn(false);
        when(userRepository.existsByUsernameIgnoreCase("test_student")).thenReturn(false);
        when(userRepository.save(any(User.class))).thenAnswer(inv -> {
            User u = inv.getArgument(0);
            u.setId(102L);
            return u;
        });

        AuthResponse res = authService.register(buildRequest("FACULTY"));
        assertEquals(Role.FACULTY, res.user().role());
        assertNull(res.user().academicYear());
    }

    @Test
    void rejectsAdminSelfRegistration() {
        assertThrows(InvalidRoleException.class, () -> authService.register(buildRequest("ADMIN")));
    }

    @Test
    void rejectsDuplicateEmail() {
        when(userRepository.existsByEmailIgnoreCase("test.student@campus.edu")).thenReturn(true);
        assertThrows(DuplicateResourceException.class, () -> authService.register(buildRequest("STUDENT")));
    }

    @Test
    void rejectsDuplicateUsername() {
        when(userRepository.existsByEmailIgnoreCase("test.student@campus.edu")).thenReturn(false);
        when(userRepository.existsByUsernameIgnoreCase("test_student")).thenReturn(true);
        assertThrows(DuplicateResourceException.class, () -> authService.register(buildRequest("STUDENT")));
    }

    @Test
    void loginReturnsJwtForValidCredentials() {
        User user = new User();
        user.setId(101L);
        user.setUsername("test_student");
        user.setEmail("test@campus.edu");
        user.setFullName("Test Student");
        user.setPhone("9876543210");
        user.setRole(Role.STUDENT);
        user.setActive(true);
        user.setPasswordHash(passwordEncoder.encode("StrongPass123"));

        when(authenticationManager.authenticate(any()))
                .thenReturn(new UsernamePasswordAuthenticationToken("test_student", null));
        when(userRepository.findByUsernameIgnoreCase("test_student")).thenReturn(Optional.of(user));

        LoginRequest req = new LoginRequest();
        req.setUsername("test_student");
        req.setPassword("StrongPass123");

        AuthResponse res = authService.login(req);
        assertEquals("test_student", jwtService.extractUsername(res.token()));
        assertEquals("STUDENT", jwtService.extractRole(res.token()));
    }

    @Test
    void loginRejectsInvalidPassword() {
        when(authenticationManager.authenticate(any()))
                .thenThrow(new BadCredentialsException("Bad credentials"));

        LoginRequest req = new LoginRequest();
        req.setUsername("test_student");
        req.setPassword("WrongPass");

        assertThrows(BadCredentialsException.class, () -> authService.login(req));
    }

    @Test
    void disabledSeedHashNeverMatchesBcrypt() {
        assertFalse(passwordEncoder.matches("anything", "!DISABLED_SEED_HASH_M4!"));
        assertFalse(passwordEncoder.matches("!DISABLED_SEED_HASH_M4!", "!DISABLED_SEED_HASH_M4!"));
    }
}
