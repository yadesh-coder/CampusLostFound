package com.campus.lostfound.controller;

import java.util.List;
import java.util.Map;

import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.multipart.MultipartFile;

import com.campus.lostfound.dto.LostReportRequest;
import com.campus.lostfound.dto.LostReportResponse;
import com.campus.lostfound.dto.ReportStatusUpdateRequest;
import com.campus.lostfound.service.LostReportService;

import jakarta.validation.Valid;

@RestController
@RequestMapping("/api/lost-reports")
public class LostReportController {

    private final LostReportService lostReportService;

    public LostReportController(LostReportService lostReportService) {
        this.lostReportService = lostReportService;
    }

    @PostMapping
    public ResponseEntity<LostReportResponse> create(
            @Valid @RequestBody LostReportRequest request,
            Authentication authentication) {
        return ResponseEntity.status(HttpStatus.CREATED)
                .body(lostReportService.create(request, authentication.getName()));
    }

    @GetMapping
    public ResponseEntity<List<LostReportResponse>> findAll() {
        return ResponseEntity.ok(lostReportService.findAll());
    }

    @GetMapping("/mine")
    public ResponseEntity<List<LostReportResponse>> findMine(Authentication authentication) {
        return ResponseEntity.ok(lostReportService.findMine(authentication.getName()));
    }

    @GetMapping("/{id}")
    public ResponseEntity<LostReportResponse> findById(@PathVariable Long id) {
        return ResponseEntity.ok(lostReportService.findById(id));
    }

    @PutMapping("/{id}")
    public ResponseEntity<LostReportResponse> update(
            @PathVariable Long id,
            @Valid @RequestBody LostReportRequest request,
            Authentication authentication) {
        return ResponseEntity.ok(lostReportService.update(id, request, authentication.getName()));
    }

    @PatchMapping("/{id}/status")
    @PreAuthorize("hasRole('ADMIN')")
    public ResponseEntity<LostReportResponse> updateStatus(
            @PathVariable Long id,
            @Valid @RequestBody ReportStatusUpdateRequest request,
            Authentication authentication) {
        return ResponseEntity.ok(lostReportService.updateStatus(id, request, authentication.getName()));
    }

    @PostMapping(value = "/{id}/image", consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
    public ResponseEntity<LostReportResponse> uploadImage(
            @PathVariable Long id,
            @RequestParam("file") MultipartFile file,
            Authentication authentication) {
        return ResponseEntity.ok(lostReportService.uploadImage(id, file, authentication.getName()));
    }

    @DeleteMapping("/{id}")
    public ResponseEntity<Map<String, String>> delete(
            @PathVariable Long id,
            Authentication authentication) {
        lostReportService.delete(id, authentication.getName());
        return ResponseEntity.ok(Map.of("message", "Lost report deleted successfully."));
    }
}
