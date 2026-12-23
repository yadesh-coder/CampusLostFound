package com.campus.lostfound.repository;

import java.math.BigDecimal;
import java.sql.Timestamp;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

import org.springframework.stereotype.Repository;

import com.campus.lostfound.dto.AdminActivityItemResponse;
import com.campus.lostfound.dto.AdminUserResponse;
import com.campus.lostfound.entity.Role;

import jakarta.persistence.EntityManager;
import jakarta.persistence.PersistenceContext;
import jakarta.persistence.Query;

/**
 * Oracle 11g XE compatible read-only native queries for Admin Dashboard recent activity
 * and Admin User Management search/pagination (uses UNION ALL + ROW_NUMBER(), no OFFSET/FETCH).
 * Never selects PASSWORD_HASH. Recent activity never selects EMAIL or PHONE.
 */
@Repository
public class AdminQueryRepository {

    private static final String RECENT_ACTIVITY_UNION = """
            SELECT CAST('USER_REGISTERED' AS VARCHAR2(30)) AS EVENT_TYPE,
                   u.USER_ID AS ENTITY_ID,
                   SUBSTR('Registered as ' || u.ROLE, 1, 200) AS DESCRIPTION,
                   CAST(u.USERNAME AS VARCHAR2(50)) AS ACTOR_USERNAME,
                   CAST(u.FULL_NAME AS VARCHAR2(100)) AS ACTOR_NAME,
                   u.CREATED_AT AS ACTIVITY_AT
            FROM USERS u
            UNION ALL
            SELECT CAST('LOST_REPORT_CREATED' AS VARCHAR2(30)) AS EVENT_TYPE,
                   lr.LOST_ID AS ENTITY_ID,
                   SUBSTR('Reported lost: ' || i.ITEM_NAME, 1, 200) AS DESCRIPTION,
                   CAST(u.USERNAME AS VARCHAR2(50)) AS ACTOR_USERNAME,
                   CAST(u.FULL_NAME AS VARCHAR2(100)) AS ACTOR_NAME,
                   lr.CREATED_AT AS ACTIVITY_AT
            FROM LOST_REPORTS lr
            JOIN ITEMS i ON lr.ITEM_ID = i.ITEM_ID
            JOIN USERS u ON lr.REPORTER_ID = u.USER_ID
            UNION ALL
            SELECT CAST('FOUND_REPORT_CREATED' AS VARCHAR2(30)) AS EVENT_TYPE,
                   fr.FOUND_ID AS ENTITY_ID,
                   SUBSTR('Reported found: ' || i.ITEM_NAME, 1, 200) AS DESCRIPTION,
                   CAST(u.USERNAME AS VARCHAR2(50)) AS ACTOR_USERNAME,
                   CAST(u.FULL_NAME AS VARCHAR2(100)) AS ACTOR_NAME,
                   fr.CREATED_AT AS ACTIVITY_AT
            FROM FOUND_REPORTS fr
            JOIN ITEMS i ON fr.ITEM_ID = i.ITEM_ID
            JOIN USERS u ON fr.REPORTER_ID = u.USER_ID
            UNION ALL
            SELECT CAST('CLAIM_SUBMITTED' AS VARCHAR2(30)) AS EVENT_TYPE,
                   c.CLAIM_ID AS ENTITY_ID,
                   SUBSTR('Submitted claim for: ' || i.ITEM_NAME, 1, 200) AS DESCRIPTION,
                   CAST(u.USERNAME AS VARCHAR2(50)) AS ACTOR_USERNAME,
                   CAST(u.FULL_NAME AS VARCHAR2(100)) AS ACTOR_NAME,
                   c.CREATED_AT AS ACTIVITY_AT
            FROM CLAIMS c
            JOIN FOUND_REPORTS fr ON c.FOUND_ID = fr.FOUND_ID
            JOIN ITEMS i ON fr.ITEM_ID = i.ITEM_ID
            JOIN USERS u ON c.CLAIMANT_ID = u.USER_ID
            UNION ALL
            SELECT CAST('CLAIM_REVIEWED' AS VARCHAR2(30)) AS EVENT_TYPE,
                   c.CLAIM_ID AS ENTITY_ID,
                   SUBSTR('Claim ' || c.STATUS || ' for: ' || i.ITEM_NAME, 1, 200) AS DESCRIPTION,
                   CAST(u.USERNAME AS VARCHAR2(50)) AS ACTOR_USERNAME,
                   CAST(u.FULL_NAME AS VARCHAR2(100)) AS ACTOR_NAME,
                   c.REVIEWED_AT AS ACTIVITY_AT
            FROM CLAIMS c
            JOIN FOUND_REPORTS fr ON c.FOUND_ID = fr.FOUND_ID
            JOIN ITEMS i ON fr.ITEM_ID = i.ITEM_ID
            LEFT JOIN USERS u ON c.REVIEWED_BY = u.USER_ID
            WHERE c.REVIEWED_AT IS NOT NULL
            UNION ALL
            SELECT CAST('MATCH_UPDATED' AS VARCHAR2(30)) AS EVENT_TYPE,
                   m.MATCH_ID AS ENTITY_ID,
                   SUBSTR('Match ' || m.MATCH_STATUS || ' (score ' || m.MATCH_SCORE || '): ' || li.ITEM_NAME || ' / ' || fi.ITEM_NAME, 1, 200) AS DESCRIPTION,
                   CAST(NULL AS VARCHAR2(50)) AS ACTOR_USERNAME,
                   CAST(NULL AS VARCHAR2(100)) AS ACTOR_NAME,
                   m.UPDATED_AT AS ACTIVITY_AT
            FROM ITEM_MATCHES m
            JOIN LOST_REPORTS lr ON m.LOST_ID = lr.LOST_ID
            JOIN ITEMS li ON lr.ITEM_ID = li.ITEM_ID
            JOIN FOUND_REPORTS fr ON m.FOUND_ID = fr.FOUND_ID
            JOIN ITEMS fi ON fr.ITEM_ID = fi.ITEM_ID
            """;

