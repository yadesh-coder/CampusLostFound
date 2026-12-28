package com.campus.lostfound.dto;

import java.time.LocalDate;
import java.time.LocalDateTime;

import com.campus.lostfound.entity.FoundReport;
import com.campus.lostfound.entity.Item;
import com.campus.lostfound.entity.ItemStatus;
import com.campus.lostfound.entity.LostReport;
import com.campus.lostfound.entity.User;

public record SearchResultItemResponse(
        String reportType,
        Long reportId,
        Long itemId,
        String itemName,
        String category,
        String description,
        String color,
        String brand,
        String imageUrl,
        ItemStatus itemStatus,
        String location,
        LocalDate reportDate,
        String reportStatus,
        Long reporterId,
        String reporterName,
        String reporterUsername,
        LocalDateTime createdAt
) {
    public static SearchResultItemResponse fromLost(LostReport report) {
        Item item = report.getItem();
        User reporter = report.getReporter();
        return new SearchResultItemResponse(
                "LOST",
                report.getId(),
                item.getId(),
                item.getItemName(),
                item.getCategory(),
                item.getDescription(),
                item.getColor(),
                item.getBrand(),
                toImageUrl(item.getImagePath()),
                item.getStatus(),
                report.getLostLocation(),
                report.getLostDate(),
                report.getReportStatus().name(),
                reporter.getId(),
                reporter.getFullName(),
                reporter.getUsername(),
                report.getCreatedAt()
        );
    }

    public static SearchResultItemResponse fromFound(FoundReport report) {
        Item item = report.getItem();
        User reporter = report.getReporter();
        return new SearchResultItemResponse(
                "FOUND",
                report.getId(),
                item.getId(),
                item.getItemName(),
                item.getCategory(),
                item.getDescription(),
                item.getColor(),
                item.getBrand(),
                toImageUrl(item.getImagePath()),
                item.getStatus(),
                report.getFoundLocation(),
                report.getFoundDate(),
                report.getReportStatus().name(),
                reporter.getId(),
                reporter.getFullName(),
                reporter.getUsername(),
                report.getCreatedAt()
        );
    }

    private static String toImageUrl(String imagePath) {
        return (imagePath == null || imagePath.isBlank()) ? null : "/api/uploads/" + imagePath;
    }
}
