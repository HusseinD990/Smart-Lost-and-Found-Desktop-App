package com.lostandfound.model;

import java.time.LocalDate;

/** Every field is optional: null means "no filter". */
public class StatisticsFilter {
    private LocalDate from;
    private LocalDate to;
    private Integer categoryId;
    private ReportStatus status;

    public StatisticsFilter() {}

    public StatisticsFilter(LocalDate from, LocalDate to, Integer categoryId, ReportStatus status) {
        this.from = from;
        this.to = to;
        this.categoryId = categoryId;
        this.status = status;
    }

    public static StatisticsFilter none()
    {
        return new StatisticsFilter();
    }

    public LocalDate getFrom()
    {
        return from;
    }

    public void setFrom(LocalDate from)
    {
        this.from = from;
    }

    public LocalDate getTo()
    {
        return to;
    }

    public void setTo(LocalDate to)
    {
        this.to = to;
    }

    public Integer getCategoryId()
    {
        return categoryId;
    }

    public void setCategoryId(Integer categoryId)
    {
        this.categoryId = categoryId;
    }

    public ReportStatus getStatus()
    {
        return status;
    }

    public void setStatus(ReportStatus status)
    {
        this.status = status;
    }
}