    private static final String USER_SELECT = """
            SELECT u.USER_ID,
                   u.FULL_NAME,
                   u.USERNAME,
                   u.EMAIL,
                   u.PHONE,
                   u.DEPARTMENT,
                   u.ACADEMIC_YEAR,
                   u.ROLE,
                   u.IS_ACTIVE,
                   u.CREATED_AT
            FROM USERS u
            """;

    @PersistenceContext
    private EntityManager entityManager;

    public record UserSearchCriteria(String qPattern, Role role, Integer activeFlag) {
    }

    public record BuiltQuery(String sql, Map<String, Object> params) {
    }

    @SuppressWarnings("unchecked")
    public List<AdminActivityItemResponse> findRecentActivity(int limit) {
        BuiltQuery built = buildRecentActivityQuery(limit);
        Query query = entityManager.createNativeQuery(built.sql());
        bindParams(query, built.params());
        List<Object[]> rows = query.getResultList();
        return rows.stream().map(this::mapActivityRow).toList();
    }

    public long countUsers(UserSearchCriteria criteria) {
        BuiltQuery base = buildUsersBaseQuery(criteria);
        String countSql = "SELECT COUNT(*) FROM (" + base.sql() + ") TOTAL_USERS";
        Query query = entityManager.createNativeQuery(countSql);
        bindParams(query, base.params());
        return toLong(query.getSingleResult());
    }

    @SuppressWarnings("unchecked")
    public List<AdminUserResponse> findUsersPage(UserSearchCriteria criteria, int page, int size) {
        BuiltQuery built = buildUsersPagedQuery(criteria, page, size);
        Query query = entityManager.createNativeQuery(built.sql());
        bindParams(query, built.params());
        List<Object[]> rows = query.getResultList();
        return rows.stream().map(this::mapUserRow).toList();
    }

    public BuiltQuery buildRecentActivityQuery(int limit) {
        String sql = "SELECT * FROM (\n"
                + "  SELECT ACT.*, ROW_NUMBER() OVER (ORDER BY ACTIVITY_AT DESC, EVENT_TYPE ASC, ENTITY_ID DESC) AS RN\n"
                + "  FROM (\n" + RECENT_ACTIVITY_UNION + "  ) ACT\n"
                + ") PAGED\n"
                + "WHERE PAGED.RN <= :limit\n"
                + "ORDER BY PAGED.RN ASC";
        Map<String, Object> params = new LinkedHashMap<>();
        params.put("limit", limit);
        return new BuiltQuery(sql, params);
    }

