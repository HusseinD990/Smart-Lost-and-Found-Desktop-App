package com.lostandfound.json;

import java.util.List;

/** One report as it appears in a JSON file. Dates are ISO strings. */
public class ReportJson {
    public Integer reportId;
    public String reportType;
    public String title;
    public String description;
    public String category;            // the category NAME, not its id
    public String color;
    public String brand;
    public String distinguishingFeatures;
    public String eventDate;           // yyyy-MM-dd
    public String locationDescription;
    public String reportStatus;
    public String createdAt;           // yyyy-MM-ddTHH:mm:ss
    public List<Integer> possibleMatchIds;
}