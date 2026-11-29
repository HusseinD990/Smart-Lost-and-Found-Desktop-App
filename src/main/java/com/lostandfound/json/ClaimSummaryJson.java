package com.lostandfound.json;

/** Claim history WITHOUT the private evidence, reason, claimant or reviewer. */
public class ClaimSummaryJson {
    public Integer claimId;
    public Integer foundReportId;
    public String status;
    public String createdAt;
    public String decisionDate;
}