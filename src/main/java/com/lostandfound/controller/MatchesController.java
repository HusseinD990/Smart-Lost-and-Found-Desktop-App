package com.lostandfound.controller;

import com.lostandfound.animation.ScanningIndicator;
import com.lostandfound.matching.MatchScorer;
import com.lostandfound.matching.MatchingService;
import com.lostandfound.model.ItemReport;
import com.lostandfound.model.MatchResult;
import com.lostandfound.model.ReportType;
import com.lostandfound.service.ClaimService;
import com.lostandfound.service.ItemReportService;
import com.lostandfound.tasks.BackgroundExecutor;
import com.lostandfound.tasks.MatchingTask;
import com.lostandfound.tasks.ThumbnailLoader;
import com.lostandfound.util.FxUtil;
import com.lostandfound.util.Session;
import com.lostandfound.view.components.ClaimDialog;
import com.lostandfound.view.components.MatchExplanationPanel;
import javafx.animation.PauseTransition;
import javafx.fxml.FXML;
import javafx.geometry.Pos;
import javafx.scene.control.Button;
import javafx.scene.control.ComboBox;
import javafx.scene.control.Label;
import javafx.scene.control.ListCell;
import javafx.scene.control.ListView;
import javafx.scene.control.ProgressBar;
import javafx.scene.control.ScrollPane;
import javafx.scene.image.ImageView;
import javafx.scene.layout.HBox;
import javafx.scene.layout.Priority;
import javafx.scene.layout.StackPane;
import javafx.scene.layout.VBox;

import javafx.util.Duration;

import java.time.format.DateTimeFormatter;
import java.util.List;
import java.util.Locale;
import java.util.Optional;

/**
 * Runs the matching engine for one of the user's lost reports in a background
 * MatchingTask, shows the scanning animation while it works, then lists the
 * ranked candidates with the explanation panel.
 */
public class MatchesController {

    private static final DateTimeFormatter DATE = DateTimeFormatter.ofPattern("d MMM yyyy");

    @FXML private ComboBox<ItemReport> lostBox;
    @FXML private Button scanButton;
    @FXML private Button cancelButton;
    @FXML private VBox scanArea;
    @FXML private Label resultsLabel;
    @FXML private ListView<MatchResult> resultsList;
    @FXML private Label placeholderLabel;
    @FXML private Label selectHint;
    @FXML private ScrollPane detailPane;
    @FXML private Label candidateTitle;
    @FXML private Label candidateMeta;
    @FXML private VBox explanationBox;
    @FXML private Button claimButton;

    private final MatchingService matchingService = new MatchingService();
    private final ItemReportService reportService = new ItemReportService();
    private final ClaimService claimService = new ClaimService();
    private final ScanningIndicator scanner = new ScanningIndicator();
    private final MatchExplanationPanel explanation = new MatchExplanationPanel();

    private MatchingTask currentTask;
    private Integer preselectId;

    @FXML
    private void initialize()
    {
        scanArea.getChildren().add(scanner);
        explanationBox.getChildren().add(explanation);
        cancelButton.setVisible(false);
        cancelButton.setManaged(false);
        showCandidate(null);

        lostBox.setCellFactory(list -> new LostCell());
        lostBox.setButtonCell(new LostCell());
        lostBox.valueProperty().addListener((obs, old, value) -> clearResults());

        resultsList.setCellFactory(list -> new MatchCell());
        resultsList.getSelectionModel().selectedItemProperty().addListener((obs, old, r) -> showCandidate(r));

        loadMyLostReports();
    }

    /** Opens the page for one lost report and starts scanning right away. */
    public void scanFor(int lostReportId)
    {
        preselectId = lostReportId;
        applyPreselection();
    }

    private void loadMyLostReports()
    {
        FxUtil.runInBackground(() -> reportService.getMyReports(Session.getCurrentUser()).stream()
                        .filter(r -> r.getReportType() == ReportType.LOST && r.isOpen())
                        .toList(),
                (List<ItemReport> lost) -> {
                    lostBox.getItems().setAll(lost);
                    if (lost.isEmpty())
                    {
                        placeholderLabel.setText("You have no open lost reports. Report a lost item first.");
                        scanButton.setDisable(true);
                    }
                    else if (lost.size() == 1 && preselectId == null)
                    {
                        lostBox.getSelectionModel().select(0);
                    }
                    applyPreselection();
                });
    }

    private void applyPreselection()
    {
        if (preselectId == null)
        {
            return;
        }
        for (ItemReport r : lostBox.getItems())
        {
            if (r.getReportId() == preselectId)
            {
                preselectId = null;
                lostBox.getSelectionModel().select(r);
                onScan();
                return;
            }
        }
    }

    // ---- Scan ------------------------------------------------------------

    @FXML
    private void onScan()
    {
        ItemReport lost = lostBox.getValue();
        if (lost == null)
        {
            FxUtil.showError("Choose one of your lost items first.");
            return;
        }
        clearResults();
        setScanning(true);

        currentTask = new MatchingTask(matchingService, Session.getCurrentUser(), lost);
        MatchingTask task = currentTask;
        scanner.track(task); // the animation follows the task's real progress

        task.setOnSucceeded(e -> {
            setScanning(false);
            showResults(task.getValue());
            // Let the "done" state show for a moment, then fade the scanner out to free space
            PauseTransition pause = new PauseTransition(Duration.seconds(1.2));
            pause.setOnFinished(done -> scanner.hide());
            pause.play();
        });
        task.setOnFailed(e -> {
            setScanning(false);
            FxUtil.showError(task.getException());
        });
        task.setOnCancelled(e -> setScanning(false));

        BackgroundExecutor.execute(task);
    }

