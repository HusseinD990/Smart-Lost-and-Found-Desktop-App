package com.lostandfound.controller;

import com.lostandfound.matching.CriterionResult;
import com.lostandfound.matching.MatchScorer;
import com.lostandfound.matching.MatchingService;
import com.lostandfound.model.ItemReport;
import com.lostandfound.model.MatchResult;
import com.lostandfound.model.ReportType;
import com.lostandfound.service.ItemReportService;
import com.lostandfound.tasks.MatchingTask;
import com.lostandfound.util.Alerts;
import com.lostandfound.util.Session;
import javafx.animation.Animation;
import javafx.animation.FadeTransition;
import javafx.animation.Interpolator;
import javafx.animation.RotateTransition;
import javafx.fxml.FXML;
import javafx.scene.control.Button;
import javafx.scene.control.ComboBox;
import javafx.scene.control.Label;
import javafx.scene.control.ListCell;
import javafx.scene.control.ListView;
import javafx.scene.control.ProgressBar;
import javafx.scene.layout.VBox;
import javafx.scene.shape.Circle;
import javafx.util.Duration;

/**
 * matches.fxml: runs the matching engine in a background thread with an animation,
 * then shows the ranked candidates and the explanation of the selected one.
 */
public class MatchesController {

    @FXML private ComboBox<ItemReport> lostBox;
    @FXML private Button scanButton;
    @FXML private Button cancelButton;
    @FXML private Circle spinner;
    @FXML private ProgressBar progressBar;
    @FXML private Label statusLabel;
    @FXML private ListView<MatchResult> resultsList;
    @FXML private Button dismissButton;
    @FXML private VBox explanationBox;

    private final MatchingService matchingService = new MatchingService();
    private final ItemReportService reportService = new ItemReportService();
    private RotateTransition spin;
    private MatchingTask task;

    @FXML
    private void initialize()
    {
        // The spinner: a dashed circle that turns forever until we stop it
        spinner.getStrokeDashArray().addAll(10.0, 6.0);
        spin = new RotateTransition(Duration.seconds(1), spinner);
        spin.setByAngle(360);
        spin.setCycleCount(Animation.INDEFINITE);
        spin.setInterpolator(Interpolator.LINEAR);

        // How a candidate looks in the list: "89%  Samsung phone with clear case"
        resultsList.setCellFactory(list -> new ListCell<>() {
            @Override
            protected void updateItem(MatchResult r, boolean empty)
            {
                super.updateItem(r, empty);
                setText(empty || r == null ? null
                        : Math.round(r.getTotalScore() * 100) + "%   " + r.getFoundReport().getTitle());
            }
        });
        resultsList.getSelectionModel().selectedItemProperty().addListener((obs, old, r) -> showExplanation(r));

        // How a lost report looks in the combo box
        lostBox.setCellFactory(list -> new ListCell<>() {
            @Override
            protected void updateItem(ItemReport r, boolean empty)
            {
                super.updateItem(r, empty);
                setText(empty || r == null ? null : r.getTitle());
            }
        });
        lostBox.setButtonCell(lostBox.getCellFactory().call(null));
    }

    /** Called by MainController when the tab is opened: reload my open lost reports. */
    public void refresh()
    {
        ItemReport current = lostBox.getValue();
        lostBox.getItems().clear();
        for (ItemReport r : reportService.getMyReports(Session.getCurrentUser()))
        {
            if (r.getReportType() == ReportType.LOST && r.isOpen())
            {
                lostBox.getItems().add(r);
            }
        }
        if (current != null)
        {
            select(current);
        }
    }

    /** Selects a lost report (used when coming from the Reports tab). */
    public void select(ItemReport lost)
    {
        for (ItemReport r : lostBox.getItems())
        {
            if (r.getReportId() == lost.getReportId())
            {
                lostBox.setValue(r);
            }
        }
    }

    // ---------- Scan (multithreading + animation) ----------

    @FXML
    private void onScan()
    {
        ItemReport lost = lostBox.getValue();
        if (lost == null)
        {
            Alerts.error("Choose one of your lost items first.");
            return;
        }
        resultsList.getItems().clear();
        explanationBox.getChildren().clear();

        // 1. Create the background task
        task = new MatchingTask(matchingService, Session.getCurrentUser(), lost);

        // 2. Connect the UI to the task: the bar and the label follow the task's real progress
        progressBar.progressProperty().bind(task.progressProperty());
        statusLabel.textProperty().bind(task.messageProperty());

        // 3. Start the animation
        spinner.setVisible(true);
        spin.play();
        scanButton.setDisable(true);
        cancelButton.setDisable(false);

        // 4. What happens when the task ends (these run on the JavaFX thread)
        task.setOnSucceeded(e -> {
            stopAnimation();
            resultsList.getItems().setAll(task.getValue());
            // Fade the results in
            FadeTransition fade = new FadeTransition(Duration.millis(500), resultsList);
            fade.setFromValue(0);
            fade.setToValue(1);
            fade.play();
        });
        task.setOnFailed(e -> {
            stopAnimation();
            statusLabel.textProperty().unbind();
            statusLabel.setText("Scan failed: " + task.getException().getMessage());
        });
        task.setOnCancelled(e -> {
            stopAnimation();
            statusLabel.textProperty().unbind();
            statusLabel.setText("Scan cancelled.");
        });

        // 5. Run it on a new thread so the window never freezes
        Thread thread = new Thread(task);
        thread.setDaemon(true);
        thread.start();
    }

    @FXML
    private void onCancel()
    {
        if (task != null)
        {
            task.cancel();
        }
    }

    private void stopAnimation()
    {
        spin.stop();
        spinner.setVisible(false);
        scanButton.setDisable(false);
        cancelButton.setDisable(true);
    }

    // ---------- Explanation (original feature) ----------

    private void showExplanation(MatchResult r)
    {
        explanationBox.getChildren().clear();
        dismissButton.setDisable(r == null);
        if (r == null)
        {
            return;
        }

        double total = r.getTotalScore();
        Label title = new Label(r.getFoundReport().getTitle() + " - " + Math.round(total * 100) + "% ("
                + MatchScorer.confidenceLabel(total) + " confidence)");
        title.getStyleClass().add("section");
        Label note = new Label("This is only a suggestion. An administrator decides who owns the item.");
        note.getStyleClass().add("hint");
        explanationBox.getChildren().addAll(title, note);

        // One line + one bar per criterion: what it compared and how much it scored
        for (CriterionResult c : matchingService.explain(r))
        {
            String score = c.isMissing() ? "missing" : Math.round(c.score() * 100) + "%";
            Label line = new Label(c.name() + " (weight " + Math.round(c.weight() * 100) + "%): "
                    + score + " - " + c.explanation());
            line.setWrapText(true);
            ProgressBar bar = new ProgressBar(c.isMissing() ? 0 : c.score());
            bar.setMaxWidth(Double.MAX_VALUE);
            explanationBox.getChildren().addAll(line, bar);
        }
    }

    @FXML
    private void onDismiss()
    {
        MatchResult r = resultsList.getSelectionModel().getSelectedItem();
        matchingService.dismiss(Session.getCurrentUser(),
                r.getLostReport().getReportId(), r.getFoundReport().getReportId());
        resultsList.getItems().remove(r);   // won't be suggested again
    }
}
