package com.campus.lostfound.controller;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.autoconfigure.web.servlet.WebMvcTest;
import org.springframework.boot.test.mock.mockito.MockBean;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.web.servlet.MockMvc;

import com.campus.lostfound.security.CustomUserDetailsService;
import com.campus.lostfound.security.JwtService;

import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@WebMvcTest(DbHealthController.class)
@AutoConfigureMockMvc(addFilters = false)
class DbHealthControllerTest {

    @Autowired
    private MockMvc mockMvc;

    @MockBean
    private JdbcTemplate jdbcTemplate;

    @MockBean
    private JwtService jwtService;

    @MockBean
    private CustomUserDetailsService customUserDetailsService;

    @Test
    void dbHealthReturnsUpAndTableCounts() throws Exception {
        when(jdbcTemplate.queryForObject(eq("SELECT USER FROM DUAL"), eq(String.class)))
                .thenReturn("CAMPUS_LF");
        when(jdbcTemplate.queryForObject(eq("SELECT 1 FROM DUAL"), eq(Integer.class)))
                .thenReturn(1);
        when(jdbcTemplate.queryForObject(eq("SELECT COUNT(*) FROM USERS"), eq(Long.class))).thenReturn(4L);
        when(jdbcTemplate.queryForObject(eq("SELECT COUNT(*) FROM ITEMS"), eq(Long.class))).thenReturn(4L);
        when(jdbcTemplate.queryForObject(eq("SELECT COUNT(*) FROM LOST_REPORTS"), eq(Long.class))).thenReturn(2L);
        when(jdbcTemplate.queryForObject(eq("SELECT COUNT(*) FROM FOUND_REPORTS"), eq(Long.class))).thenReturn(2L);
        when(jdbcTemplate.queryForObject(eq("SELECT COUNT(*) FROM CLAIMS"), eq(Long.class))).thenReturn(1L);
        when(jdbcTemplate.queryForObject(eq("SELECT COUNT(*) FROM ITEM_MATCHES"), eq(Long.class))).thenReturn(2L);

        mockMvc.perform(get("/api/health/db"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.database").value("UP"))
                .andExpect(jsonPath("$.connectedUser").value("CAMPUS_LF"))
                .andExpect(jsonPath("$.selectOneFromDual").value(1))
                .andExpect(jsonPath("$.tableCounts.USERS").value(4))
                .andExpect(jsonPath("$.tableCounts.ITEM_MATCHES").value(2));
    }

    @Test
    void dbHealthReturnsServiceUnavailableWhenDatabaseFails() throws Exception {
        when(jdbcTemplate.queryForObject(eq("SELECT USER FROM DUAL"), eq(String.class)))
                .thenThrow(new RuntimeException("Simulated DB failure"));

        mockMvc.perform(get("/api/health/db"))
                .andExpect(status().isServiceUnavailable())
                .andExpect(jsonPath("$.database").value("DOWN"));
    }
}
