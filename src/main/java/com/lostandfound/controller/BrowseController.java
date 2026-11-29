package com.lostandfound.controller;

import com.lostandfound.model.Category;
import com.lostandfound.model.ItemReport;
import com.lostandfound.model.ReportStatus;
import com.lostandfound.model.ReportType;
import com.lostandfound.service.ItemReportService;
import com.lostandfound.util.FxUtil;
import com.lostandfound.util.Session;
import com.lostandfound.view.components.ReportCard;
import javafx.fxml.FXML;
import javafx.scene.control.Button;
import javafx.scene.control.CheckBox;
import javafx.scene.control.ComboBox;
import javafx.scene.control.DatePicker;
import javafx.scene.control.Label;
import javafx.scene.control.ProgressIndicator;
import javafx.scene.control.TextField;
import javafx.scene.layout.FlowPane;

import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;
import java.util.stream.Collectors;

/**
 * Gallery of reports with search and filters. Every filter is optional.
 */
public class BrowseController {

    private static final String ANY_TYPE = "All types";
    private static final String ANY_STATUS = "Any status";
    private static final Category ANY_CATEGORY = new Category(0, "All categories", null);

    @FXML private TextField keywordField;
    @FXML private ComboBox<String> typeBox;
    @FXML private ComboBox<Category> categoryBox;
    @FXML private ComboBox<String> statusBox;
    @FXML private TextField colorField;
    @FXML private TextField locationField;
    @FXML private DatePicker fromDate;
    @FXML private DatePicker toDate;
    @FXML private CheckBox onlyMineBox;
    @FXML private Button searchButton;
    @FXML private Label resultLabel;
    @FXML private ProgressIndicator spinner;
    @FXML private FlowPane resultsPane;
    @FXML private Label emptyLabel;

    private final ItemReportService reportService = new ItemReportService();

    @FXML
    private void initialize()
    {
        typeBox.getItems().setAll(ANY_TYPE, "Lost", "Found");

        statusBox.getItems().add(ANY_STATUS);
        for (ReportStatus s : ReportStatus.values())
        {
            statusBox.getItems().add(FxUtil.pretty(s));
        }

        categoryBox.getItems().add(ANY_CATEGORY);
        FxUtil.runInBackground(reportService::getCategories,
                categories -> categoryBox.getItems().addAll(categories));

        resetFilters();
        keywordField.setOnAction(e -> onSearch());
        onSearch();
    }

    /** Lets other pages open the browser already filtered, e.g. "my reports". */
    public void showOnlyMine()
    {
        onlyMineBox.setSelected(true);
        onSearch();
    }

    @FXML
    private void onReset()
    {
        resetFilters();
        onSearch();
    }

    private void resetFilters()
    {
        keywordField.clear();
        colorField.clear();
        locationField.clear();
        fromDate.setValue(null);
        toDate.setValue(null);
        onlyMineBox.setSelected(false);
        typeBox.getSelectionModel().select(ANY_TYPE);
        statusBox.getSelectionModel().select(ANY_STATUS);
        categoryBox.getSelectionModel().select(ANY_CATEGORY);
    }

    @FXML
    private void onSearch()
    {
        // Read every filter on the UI thread, then search in the background
        String keyword = FxUtil.clean(keywordField.getText());
        Integer categoryId = selectedCategoryId();
        LocalDate from = fromDate.getValue();
        LocalDate to = toDate.getValue();
        String location = FxUtil.clean(locationField.getText());
        String color = FxUtil.clean(colorField.getText());
        ReportStatus status = selectedStatus();
        ReportType type = selectedType();
        boolean onlyMine = onlyMineBox.isSelected();
        int myId = Session.getCurrentUser().getUserId();

        setLoading(true);
        FxUtil.runInBackground(() -> {
            List<ItemReport> results = reportService.search(keyword, categoryId, from, to, location, color, status, type);
            if (onlyMine)
            {
                results = results.stream().filter(r -> r.getUserId() == myId).collect(Collectors.toList());
            }
            return results;
        }, this::showResults, error -> {
            setLoading(false);
            FxUtil.showError(error);
        });
    }

    private void showResults(List<ItemReport> reports)
    {
        setLoading(false);
        List<ReportCard> cards = new ArrayList<>();
        for (ItemReport r : reports)
        {
            cards.add(new ReportCard(r, report -> MainController.get().openReportDetail(report.getReportId())));
        }
        resultsPane.getChildren().setAll(cards);
        emptyLabel.setVisible(reports.isEmpty());
        resultLabel.setText(reports.size() == 1 ? "1 report" : reports.size() + " reports");
    }

    private Integer selectedCategoryId()
    {
        Category c = categoryBox.getValue();
        return (c == null || c == ANY_CATEGORY) ? null : c.getCategoryId();
    }

    private ReportType selectedType()
    {
        String t = typeBox.getValue();
        if ("Lost".equals(t))
        {
            return ReportType.LOST;
        }
        if ("Found".equals(t))
        {
            return ReportType.FOUND;
        }
        return null;
    }

    private ReportStatus selectedStatus()
    {
        int index = statusBox.getSelectionModel().getSelectedIndex();
        // index 0 is "Any status"; the rest follow ReportStatus.values() order
        return index <= 0 ? null : ReportStatus.values()[index - 1];
    }

    private void setLoading(boolean loading)
    {
        searchButton.setDisable(loading);
        spinner.setVisible(loading);
    }
}
