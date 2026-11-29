package com.lostandfound.service;

import com.lostandfound.dao.StatisticsDAO;
import com.lostandfound.model.ClaimStatus;
import com.lostandfound.model.DailyCount;
import com.lostandfound.model.DashboardStats;
import com.lostandfound.model.ReportStatus;
import com.lostandfound.model.ReportType;
import com.lostandfound.model.StatisticsFilter;
import com.lostandfound.model.User;

import java.util.List;
import java.util.Map;

public class StatisticsService {

    private final StatisticsDAO statisticsDAO = new StatisticsDAO();

    /**
     * Administrators get system-wide numbers; everyone else gets only their own reports and claims.
     * Runs several queries, so call it from a background Task.
     */
    public DashboardStats getDashboardStats(User actor, StatisticsFilter filter)
    {
        if (actor == null)
        {
            throw new AuthorizationException("You must be logged in");
        }
        StatisticsFilter f = (filter == null) ? StatisticsFilter.none() : filter;
        if (f.getFrom() != null && f.getTo() != null && f.getFrom().isAfter(f.getTo()))
        {
            throw new ServiceException("The start date must be before the end date");
        }

        Integer scope = actor.isAdmin() ? null : actor.getUserId();

        int lost = statisticsDAO.countReports(f, scope, ReportType.LOST, null);
        int found = statisticsDAO.countReports(f, scope, ReportType.FOUND, null);
        int returned = statisticsDAO.countReports(f, scope, ReportType.FOUND, ReportStatus.RETURNED);
        Map<ClaimStatus, Integer> claims = statisticsDAO.claimCountsByStatus(f, scope);
        Map<String, Integer> byCategory = statisticsDAO.reportsByCategory(f, scope);
        List<DailyCount> overTime = statisticsDAO.reportsPerDay(f, scope);

        return new DashboardStats(lost, found, returned, claims, byCategory, overTime);
    }
}