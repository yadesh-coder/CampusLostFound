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

import com.campus.lostfound.dto.FoundReportRequest;
import com.campus.lostfound.dto.FoundReportResponse;
import com.campus.lostfound.dto.ReportStatusUpdateRequest;
import com.campus.lostfound.service.FoundReportService;

import jakarta.validation.Valid;

@RestController
@RequestMapping("/api/found-reports")
public class FoundReportController {

    private final FoundReportService foundReportService;

    public FoundReportController(FoundReportService foundReportService) {
        this.foundReportService = foundReportService;
    }

    @PostMapping
    public ResponseEntity<FoundReportResponse> create(
            @Valid @RequestBody FoundReportRequest request,
            Authentication authentication) {
        return ResponseEntity.status(HttpStatus.CREATED)
                .body(foundReportService.create(request, authentication.getName()));
    }

    @GetMapping
    public ResponseEntity<List<FoundReportResponse>> findAll() {
        return ResponseEntity.ok(foundReportService.findAll());
    }

    @GetMapping("/mine")
    public ResponseEntity<List<FoundReportResponse>> findMine(Authentication authentication) {
        return ResponseEntity.ok(foundReportService.findMine(authentication.getName()));
    }

    @GetMapping("/{id}")
    public ResponseEntity<FoundReportResponse> findById(@PathVariable Long id) {
        return ResponseEntity.ok(foundReportService.findById(id));
    }

    @PutMapping("/{id}")
    public ResponseEntity<FoundReportResponse> update(
            @PathVariable Long id,
            @Valid @RequestBody FoundReportRequest request,
            Authentication authentication) {
        return ResponseEntity.ok(foundReportService.update(id, request, authentication.getName()));
    }

    @PatchMapping("/{id}/status")
    @PreAuthorize("hasRole('ADMIN')")
    public ResponseEntity<FoundReportResponse> updateStatus(
            @PathVariable Long id,
            @Valid @RequestBody ReportStatusUpdateRequest request,
            Authentication authentication) {
        return ResponseEntity.ok(foundReportService.updateStatus(id, request, authentication.getName()));
    }

    @PostMapping(value = "/{id}/image", consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
    public ResponseEntity<FoundReportResponse> uploadImage(
            @PathVariable Long id,
            @RequestParam("file") MultipartFile file,
            Authentication authentication) {
        return ResponseEntity.ok(foundReportService.uploadImage(id, file, authentication.getName()));
    }

    @DeleteMapping("/{id}")
    public ResponseEntity<Map<String, String>> delete(
            @PathVariable Long id,
            Authentication authentication) {
        foundReportService.delete(id, authentication.getName());
        return ResponseEntity.ok(Map.of("message", "Found report deleted successfully."));
    }
}
