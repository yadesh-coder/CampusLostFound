package com.campus.lostfound.repository;

import java.math.BigDecimal;
import java.sql.Date;
import java.sql.Timestamp;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

import org.springframework.stereotype.Repository;

import com.campus.lostfound.dto.SearchResultItemResponse;
import com.campus.lostfound.entity.FoundReportStatus;
import com.campus.lostfound.entity.ItemStatus;
import com.campus.lostfound.entity.LostReportStatus;

import jakarta.persistence.EntityManager;
import jakarta.persistence.PersistenceContext;
import jakarta.persistence.Query;

/**
 * Oracle 11g XE compatible database-level search pagination across LOST_REPORTS and FOUND_REPORTS.
 * Uses parameterized UNION ALL + ROW_NUMBER() (no 12c+ OFFSET/FETCH, no in-memory merging).
 */
@Repository
public class SearchQueryRepository {

    public static final String GLOBAL_ORDER_CLAUSE =
            "ORDER BY REPORT_DATE DESC, CREATED_AT DESC, REPORT_TYPE ASC, REPORT_ID DESC";

    private static final String LOST_SELECT = """
            SELECT 'LOST' AS REPORT_TYPE,
                   lr.LOST_ID AS REPORT_ID,
                   i.ITEM_ID AS ITEM_ID,
                   i.ITEM_NAME AS ITEM_NAME,
                   i.CATEGORY AS CATEGORY,
                   i.DESCRIPTION AS DESCRIPTION,
                   i.COLOR AS COLOR,
                   i.BRAND AS BRAND,
                   i.IMAGE_PATH AS IMAGE_PATH,
                   i.STATUS AS ITEM_STATUS,
                   lr.LOST_LOCATION AS LOCATION,
                   lr.LOST_DATE AS REPORT_DATE,
                   lr.REPORT_STATUS AS REPORT_STATUS,
                   u.USER_ID AS REPORTER_ID,
                   u.FULL_NAME AS REPORTER_NAME,
                   u.USERNAME AS REPORTER_USERNAME,
                   lr.CREATED_AT AS CREATED_AT
            FROM LOST_REPORTS lr
            JOIN ITEMS i ON lr.ITEM_ID = i.ITEM_ID
            JOIN USERS u ON lr.REPORTER_ID = u.USER_ID
            """;

    private static final String FOUND_SELECT = """
            SELECT 'FOUND' AS REPORT_TYPE,
                   fr.FOUND_ID AS REPORT_ID,
                   i.ITEM_ID AS ITEM_ID,
                   i.ITEM_NAME AS ITEM_NAME,
                   i.CATEGORY AS CATEGORY,
                   i.DESCRIPTION AS DESCRIPTION,
                   i.COLOR AS COLOR,
                   i.BRAND AS BRAND,
                   i.IMAGE_PATH AS IMAGE_PATH,
                   i.STATUS AS ITEM_STATUS,
                   fr.FOUND_LOCATION AS LOCATION,
                   fr.FOUND_DATE AS REPORT_DATE,
                   fr.REPORT_STATUS AS REPORT_STATUS,
                   u.USER_ID AS REPORTER_ID,
                   u.FULL_NAME AS REPORTER_NAME,
                   u.USERNAME AS REPORTER_USERNAME,
                   fr.CREATED_AT AS CREATED_AT
            FROM FOUND_REPORTS fr
            JOIN ITEMS i ON fr.ITEM_ID = i.ITEM_ID
            JOIN USERS u ON fr.REPORTER_ID = u.USER_ID
            """;

    @PersistenceContext
    private EntityManager entityManager;

    public record SearchCriteria(
            boolean includeLost,
            boolean includeFound,
            String qPattern,
            String category,
            String locPattern,
            LostReportStatus lostStatus,
            FoundReportStatus foundStatus,
            LocalDate fromDate,
            LocalDate toDate
    ) {
    }

    public record BuiltQuery(String sql, Map<String, Object> params) {
    }

    public long count(SearchCriteria criteria) {
        BuiltQuery union = buildUnionQuery(criteria);
        if (union == null) {
            return 0L;
        }
        String countSql = "SELECT COUNT(*) FROM (" + union.sql() + ") TOTAL_ROWS";
        Query query = entityManager.createNativeQuery(countSql);
        bindParams(query, union.params());
        Object result = query.getSingleResult();
        return toLong(result);
    }

    @SuppressWarnings("unchecked")
    public List<SearchResultItemResponse> findPage(SearchCriteria criteria, int page, int size) {
        BuiltQuery built = buildPagedQuery(criteria, page, size);
        if (built == null) {
            return List.of();
        }
        Query query = entityManager.createNativeQuery(built.sql());
        bindParams(query, built.params());
        List<Object[]> rows = query.getResultList();
        return rows.stream().map(this::mapRow).toList();
    }

