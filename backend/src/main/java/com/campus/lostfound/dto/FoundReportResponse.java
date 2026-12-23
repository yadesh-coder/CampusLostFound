package com.campus.lostfound.dto;

import java.time.LocalDate;
import java.time.LocalDateTime;

import com.campus.lostfound.entity.FoundReport;
import com.campus.lostfound.entity.FoundReportStatus;
import com.campus.lostfound.entity.Item;
import com.campus.lostfound.entity.ItemStatus;
import com.campus.lostfound.entity.User;

public record FoundReportResponse(
        Long foundId,
        Long itemId,
        String itemName,
        String category,
        String description,
        String color,
        String brand,
        String identificationDetails,
        String imageUrl,
        ItemStatus itemStatus,
        String foundLocation,
        LocalDate foundDate,
        FoundReportStatus reportStatus,
        Long reporterId,
        String reporterName,
        String reporterUsername,
        LocalDateTime createdAt,
        LocalDateTime updatedAt
) {
    public static FoundReportResponse from(FoundReport report) {
        Item item = report.getItem();
        User reporter = report.getReporter();
        String imgUrl = (item.getImagePath() == null || item.getImagePath().isBlank())
                ? null
                : "/api/uploads/" + item.getImagePath();

        return new FoundReportResponse(
                report.getId(),
                item.getId(),
                item.getItemName(),
                item.getCategory(),
                item.getDescription(),
                item.getColor(),
                item.getBrand(),
                item.getIdentificationDetails(),
                imgUrl,
                item.getStatus(),
                report.getFoundLocation(),
                report.getFoundDate(),
                report.getReportStatus(),
                reporter.getId(),
                reporter.getFullName(),
                reporter.getUsername(),
                report.getCreatedAt(),
                report.getUpdatedAt()
        );
    }
}
