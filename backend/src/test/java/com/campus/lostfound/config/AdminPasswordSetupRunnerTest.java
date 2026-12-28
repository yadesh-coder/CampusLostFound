package com.campus.lostfound.config;

import java.util.Optional;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.security.crypto.password.PasswordEncoder;

import com.campus.lostfound.entity.Role;
import com.campus.lostfound.entity.User;
import com.campus.lostfound.repository.UserRepository;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class AdminPasswordSetupRunnerTest {

    @Mock
    private UserRepository userRepository;

    private PasswordEncoder passwordEncoder;

    @BeforeEach
    void setUp() {
        passwordEncoder = new BCryptPasswordEncoder();
    }

    @Test
    void updatesExistingAdminWithBcryptHashCommitsAndVerifies() {
        User admin = new User();
        admin.setId(1L);
        admin.setUsername("campus_admin");
        admin.setRole(Role.ADMIN);
        admin.setActive(false);
        admin.setPasswordHash("!DISABLED_SEED_HASH_M4!");

        when(userRepository.findByUsernameIgnoreCase("campus_admin")).thenReturn(Optional.of(admin));
        when(userRepository.saveAndFlush(any(User.class))).thenAnswer(inv -> inv.getArgument(0));

        AdminPasswordSetupRunner runner = new AdminPasswordSetupRunner(
                userRepository, passwordEncoder, null, "campus_admin", "StrongAdminPass2026");

        runner.run(null);

        assertTrue(runner.isSetupCompleted());
        assertEquals(Role.ADMIN, admin.getRole());
        assertTrue(admin.isActive());
        assertNotEquals("StrongAdminPass2026", admin.getPasswordHash());
        assertTrue(admin.getPasswordHash().startsWith("$2a$"));
        assertTrue(passwordEncoder.matches("StrongAdminPass2026", admin.getPasswordHash()));
        verify(userRepository).saveAndFlush(admin);
    }

    @Test
    void refusesToModifyNonAdminUser() {
        User student = new User();
        student.setId(2L);
        student.setUsername("aarav_k");
        student.setRole(Role.STUDENT);
        student.setActive(true);
        student.setPasswordHash("!DISABLED_SEED_HASH_M4!");

        when(userRepository.findByUsernameIgnoreCase("aarav_k")).thenReturn(Optional.of(student));

        AdminPasswordSetupRunner runner = new AdminPasswordSetupRunner(
                userRepository, passwordEncoder, null, "aarav_k", "StrongAdminPass2026");

        assertThrows(IllegalStateException.class, () -> runner.run(null));
        assertFalse(runner.isSetupCompleted());
        verify(userRepository, never()).saveAndFlush(any());
    }

    @Test
    void refusesShortPassword() {
        AdminPasswordSetupRunner runner = new AdminPasswordSetupRunner(
                userRepository, passwordEncoder, null, "campus_admin", "short");

        assertThrows(IllegalArgumentException.class, () -> runner.run(null));
        assertFalse(runner.isSetupCompleted());
        verify(userRepository, never()).saveAndFlush(any());
    }

    @Test
    void refusesMissingTargetUser() {
        when(userRepository.findByUsernameIgnoreCase("unknown_admin")).thenReturn(Optional.empty());

        AdminPasswordSetupRunner runner = new AdminPasswordSetupRunner(
                userRepository, passwordEncoder, null, "unknown_admin", "StrongAdminPass2026");

        assertThrows(IllegalStateException.class, () -> runner.run(null));
        assertFalse(runner.isSetupCompleted());
        verify(userRepository, never()).saveAndFlush(any());
    }
}
