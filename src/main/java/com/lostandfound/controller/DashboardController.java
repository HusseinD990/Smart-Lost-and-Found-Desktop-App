package com.lostandfound.controller;

import com.lostandfound.animation.AnimatedProgressBar;
import com.lostandfound.dashboard.RateGauge;
import com.lostandfound.model.Activity;
import com.lostandfound.model.Category;
import com.lostandfound.model.ClaimStatus;
import com.lostandfound.model.DailyCount;
import com.lostandfound.model.DashboardStats;
import com.lostandfound.model.ReportStatus;
import com.lostandfound.model.StatisticsFilter;
import com.lostandfound.model.User;
import com.lostandfound.service.ActivityService;
import com.lostandfound.service.ItemReportService;
import com.lostandfound.tasks.BackgroundExecutor;
import com.lostandfound.tasks.StatisticsTask;
import com.lostandfound.util.FxUtil;
import com.lostandfound.util.Session;
import com.lostandfound.view.components.ActivityTimeline;
import javafx.collections.FXCollections;
import javafx.collections.ObservableList;
import javafx.fxml.FXML;
import javafx.util.StringConverter;
import javafx.scene.chart.BarChart;
import javafx.scene.chart.CategoryAxis;
import javafx.scene.chart.LineChart;
import javafx.scene.chart.NumberAxis;
import javafx.scene.chart.PieChart;
import javafx.scene.chart.XYChart;
import javafx.scene.control.Button;
import javafx.scene.control.ComboBox;
import javafx.scene.control.DatePicker;
import javafx.scene.control.Label;
import javafx.scene.layout.HBox;
import javafx.scene.layout.VBox;

import java.time.DayOfWeek;
import java.time.LocalDate;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;

/**
 * Dashboard: key numbers, charts (line, pie, bar), two hand-drawn Canvas gauges,
 * recent activity and quick actions. Admins see the whole system and can filter it;
 * other users see their own reports and claims.
 *
 * The statistics are calculated by a StatisticsTask on a background thread.
 */
public class DashboardController {

    private static final String ANY_STATUS = "Any status";
    private static final Category ANY_CATEGORY = new Category(0, "All categories", null);
    private static final DateTimeFormatter DAY = DateTimeFormatter.ofPattern("d MMM");

    @FXML private Label welcomeLabel;
    @FXML private Label scopeLabel;
    @FXML private HBox filterBar;
    @FXML private DatePicker fromDate;
    @FXML private DatePicker toDate;
    @FXML private ComboBox<Category> categoryBox;
    @FXML private ComboBox<String> statusBox;
    @FXML private Button applyButton;
    @FXML private VBox progressBox;
    @FXML private Label lostValue;
    @FXML private Label foundValue;
    @FXML private Label claimsValue;
    @FXML private Label returnedValue;
    @FXML private LineChart<Number, Number> overTimeChart;
    @FXML private NumberAxis overTimeX;
    @FXML private NumberAxis overTimeY;
    @FXML private VBox gaugeBox;
    @FXML private PieChart categoryChart;
    @FXML private Label categoryEmpty;
    @FXML private BarChart<String, Number> claimsChart;
    @FXML private VBox activityBox;

    private final ActivityService activityService = new ActivityService();
    private final ItemReportService reportService = new ItemReportService();
    private final ActivityTimeline timeline = new ActivityTimeline();
    private final RateGauge returnGauge = new RateGauge("Item return rate", 250, 210);
    private final RateGauge approvalGauge = new RateGauge("Claim approval rate", 250, 210);

    // The series are created once and only their data changes, so the colors stay the same
    private final XYChart.Series<Number, Number> lostSeries = new XYChart.Series<>();
    private final XYChart.Series<Number, Number> foundSeries = new XYChart.Series<>();
    private List<String> periodLabels = List.of(); // x = 0, 1, 2 ... -> "wk 2 Nov", ...
    private final XYChart.Series<String, Number> claimSeries = new XYChart.Series<>();

    private StatisticsTask currentTask;

    @FXML
    private void initialize()
    {
        User me = Session.getCurrentUser();
        String firstName = me.getFullName().trim().split("\\s+")[0];
        welcomeLabel.setText("Welcome back, " + firstName + "!");
        scopeLabel.setText(me.isAdmin()
                ? "Statistics for the whole system. Use the filters to narrow them down."
                : "Statistics for your own reports and claims.");

        // Only administrators get the filters
        filterBar.setVisible(me.isAdmin());
        filterBar.setManaged(me.isAdmin());
        if (me.isAdmin())
        {
            setUpFilters();
        }

        gaugeBox.getChildren().addAll(returnGauge, approvalGauge);

        lostSeries.setName("Lost");
        foundSeries.setName("Found");
        overTimeChart.setAnimated(false); // points jump straight to their new day/week
        // The x axis is numeric (0, 1, 2, ...) and shows the period label for each number.
        // (A CategoryAxis keeps stale labels in JavaFX when the categories change.)
        overTimeX.setTickLabelFormatter(new StringConverter<>() {
            @Override
            public String toString(Number n)
            {
                int i = (int) Math.round(n.doubleValue());
                return (i >= 0 && i < periodLabels.size() && Math.abs(n.doubleValue() - i) < 0.01) ? periodLabels.get(i) : "";
            }

            @Override
            public Number fromString(String s)
            {
                return periodLabels.indexOf(s);
            }
        });
        overTimeChart.getData().setAll(List.of(lostSeries, foundSeries));
        claimsChart.getData().setAll(List.of(claimSeries));
        activityBox.getChildren().add(timeline);

        loadStatistics();
        loadActivity(me);
    }

