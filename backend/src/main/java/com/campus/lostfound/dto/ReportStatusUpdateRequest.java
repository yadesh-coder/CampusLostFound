package com.campus.lostfound.dto;

import jakarta.validation.constraints.NotBlank;

public class ReportStatusUpdateRequest {

    @NotBlank(message = "Report status is required.")
    private String reportStatus;

    private String itemStatus;

    public String getReportStatus() { return reportStatus; }
    public void setReportStatus(String reportStatus) { this.reportStatus = reportStatus; }

    public String getItemStatus() { return itemStatus; }
    public void setItemStatus(String itemStatus) { this.itemStatus = itemStatus; }
}
