package com.lostandfound.controller;

import com.lostandfound.model.Activity;
import com.lostandfound.model.Claim;
import com.lostandfound.model.ClaimStatus;
import com.lostandfound.model.User;
import com.lostandfound.service.ClaimService;
import com.lostandfound.service.ItemReportService;
import com.lostandfound.util.Alerts;
import com.lostandfound.util.Session;
import javafx.beans.property.SimpleStringProperty;
import javafx.fxml.FXML;
import javafx.scene.control.Button;
import javafx.scene.control.ComboBox;
import javafx.scene.control.Label;
import javafx.scene.control.ListView;
import javafx.scene.control.TableColumn;
import javafx.scene.control.TableView;
import javafx.scene.control.TextField;
import javafx.scene.layout.VBox;

import java.util.HashMap;
import java.util.Map;

/**
 * claims.fxml: the user's own claims (status, decision, history) and, for administrators,
 * the review workflow: PENDING -> Start review -> UNDER_REVIEW -> Approve / Reject -> Mark returned.
 */
public class ClaimsController {

    // My claims
    @FXML private TableView<Claim> myClaimsTable;
    @FXML private TableColumn<Claim, String> myItemColumn;
    @FXML private TableColumn<Claim, String> myStatusColumn;
    @FXML private TableColumn<Claim, String> myReasonColumn;
    @FXML private ListView<String> historyList;
    @FXML private Button withdrawButton;

    // Administrator review
    @FXML private VBox adminSection;
    @FXML private ComboBox<ClaimStatus> statusFilter;
    @FXML private TableView<Claim> allClaimsTable;
    @FXML private TableColumn<Claim, String> allItemColumn;
    @FXML private TableColumn<Claim, String> allClaimantColumn;
    @FXML private TableColumn<Claim, String> allStatusColumn;
    @FXML private TableColumn<Claim, String> allDateColumn;
    @FXML private Label evidenceLabel;
    @FXML private TextField reasonField;

    private final ClaimService claimService = new ClaimService();
    private final ItemReportService reportService = new ItemReportService();
    private final Map<Integer, String> itemTitles = new HashMap<>();   // report id -> title (claims only store the id)

    @FXML
    private void initialize()
    {
        myItemColumn.setCellValueFactory(c -> new SimpleStringProperty(titleOf(c.getValue().getFoundReportId())));
        myStatusColumn.setCellValueFactory(c -> new SimpleStringProperty(c.getValue().getStatus().name()));
        myReasonColumn.setCellValueFactory(c -> new SimpleStringProperty(c.getValue().getDecisionReason()));
        myClaimsTable.getSelectionModel().selectedItemProperty().addListener((obs, old, claim) -> showHistory(claim));

        allItemColumn.setCellValueFactory(c -> new SimpleStringProperty(titleOf(c.getValue().getFoundReportId())));
        allClaimantColumn.setCellValueFactory(c -> new SimpleStringProperty("User #" + c.getValue().getClaimantId()));
        allStatusColumn.setCellValueFactory(c -> new SimpleStringProperty(c.getValue().getStatus().name()));
        allDateColumn.setCellValueFactory(c -> new SimpleStringProperty(c.getValue().getCreatedAt().toLocalDate().toString()));
        allClaimsTable.getSelectionModel().selectedItemProperty().addListener((obs, old, claim) ->
                evidenceLabel.setText(claim == null ? "" : claim.getOwnershipDetails()));

        statusFilter.getItems().addAll(ClaimStatus.values());
        statusFilter.setOnAction(e -> loadAllClaims());
    }

    /** Called by MainController when the tab is opened. */
    public void refresh()
    {
        myClaimsTable.getItems().setAll(claimService.getMyClaims(Session.getCurrentUser()));
        historyList.getItems().clear();

        // The review section only exists for administrators
        adminSection.setVisible(Session.isAdmin());
        adminSection.setManaged(Session.isAdmin());
        if (Session.isAdmin())
        {
            loadAllClaims();
        }
    }

    private String titleOf(int reportId)
    {
        try
        {
            return itemTitles.computeIfAbsent(reportId, id -> reportService.getReport(id).getTitle());
        }
        catch (Exception e)
        {
            return "Report #" + reportId;   // the report was deleted
        }
    }

    // ---------- My claims ----------

    private void showHistory(Claim claim)
    {
        historyList.getItems().clear();
        withdrawButton.setDisable(claim == null || claim.getStatus() != ClaimStatus.PENDING && claim.getStatus() != ClaimStatus.UNDER_REVIEW);
        if (claim == null)
        {
            return;
        }
        for (Activity a : claimService.getClaimHistory(Session.getCurrentUser(), claim.getClaimId()))
        {
            historyList.getItems().add(a.getCreatedAt().toLocalDate() + "  " + a.getAction() + ": " + a.getDetails());
        }
    }

    @FXML
    private void onWithdraw()
    {
        Claim claim = myClaimsTable.getSelectionModel().getSelectedItem();
        if (claim != null && Alerts.confirm("Withdraw this claim?"))
        {
            claimService.withdrawClaim(Session.getCurrentUser(), claim.getClaimId());
            refresh();
        }
    }

    // ---------- Administrator review ----------

    private void loadAllClaims()
    {
        User admin = Session.getCurrentUser();
        ClaimStatus filter = statusFilter.getValue();
        allClaimsTable.getItems().setAll(filter == null
                ? claimService.getAllClaims(admin)
                : claimService.getClaimsByStatus(admin, filter));
        evidenceLabel.setText("");
        reasonField.clear();
    }

    private Claim selectedForReview()
    {
        return allClaimsTable.getSelectionModel().getSelectedItem();
    }

    @FXML
    private void onStartReview()
    {
        review("start");
    }

    @FXML
    private void onApprove()
    {
        review("approve");
    }

    @FXML
    private void onReject()
    {
        review("reject");
    }

    @FXML
    private void onMarkReturned()
    {
        review("returned");
    }

    /** One method for the four buttons. The service checks that the step is allowed. */
    private void review(String step)
    {
        Claim claim = selectedForReview();
        if (claim == null)
        {
            Alerts.error("Select a claim first.");
            return;
        }
        User admin = Session.getCurrentUser();
        try
        {
            switch (step)
            {
                case "start" -> claimService.startReview(admin, claim.getClaimId());
                case "approve" -> claimService.approve(admin, claim.getClaimId(), reasonField.getText());
                case "reject" -> claimService.reject(admin, claim.getClaimId(), reasonField.getText());
                case "returned" -> claimService.markReturned(admin, claim.getClaimId());
            }
            loadAllClaims();
        }
        catch (Exception e)
        {
            Alerts.error(e.getMessage());   // e.g. "A reason is required", wrong order of steps
        }
    }
}
