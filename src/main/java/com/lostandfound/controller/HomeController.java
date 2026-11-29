package com.lostandfound.controller;

import com.lostandfound.model.Activity;
import com.lostandfound.model.DashboardStats;
import com.lostandfound.model.StatisticsFilter;
import com.lostandfound.model.User;
import com.lostandfound.service.ActivityService;
import com.lostandfound.service.StatisticsService;
import com.lostandfound.util.FxUtil;
import com.lostandfound.util.Session;
import com.lostandfound.view.components.ActivityTimeline;
import javafx.fxml.FXML;
import javafx.scene.control.Label;
import javafx.scene.layout.VBox;

import java.util.List;

/**
 * Home page shown right after login: key numbers, recent activity and quick actions.
 */
public class HomeController {

    @FXML private Label welcomeLabel;
    @FXML private Label scopeLabel;
    @FXML private Label lostValue;
    @FXML private Label foundValue;
    @FXML private Label claimsValue;
    @FXML private Label returnedValue;
    @FXML private VBox activityBox;

    private final StatisticsService statisticsService = new StatisticsService();
    private final ActivityService activityService = new ActivityService();
    private final ActivityTimeline timeline = new ActivityTimeline();

    @FXML
    private void initialize()
    {
        User me = Session.getCurrentUser();
        String firstName = me.getFullName().trim().split("\\s+")[0];
        welcomeLabel.setText("Welcome back, " + firstName + "!");
        scopeLabel.setText(me.isAdmin()
                ? "Numbers for the whole system."
                : "Numbers for your own reports and claims.");

        activityBox.getChildren().add(timeline);
        Label loading = new Label("Loading...");
        loading.getStyleClass().add("muted");
        timeline.getChildren().add(loading);

        FxUtil.runInBackground(() -> statisticsService.getDashboardStats(me, StatisticsFilter.none()),
                this::showStats, error -> { });
        FxUtil.runInBackground(() -> activityService.getRecentActivity(me, 8),
                (List<Activity> list) -> timeline.setActivities(list),
                error -> timeline.setActivities(List.of()));
    }

    private void showStats(DashboardStats stats)
    {
        lostValue.setText(String.valueOf(stats.getTotalLost()));
        foundValue.setText(String.valueOf(stats.getTotalFound()));
        claimsValue.setText(String.valueOf(stats.getOpenClaims()));
        returnedValue.setText(String.valueOf(stats.getReturnedItems()));
    }

    @FXML
    private void onReportLost()
    {
        MainController.get().showReportLost();
    }

    @FXML
    private void onReportFound()
    {
        MainController.get().showReportFound();
    }

    @FXML
    private void onMyReports()
    {
        MainController.get().showMyReports();
    }

    @FXML
    private void onBrowse()
    {
        MainController.get().showBrowse();
    }
}
