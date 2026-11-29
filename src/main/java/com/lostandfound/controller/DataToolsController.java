package com.lostandfound.controller;

import com.lostandfound.animation.AnimatedProgressBar;
import com.lostandfound.service.ImportResult;
import com.lostandfound.tasks.BackgroundExecutor;
import com.lostandfound.tasks.JsonExportTask;
import com.lostandfound.tasks.JsonImportTask;
import com.lostandfound.util.FxUtil;
import com.lostandfound.util.Session;
import com.lostandfound.view.SceneManager;
import javafx.fxml.FXML;
import javafx.scene.control.Button;
import javafx.scene.control.Label;
import javafx.scene.control.ListView;
import javafx.scene.layout.VBox;
import javafx.stage.FileChooser;

import java.io.File;
import java.nio.file.Path;
import java.time.LocalDate;

/**
 * JSON export and import, both running as background tasks with an animated
 * progress bar. The import can be cancelled half-way.
 */
public class DataToolsController {

    @FXML private Button exportMineButton;
    @FXML private Button exportAllButton;
    @FXML private VBox exportProgressBox;
    @FXML private Label exportResultLabel;
    @FXML private Button importButton;
    @FXML private Button cancelImportButton;
    @FXML private VBox importProgressBox;
    @FXML private Label importResultLabel;
    @FXML private ListView<String> importErrorsList;

    private JsonImportTask importTask;

    @FXML
    private void initialize()
    {
        boolean admin = Session.isAdmin();
        exportAllButton.setVisible(admin);
        exportAllButton.setManaged(admin);
        cancelImportButton.setVisible(false);
        showErrors(false);
    }

    // ---- Export ----------------------------------------------------------

    @FXML
    private void onExportMine()
    {
        export(false);
    }

    @FXML
    private void onExportAll()
    {
        export(true);
    }

    private void export(boolean all)
    {
        FileChooser chooser = jsonChooser("Export reports");
        chooser.setInitialFileName((all ? "all-reports-" : "my-reports-") + LocalDate.now() + ".json");
        File file = chooser.showSaveDialog(SceneManager.getStage());
        if (file == null)
        {
            return;
        }

        JsonExportTask task = new JsonExportTask(Session.getCurrentUser(), file.toPath(), all);
        exportResultLabel.setText("");
        exportProgressBox.getChildren().setAll(progressFor(task));
        setExporting(true);

        task.setOnSucceeded(e -> {
            setExporting(false);
            int count = task.getValue();
            exportResultLabel.setText("✓ Exported " + count + (count == 1 ? " report" : " reports") + " to " + file.getName());
        });
        task.setOnFailed(e -> {
            setExporting(false);
            exportResultLabel.setText("Export failed: " + FxUtil.friendlyMessage(task.getException()));
        });
        BackgroundExecutor.execute(task);
    }

    private void setExporting(boolean busy)
    {
        exportMineButton.setDisable(busy);
        exportAllButton.setDisable(busy);
    }

    // ---- Import ----------------------------------------------------------

    @FXML
    private void onImport()
    {
        File file = jsonChooser("Import reports").showOpenDialog(SceneManager.getStage());
        if (file == null)
        {
            return;
        }
        startImport(file.toPath());
    }

    /** Imports the given file in the background. */
    public void startImport(Path file)
    {
        importTask = new JsonImportTask(Session.getCurrentUser(), file);
        JsonImportTask task = importTask;

        importResultLabel.setText("");
        showErrors(false);
        importProgressBox.getChildren().setAll(progressFor(task));
        importButton.setDisable(true);
        cancelImportButton.setVisible(true);

        task.setOnSucceeded(e -> showImportResult(task.getValue()));
        task.setOnCancelled(e -> {
            importDone();
            importResultLabel.setText("Import cancelled. Records imported before cancelling were kept.");
        });
        task.setOnFailed(e -> {
            importDone();
            importResultLabel.setText("Import failed: " + FxUtil.friendlyMessage(task.getException()));
        });
        BackgroundExecutor.execute(task);
    }

    @FXML
    private void onCancelImport()
    {
        if (importTask != null)
        {
            importTask.cancel();
        }
    }

    private void showImportResult(ImportResult result)
    {
        importDone();
        importResultLabel.setText(describe(result));
        importErrorsList.getItems().setAll(result.getErrors());
        showErrors(!result.getErrors().isEmpty());
        if (result.getImported() > 0)
        {
            MainController.get().refreshUnreadCount();
        }
    }

    /** "✓ Imported 3 of 5 records · 1 duplicate skipped · 1 invalid record" */
    private static String describe(ImportResult r)
    {
        StringBuilder text = new StringBuilder(r.isCancelled() ? "Import cancelled. " : "✓ ");
        text.append("Imported ").append(r.getImported()).append(" of ").append(r.getTotal())
            .append(r.getTotal() == 1 ? " record" : " records");
        if (r.getDuplicates() > 0)
        {
            text.append("  ·  ").append(r.getDuplicates()).append(r.getDuplicates() == 1 ? " duplicate" : " duplicates").append(" skipped");
        }
        if (!r.getErrors().isEmpty())
        {
            text.append("  ·  ").append(r.getErrors().size()).append(r.getErrors().size() == 1 ? " invalid record" : " invalid records");
        }
        return text.toString();
    }

    private void importDone()
    {
        importButton.setDisable(false);
        cancelImportButton.setVisible(false);
    }

    private void showErrors(boolean show)
    {
        importErrorsList.setVisible(show);
        importErrorsList.setManaged(show);
    }

    // ---- Helpers ---------------------------------------------------------

    /** A progress bar plus a message line, both following the task. */
    private VBox progressFor(javafx.concurrent.Task<?> task)
    {
        AnimatedProgressBar bar = new AnimatedProgressBar();
        bar.track(task);
        Label message = new Label();
        message.getStyleClass().add("hint");
        message.textProperty().bind(task.messageProperty());
        return new VBox(4, bar, message);
    }

    private static FileChooser jsonChooser(String title)
    {
        FileChooser chooser = new FileChooser();
        chooser.setTitle(title);
        chooser.getExtensionFilters().add(new FileChooser.ExtensionFilter("JSON files", "*.json"));
        return chooser;
    }
}
