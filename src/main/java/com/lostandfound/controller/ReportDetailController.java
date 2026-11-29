package com.lostandfound.controller;

import com.lostandfound.model.ItemReport;
import com.lostandfound.model.ReportStatus;
import com.lostandfound.model.User;
import com.lostandfound.service.ItemReportService;
import com.lostandfound.util.FxUtil;
import com.lostandfound.util.ImagePreview;
import com.lostandfound.util.Session;
import com.lostandfound.view.components.Badges;
import javafx.fxml.FXML;
import javafx.scene.control.Button;
import javafx.scene.control.ComboBox;
import javafx.scene.control.Label;
import javafx.scene.control.ListCell;
import javafx.scene.control.ProgressIndicator;
import javafx.scene.image.Image;
import javafx.scene.image.ImageView;
import javafx.scene.layout.GridPane;
import javafx.scene.layout.HBox;
import javafx.scene.layout.VBox;

import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.List;

/**
 * Full view of one report. Owners and admins can edit, delete and change the status.
 */
public class ReportDetailController {

    private static final DateTimeFormatter DATE = DateTimeFormatter.ofPattern("d MMMM yyyy");
    private static final DateTimeFormatter DATE_TIME = DateTimeFormatter.ofPattern("d MMM yyyy, HH:mm");

    @FXML private ProgressIndicator spinner;
    @FXML private HBox badgeBox;
    @FXML private Label titleLabel;
    @FXML private Label metaLabel;
    @FXML private ImageView imageView;
    @FXML private Label noImageLabel;
    @FXML private GridPane detailsGrid;
    @FXML private VBox ownerActions;
    @FXML private ComboBox<ReportStatus> statusBox;
    @FXML private Button applyStatusButton;
    @FXML private HBox otherActions;
    @FXML private VBox extraSections;

    private final ItemReportService reportService = new ItemReportService();

    private ItemReport report;

    @FXML
    private void initialize()
    {
        spinner.setVisible(false);
        ownerActions.setVisible(false);
        ownerActions.setManaged(false);

        // Show "Under review"-style names in the status box
        statusBox.setCellFactory(list -> new StatusCell());
        statusBox.setButtonCell(new StatusCell());
    }

    /** Loads the report with this id and shows it. */
    public void init(int reportId)
    {
        spinner.setVisible(true);
        FxUtil.runInBackground(() -> reportService.getReport(reportId), this::show, error -> {
            spinner.setVisible(false);
            FxUtil.showError(error);
            MainController.get().goBack();
        });
    }

    private void show(ItemReport r)
    {
        this.report = r;
        spinner.setVisible(false);
        User me = Session.getCurrentUser();
        boolean isOwner = r.getUserId() == me.getUserId();

        badgeBox.getChildren().setAll(Badges.forType(r.getReportType()), Badges.forStatus(r.getStatus()));
        titleLabel.setText(r.getTitle());
        metaLabel.setText((isOwner ? "Reported by you" : "Report #" + r.getReportId())
                + "  ·  created " + format(r.getCreatedAt())
                + "  ·  last updated " + format(r.getUpdatedAt()));

        Image image = ImagePreview.load(r.getImagePath(), 680, 560);
        imageView.setImage(image);
        noImageLabel.setVisible(image == null);

        fillDetails(r);

        boolean canManage = isOwner || me.isAdmin();
        ownerActions.setVisible(canManage);
        ownerActions.setManaged(canManage);
        if (canManage)
        {
            statusBox.getItems().setAll(allowedStatuses(me));
            statusBox.getSelectionModel().select(r.getStatus());
        }

        otherActions.getChildren().clear();
        extraSections.getChildren().clear();
        addFeatureSections(r, isOwner);
    }

    /** Hook for later features (claims, matching) to add their buttons and sections. */
    protected void addFeatureSections(ItemReport r, boolean isOwner)
    {
        // nothing yet
    }

    private void fillDetails(ItemReport r)
    {
        detailsGrid.getChildren().clear();
        int row = 0;
        row = addRow(row, "Category", r.getCategoryName());
        row = addRow(row, r.getDateLabel(), r.getEventDate() == null ? null : r.getEventDate().format(DATE));
        row = addRow(row, "Location", r.getLocation());
        row = addRow(row, "Color", r.getColor());
        row = addRow(row, "Brand", r.getBrand());
        row = addRow(row, "Description", r.getDescription());
        addRow(row, "Distinguishing features", r.getDistinguishingFeatures());
    }

    private int addRow(int row, String name, String value)
    {
        Label key = new Label(name);
        key.getStyleClass().add("field-label");
        key.setMinWidth(Label.USE_PREF_SIZE);
        Label val = new Label(FxUtil.isBlank(value) ? "—" : value);
        val.setWrapText(true);
        if (FxUtil.isBlank(value))
        {
            val.getStyleClass().add("muted");
        }
        detailsGrid.addRow(row, key, val);
        return row + 1;
    }

    /** Owners can open, resolve or close; RETURNED and EXPIRED are for admins (same rule as the service). */
    private List<ReportStatus> allowedStatuses(User me)
    {
        List<ReportStatus> list = new ArrayList<>(List.of(ReportStatus.OPEN, ReportStatus.RESOLVED, ReportStatus.CLOSED));
        if (me.isAdmin())
        {
            list.add(ReportStatus.RETURNED);
            list.add(ReportStatus.EXPIRED);
        }
        if (!list.contains(report.getStatus()))
        {
            list.add(report.getStatus()); // show the current one even if the user can't pick it
        }
        return list;
    }

    // ---- Actions ---------------------------------------------------------

    @FXML
    private void onBack()
    {
        MainController.get().goBack();
    }

    @FXML
    private void onEdit()
    {
        MainController.get().openEditReport(report);
    }

    @FXML
    private void onDelete()
    {
        boolean sure = FxUtil.confirm("Delete report",
                "Delete \"" + report.getTitle() + "\"? This cannot be undone.");
        if (!sure)
        {
            return;
        }
        spinner.setVisible(true);
        FxUtil.runInBackground(() -> {
            reportService.deleteReport(Session.getCurrentUser(), report.getReportId());
            return null;
        }, ignored -> {
            FxUtil.showInfo("The report was deleted.");
            MainController.get().showBrowse();
        }, error -> {
            spinner.setVisible(false);
            FxUtil.showError(error);
        });
    }

    @FXML
    private void onChangeStatus()
    {
        ReportStatus newStatus = statusBox.getValue();
        if (newStatus == null || newStatus == report.getStatus())
        {
            return;
        }
        applyStatusButton.setDisable(true);
        FxUtil.runInBackground(() -> {
            reportService.changeStatus(Session.getCurrentUser(), report.getReportId(), newStatus);
            return reportService.getReport(report.getReportId());
        }, updated -> {
            applyStatusButton.setDisable(false);
            show(updated);
        }, error -> {
            applyStatusButton.setDisable(false);
            statusBox.getSelectionModel().select(report.getStatus());
            FxUtil.showError(error);
        });
    }

    // ---- Helpers ---------------------------------------------------------

    protected ItemReport getReport()
    {
        return report;
    }

    protected HBox getOtherActions()
    {
        return otherActions;
    }

    protected VBox getExtraSections()
    {
        return extraSections;
    }

    private static String format(java.time.LocalDateTime time)
    {
        return time == null ? "—" : time.format(DATE_TIME);
    }

    private static class StatusCell extends ListCell<ReportStatus> {
        @Override
        protected void updateItem(ReportStatus item, boolean empty)
        {
            super.updateItem(item, empty);
            setText(empty || item == null ? null : FxUtil.pretty(item));
        }
    }
}
