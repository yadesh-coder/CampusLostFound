package com.campus.lostfound.dto;

import java.time.LocalDateTime;

import com.campus.lostfound.entity.Role;
import com.campus.lostfound.entity.User;

/**
 * Admin-only user management projection.
 * Exposes email and phone per approved policy, never exposes PASSWORD_HASH.
 */
public record AdminUserResponse(
        Long userId,
        String fullName,
        String username,
        String email,
        String phone,
        String department,
        Integer academicYear,
        Role role,
        boolean active,
        LocalDateTime createdAt
) {
    public static AdminUserResponse from(User user) {
        return new AdminUserResponse(
                user.getId(),
                user.getFullName(),
                user.getUsername(),
                user.getEmail(),
                user.getPhone(),
                user.getDepartment(),
                user.getAcademicYear(),
                user.getRole(),
                user.isActive(),
                user.getCreatedAt()
        );
    }
}