    public BuiltQuery buildUnionQuery(SearchCriteria criteria) {
        List<String> branches = new ArrayList<>();
        Map<String, Object> params = new LinkedHashMap<>();

        if (criteria.includeLost()) {
            String where = buildBranchWhere("lr", "LOST_LOCATION", "LOST_DATE", "lostStatus",
                    criteria.lostStatus() != null ? criteria.lostStatus().name() : null, criteria, params);
            branches.add(LOST_SELECT + where);
        }
        if (criteria.includeFound()) {
            String where = buildBranchWhere("fr", "FOUND_LOCATION", "FOUND_DATE", "foundStatus",
                    criteria.foundStatus() != null ? criteria.foundStatus().name() : null, criteria, params);
            branches.add(FOUND_SELECT + where);
        }
        if (branches.isEmpty()) {
            return null;
        }
        return new BuiltQuery(String.join("\nUNION ALL\n", branches), params);
    }

    public BuiltQuery buildPagedQuery(SearchCriteria criteria, int page, int size) {
        BuiltQuery union = buildUnionQuery(criteria);
        if (union == null) {
            return null;
        }
        int startRow = page * size;
        int endRow = startRow + size;

        String pagedSql = "SELECT * FROM (\n"
                + "  SELECT COMBINED.*, ROW_NUMBER() OVER (" + GLOBAL_ORDER_CLAUSE + ") AS RN\n"
                + "  FROM (\n" + union.sql() + "\n  ) COMBINED\n"
                + ") PAGED\n"
                + "WHERE PAGED.RN > :startRow AND PAGED.RN <= :endRow\n"
                + "ORDER BY PAGED.RN ASC";

        Map<String, Object> params = new LinkedHashMap<>(union.params());
        params.put("startRow", startRow);
        params.put("endRow", endRow);
        return new BuiltQuery(pagedSql, params);
    }

    private String buildBranchWhere(
            String alias,
            String locationCol,
            String dateCol,
            String statusParamName,
            String statusValue,
            SearchCriteria criteria,
            Map<String, Object> params) {

        List<String> conditions = new ArrayList<>();

        if (criteria.qPattern() != null) {
            conditions.add("(LOWER(i.ITEM_NAME) LIKE :qPattern ESCAPE '\\' OR LOWER(i.DESCRIPTION) LIKE :qPattern ESCAPE '\\')");
            params.putIfAbsent("qPattern", criteria.qPattern());
        }
        if (criteria.category() != null) {
            conditions.add("i.CATEGORY = :category");
            params.putIfAbsent("category", criteria.category());
        }
        if (criteria.locPattern() != null) {
            conditions.add("LOWER(" + alias + "." + locationCol + ") LIKE :locPattern ESCAPE '\\'");
            params.putIfAbsent("locPattern", criteria.locPattern());
        }
        if (statusValue != null) {
            conditions.add(alias + ".REPORT_STATUS = :" + statusParamName);
            params.put(statusParamName, statusValue);
        }
        if (criteria.fromDate() != null) {
            conditions.add(alias + "." + dateCol + " >= :fromDate");
            params.putIfAbsent("fromDate", Date.valueOf(criteria.fromDate()));
        }
        if (criteria.toDate() != null) {
            conditions.add(alias + "." + dateCol + " <= :toDate");
            params.putIfAbsent("toDate", Date.valueOf(criteria.toDate()));
        }

        if (conditions.isEmpty()) {
            return "";
        }
        return "WHERE " + String.join(" AND ", conditions) + "\n";
    }

    private void bindParams(Query query, Map<String, Object> params) {
        for (Map.Entry<String, Object> entry : params.entrySet()) {
            query.setParameter(entry.getKey(), entry.getValue());
        }
    }

    private SearchResultItemResponse mapRow(Object[] row) {
        String imagePath = toStringVal(row[8]);
        String imageUrl = (imagePath == null || imagePath.isBlank()) ? null : "/api/uploads/" + imagePath;
        String itemStatusRaw = toStringVal(row[9]);

        return new SearchResultItemResponse(
                toStringVal(row[0]),
                toLongObj(row[1]),
                toLongObj(row[2]),
                toStringVal(row[3]),
                toStringVal(row[4]),
                toStringVal(row[5]),
                toStringVal(row[6]),
                toStringVal(row[7]),
                imageUrl,
                itemStatusRaw != null ? ItemStatus.valueOf(itemStatusRaw) : null,
                toStringVal(row[10]),
                toLocalDate(row[11]),
                toStringVal(row[12]),
                toLongObj(row[13]),
                toStringVal(row[14]),
                toStringVal(row[15]),
                toLocalDateTime(row[16])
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

    private LocalDate toLocalDate(Object val) {
        if (val == null) return null;
        if (val instanceof LocalDate ld) return ld;
        if (val instanceof Date d) return d.toLocalDate();
        if (val instanceof Timestamp ts) return ts.toLocalDateTime().toLocalDate();
        return LocalDate.parse(val.toString());
    }

    private LocalDateTime toLocalDateTime(Object val) {
        if (val == null) return null;
        if (val instanceof LocalDateTime ldt) return ldt;
        if (val instanceof Timestamp ts) return ts.toLocalDateTime();
        return LocalDateTime.parse(val.toString());
    }
}
