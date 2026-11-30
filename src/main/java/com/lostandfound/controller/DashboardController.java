package com.lostandfound.controller;

import com.lostandfound.dashboard.ReturnRateChart;
import com.lostandfound.model.Category;
import com.lostandfound.model.ClaimStatus;
import com.lostandfound.model.DailyCount;
import com.lostandfound.model.DashboardStats;
import com.lostandfound.model.ReportStatus;
import com.lostandfound.model.StatisticsFilter;
import com.lostandfound.service.ItemReportService;
import com.lostandfound.tasks.StatisticsTask;
import com.lostandfound.util.Alerts;
import com.lostandfound.util.Session;
import javafx.animation.FadeTransition;
import javafx.fxml.FXML;
import javafx.scene.chart.BarChart;
import javafx.scene.chart.LineChart;
import javafx.scene.chart.PieChart;
import javafx.scene.chart.XYChart;
import javafx.scene.control.ComboBox;
import javafx.scene.control.DatePicker;
import javafx.scene.control.Label;
import javafx.scene.control.ProgressIndicator;
import javafx.scene.layout.HBox;
import javafx.scene.layout.VBox;
import javafx.util.Duration;

import java.time.LocalDate;
import java.time.temporal.ChronoUnit;
import java.util.List;
import java.util.Map;

/**
 * dashboard.fxml: statistics calculated in a background task and shown as numbers,
 * a PieChart, a BarChart, a LineChart and the custom Canvas chart.
 * Administrators see the whole system and can filter; users see their own data.
 */
public class DashboardController {

    @FXML private HBox filterBar;
    @FXML private DatePicker fromDate;
    @FXML private DatePicker toDate;
    @FXML private ComboBox<Category> categoryBox;
    @FXML private ComboBox<ReportStatus> statusBox;
    @FXML private Label scopeLabel;
    @FXML private ProgressIndicator loading;
    @FXML private HBox numbersBox;
    @FXML private Label lostLabel;
    @FXML private Label foundLabel;
    @FXML private Label openClaimsLabel;
    @FXML private Label returnedLabel;
    @FXML private Label decisionsLabel;
    @FXML private PieChart categoryChart;
    @FXML private BarChart<String, Number> claimsChart;
    @FXML private LineChart<Number, Number> timeChart;
    @FXML private VBox rateBox;

    private final ReturnRateChart returnRateChart = new ReturnRateChart();

    @FXML
    private void initialize()
    {
        rateBox.getChildren().add(returnRateChart);
        statusBox.getItems().addAll(ReportStatus.values());
    }

    /** Called by MainController when the tab is opened. */
    public void refresh()
    {
        boolean admin = Session.isAdmin();
        filterBar.setVisible(admin);
        filterBar.setManaged(admin);
        scopeLabel.setText(admin ? "Statistics for the whole system." : "Statistics for your own reports and claims.");
        if (admin && categoryBox.getItems().isEmpty())
        {
            categoryBox.getItems().addAll(new ItemReportService().getCategories());
        }
        loadStatistics();
    }

    @FXML
    private void onApply()
    {
        loadStatistics();
    }

    @FXML
    private void onReset()
    {
        fromDate.setValue(null);
        toDate.setValue(null);
        categoryBox.setValue(null);
        statusBox.setValue(null);
        loadStatistics();
    }

    /** Runs the statistics queries on a background thread, then shows the results. */
    private void loadStatistics()
    {
        StatisticsFilter filter = StatisticsFilter.none();
        if (Session.isAdmin())
        {
            Integer categoryId = categoryBox.getValue() == null ? null : categoryBox.getValue().getCategoryId();
            filter = new StatisticsFilter(fromDate.getValue(), toDate.getValue(), categoryId, statusBox.getValue());
        }

        StatisticsTask task = new StatisticsTask(Session.getCurrentUser(), filter);
        loading.setVisible(true);   // spinning indicator while the task runs

        task.setOnSucceeded(e -> {
            loading.setVisible(false);
            show(task.getValue());
            // Fade the numbers in when they arrive
            FadeTransition fade = new FadeTransition(Duration.millis(400), numbersBox);
            fade.setFromValue(0.2);
            fade.setToValue(1);
            fade.play();
        });
        task.setOnFailed(e -> {
            loading.setVisible(false);
            Alerts.error("Could not load statistics: " + task.getException().getMessage());
        });

        Thread thread = new Thread(task);
        thread.setDaemon(true);
        thread.start();
    }

    private void show(DashboardStats stats)
    {
        // Numbers
        lostLabel.setText(String.valueOf(stats.getTotalLost()));
        foundLabel.setText(String.valueOf(stats.getTotalFound()));
        openClaimsLabel.setText(String.valueOf(stats.getOpenClaims()));
        returnedLabel.setText(String.valueOf(stats.getReturnedItems()));
        decisionsLabel.setText(stats.getApprovedClaims() + " / " + stats.getRejectedClaims());

        // PieChart: one slice per category
        categoryChart.getData().clear();
        for (Map.Entry<String, Integer> e : stats.getReportsByCategory().entrySet())
        {
            categoryChart.getData().add(new PieChart.Data(e.getKey() + " (" + e.getValue() + ")", e.getValue()));
        }

        // BarChart: one bar per claim status
        XYChart.Series<String, Number> claims = new XYChart.Series<>();
        for (ClaimStatus s : ClaimStatus.values())
        {
            claims.getData().add(new XYChart.Data<>(s.name(), stats.getClaimsByStatus().getOrDefault(s, 0)));
        }
        claimsChart.getData().setAll(List.of(claims));

        // LineChart: lost and found reports per day (x = how many days ago)
        XYChart.Series<Number, Number> lost = new XYChart.Series<>();
        lost.setName("Lost");
        XYChart.Series<Number, Number> found = new XYChart.Series<>();
        found.setName("Found");
        for (DailyCount d : stats.getReportsOverTime())
        {
            long daysAgo = ChronoUnit.DAYS.between(d.getDate(), LocalDate.now());
            lost.getData().add(new XYChart.Data<>(-daysAgo, d.getLost()));
            found.getData().add(new XYChart.Data<>(-daysAgo, d.getFound()));
        }
        timeChart.getData().setAll(List.of(lost, found));

        // Custom Canvas chart
        returnRateChart.draw(stats.getReturnRate());
    }
}
