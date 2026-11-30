package com.lostandfound.controller;

import com.lostandfound.model.Category;
import com.lostandfound.model.ItemReport;
import com.lostandfound.model.ReportStatus;
import com.lostandfound.model.ReportType;
import com.lostandfound.model.User;
import com.lostandfound.service.ClaimService;
import com.lostandfound.service.ItemReportService;
import com.lostandfound.util.Alerts;
import com.lostandfound.util.ImageUtil;
import com.lostandfound.util.Session;
import javafx.beans.property.SimpleStringProperty;
import javafx.fxml.FXML;
import javafx.scene.control.Button;
import javafx.scene.control.ButtonType;
import javafx.scene.control.ComboBox;
import javafx.scene.control.DatePicker;
import javafx.scene.control.Dialog;
import javafx.scene.control.Label;
import javafx.scene.control.TableColumn;
import javafx.scene.control.TableView;
import javafx.scene.control.TextArea;
import javafx.scene.control.TextField;
import javafx.scene.image.Image;
import javafx.scene.image.ImageView;

import java.nio.file.Path;
import java.util.List;

/**
 * reports.fxml: search and filter reports, see the details of one report,
 * and edit / delete / change status / claim it.
 */
public class ReportsController {

    // Filters
    @FXML private TextField keywordField;
    @FXML private ComboBox<String> typeBox;
    @FXML private ComboBox<Category> categoryBox;
    @FXML private ComboBox<ReportStatus> statusBox;
    @FXML private TextField colorField;
    @FXML private TextField locationField;
    @FXML private DatePicker fromDate;
    @FXML private DatePicker toDate;

    // Table
    @FXML private TableView<ItemReport> table;
    @FXML private TableColumn<ItemReport, String> typeColumn;
    @FXML private TableColumn<ItemReport, String> titleColumn;
    @FXML private TableColumn<ItemReport, String> categoryColumn;
    @FXML private TableColumn<ItemReport, String> statusColumn;
    @FXML private TableColumn<ItemReport, String> dateColumn;
    @FXML private TableColumn<ItemReport, String> locationColumn;

    // Details
    @FXML private ImageView imageView;
    @FXML private Label detailsLabel;
    @FXML private Button editButton;
    @FXML private Button deleteButton;
    @FXML private ComboBox<ReportStatus> newStatusBox;
    @FXML private Button statusButton;
    @FXML private Button claimButton;
    @FXML private Button matchesButton;

    private final ItemReportService reportService = new ItemReportService();
    private final ClaimService claimService = new ClaimService();

    @FXML
    private void initialize()
    {
        typeBox.getItems().addAll("All", "Lost", "Found");
        statusBox.getItems().addAll(ReportStatus.values());
        newStatusBox.getItems().addAll(ReportStatus.values());

        // What each column shows for a report
        typeColumn.setCellValueFactory(c -> new SimpleStringProperty(c.getValue().getReportType().name()));
        titleColumn.setCellValueFactory(c -> new SimpleStringProperty(c.getValue().getTitle()));
        categoryColumn.setCellValueFactory(c -> new SimpleStringProperty(c.getValue().getCategoryName()));
        statusColumn.setCellValueFactory(c -> new SimpleStringProperty(c.getValue().getStatus().name()));
        dateColumn.setCellValueFactory(c -> new SimpleStringProperty(c.getValue().getEventDate().toString()));
        locationColumn.setCellValueFactory(c -> new SimpleStringProperty(c.getValue().getLocation()));

        // When a row is selected, show its details
        table.getSelectionModel().selectedItemProperty().addListener((obs, oldReport, report) -> showDetails(report));
        showDetails(null);
    }

    /** Called by MainController when the tab is opened. */
    public void refresh()
    {
        if (categoryBox.getItems().isEmpty())
        {
            categoryBox.getItems().addAll(reportService.getCategories());
        }
        onSearch();
    }

    // ---------- Search ----------

    @FXML
    private void onSearch()
    {
        ReportType type = null;
        if ("Lost".equals(typeBox.getValue())) type = ReportType.LOST;
        if ("Found".equals(typeBox.getValue())) type = ReportType.FOUND;

        Category category = categoryBox.getValue();
        Integer categoryId = (category == null) ? null : category.getCategoryId();

        try
        {
            // Every filter is optional: null / empty means "any"
            List<ItemReport> results = reportService.search(
                    keywordField.getText(), categoryId, fromDate.getValue(), toDate.getValue(),
                    locationField.getText(), colorField.getText(), statusBox.getValue(), type);
            table.getItems().setAll(results);
        }
        catch (Exception e)
        {
            Alerts.error(e.getMessage());   // e.g. "The start date must be before the end date"
        }
    }

