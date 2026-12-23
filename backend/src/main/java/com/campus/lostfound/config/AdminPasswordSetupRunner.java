package com.campus.lostfound.config;

import java.io.Console;
import java.nio.charset.StandardCharsets;
import java.util.Arrays;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.boot.SpringApplication;
import org.springframework.boot.context.event.ApplicationReadyEvent;
import org.springframework.context.ConfigurableApplicationContext;
import org.springframework.context.annotation.Profile;
import org.springframework.context.event.EventListener;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Component;

import com.campus.lostfound.entity.Role;
import com.campus.lostfound.entity.User;
import com.campus.lostfound.repository.UserRepository;

/**
 * One-time administrative password setup/reset runner.
 * Activated ONLY when running with profile "admin-setup".
 * Never runs during normal application startup.
 */
@Component
@Profile("admin-setup")
public class AdminPasswordSetupRunner implements ApplicationRunner {

    private static final Logger log = LoggerFactory.getLogger(AdminPasswordSetupRunner.class);

    private final UserRepository userRepository;
    private final PasswordEncoder passwordEncoder;
    private final ConfigurableApplicationContext context;
    private final String targetUsername;
    private final String envPassword;

    private volatile boolean setupCompleted = false;

    public AdminPasswordSetupRunner(
            UserRepository userRepository,
            PasswordEncoder passwordEncoder,
            ConfigurableApplicationContext context,
            @Value("${app.admin-setup.username:}") String targetUsername,
            @Value("${ADMIN_NEW_PASSWORD:}") String envPassword) {
        this.userRepository = userRepository;
        this.passwordEncoder = passwordEncoder;
        this.context = context;
        this.targetUsername = targetUsername;
        this.envPassword = envPassword;
    }

    @Override
    public void run(ApplicationArguments args) {
        char[] rawChars = null;
        try {
            if (targetUsername == null || targetUsername.isBlank()) {
                throw new IllegalArgumentException(
                        "ADMIN_SETUP_USERNAME (app.admin-setup.username) must be provided.");
            }

            rawChars = readPasswordSecurely();
            String rawPassword = new String(rawChars);

            int byteLength = rawPassword.getBytes(StandardCharsets.UTF_8).length;
            if (rawPassword.length() < 8 || byteLength > 72) {
                throw new IllegalArgumentException("Admin password must be between 8 and 72 bytes.");
            }

            String lookup = targetUsername.trim();
            User user = userRepository.findByUsernameIgnoreCase(lookup)
                    .orElseThrow(() -> new IllegalStateException(
                            "Target ADMIN user not found: " + lookup));

            if (user.getRole() != Role.ADMIN) {
                throw new IllegalStateException(
                        "Refusing to modify non-ADMIN account (role=" + user.getRole() + ").");
            }

            String hash = passwordEncoder.encode(rawPassword);
            if (!passwordEncoder.matches(rawPassword, hash)) {
                throw new IllegalStateException("BCrypt verification failed immediately after hashing.");
            }

            user.setPasswordHash(hash);
            user.setRole(Role.ADMIN);
            user.setActive(true);
            // Commit immediately in repository transaction before shutting down context.
            userRepository.saveAndFlush(user);

            // Re-read committed row from database to prove persistence succeeded.
            User persisted = userRepository.findByUsernameIgnoreCase(lookup)
                    .orElseThrow(() -> new IllegalStateException(
                            "Unable to re-read ADMIN account after commit: " + lookup));
            if (persisted.getRole() != Role.ADMIN
                    || !persisted.isActive()
                    || !passwordEncoder.matches(rawPassword, persisted.getPasswordHash())) {
                throw new IllegalStateException("Post-commit verification failed for ADMIN account: " + lookup);
            }

            setupCompleted = true;
            log.info("ADMIN_PASSWORD_SETUP=SUCCESS username={} role={} active={}",
                    persisted.getUsername(), persisted.getRole(), persisted.isActive());
        } finally {
            if (rawChars != null) {
                Arrays.fill(rawChars, '\0');
            }
        }
    }

    /**
     * Shut down cleanly AFTER startup and ApplicationRunner transaction commit complete.
     */
    @EventListener(ApplicationReadyEvent.class)
    public void shutdownAfterCommit() {
        if (setupCompleted && context != null) {
            int exitCode = SpringApplication.exit(context, () -> 0);
            if (exitCode != 0) {
                log.error("Unexpected shutdown exit code: {}", exitCode);
            }
        }
    }

    boolean isSetupCompleted() {
        return setupCompleted;
    }

    private char[] readPasswordSecurely() {
        if (envPassword != null && !envPassword.isEmpty()) {
            return envPassword.toCharArray();
        }
        Console console = System.console();
        if (console != null) {
            char[] entered = console.readPassword("Enter NEW password for ADMIN account '%s': ", targetUsername.trim());
            if (entered != null && entered.length > 0) {
                return entered;
            }
        }
        throw new IllegalStateException(
                "No password supplied. Provide ADMIN_NEW_PASSWORD in memory or run in an interactive console.");
    }
}
