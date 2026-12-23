package com.campus.lostfound.repository;

import java.time.LocalDate;
import java.util.List;
import java.util.Optional;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import com.campus.lostfound.entity.FoundReport;
import com.campus.lostfound.entity.FoundReportStatus;

import jakarta.persistence.LockModeType;

public interface FoundReportRepository extends JpaRepository<FoundReport, Long> {

    @Query("SELECT fr FROM FoundReport fr JOIN FETCH fr.item JOIN FETCH fr.reporter ORDER BY fr.createdAt DESC, fr.id DESC")
    List<FoundReport> findAllWithDetails();

    @Query("SELECT fr FROM FoundReport fr JOIN FETCH fr.item JOIN FETCH fr.reporter WHERE fr.reporter.id = :reporterId ORDER BY fr.createdAt DESC, fr.id DESC")
    List<FoundReport> findByReporterIdWithDetails(@Param("reporterId") Long reporterId);

    @Query("SELECT fr FROM FoundReport fr JOIN FETCH fr.item JOIN FETCH fr.reporter WHERE fr.id = :id")
    Optional<FoundReport> findByIdWithDetails(@Param("id") Long id);

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("SELECT fr FROM FoundReport fr WHERE fr.id = :id")
    Optional<FoundReport> findByIdForUpdate(@Param("id") Long id);

    @Query(value = "SELECT COUNT(*) FROM CLAIMS WHERE FOUND_ID = :foundId", nativeQuery = true)
    long countReferencingClaims(@Param("foundId") Long foundId);

    @Query(value = "SELECT COUNT(*) FROM ITEM_MATCHES WHERE FOUND_ID = :foundId", nativeQuery = true)
    long countReferencingMatches(@Param("foundId") Long foundId);

    long countByReportStatus(FoundReportStatus status);

    long countByReporterId(Long reporterId);

    @Query("""
            SELECT fr FROM FoundReport fr
            JOIN FETCH fr.item i
            JOIN FETCH fr.reporter
            WHERE fr.reportStatus = com.campus.lostfound.entity.FoundReportStatus.ACTIVE
              AND i.status = com.campus.lostfound.entity.ItemStatus.FOUND
            ORDER BY fr.id ASC
            """)
    List<FoundReport> findEligibleForMatching();

    @Query("""
            SELECT fr FROM FoundReport fr
            JOIN FETCH fr.item i
            JOIN FETCH fr.reporter
            WHERE (:qPattern IS NULL
                   OR LOWER(i.itemName) LIKE :qPattern ESCAPE '\\'
                   OR LOWER(i.description) LIKE :qPattern ESCAPE '\\')
              AND (:category IS NULL OR i.category = :category)
              AND (:locPattern IS NULL OR LOWER(fr.foundLocation) LIKE :locPattern ESCAPE '\\')
              AND (:status IS NULL OR fr.reportStatus = :status)
              AND (:fromDate IS NULL OR fr.foundDate >= :fromDate)
              AND (:toDate IS NULL OR fr.foundDate <= :toDate)
            ORDER BY fr.foundDate DESC, fr.createdAt DESC, fr.id DESC
            """)
    List<FoundReport> searchWithDetails(
            @Param("qPattern") String qPattern,
            @Param("category") String category,
            @Param("locPattern") String locPattern,
            @Param("status") FoundReportStatus status,
            @Param("fromDate") LocalDate fromDate,
            @Param("toDate") LocalDate toDate
    );
}
