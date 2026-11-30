package com.lostandfound.tasks;

import com.lostandfound.matching.MatchingService;
import com.lostandfound.model.ItemReport;
import com.lostandfound.model.MatchResult;
import com.lostandfound.model.User;
import com.lostandfound.service.ProgressCallback;
import javafx.concurrent.Task;

import java.util.List;

/**
 * Compares one lost report with every open found report on a background thread.
 *
 * Progress and messages are published with updateProgress / updateMessage, which
 * JavaFX forwards to the Application Thread, so the UI can bind a progress bar or
 * the scanning animation to them safely. cancel() stops the scan between two candidates.
 */
public class MatchingTask extends Task<List<MatchResult>> {

    private final MatchingService matchingService;
    private final User actor;
    private final ItemReport lostReport;

    public MatchingTask(MatchingService matchingService, User actor, ItemReport lostReport)
    {
        this.matchingService = matchingService;
        this.actor = actor;
        this.lostReport = lostReport;
    }

    @Override
    protected List<MatchResult> call()
    {
        updateMessage("Loading found reports...");
        updateProgress(-1, 1); // unknown until we know how many candidates there are

        List<MatchResult> results = matchingService.findMatches(actor, lostReport, new ProgressCallback() {
            @Override
            public void onProgress(int done, int total)
            {
                updateProgress(done, total);
                updateMessage("Compared " + done + " of " + total + " found reports");
            }

            @Override
            public boolean isCancelled()
            {
                return MatchingTask.this.isCancelled();
            }
        });

        updateMessage(results.isEmpty() ? "No likely matches"
                : results.size() == 1 ? "1 possible match" : results.size() + " possible matches");
        return results;
    }
}