    // ---- Filters (admins) ------------------------------------------------

    private void setUpFilters()
    {
        statusBox.getItems().add(ANY_STATUS);
        for (ReportStatus s : ReportStatus.values())
        {
            statusBox.getItems().add(FxUtil.pretty(s));
        }
        statusBox.getSelectionModel().select(ANY_STATUS);

        categoryBox.getItems().add(ANY_CATEGORY);
        categoryBox.getSelectionModel().select(ANY_CATEGORY);
        FxUtil.runInBackground(reportService::getCategories, categories -> categoryBox.getItems().addAll(categories));
    }

    @FXML
    private void onApplyFilters()
    {
        loadStatistics();
    }

    @FXML
    private void onResetFilters()
    {
        fromDate.setValue(null);
        toDate.setValue(null);
        categoryBox.getSelectionModel().select(ANY_CATEGORY);
        statusBox.getSelectionModel().select(ANY_STATUS);
        loadStatistics();
    }

    private StatisticsFilter currentFilter()
    {
        if (!Session.isAdmin())
        {
            return StatisticsFilter.none();
        }
        Category c = categoryBox.getValue();
        Integer categoryId = (c == null || c == ANY_CATEGORY) ? null : c.getCategoryId();
        int statusIndex = statusBox.getSelectionModel().getSelectedIndex();
        ReportStatus status = statusIndex <= 0 ? null : ReportStatus.values()[statusIndex - 1];
        return new StatisticsFilter(fromDate.getValue(), toDate.getValue(), categoryId, status);
    }

    // ---- Statistics (background task) ------------------------------------

    private void loadStatistics()
    {
        if (currentTask != null && currentTask.isRunning())
        {
            currentTask.cancel();
        }
        StatisticsTask task = new StatisticsTask(Session.getCurrentUser(), currentFilter());
        currentTask = task;

        AnimatedProgressBar bar = new AnimatedProgressBar();
        bar.getStyleClass().add("thin-progress");
        bar.track(task);
        progressBox.getChildren().setAll(bar);
        applyButton.setDisable(true);

        task.setOnSucceeded(e -> {
            applyButton.setDisable(false);
            progressBox.getChildren().clear();
            show(task.getValue());
        });
        task.setOnFailed(e -> {
            applyButton.setDisable(false);
            progressBox.getChildren().clear();
            FxUtil.showError(task.getException());
        });
        task.setOnCancelled(e -> applyButton.setDisable(false));
        BackgroundExecutor.execute(task);
    }

    private void show(DashboardStats stats)
    {
        lostValue.setText(String.valueOf(stats.getTotalLost()));
        foundValue.setText(String.valueOf(stats.getTotalFound()));
        claimsValue.setText(String.valueOf(stats.getOpenClaims()));
        returnedValue.setText(String.valueOf(stats.getReturnedItems()));

        returnGauge.setValue(stats.getReturnRate(),
                stats.getReturnedItems() + " of " + stats.getTotalFound() + " found items returned");
        int decided = stats.getApprovedClaims() + stats.getRejectedClaims();
        approvalGauge.setValue(stats.getApprovalRate(),
                decided == 0 ? "no claims decided yet" : stats.getApprovedClaims() + " of " + decided + " decided claims");

        showOverTime(stats.getReportsOverTime());
        showCategories(stats.getReportsByCategory());
        showClaims(stats.getClaimsByStatus());
    }

