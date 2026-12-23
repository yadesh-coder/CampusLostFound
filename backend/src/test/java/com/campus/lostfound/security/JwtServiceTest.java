package com.campus.lostfound.security;

import java.util.List;

import org.junit.jupiter.api.Test;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.core.userdetails.UserDetails;

import com.campus.lostfound.entity.Role;

import io.jsonwebtoken.ExpiredJwtException;
import io.jsonwebtoken.JwtException;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

class JwtServiceTest {

    private static final String TEST_SECRET = "TestOnlyJwtSecretKeyForUnitTestsMustBeAtLeast32BytesLong!";

    @Test
    void generatesAndValidatesToken() {
        JwtService jwtService = new JwtService(TEST_SECRET, 60_000L);
        String token = jwtService.generateToken("student_test", Role.STUDENT);

        UserDetails details = new org.springframework.security.core.userdetails.User(
                "student_test", "hash", List.of(new SimpleGrantedAuthority("ROLE_STUDENT"))
        );

        assertEquals("student_test", jwtService.extractUsername(token));
        assertEquals("STUDENT", jwtService.extractRole(token));
        assertTrue(jwtService.isTokenValid(token, details));
    }

    @Test
    void rejectsExpiredToken() {
        JwtService jwtService = new JwtService(TEST_SECRET, 60_000L);
        String expired = jwtService.generateToken("student_test", Role.STUDENT, -10_000L);

        assertThrows(ExpiredJwtException.class, () -> jwtService.extractUsername(expired));
    }

    @Test
    void rejectsTamperedToken() {
        JwtService jwtService = new JwtService(TEST_SECRET, 60_000L);
        String valid = jwtService.generateToken("student_test", Role.STUDENT);
        String tampered = valid.substring(0, valid.length() - 2) + "xx";

        assertThrows(JwtException.class, () -> jwtService.extractUsername(tampered));
    }

    @Test
    void rejectsMissingOrShortSecret() {
        JwtService blank = new JwtService("", 60_000L);
        assertThrows(IllegalStateException.class, () -> blank.generateToken("u", Role.STUDENT));

        JwtService shortKey = new JwtService("too-short", 60_000L);
        assertThrows(IllegalStateException.class, () -> shortKey.generateToken("u", Role.STUDENT));
    }
}
