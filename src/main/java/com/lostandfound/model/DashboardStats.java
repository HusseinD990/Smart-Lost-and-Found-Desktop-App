package com.lostandfound.model;

import java.util.ArrayList;
import java.util.Collections;
import java.util.EnumMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/** A read-only snapshot of everything the dashboard shows. */
public class DashboardStats {
    private final int totalLost;
    private final int totalFound;
    private final int returnedItems;
    private final Map<ClaimStatus, Integer> claimsByStatus = new EnumMap<>(ClaimStatus.class);
    private final Map<String, Integer> reportsByCategory = new LinkedHashMap<>();
    private final List<DailyCount> reportsOverTime = new ArrayList<>();

    public DashboardStats(int totalLost, int totalFound, int returnedItems,
                          Map<ClaimStatus, Integer> claimsByStatus,
                          Map<String, Integer> reportsByCategory,
                          List<DailyCount> reportsOverTime) {
        this.totalLost = totalLost;
        this.totalFound = totalFound;
        this.returnedItems = returnedItems;
        this.claimsByStatus.putAll(claimsByStatus);
        this.reportsByCategory.putAll(reportsByCategory);
        this.reportsOverTime.addAll(reportsOverTime);
    }

    public int getTotalLost()
    {
        return totalLost;
    }

    public int getTotalFound()
    {
        return totalFound;
    }

    public int getReturnedItems()
    {
        return returnedItems;
    }

    /** Pending + Under Review. */
    public int getOpenClaims()
    {
        return count(ClaimStatus.PENDING) + count(ClaimStatus.UNDER_REVIEW);
    }

    /** Approved + Returned (a returned item was approved first). */
    public int getApprovedClaims()
    {
        return count(ClaimStatus.APPROVED) + count(ClaimStatus.RETURNED);
    }

    public int getRejectedClaims()
    {
        return count(ClaimStatus.REJECTED);
    }

    /** Approved / (approved + rejected), or 0 when nothing has been decided yet. */
    public double getApprovalRate()
    {
        int decided = getApprovedClaims() + getRejectedClaims();
        return decided == 0 ? 0.0 : (double) getApprovedClaims() / decided;
    }

    /** Returned found items / all found items, or 0 when there are no found reports. */
    public double getReturnRate()
    {
        return totalFound == 0 ? 0.0 : (double) returnedItems / totalFound;
    }

    public Map<ClaimStatus, Integer> getClaimsByStatus()
    {
        return Collections.unmodifiableMap(claimsByStatus);
    }

    /** Largest category first. Categories with no reports are not included. */
    public Map<String, Integer> getReportsByCategory()
    {
        return Collections.unmodifiableMap(reportsByCategory);
    }

    /** Oldest day first. Days with no reports are not included. */
    public List<DailyCount> getReportsOverTime()
    {
        return Collections.unmodifiableList(reportsOverTime);
    }

    private int count(ClaimStatus status)
    {
        return claimsByStatus.getOrDefault(status, 0);
    }
}