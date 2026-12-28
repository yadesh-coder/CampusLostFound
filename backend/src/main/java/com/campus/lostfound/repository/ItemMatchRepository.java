package com.campus.lostfound.repository;

import java.util.List;
import java.util.Optional;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import com.campus.lostfound.entity.ItemMatch;
import com.campus.lostfound.entity.MatchStatus;

public interface ItemMatchRepository extends JpaRepository<ItemMatch, Long> {

    @Query("""
            SELECT m FROM ItemMatch m
            JOIN FETCH m.lostReport lr
            JOIN FETCH lr.item
            JOIN FETCH lr.reporter
            JOIN FETCH m.foundReport fr
            JOIN FETCH fr.item
            JOIN FETCH fr.reporter
            ORDER BY m.matchScore DESC, m.updatedAt DESC, m.id DESC
            """)
    List<ItemMatch> findAllWithDetails();

    @Query("""
            SELECT m FROM ItemMatch m
            JOIN FETCH m.lostReport lr
            JOIN FETCH lr.item
            JOIN FETCH lr.reporter
            JOIN FETCH m.foundReport fr
            JOIN FETCH fr.item
            JOIN FETCH fr.reporter
            WHERE (:status IS NULL OR m.matchStatus = :status)
              AND (:minScore IS NULL OR m.matchScore >= :minScore)
            ORDER BY m.matchScore DESC, m.updatedAt DESC, m.id DESC
            """)
    List<ItemMatch> findFilteredWithDetails(
            @Param("status") MatchStatus status,
            @Param("minScore") Integer minScore
    );

    @Query("""
            SELECT m FROM ItemMatch m
            JOIN FETCH m.lostReport lr
            JOIN FETCH lr.item
            JOIN FETCH lr.reporter
            JOIN FETCH m.foundReport fr
            JOIN FETCH fr.item
            JOIN FETCH fr.reporter
            WHERE lr.id = :lostId
            ORDER BY m.matchScore DESC, m.id DESC
            """)
    List<ItemMatch> findByLostIdWithDetails(@Param("lostId") Long lostId);

    @Query("""
            SELECT m FROM ItemMatch m
            JOIN FETCH m.lostReport lr
            JOIN FETCH lr.item
            JOIN FETCH lr.reporter
            JOIN FETCH m.foundReport fr
            JOIN FETCH fr.item
            JOIN FETCH fr.reporter
            WHERE fr.id = :foundId
            ORDER BY m.matchScore DESC, m.id DESC
            """)
    List<ItemMatch> findByFoundIdWithDetails(@Param("foundId") Long foundId);

    @Query("""
            SELECT m FROM ItemMatch m
            JOIN FETCH m.lostReport lr
            JOIN FETCH lr.item
            JOIN FETCH lr.reporter
            JOIN FETCH m.foundReport fr
            JOIN FETCH fr.item
            JOIN FETCH fr.reporter
            WHERE m.id = :matchId
            """)
    Optional<ItemMatch> findByIdWithDetails(@Param("matchId") Long matchId);

    Optional<ItemMatch> findByLostReportIdAndFoundReportId(Long lostId, Long foundId);

    long countByMatchStatus(MatchStatus status);
}
