package com.lostandfound.controller;

import com.lostandfound.model.Activity;
import com.lostandfound.model.Claim;
import com.lostandfound.model.ClaimStatus;
import com.lostandfound.model.User;
import com.lostandfound.service.ClaimService;
import com.lostandfound.service.ItemReportService;
import com.lostandfound.service.UserService;
import com.lostandfound.util.FxUtil;
import com.lostandfound.util.Session;
import com.lostandfound.view.ClaimRow;
import com.lostandfound.view.components.ActivityTimeline;
import com.lostandfound.view.components.Badges;
import javafx.beans.property.SimpleObjectProperty;
import javafx.beans.property.SimpleStringProperty;
import javafx.fxml.FXML;
import javafx.scene.control.Button;
import javafx.scene.control.ComboBox;
import javafx.scene.control.Hyperlink;
import javafx.scene.control.Label;
import javafx.scene.control.ScrollPane;
import javafx.scene.control.TableColumn;
import javafx.scene.control.TableView;
import javafx.scene.control.TextArea;
import javafx.scene.layout.HBox;
import javafx.scene.layout.VBox;

import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.concurrent.Callable;

/**
 * Administrator screen: PENDING -> start review -> UNDER_REVIEW -> approve / reject (with a reason)
 * -> APPROVED -> mark item as returned. The buttons shown follow that workflow.
 */
public class ReviewClaimsController {

    private static final String ALL = "All claims";
    private static final DateTimeFormatter DATE = DateTimeFormatter.ofPattern("d MMM yyyy");
    private static final DateTimeFormatter DATE_TIME = DateTimeFormatter.ofPattern("d MMM yyyy, HH:mm");

    @FXML private ComboBox<String> filterBox;
    @FXML private TableView<ClaimRow> claimsTable;
    @FXML private TableColumn<ClaimRow, String> itemColumn;
    @FXML private TableColumn<ClaimRow, String> claimantColumn;
    @FXML private TableColumn<ClaimRow, ClaimStatus> statusColumn;
    @FXML private TableColumn<ClaimRow, String> dateColumn;
    @FXML private Label selectHint;
    @FXML private ScrollPane detailPane;
    @FXML private Hyperlink itemLink;
    @FXML private HBox statusBox;
    @FXML private Label claimantLabel;
    @FXML private Label submittedLabel;
    @FXML private Label evidenceLabel;
    @FXML private VBox decisionBox;
    @FXML private Label decisionLabel;
    @FXML private VBox reasonBox;
    @FXML private TextArea reasonArea;
    @FXML private Button startReviewButton;
    @FXML private Button approveButton;
    @FXML private Button rejectButton;
    @FXML private Button returnedButton;
    @FXML private VBox historyBox;

    private final ClaimService claimService = new ClaimService();
    private final ItemReportService reportService = new ItemReportService();
    private final UserService userService = new UserService();
    private final ActivityTimeline timeline = new ActivityTimeline();

    private final Map<Integer, User> claimants = new HashMap<>();
    private Integer claimToSelect;

    @FXML
    private void initialize()
    {
        filterBox.getItems().add(ALL);
        for (ClaimStatus s : ClaimStatus.values())
        {
            filterBox.getItems().add(FxUtil.pretty(s));
        }
        filterBox.getSelectionModel().select(FxUtil.pretty(ClaimStatus.PENDING));
        filterBox.setOnAction(e -> load());

        itemColumn.setCellValueFactory(c -> new SimpleStringProperty(c.getValue().itemTitle()));
        claimantColumn.setCellValueFactory(c -> new SimpleStringProperty(c.getValue().claimantName()));
        statusColumn.setCellValueFactory(c -> new SimpleObjectProperty<>(c.getValue().claim().getStatus()));
        statusColumn.setCellFactory(col -> new MyClaimsController.ClaimStatusCell());
        dateColumn.setCellValueFactory(c -> new SimpleStringProperty(c.getValue().claim().getCreatedAt().format(DATE)));

        historyBox.getChildren().add(timeline);
        showDetails(null);
        claimsTable.getSelectionModel().selectedItemProperty().addListener((obs, old, row) -> showDetails(row));

        load();
    }

    /** Opens the page with one claim selected (from a notification or a report page). */
    public void select(int claimId)
    {
        claimToSelect = claimId;
        selectFilterSilently(ALL); // make sure the claim is in the list
        load();
    }

    /** Changes the filter without triggering a reload (the caller reloads itself). */
    private void selectFilterSilently(String value)
    {
        var handler = filterBox.getOnAction();
        filterBox.setOnAction(null);
        filterBox.getSelectionModel().select(value);
        filterBox.setOnAction(handler);
    }

    private ClaimStatus selectedFilter()
    {
        int index = filterBox.getSelectionModel().getSelectedIndex();
        return index <= 0 ? null : ClaimStatus.values()[index - 1];
    }

    private void load()
    {
        User admin = Session.getCurrentUser();
        ClaimStatus filter = selectedFilter();
        Integer keepSelected = claimToSelect != null ? claimToSelect : selectedClaimId();

        FxUtil.runInBackground(() -> {
            List<Claim> claims = filter == null
                    ? claimService.getAllClaims(admin)
                    : claimService.getClaimsByStatus(admin, filter);
            Map<Integer, String> titles = new HashMap<>();
            List<ClaimRow> rows = new ArrayList<>();
            for (Claim c : claims)
            {
                String title = titles.computeIfAbsent(c.getFoundReportId(), this::titleOf);
                User claimant = claimants.computeIfAbsent(c.getClaimantId(), id -> userService.getUser(admin, id));
                rows.add(new ClaimRow(c, title, claimant.getFullName()));
            }
            return rows;
        }, rows -> {
            claimsTable.getItems().setAll(rows);
            claimToSelect = null;
            if (keepSelected != null)
            {
                rows.stream().filter(r -> r.claim().getClaimId() == keepSelected).findFirst().ifPresent(r -> {
                    claimsTable.getSelectionModel().select(r);
                    claimsTable.scrollTo(r);
                });
            }
        });
    }

