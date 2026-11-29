package com.lostandfound.json;

import java.util.List;

/** The top-level structure of every export file. */
public class ExportFile {
    public Integer version;
    public String exportedAt;
    public List<ReportJson> reports;
    public List<ClaimSummaryJson> claimSummaries;   // only in administrator exports
}