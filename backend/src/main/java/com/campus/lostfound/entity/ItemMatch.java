package com.campus.lostfound.entity;

import java.time.LocalDateTime;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.FetchType;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.PrePersist;
import jakarta.persistence.PreUpdate;
import jakarta.persistence.SequenceGenerator;
import jakarta.persistence.Table;
import jakarta.persistence.UniqueConstraint;

@Entity
@Table(
        name = "ITEM_MATCHES",
        uniqueConstraints = @UniqueConstraint(name = "UQ_MATCH_PAIR", columnNames = {"LOST_ID", "FOUND_ID"})
)
public class ItemMatch {

    @Id
    @GeneratedValue(strategy = GenerationType.SEQUENCE, generator = "item_matches_seq_gen")
    @SequenceGenerator(name = "item_matches_seq_gen", sequenceName = "SEQ_ITEM_MATCHES_ID", allocationSize = 1)
    @Column(name = "MATCH_ID", nullable = false)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "LOST_ID", nullable = false)
    private LostReport lostReport;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "FOUND_ID", nullable = false)
    private FoundReport foundReport;

    @Column(name = "MATCH_SCORE", nullable = false)
    private Integer matchScore;

    @Column(name = "MATCH_REASON", length = 500)
    private String matchReason;

    @Enumerated(EnumType.STRING)
    @Column(name = "MATCH_STATUS", nullable = false, length = 20)
    private MatchStatus matchStatus = MatchStatus.SUGGESTED;

    @Column(name = "CREATED_AT", nullable = false, updatable = false)
    private LocalDateTime createdAt;

    @Column(name = "UPDATED_AT", nullable = false)
    private LocalDateTime updatedAt;

    @PrePersist
    void onCreate() {
        LocalDateTime now = LocalDateTime.now();
        if (this.createdAt == null) {
            this.createdAt = now;
        }
        this.updatedAt = now;
        if (this.matchStatus == null) {
            this.matchStatus = MatchStatus.SUGGESTED;
        }
    }

    @PreUpdate
    void onUpdate() {
        this.updatedAt = LocalDateTime.now();
    }

    public Long getId() { return id; }
    public void setId(Long id) { this.id = id; }

    public LostReport getLostReport() { return lostReport; }
    public void setLostReport(LostReport lostReport) { this.lostReport = lostReport; }

    public FoundReport getFoundReport() { return foundReport; }
    public void setFoundReport(FoundReport foundReport) { this.foundReport = foundReport; }

    public Integer getMatchScore() { return matchScore; }
    public void setMatchScore(Integer matchScore) { this.matchScore = matchScore; }

    public String getMatchReason() { return matchReason; }
    public void setMatchReason(String matchReason) { this.matchReason = matchReason; }

    public MatchStatus getMatchStatus() { return matchStatus; }
    public void setMatchStatus(MatchStatus matchStatus) { this.matchStatus = matchStatus; }

    public LocalDateTime getCreatedAt() { return createdAt; }
    public void setCreatedAt(LocalDateTime createdAt) { this.createdAt = createdAt; }

    public LocalDateTime getUpdatedAt() { return updatedAt; }
    public void setUpdatedAt(LocalDateTime updatedAt) { this.updatedAt = updatedAt; }
}