    private Integer selectedClaimId()
    {
        ClaimRow row = claimsTable.getSelectionModel().getSelectedItem();
        return row == null ? null : row.claim().getClaimId();
    }

    private String titleOf(int reportId)
    {
        try
        {
            return reportService.getReport(reportId).getTitle();
        }
        catch (RuntimeException e)
        {
            return "Report #" + reportId;
        }
    }

    private void showDetails(ClaimRow row)
    {
        boolean has = row != null;
        detailPane.setVisible(has);
        selectHint.setVisible(!has);
        if (!has)
        {
            return;
        }
        Claim c = row.claim();
        User claimant = claimants.get(c.getClaimantId());

        itemLink.setText(row.itemTitle());
        statusBox.getChildren().setAll(Badges.forClaim(c.getStatus()));
        claimantLabel.setText("Claimed by " + row.claimantName()
                + (claimant == null ? "" : "  (@" + claimant.getUsername() + ", " + claimant.getEmail() + ")"));
        submittedLabel.setText("Submitted " + c.getCreatedAt().format(DATE_TIME));
        evidenceLabel.setText(c.getOwnershipDetails());

        boolean decided = c.getDecisionDate() != null;
        decisionBox.setVisible(decided);
        decisionBox.setManaged(decided);
        if (decided)
        {
            decisionLabel.setText(FxUtil.pretty(c.getStatus()) + " on " + c.getDecisionDate().format(DATE_TIME)
                    + (FxUtil.isBlank(c.getDecisionReason()) ? "" : "\n\"" + c.getDecisionReason() + "\""));
        }

        // Only the next step of the workflow is offered
        ClaimStatus s = c.getStatus();
        boolean ownClaim = c.getClaimantId() == Session.getCurrentUser().getUserId();
        show(startReviewButton, s == ClaimStatus.PENDING && !ownClaim);
        show(approveButton, s == ClaimStatus.UNDER_REVIEW && !ownClaim);
        show(rejectButton, s == ClaimStatus.UNDER_REVIEW && !ownClaim);
        show(returnedButton, s == ClaimStatus.APPROVED && !ownClaim);
        reasonBox.setVisible(s == ClaimStatus.UNDER_REVIEW && !ownClaim);
        reasonBox.setManaged(s == ClaimStatus.UNDER_REVIEW && !ownClaim);
        reasonArea.clear();

        timeline.setActivities(List.of());
        FxUtil.runInBackground(() -> claimService.getClaimHistory(Session.getCurrentUser(), c.getClaimId()),
                (List<Activity> history) -> timeline.setActivities(history),
                error -> timeline.setActivities(List.of()));
    }

    private static void show(Button button, boolean visible)
    {
        button.setVisible(visible);
        button.setManaged(visible);
    }

    // ---- Workflow actions ------------------------------------------------

    @FXML
    private void onStartReview()
    {
        act(id -> () -> { claimService.startReview(Session.getCurrentUser(), id); return null; });
    }

    @FXML
    private void onApprove()
    {
        String reason = reasonArea.getText();
        if (FxUtil.isBlank(reason))
        {
            FxUtil.showError("Please write the reason for approving.");
            return;
        }
        act(id -> () -> { claimService.approve(Session.getCurrentUser(), id, reason.trim()); return null; });
    }

    @FXML
    private void onReject()
    {
        String reason = reasonArea.getText();
        if (FxUtil.isBlank(reason))
        {
            FxUtil.showError("Please write the reason for rejecting.");
            return;
        }
        act(id -> () -> { claimService.reject(Session.getCurrentUser(), id, reason.trim()); return null; });
    }

    @FXML
    private void onMarkReturned()
    {
        ClaimRow row = claimsTable.getSelectionModel().getSelectedItem();
        if (row == null || !FxUtil.confirm("Mark as returned",
                "Confirm that \"" + row.itemTitle() + "\" was handed over to " + row.claimantName()
                        + "? Other open claims on this item will be rejected."))
        {
            return;
        }
        act(id -> () -> { claimService.markReturned(Session.getCurrentUser(), id); return null; });
    }

    /** Runs a workflow step for the selected claim in the background, then reloads the list. */
    private void act(java.util.function.IntFunction<Callable<Void>> step)
    {
        Integer id = selectedClaimId();
        if (id == null)
        {
            return;
        }
        claimToSelect = id;
        // After a step the claim usually leaves the current filter, so show all claims
        selectFilterSilently(ALL);
        FxUtil.runInBackground(step.apply(id), ignored -> {
            load();
            MainController.get().refreshUnreadCount();
        }, error -> {
            claimToSelect = null;
            FxUtil.showError(error);
        });
    }

    @FXML
    private void onOpenItem()
    {
        ClaimRow row = claimsTable.getSelectionModel().getSelectedItem();
        if (row != null)
        {
            MainController.get().openReportDetail(row.claim().getFoundReportId());
        }
    }
}
