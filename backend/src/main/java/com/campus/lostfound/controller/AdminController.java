package com.campus.lostfound.controller;

import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.method.annotation.MethodArgumentTypeMismatchException;

import com.campus.lostfound.dto.AdminDashboardResponse;
import com.campus.lostfound.dto.AdminUserDetailResponse;
import com.campus.lostfound.dto.AdminUserPageResponse;
import com.campus.lostfound.dto.AdminUserResponse;
import com.campus.lostfound.dto.ApiErrorResponse;
import com.campus.lostfound.dto.UserStatusUpdateRequest;
import com.campus.lostfound.service.AdminDashboardService;
import com.campus.lostfound.service.AdminUserService;

import jakarta.validation.Valid;

@RestController
@RequestMapping("/api/admin")
@PreAuthorize("hasRole('ADMIN')")
public class AdminController {

    private final AdminDashboardService adminDashboardService;
    private final AdminUserService adminUserService;

    public AdminController(
            AdminDashboardService adminDashboardService,
            AdminUserService adminUserService) {
        this.adminDashboardService = adminDashboardService;
        this.adminUserService = adminUserService;
    }

    @GetMapping("/dashboard")
    public ResponseEntity<AdminDashboardResponse> getDashboard(
            @RequestParam(required = false) Integer activityLimit,
            Authentication authentication) {

        if (activityLimit != null
                && (activityLimit < 1 || activityLimit > AdminDashboardService.MAX_ACTIVITY_LIMIT)) {
            throw new IllegalArgumentException(
                    "Activity limit must be between 1 and " + AdminDashboardService.MAX_ACTIVITY_LIMIT + ".");
        }
        return ResponseEntity.ok(adminDashboardService.getDashboard(activityLimit, authentication.getName()));
    }

    @GetMapping("/users")
    public ResponseEntity<AdminUserPageResponse> listUsers(
            @RequestParam(required = false) String q,
            @RequestParam(required = false) String role,
            @RequestParam(required = false) Boolean active,
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "12") int size,
            Authentication authentication) {

        if (page < 0) {
            throw new IllegalArgumentException("Page index must be 0 or greater.");
        }
        if (size < 1 || size > AdminUserService.MAX_PAGE_SIZE) {
            throw new IllegalArgumentException(
                    "Page size must be between 1 and " + AdminUserService.MAX_PAGE_SIZE + ".");
        }
        return ResponseEntity.ok(
                adminUserService.searchUsers(q, role, active, page, size, authentication.getName())
        );
    }

    @GetMapping("/users/{userId}")
    public ResponseEntity<AdminUserDetailResponse> getUserDetail(
            @PathVariable Long userId,
            Authentication authentication) {

        validateUserId(userId);
        return ResponseEntity.ok(adminUserService.getUserDetail(userId, authentication.getName()));
    }

    @PatchMapping("/users/{userId}/status")
    public ResponseEntity<AdminUserResponse> updateUserStatus(
            @PathVariable Long userId,
            @Valid @RequestBody UserStatusUpdateRequest request,
            Authentication authentication) {

        validateUserId(userId);
        return ResponseEntity.ok(
                adminUserService.updateUserStatus(userId, request.getActive(), authentication.getName())
        );
    }

    @ExceptionHandler(MethodArgumentTypeMismatchException.class)
    public ResponseEntity<ApiErrorResponse> handleTypeMismatch(MethodArgumentTypeMismatchException ex) {
        return ResponseEntity.badRequest()
                .body(ApiErrorResponse.of(400, "Bad Request",
                        "Invalid value for parameter '" + ex.getName() + "'."));
    }

    private void validateUserId(Long userId) {
        if (userId == null || userId <= 0) {
            throw new IllegalArgumentException("User ID must be a positive number.");
        }
    }
}
