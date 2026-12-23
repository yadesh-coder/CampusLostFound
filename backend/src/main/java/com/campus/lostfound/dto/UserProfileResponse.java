package com.campus.lostfound.dto;

import java.time.LocalDateTime;

import com.campus.lostfound.entity.Role;
import com.campus.lostfound.entity.User;

public record UserProfileResponse(
        Long userId,
        String fullName,
        String email,
        String phone,
        String department,
        Integer academicYear,
        String username,
        Role role,
        boolean active,
        LocalDateTime createdAt
) {
    public static UserProfileResponse from(User user) {
        return new UserProfileResponse(
                user.getId(),
                user.getFullName(),
                user.getEmail(),
                user.getPhone(),
                user.getDepartment(),
                user.getAcademicYear(),
                user.getUsername(),
                user.getRole(),
                user.isActive(),
                user.getCreatedAt()
        );
    }
}
