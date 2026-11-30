package com.lostandfound.tasks;

import com.lostandfound.model.DashboardStats;
import com.lostandfound.model.StatisticsFilter;
import com.lostandfound.model.User;
import com.lostandfound.service.StatisticsService;
import javafx.concurrent.Task;

/**
 * Calculates the dashboard numbers in the background (several database queries).
 */
public class StatisticsTask extends Task<DashboardStats> {

    private final StatisticsService statisticsService = new StatisticsService();
    private final User actor;
    private final StatisticsFilter filter;

    public StatisticsTask(User actor, StatisticsFilter filter)
    {
        this.actor = actor;
        this.filter = filter;
    }

    @Override
    protected DashboardStats call()
    {
        updateMessage("Calculating statistics...");
        updateProgress(-1, 1);
        DashboardStats stats = statisticsService.getDashboardStats(actor, filter);
        updateProgress(1, 1);
        updateMessage("Up to date");
        return stats;
    }
}