    @FXML
    private void onClear()
    {
        keywordField.clear();
        colorField.clear();
        locationField.clear();
        typeBox.setValue(null);
        categoryBox.setValue(null);
        statusBox.setValue(null);
        fromDate.setValue(null);
        toDate.setValue(null);
        onSearch();
    }

    // ---------- Details ----------

    private void showDetails(ItemReport r)
    {
        // Disable every action until we know who can do what
        editButton.setDisable(true);
        deleteButton.setDisable(true);
        statusButton.setDisable(true);
        claimButton.setDisable(true);
        matchesButton.setDisable(true);
        imageView.setImage(null);

        if (r == null)
        {
            detailsLabel.setText("Select a report.");
            return;
        }

        detailsLabel.setText(
                r.getReportType() + " - " + r.getTitle() + "\n"
              + "Status: " + r.getStatus() + "\n"
              + "Category: " + r.getCategoryName() + "\n"
              + r.getDateLabel() + ": " + r.getEventDate() + "\n"
              + "Location: " + text(r.getLocation()) + "\n"
              + "Color: " + text(r.getColor()) + "   Brand: " + text(r.getBrand()) + "\n"
              + "Description: " + text(r.getDescription()) + "\n"
              + "Features: " + text(r.getDistinguishingFeatures()) + "\n"
              + "Created: " + r.getCreatedAt().toLocalDate() + "\n"
              + "Last updated: " + r.getUpdatedAt().toLocalDate());

        // The photo is loaded in the background (last argument = true), so the UI doesn't wait for it
        Path photo = ImageUtil.resolve(r.getImagePath());
        if (photo != null)
        {
            imageView.setImage(new Image(photo.toUri().toString(), 600, 400, true, true, true));
        }

        // Who can do what
        User me = Session.getCurrentUser();
        boolean isOwner = r.getUserId() == me.getUserId();
        boolean canManage = isOwner || me.isAdmin();
        editButton.setDisable(!canManage);
        deleteButton.setDisable(!canManage);
        statusButton.setDisable(!canManage);
        newStatusBox.setValue(r.getStatus());
        claimButton.setDisable(!(r.getReportType() == ReportType.FOUND && r.isOpen() && !isOwner));
        matchesButton.setDisable(!(r.getReportType() == ReportType.LOST && isOwner && r.isOpen()));
    }

    private static String text(String value)
    {
        return (value == null || value.isBlank()) ? "-" : value;
    }

    private ItemReport selected()
    {
        return table.getSelectionModel().getSelectedItem();
    }

    // ---------- Actions ----------

    @FXML
    private void onEdit()
    {
        MainController.editReport(selected());
    }

    @FXML
    private void onDelete()
    {
        ItemReport r = selected();
        if (Alerts.confirm("Delete \"" + r.getTitle() + "\"?"))
        {
            try
            {
                reportService.deleteReport(Session.getCurrentUser(), r.getReportId());
                onSearch();
            }
            catch (Exception e)
            {
                Alerts.error(e.getMessage());
            }
        }
    }

    @FXML
    private void onChangeStatus()
    {
        try
        {
            reportService.changeStatus(Session.getCurrentUser(), selected().getReportId(), newStatusBox.getValue());
            onSearch();
        }
        catch (Exception e)
        {
            Alerts.error(e.getMessage());   // e.g. only admins can set RETURNED
        }
    }

    @FXML
    private void onClaim()
    {
        // Private ownership explanation: only administrators will read it
        TextArea explanation = new TextArea();
        explanation.setPromptText("Explain how you can prove it's yours (marks, contents, serial number...)");
        Dialog<ButtonType> dialog = new Dialog<>();
        dialog.setTitle("Claim this item");
        dialog.setHeaderText("Private: only administrators can read this.");
        dialog.getDialogPane().setContent(explanation);
        dialog.getDialogPane().getButtonTypes().addAll(ButtonType.OK, ButtonType.CANCEL);

        if (dialog.showAndWait().orElse(ButtonType.CANCEL) == ButtonType.OK)
        {
            try
            {
                claimService.submitClaim(Session.getCurrentUser(), selected().getReportId(), explanation.getText());
                Alerts.info("Claim submitted. Follow it in the Claims tab.");
            }
            catch (Exception e)
            {
                Alerts.error(e.getMessage());   // e.g. explanation too short, already claimed
            }
        }
    }

    @FXML
    private void onFindMatches()
    {
        MainController.showMatchesFor(selected());
    }
}
