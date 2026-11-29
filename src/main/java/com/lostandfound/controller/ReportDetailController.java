package com.lostandfound.controller;

import com.lostandfound.model.Claim;
import com.lostandfound.model.ItemReport;
import com.lostandfound.model.ReportStatus;
import com.lostandfound.model.ReportType;
import com.lostandfound.model.User;
import com.lostandfound.service.ClaimService;
import com.lostandfound.service.ItemReportService;
import com.lostandfound.service.UserService;
import com.lostandfound.util.FxUtil;
import com.lostandfound.util.ImagePreview;
import com.lostandfound.util.Session;
import com.lostandfound.view.components.Badges;
import com.lostandfound.view.components.ClaimDialog;
import javafx.geometry.Pos;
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
import javafx.scene.layout.Priority;
import javafx.scene.layout.Region;
import javafx.scene.layout.VBox;

import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;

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
    private final ClaimService claimService = new ClaimService();
    private final UserService userService = new UserService();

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

    /** Buttons and sections that depend on who is looking at which kind of report. */
    private void addFeatureSections(ItemReport r, boolean isOwner)
    {
        User me = Session.getCurrentUser();
        boolean found = r.getReportType() == ReportType.FOUND;

        // Someone else's open found item: offer to claim it
        if (found && r.isOpen() && !isOwner)
        {
            Button claim = new Button("This is mine, claim it");
            claim.getStyleClass().add("primary-button");
            claim.setOnAction(e -> onClaim());
            Label note = new Label("You'll be asked to prove ownership. An administrator reviews every claim.");
            note.getStyleClass().add("hint");
            otherActions.getChildren().addAll(claim, note);
        }

        // My own open lost item: search the found reports for it
        if (!found && isOwner && r.isOpen())
        {
            Button matches = new Button("Find matches");
            matches.getStyleClass().add("primary-button");
            matches.setOnAction(e -> MainController.get().showMatches(r.getReportId()));
            Label note = new Label("Compares this report with every open found report.");
            note.getStyleClass().add("hint");
            otherActions.getChildren().addAll(matches, note);
        }

        // The finder and admins see the claims made on a found item
        if (found && (isOwner || me.isAdmin()))
        {
            extraSections.getChildren().add(buildClaimsSection(r, me));
        }
    }

    // ---- Claims ----------------------------------------------------------

    private void onClaim()
    {
        Optional<String> explanation = new ClaimDialog(report).ask();
        if (explanation.isEmpty())
        {
            return;
        }
        spinner.setVisible(true);
        FxUtil.runInBackground(
                () -> claimService.submitClaim(Session.getCurrentUser(), report.getReportId(), explanation.get()),
                claim -> {
                    spinner.setVisible(false);
                    FxUtil.showInfo("Your claim was submitted. You can follow it under \"My Claims\".");
                    MainController.get().refreshUnreadCount();
                },
                error -> {
                    spinner.setVisible(false);
                    FxUtil.showError(error);
                });
    }

    private VBox buildClaimsSection(ItemReport r, User me)
    {
        Label heading = new Label("Claims on this item");
        heading.getStyleClass().add("section-title");
        VBox list = new VBox(8);
        Label loading = new Label("Loading claims...");
        loading.getStyleClass().add("muted");
        list.getChildren().add(loading);

        VBox section = new VBox(12, heading, list);
        section.getStyleClass().add("card");

        FxUtil.runInBackground(() -> {
            List<Claim> claims = claimService.getClaimsOnReport(me, r.getReportId());
            // Admins see who claimed; the finder only sees that there are claims
            Map<Integer, String> names = new HashMap<>();
            if (me.isAdmin())
            {
                for (Claim c : claims)
                {
                    names.computeIfAbsent(c.getClaimantId(), id -> userService.getUser(me, id).getFullName());
                }
            }
            return new ClaimsData(claims, names);
        }, data -> {
            list.getChildren().clear();
            if (data.claims().isEmpty())
            {
                Label none = new Label("No one has claimed this item yet.");
                none.getStyleClass().add("muted");
                list.getChildren().add(none);
            }
            for (Claim c : data.claims())
            {
                list.getChildren().add(claimRow(c, data.names().get(c.getClaimantId()), me.isAdmin()));
            }
        }, error -> {
            list.getChildren().clear();
            Label failed = new Label(FxUtil.friendlyMessage(error));
            failed.getStyleClass().add("muted");
            list.getChildren().add(failed);
        });
        return section;
    }

    private HBox claimRow(Claim c, String claimantName, boolean admin)
    {
        Label who = new Label(claimantName != null ? claimantName : "Claim #" + c.getClaimId());
        who.getStyleClass().add("field-label");
        Label when = new Label("submitted " + format(c.getCreatedAt()));
        when.getStyleClass().add("hint");
        Region spacer = new Region();
        HBox.setHgrow(spacer, Priority.ALWAYS);

        HBox row = new HBox(10, who, when, spacer, Badges.forClaim(c.getStatus()));
        row.setAlignment(Pos.CENTER_LEFT);
        row.getStyleClass().add("list-row");
        if (admin)
        {
            Button review = new Button("Review");
            review.getStyleClass().add("secondary-button");
            review.setOnAction(e -> MainController.get().showReviewClaims(c.getClaimId()));
            row.getChildren().add(review);
        }
        return row;
    }

    private record ClaimsData(List<Claim> claims, Map<Integer, String> names) {}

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