    /**
     * Lost and found reports over time. Short ranges are shown per day; longer ranges
     * (more than 3 weeks) are grouped per week so the lines stay readable.
     * Days without reports count as 0 so the lines are continuous.
     */
    private void showOverTime(List<DailyCount> days)
    {
        List<XYChart.Data<Number, Number>> lost = new ArrayList<>();
        List<XYChart.Data<Number, Number>> found = new ArrayList<>();
        List<String> labels = new ArrayList<>();

        if (!days.isEmpty())
        {
            LocalDate first = days.get(0).getDate();
            LocalDate last = days.get(days.size() - 1).getDate();
            boolean weekly = first.isBefore(last.minusDays(21));
            int step = weekly ? 7 : 1;
            if (weekly)
            {
                first = first.with(DayOfWeek.MONDAY); // weeks start on Monday
            }

            for (LocalDate start = first; !start.isAfter(last); start = start.plusDays(step))
            {
                LocalDate end = start.plusDays(step); // exclusive
                int lostCount = 0;
                int foundCount = 0;
                for (DailyCount d : days)
                {
                    if (!d.getDate().isBefore(start) && d.getDate().isBefore(end))
                    {
                        lostCount += d.getLost();
                        foundCount += d.getFound();
                    }
                }
                int x = labels.size();
                labels.add((weekly ? "wk " : "") + start.format(DAY));
                lost.add(new XYChart.Data<>(x, lostCount));
                found.add(new XYChart.Data<>(x, foundCount));
            }
        }
        int max = 0;
        for (int i = 0; i < labels.size(); i++)
        {
            max = Math.max(max, Math.max(lost.get(i).getYValue().intValue(), found.get(i).getYValue().intValue()));
        }
        periodLabels = labels;
        overTimeX.setAutoRanging(false);
        overTimeX.setLowerBound(-0.5);
        overTimeX.setUpperBound(Math.max(0.5, labels.size() - 0.5));
        // Label every period, or every 2nd/3rd one when there are many
        overTimeX.setTickUnit(Math.max(1, (int) Math.ceil(labels.size() / 10.0)));
        fitIntegerAxis(overTimeY, max);
        lostSeries.getData().setAll(lost);
        foundSeries.getData().setAll(found);
    }

    /**
     * Counts are whole numbers: fix the axis to 0..max with a whole-number step,
     * instead of letting JavaFX pick steps like 0.25.
     */
    private static void fitIntegerAxis(NumberAxis axis, int max)
    {
        int upper = Math.max(1, max);
        int step = Math.max(1, (int) Math.ceil(upper / 5.0));
        upper = ((upper + step - 1) / step) * step; // round up to a multiple of the step
        axis.setAutoRanging(false);
        axis.setLowerBound(0);
        axis.setUpperBound(upper);
        axis.setTickUnit(step);
        axis.setMinorTickVisible(false);
    }

    /**
     * Sets the category labels before the data: replacing data on an animated chart
     * otherwise leaves the old (or no) labels on the CategoryAxis.
     */
    private static void setCategories(XYChart<String, Number> chart, List<String> labels)
    {
        CategoryAxis axis = (CategoryAxis) chart.getXAxis();
        axis.setAnimated(false);
        axis.setAutoRanging(false); // use exactly these categories, don't recompute from old data
        axis.setCategories(FXCollections.observableArrayList(labels));
        chart.requestLayout();
    }

    private void showCategories(Map<String, Integer> byCategory)
    {
        ObservableList<PieChart.Data> slices = FXCollections.observableArrayList();
        int total = byCategory.values().stream().mapToInt(Integer::intValue).sum();
        for (Map.Entry<String, Integer> e : byCategory.entrySet())
        {
            long percent = Math.round(100.0 * e.getValue() / total);
            slices.add(new PieChart.Data(e.getKey() + " (" + e.getValue() + ", " + percent + "%)", e.getValue()));
        }
        categoryChart.setData(slices);
        boolean empty = slices.isEmpty();
        categoryChart.setVisible(!empty);
        categoryChart.setManaged(!empty);
        categoryEmpty.setVisible(empty);
        categoryEmpty.setManaged(empty);
    }

    private void showClaims(Map<ClaimStatus, Integer> byStatus)
    {
        List<XYChart.Data<String, Number>> bars = new ArrayList<>();
        for (ClaimStatus s : ClaimStatus.values())
        {
            bars.add(new XYChart.Data<>(FxUtil.pretty(s), byStatus.getOrDefault(s, 0)));
        }
        setCategories(claimsChart, bars.stream().map(XYChart.Data::getXValue).toList());
        fitIntegerAxis((NumberAxis) claimsChart.getYAxis(),
                bars.stream().mapToInt(d -> d.getYValue().intValue()).max().orElse(0));
        claimSeries.getData().setAll(bars);
        // Color each bar like the status badges
        for (XYChart.Data<String, Number> d : bars)
        {
            String styleClass = "bar-" + d.getXValue().toLowerCase().replace(' ', '-');
            if (d.getNode() != null)
            {
                d.getNode().getStyleClass().add(styleClass);
            }
            else
            {
                d.nodeProperty().addListener((obs, old, node) -> node.getStyleClass().add(styleClass));
            }
        }
    }

    // ---- Activity --------------------------------------------------------

    private void loadActivity(User me)
    {
        Label loading = new Label("Loading...");
        loading.getStyleClass().add("muted");
        timeline.getChildren().setAll(loading);
        FxUtil.runInBackground(() -> activityService.getRecentActivity(me, 8),
                (List<Activity> list) -> timeline.setActivities(list),
                error -> timeline.setActivities(List.of()));
    }

    // ---- Quick actions ---------------------------------------------------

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
    private void onFindMatches()
    {
        MainController.get().showMatches();
    }
}
