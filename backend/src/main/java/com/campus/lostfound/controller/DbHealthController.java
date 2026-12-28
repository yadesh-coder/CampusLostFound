package com.campus.lostfound.controller;

import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/health")
public class DbHealthController {

    private static final List<String> REQUIRED_TABLES = List.of(
            "USERS",
            "ITEMS",
            "LOST_REPORTS",
            "FOUND_REPORTS",
            "CLAIMS",
            "ITEM_MATCHES"
    );

    private final JdbcTemplate jdbcTemplate;

    public DbHealthController(JdbcTemplate jdbcTemplate) {
        this.jdbcTemplate = jdbcTemplate;
    }

    @GetMapping("/db")
    public ResponseEntity<Map<String, Object>> databaseHealth() {
        Map<String, Object> body = new LinkedHashMap<>();
        try {
            String currentUser = jdbcTemplate.queryForObject("SELECT USER FROM DUAL", String.class);
            Integer dualCheck = jdbcTemplate.queryForObject("SELECT 1 FROM DUAL", Integer.class);

            Map<String, Long> tableCounts = new LinkedHashMap<>();
            for (String table : REQUIRED_TABLES) {
                Long count = jdbcTemplate.queryForObject("SELECT COUNT(*) FROM " + table, Long.class);
                tableCounts.put(table, count != null ? count : 0L);
            }

            body.put("database", "UP");
            body.put("connectedUser", currentUser);
            body.put("selectOneFromDual", dualCheck);
            body.put("tableCounts", tableCounts);
            return ResponseEntity.ok(body);
        } catch (Exception ex) {
            body.put("database", "DOWN");
            body.put("error", ex.getClass().getSimpleName());
            body.put("message", ex.getMessage());
            return ResponseEntity.status(HttpStatus.SERVICE_UNAVAILABLE).body(body);
        }
    }
}