    public BuiltQuery buildUsersBaseQuery(UserSearchCriteria criteria) {
        List<String> conditions = new ArrayList<>();
        Map<String, Object> params = new LinkedHashMap<>();

        if (criteria.qPattern() != null) {
            conditions.add(
                    "(LOWER(u.FULL_NAME) LIKE :qPattern ESCAPE '\\' "
                            + "OR LOWER(u.USERNAME) LIKE :qPattern ESCAPE '\\' "
                            + "OR LOWER(u.EMAIL) LIKE :qPattern ESCAPE '\\')"
            );
            params.put("qPattern", criteria.qPattern());
        }
        if (criteria.role() != null) {
            conditions.add("u.ROLE = :role");
            params.put("role", criteria.role().name());
        }
        if (criteria.activeFlag() != null) {
            conditions.add("u.IS_ACTIVE = :activeFlag");
            params.put("activeFlag", criteria.activeFlag());
        }

        String where = conditions.isEmpty() ? "" : "WHERE " + String.join(" AND ", conditions) + "\n";
        return new BuiltQuery(USER_SELECT + where, params);
    }

    public BuiltQuery buildUsersPagedQuery(UserSearchCriteria criteria, int page, int size) {
        BuiltQuery base = buildUsersBaseQuery(criteria);
        int startRow = page * size;
        int endRow = startRow + size;

        String pagedSql = "SELECT * FROM (\n"
                + "  SELECT UQ.*, ROW_NUMBER() OVER (ORDER BY CREATED_AT DESC, USER_ID DESC) AS RN\n"
                + "  FROM (\n" + base.sql() + "  ) UQ\n"
                + ") PAGED\n"
                + "WHERE PAGED.RN > :startRow AND PAGED.RN <= :endRow\n"
                + "ORDER BY PAGED.RN ASC";

        Map<String, Object> params = new LinkedHashMap<>(base.params());
        params.put("startRow", startRow);
        params.put("endRow", endRow);
        return new BuiltQuery(pagedSql, params);
    }

    private void bindParams(Query query, Map<String, Object> params) {
        for (Map.Entry<String, Object> entry : params.entrySet()) {
            query.setParameter(entry.getKey(), entry.getValue());
        }
    }

    private AdminActivityItemResponse mapActivityRow(Object[] row) {
        return new AdminActivityItemResponse(
                toStringVal(row[0]),
                toLongObj(row[1]),
                toStringVal(row[2]),
                toStringVal(row[3]),
                toStringVal(row[4]),
                toLocalDateTime(row[5])
        );
    }

    private AdminUserResponse mapUserRow(Object[] row) {
        Integer academicYear = row[6] == null ? null : (int) toLong(row[6]);
        String roleRaw = toStringVal(row[7]);
        boolean active = toLong(row[8]) == 1L;
        return new AdminUserResponse(
                toLongObj(row[0]),
                toStringVal(row[1]),
                toStringVal(row[2]),
                toStringVal(row[3]),
                toStringVal(row[4]),
                toStringVal(row[5]),
                academicYear,
                roleRaw != null ? Role.valueOf(roleRaw) : null,
                active,
                toLocalDateTime(row[9])
        );
    }

    private String toStringVal(Object val) {
        return val == null ? null : val.toString();
    }

    private long toLong(Object val) {
        if (val instanceof BigDecimal bd) return bd.longValue();
        if (val instanceof Number n) return n.longValue();
        return Long.parseLong(val.toString());
    }

    private Long toLongObj(Object val) {
        return val == null ? null : toLong(val);
    }

    private LocalDateTime toLocalDateTime(Object val) {
        if (val == null) return null;
        if (val instanceof LocalDateTime ldt) return ldt;
        if (val instanceof Timestamp ts) return ts.toLocalDateTime();
        return LocalDateTime.parse(val.toString());
    }
}
