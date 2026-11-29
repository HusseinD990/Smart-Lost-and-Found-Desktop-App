package com.lostandfound.controller;

import com.lostandfound.model.Activity;
import com.lostandfound.model.Claim;
import com.lostandfound.model.ClaimStatus;
import com.lostandfound.model.User;
import com.lostandfound.service.ClaimService;
import com.lostandfound.service.ItemReportService;
import com.lostandfound.util.FxUtil;
import com.lostandfound.util.Session;
import com.lostandfound.view.ClaimRow;
import com.lostandfound.view.components.ActivityTimeline;
import com.lostandfound.view.components.Badges;
import javafx.beans.property.SimpleStringProperty;
import javafx.fxml.FXML;
import javafx.scene.control.Button;
import javafx.scene.control.Hyperlink;
import javafx.scene.control.Label;
import javafx.scene.control.ScrollPane;
import javafx.scene.control.TableCell;
import javafx.scene.control.TableColumn;
import javafx.scene.control.TableView;
import javafx.scene.layout.HBox;
import javafx.scene.layout.VBox;

import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * The claims the logged-in user submitted, with their status, decision and history.
 */
public class MyClaimsController {

    private static final DateTimeFormatter DATE = DateTimeFormatter.ofPattern("d MMM yyyy");
    private static final DateTimeFormatter DATE_TIME = DateTimeFormatter.ofPattern("d MMM yyyy, HH:mm");

    @FXML private TableView<ClaimRow> claimsTable;
    @FXML private TableColumn<ClaimRow, String> itemColumn;
    @FXML private TableColumn<ClaimRow, ClaimStatus> statusColumn;
    @FXML private TableColumn<ClaimRow, String> dateColumn;
    @FXML private TableColumn<ClaimRow, String> decisionColumn;
    @FXML private Label selectHint;
    @FXML private ScrollPane detailPane;
    @FXML private Hyperlink itemLink;
    @FXML private HBox statusBox;
    @FXML private Label submittedLabel;
    @FXML private Label evidenceLabel;
    @FXML private VBox decisionBox;
    @FXML private Label decisionLabel;
    @FXML private VBox historyBox;
    @FXML private Button withdrawButton;

    private final ClaimService claimService = new ClaimService();
    private final ItemReportService reportService = new ItemReportService();
    private final ActivityTimeline timeline = new ActivityTimeline();

    private Integer claimToSelect; // set when opened from a notification

    @FXML
    private void initialize()
    {
        itemColumn.setCellValueFactory(c -> new SimpleStringProperty(c.getValue().itemTitle()));
        statusColumn.setCellValueFactory(c -> new javafx.beans.property.SimpleObjectProperty<>(c.getValue().claim().getStatus()));
        statusColumn.setCellFactory(col -> new ClaimStatusCell());
        dateColumn.setCellValueFactory(c -> new SimpleStringProperty(c.getValue().claim().getCreatedAt().format(DATE)));
        decisionColumn.setCellValueFactory(c -> new SimpleStringProperty(
                c.getValue().claim().getDecisionDate() == null ? "—" : c.getValue().claim().getDecisionDate().format(DATE)));

        historyBox.getChildren().add(timeline);
        showDetails(null);
        claimsTable.getSelectionModel().selectedItemProperty().addListener((obs, old, row) -> showDetails(row));

        load();
    }

    /** Opens the page with one claim already selected (from a notification). */
    public void select(int claimId)
    {
        claimToSelect = claimId;
        selectPending();
    }

    private void load()
    {
        User me = Session.getCurrentUser();
        FxUtil.runInBackground(() -> {
            List<Claim> claims = claimService.getMyClaims(me);
            Map<Integer, String> titles = new HashMap<>();
            List<ClaimRow> rows = new ArrayList<>();
            for (Claim c : claims)
            {
                String title = titles.computeIfAbsent(c.getFoundReportId(), this::titleOf);
                rows.add(new ClaimRow(c, title, me.getFullName()));
            }
            return rows;
        }, rows -> {
            claimsTable.getItems().setAll(rows);
            selectPending();
        });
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

    private void selectPending()
    {
        if (claimToSelect == null)
        {
            return;
        }
        for (ClaimRow row : claimsTable.getItems())
        {
            if (row.claim().getClaimId() == claimToSelect)
            {
                claimsTable.getSelectionModel().select(row);
                claimsTable.scrollTo(row);
                claimToSelect = null;
                return;
            }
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
        itemLink.setText(row.itemTitle());
        statusBox.getChildren().setAll(Badges.forClaim(c.getStatus()));
        submittedLabel.setText("Submitted " + c.getCreatedAt().format(DATE_TIME));
        evidenceLabel.setText(c.getOwnershipDetails());

        boolean decided = c.getDecisionDate() != null;
        decisionBox.setVisible(decided);
        decisionBox.setManaged(decided);
        if (decided)
        {
            String reason = FxUtil.isBlank(c.getDecisionReason()) ? "" : "\n\"" + c.getDecisionReason() + "\"";
            decisionLabel.setText(FxUtil.pretty(c.getStatus()) + " on " + c.getDecisionDate().format(DATE_TIME) + reason);
        }

        boolean canWithdraw = c.getStatus() == ClaimStatus.PENDING || c.getStatus() == ClaimStatus.UNDER_REVIEW;
        withdrawButton.setVisible(canWithdraw);
        withdrawButton.setManaged(canWithdraw);

        timeline.setActivities(List.of());
        FxUtil.runInBackground(() -> claimService.getClaimHistory(Session.getCurrentUser(), c.getClaimId()),
                (List<Activity> history) -> timeline.setActivities(history),
                error -> timeline.setActivities(List.of()));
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

    @FXML
    private void onWithdraw()
    {
        ClaimRow row = claimsTable.getSelectionModel().getSelectedItem();
        if (row == null || !FxUtil.confirm("Withdraw claim",
                "Withdraw your claim on \"" + row.itemTitle() + "\"? You can submit a new one later."))
        {
            return;
        }
        FxUtil.runInBackground(() -> {
            claimService.withdrawClaim(Session.getCurrentUser(), row.claim().getClaimId());
            return null;
        }, ignored -> load());
    }

    /** Shows the status as a colored badge inside the table. */
    static class ClaimStatusCell extends TableCell<ClaimRow, ClaimStatus> {
        @Override
        protected void updateItem(ClaimStatus status, boolean empty)
        {
            super.updateItem(status, empty);
            setText(null);
            setGraphic(empty || status == null ? null : Badges.forClaim(status));
        }
    }
}
