package com.lostandfound.tasks;

import com.lostandfound.model.User;
import com.lostandfound.service.ImportResult;
import com.lostandfound.service.JsonService;
import com.lostandfound.service.ProgressCallback;
import javafx.concurrent.Task;

import java.nio.file.Path;

/**
 * Imports reports from a JSON file in the background, one record at a time,
 * with progress and cancellation (records already imported stay saved).
 */
public class JsonImportTask extends Task<ImportResult> {

    private final JsonService jsonService = new JsonService();
    private final User actor;
    private final Path file;

    public JsonImportTask(User actor, Path file)
    {
        this.actor = actor;
        this.file = file;
    }

    @Override
    protected ImportResult call()
    {
        updateMessage("Reading " + file.getFileName() + "...");
        updateProgress(-1, 1);
        return jsonService.importReports(actor, file, new ProgressCallback() {
            @Override
            public void onProgress(int done, int total)
            {
                updateProgress(done, total);
                updateMessage("Imported " + done + " of " + total + " records");
            }

            @Override
            public boolean isCancelled()
            {
                return JsonImportTask.this.isCancelled();
            }
        });
    }
}