    @FXML
    private void onCancel()
    {
        if (currentTask != null)
        {
            currentTask.cancel();
        }
    }

    private void setScanning(boolean scanning)
    {
        scanButton.setDisable(scanning);
        lostBox.setDisable(scanning);
        cancelButton.setVisible(scanning);
        cancelButton.setManaged(scanning);
    }

    private void showResults(List<MatchResult> results)
    {
        resultsList.getItems().setAll(results);
        resultsLabel.setText(results.isEmpty() ? "" : results.size() + (results.size() == 1 ? " candidate" : " candidates") + ", best first");
        placeholderLabel.setText("No likely matches yet. You'll get a notification when a similar item is reported.");
        if (!results.isEmpty())
        {
            resultsList.getSelectionModel().select(0);
        }
    }

    private void clearResults()
    {
        resultsList.getItems().clear();
        resultsLabel.setText("");
        placeholderLabel.setText("Choose a lost item and press \"Scan for matches\".");
    }

    // ---- Selected candidate ----------------------------------------------

    private void showCandidate(MatchResult r)
    {
        boolean has = r != null;
        detailPane.setVisible(has);
        selectHint.setVisible(!has);
        if (!has)
        {
            return;
        }
        ItemReport found = r.getFoundReport();
        candidateTitle.setText(found.getTitle());
        candidateMeta.setText("Found " + found.getEventDate().format(DATE)
                + (found.getLocation() == null ? "" : " at " + found.getLocation())
                + "  ·  Report #" + found.getReportId());
        explanation.show(r, matchingService.explain(r), matchingService.getScorer().coverage(r));
    }

    private MatchResult selected()
    {
        return resultsList.getSelectionModel().getSelectedItem();
    }

    @FXML
    private void onViewReport()
    {
        MatchResult r = selected();
        if (r != null)
        {
            MainController.get().openReportDetail(r.getFoundReport().getReportId());
        }
    }

    @FXML
    private void onClaim()
    {
        MatchResult r = selected();
        if (r == null)
        {
            return;
        }
        Optional<String> text = new ClaimDialog(r.getFoundReport()).ask();
        if (text.isEmpty())
        {
            return;
        }
        FxUtil.runInBackground(
                () -> claimService.submitClaim(Session.getCurrentUser(), r.getFoundReport().getReportId(), text.get()),
                claim -> FxUtil.showInfo("Your claim was submitted. An administrator will review it."));
    }

    @FXML
    private void onDismiss()
    {
        MatchResult r = selected();
        if (r == null)
        {
            return;
        }
        int lostId = r.getLostReport().getReportId();
        int foundId = r.getFoundReport().getReportId();
        FxUtil.runInBackground(() -> {
            matchingService.dismiss(Session.getCurrentUser(), lostId, foundId);
            return null;
        }, ignored -> {
            resultsList.getItems().remove(r);
            int left = resultsList.getItems().size();
            resultsLabel.setText(left == 0 ? "" : left + (left == 1 ? " candidate" : " candidates") + ", best first");
        });
    }

    // ---- List cells ------------------------------------------------------

    private static class LostCell extends ListCell<ItemReport> {
        @Override
        protected void updateItem(ItemReport r, boolean empty)
        {
            super.updateItem(r, empty);
            setText(empty || r == null ? null : r.getTitle() + "  (lost " + r.getEventDate().format(DATE) + ")");
        }
    }

    /** One candidate: thumbnail, title, place/date, score bar and confidence. */
    private static class MatchCell extends ListCell<MatchResult> {
        @Override
        protected void updateItem(MatchResult r, boolean empty)
        {
            super.updateItem(r, empty);
            setText(null);
            if (empty || r == null)
            {
                setGraphic(null);
                return;
            }
            ItemReport f = r.getFoundReport();

            ImageView thumb = new ImageView();
            thumb.setFitWidth(56);
            thumb.setFitHeight(56);
            thumb.setPreserveRatio(true);
            StackPane thumbBox = new StackPane(thumb);
            thumbBox.getStyleClass().add("match-thumb");
            thumbBox.setMinSize(56, 56);
            thumbBox.setMaxSize(56, 56);
            ThumbnailLoader.load(f.getImagePath(), 112, 112, thumb::setImage);

            Label title = new Label(f.getTitle());
            title.getStyleClass().add("criterion-name");
            Label meta = new Label((f.getLocation() == null ? "" : f.getLocation() + "  ·  ") + f.getEventDate().format(DATE));
            meta.getStyleClass().add("hint");

            String level = MatchScorer.confidenceLabel(r.getTotalScore()).toLowerCase(Locale.ROOT);
            ProgressBar bar = new ProgressBar(r.getTotalScore());
            bar.getStyleClass().addAll("score-bar", "score-" + level);
            bar.setMaxWidth(Double.MAX_VALUE);
            HBox.setHgrow(bar, Priority.ALWAYS);
            Label percent = new Label(Math.round(r.getTotalScore() * 100) + "%");
            percent.getStyleClass().addAll("score-percent", "score-text-" + level);
            HBox scoreRow = new HBox(8, bar, percent);
            scoreRow.setAlignment(Pos.CENTER_LEFT);

            VBox text = new VBox(3, title, meta, scoreRow);
            HBox.setHgrow(text, Priority.ALWAYS);
            HBox row = new HBox(12, thumbBox, text);
            row.setAlignment(Pos.CENTER_LEFT);
            setPrefWidth(0); // fit the list's width instead of growing a horizontal scrollbar
            setGraphic(row);
        }
    }
}
