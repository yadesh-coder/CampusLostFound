package com.campus.lostfound.service;

import java.util.Locale;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.security.authentication.AuthenticationManager;
import org.springframework.security.authentication.BadCredentialsException;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.userdetails.UsernameNotFoundException;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.campus.lostfound.dto.AuthResponse;
import com.campus.lostfound.dto.LoginRequest;
import com.campus.lostfound.dto.RegisterRequest;
import com.campus.lostfound.dto.UserProfileResponse;
import com.campus.lostfound.entity.Role;
import com.campus.lostfound.entity.User;
import com.campus.lostfound.exception.DuplicateResourceException;
import com.campus.lostfound.exception.InvalidRoleException;
import com.campus.lostfound.repository.UserRepository;
import com.campus.lostfound.security.JwtService;

@Service
public class AuthService {

    private static final Logger log = LoggerFactory.getLogger(AuthService.class);

    private final UserRepository userRepository;
    private final PasswordEncoder passwordEncoder;
    private final AuthenticationManager authenticationManager;
    private final JwtService jwtService;

    public AuthService(
            UserRepository userRepository,
            PasswordEncoder passwordEncoder,
            AuthenticationManager authenticationManager,
            JwtService jwtService) {
        this.userRepository = userRepository;
        this.passwordEncoder = passwordEncoder;
        this.authenticationManager = authenticationManager;
        this.jwtService = jwtService;
    }

    @Transactional
    public AuthResponse register(RegisterRequest request) {
        String email = request.getEmail().trim().toLowerCase(Locale.ROOT);
        String username = request.getUsername().trim();
        Role role = resolveSelfRegistrationRole(request.getRole());

        if (userRepository.existsByEmailIgnoreCase(email)) {
            throw new DuplicateResourceException("An account with this email already exists.");
        }
        if (userRepository.existsByUsernameIgnoreCase(username)) {
            throw new DuplicateResourceException("This username is already taken.");
        }

        User user = new User();
        user.setFullName(request.getFullName().trim());
        user.setEmail(email);
        user.setPhone(request.getPhone().trim());
        user.setDepartment(blankToNull(request.getDepartment()));
        user.setAcademicYear(role == Role.STUDENT ? request.getAcademicYear() : null);
        user.setUsername(username);
        user.setPasswordHash(passwordEncoder.encode(request.getPassword()));
        user.setRole(role);
        user.setActive(true);

        User saved = userRepository.save(user);
        log.info("Registered new {} account: username={}", saved.getRole(), saved.getUsername());

        String token = jwtService.generateToken(saved.getUsername(), saved.getRole());
        return new AuthResponse(token, "Bearer", jwtService.getExpirationMs(), UserProfileResponse.from(saved));
    }

    @Transactional(readOnly = true)
    public AuthResponse login(LoginRequest request) {
        String identifier = request.getUsername().trim();

        Authentication authentication = authenticationManager.authenticate(
                new UsernamePasswordAuthenticationToken(identifier, request.getPassword())
        );

        String resolvedUsername = authentication.getName();
        User user = userRepository.findByUsernameIgnoreCase(resolvedUsername)
                .orElseThrow(() -> new BadCredentialsException("Invalid username or password."));

        String token = jwtService.generateToken(user.getUsername(), user.getRole());
        return new AuthResponse(token, "Bearer", jwtService.getExpirationMs(), UserProfileResponse.from(user));
    }

    @Transactional(readOnly = true)
    public UserProfileResponse getCurrentUser(String username) {
        User user = userRepository.findByUsernameIgnoreCase(username)
                .orElseThrow(() -> new UsernameNotFoundException("User not found."));
        return UserProfileResponse.from(user);
    }

    private Role resolveSelfRegistrationRole(String rawRole) {
        if (rawRole == null || rawRole.isBlank()) {
            return Role.STUDENT;
        }
        String normalized = rawRole.trim().toUpperCase(Locale.ROOT);
        if ("ADMIN".equals(normalized)) {
            throw new InvalidRoleException(
                    "ADMIN accounts cannot be created through self-registration.");
        }
        if ("STUDENT".equals(normalized)) {
            return Role.STUDENT;
        }
        if ("FACULTY".equals(normalized)) {
            return Role.FACULTY;
        }
        throw new InvalidRoleException("Role must be STUDENT or FACULTY.");
    }

    private String blankToNull(String value) {
        if (value == null || value.isBlank()) {
            return null;
        }
        return value.trim();
    }
}
