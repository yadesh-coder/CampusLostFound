package com.campus.lostfound.repository;

import java.time.LocalDate;
import java.util.List;
import java.util.Optional;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import com.campus.lostfound.entity.LostReport;
import com.campus.lostfound.entity.LostReportStatus;

import jakarta.persistence.LockModeType;

public interface LostReportRepository extends JpaRepository<LostReport, Long> {

    @Query("SELECT lr FROM LostReport lr JOIN FETCH lr.item JOIN FETCH lr.reporter ORDER BY lr.createdAt DESC, lr.id DESC")
    List<LostReport> findAllWithDetails();

    @Query("SELECT lr FROM LostReport lr JOIN FETCH lr.item JOIN FETCH lr.reporter WHERE lr.reporter.id = :reporterId ORDER BY lr.createdAt DESC, lr.id DESC")
    List<LostReport> findByReporterIdWithDetails(@Param("reporterId") Long reporterId);

    @Query("SELECT lr FROM LostReport lr JOIN FETCH lr.item JOIN FETCH lr.reporter WHERE lr.id = :id")
    Optional<LostReport> findByIdWithDetails(@Param("id") Long id);

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("SELECT lr FROM LostReport lr WHERE lr.id = :id")
    Optional<LostReport> findByIdForUpdate(@Param("id") Long id);

    @Query(value = "SELECT COUNT(*) FROM CLAIMS WHERE LOST_ID = :lostId", nativeQuery = true)
    long countReferencingClaims(@Param("lostId") Long lostId);

    @Query(value = "SELECT COUNT(*) FROM ITEM_MATCHES WHERE LOST_ID = :lostId", nativeQuery = true)
    long countReferencingMatches(@Param("lostId") Long lostId);

    long countByReportStatus(LostReportStatus status);

    long countByReporterId(Long reporterId);

    @Query("""
            SELECT lr FROM LostReport lr
            JOIN FETCH lr.item i
            JOIN FETCH lr.reporter
            WHERE lr.reportStatus IN (com.campus.lostfound.entity.LostReportStatus.ACTIVE,
                                      com.campus.lostfound.entity.LostReportStatus.MATCHED)
              AND i.status = com.campus.lostfound.entity.ItemStatus.LOST
            ORDER BY lr.id ASC
            """)
    List<LostReport> findEligibleForMatching();

    @Query("""
            SELECT lr FROM LostReport lr
            JOIN FETCH lr.item i
            JOIN FETCH lr.reporter
            WHERE (:qPattern IS NULL
                   OR LOWER(i.itemName) LIKE :qPattern ESCAPE '\\'
                   OR LOWER(i.description) LIKE :qPattern ESCAPE '\\')
              AND (:category IS NULL OR i.category = :category)
              AND (:locPattern IS NULL OR LOWER(lr.lostLocation) LIKE :locPattern ESCAPE '\\')
              AND (:status IS NULL OR lr.reportStatus = :status)
              AND (:fromDate IS NULL OR lr.lostDate >= :fromDate)
              AND (:toDate IS NULL OR lr.lostDate <= :toDate)
            ORDER BY lr.lostDate DESC, lr.createdAt DESC, lr.id DESC
            """)
    List<LostReport> searchWithDetails(
            @Param("qPattern") String qPattern,
            @Param("category") String category,
            @Param("locPattern") String locPattern,
            @Param("status") LostReportStatus status,
            @Param("fromDate") LocalDate fromDate,
            @Param("toDate") LocalDate toDate
    );
}
