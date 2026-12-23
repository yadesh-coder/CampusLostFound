package com.campus.lostfound.dto;

import java.time.LocalDate;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.PastOrPresent;
import jakarta.validation.constraints.Size;

public class LostReportRequest {

    @NotBlank(message = "Item name is required.")
    @Size(min = 2, max = 120, message = "Item name must be between 2 and 120 characters.")
    private String itemName;

    @NotBlank(message = "Category is required.")
    @Size(max = 50, message = "Category must not exceed 50 characters.")
    private String category;

    @NotBlank(message = "Description is required.")
    @Size(min = 5, max = 1000, message = "Description must be between 5 and 1000 characters.")
    private String description;

    @Size(max = 40, message = "Color must not exceed 40 characters.")
    private String color;

    @Size(max = 60, message = "Brand must not exceed 60 characters.")
    private String brand;

    @Size(max = 500, message = "Identification details must not exceed 500 characters.")
    private String identificationDetails;

    @NotBlank(message = "Lost location is required.")
    @Size(min = 2, max = 150, message = "Lost location must be between 2 and 150 characters.")
    private String lostLocation;

    @NotNull(message = "Lost date is required.")
    @PastOrPresent(message = "Lost date cannot be in the future.")
    private LocalDate lostDate;

    public String getItemName() { return itemName; }
    public void setItemName(String itemName) { this.itemName = itemName; }

    public String getCategory() { return category; }
    public void setCategory(String category) { this.category = category; }

    public String getDescription() { return description; }
    public void setDescription(String description) { this.description = description; }

    public String getColor() { return color; }
    public void setColor(String color) { this.color = color; }

    public String getBrand() { return brand; }
    public void setBrand(String brand) { this.brand = brand; }

    public String getIdentificationDetails() { return identificationDetails; }
    public void setIdentificationDetails(String identificationDetails) { this.identificationDetails = identificationDetails; }

    public String getLostLocation() { return lostLocation; }
    public void setLostLocation(String lostLocation) { this.lostLocation = lostLocation; }

    public LocalDate getLostDate() { return lostDate; }
    public void setLostDate(LocalDate lostDate) { this.lostDate = lostDate; }
}
