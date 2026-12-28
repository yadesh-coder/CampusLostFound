package com.campus.lostfound.repository;

import java.util.List;
import java.util.Optional;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import com.campus.lostfound.entity.Claim;
import com.campus.lostfound.entity.ClaimStatus;

public interface ClaimRepository extends JpaRepository<Claim, Long> {

    String BASE_FETCH = """
            SELECT c FROM Claim c
            JOIN FETCH c.foundReport fr
            JOIN FETCH fr.item
            JOIN FETCH fr.reporter
            JOIN FETCH c.claimant
            LEFT JOIN FETCH c.lostReport lr
            LEFT JOIN FETCH lr.item
            LEFT JOIN FETCH lr.reporter
            LEFT JOIN FETCH c.reviewedBy
            """;

    @Query(BASE_FETCH + "ORDER BY c.createdAt DESC, c.id DESC")
    List<Claim> findAllWithDetails();

    @Query(BASE_FETCH + "WHERE c.status = :status ORDER BY c.createdAt DESC, c.id DESC")
    List<Claim> findByStatusWithDetails(@Param("status") ClaimStatus status);

    @Query(BASE_FETCH + "WHERE c.claimant.id = :claimantId ORDER BY c.createdAt DESC, c.id DESC")
    List<Claim> findByClaimantIdWithDetails(@Param("claimantId") Long claimantId);

    @Query(BASE_FETCH + "WHERE fr.id = :foundId ORDER BY c.createdAt DESC, c.id DESC")
    List<Claim> findByFoundIdWithDetails(@Param("foundId") Long foundId);

    @Query("SELECT c.foundReport.id FROM Claim c WHERE c.id = :claimId")
    Optional<Long> findFoundReportIdByClaimId(@Param("claimId") Long claimId);

    @Query("SELECT lr.id FROM Claim c LEFT JOIN c.lostReport lr WHERE c.id = :claimId")
    Optional<Long> findLostReportIdByClaimId(@Param("claimId") Long claimId);

    @Query(BASE_FETCH + "WHERE c.id = :claimId")
    Optional<Claim> findByIdWithDetails(@Param("claimId") Long claimId);

    @Query("""
            SELECT c FROM Claim c
            WHERE c.foundReport.id = :foundId
              AND c.status = com.campus.lostfound.entity.ClaimStatus.PENDING
            """)
    List<Claim> findPendingByFoundId(@Param("foundId") Long foundId);

    boolean existsByClaimantIdAndFoundReportIdAndStatus(Long claimantId, Long foundId, ClaimStatus status);

    long countByStatus(ClaimStatus status);

    long countByClaimantId(Long claimantId);

    long countByReviewedById(Long reviewedById);
}
