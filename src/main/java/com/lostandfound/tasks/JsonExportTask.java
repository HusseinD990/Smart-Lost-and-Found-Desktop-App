package com.lostandfound.tasks;

import com.lostandfound.matching.MatchingService;
import com.lostandfound.model.ItemReport;
import com.lostandfound.model.MatchResult;
import com.lostandfound.model.ReportType;
import com.lostandfound.model.User;
import com.lostandfound.service.ItemReportService;
import com.lostandfound.service.JsonService;
import com.lostandfound.service.ProgressCallback;
import javafx.concurrent.Task;

import java.nio.file.Path;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * Exports reports to a JSON file in the background.
 * For the user's own export, the possible matches of each open lost report are
 * calculated first and written into the file too.
 */
public class JsonExportTask extends Task<Integer> {

    private final JsonService jsonService = new JsonService();
    private final ItemReportService reportService = new ItemReportService();
    private final MatchingService matchingService = new MatchingService();
    private final User actor;
    private final Path file;
    private final boolean allReports;

    /** allReports = true exports everything (administrators only). */
    public JsonExportTask(User actor, Path file, boolean allReports)
    {
        this.actor = actor;
        this.file = file;
        this.allReports = allReports;
    }

    @Override
    protected Integer call()
    {
        if (allReports)
        {
            updateMessage("Exporting all reports and claim history...");
            updateProgress(-1, 1);
            int count = jsonService.exportAllReports(actor, file);
            updateProgress(1, 1);
            return count;
        }

        // 1. Possible matches for each of my open lost reports
        List<ItemReport> myLost = reportService.getMyReports(actor).stream()
                .filter(r -> r.getReportType() == ReportType.LOST && r.isOpen())
                .toList();
        Map<Integer, List<Integer>> matches = new HashMap<>();
        for (int i = 0; i < myLost.size(); i++)
        {
            if (isCancelled())
            {
                return 0;
            }
            ItemReport lost = myLost.get(i);
            updateMessage("Finding matches for \"" + lost.getTitle() + "\"...");
            List<Integer> ids = matchingService.findMatches(actor, lost, ProgressCallback.NONE).stream()
                    .map(MatchResult::getFoundReport)
                    .map(ItemReport::getReportId)
                    .toList();
            matches.put(lost.getReportId(), ids);
            updateProgress(i + 1, myLost.size() + 1);
        }

        // 2. Write the file
        updateMessage("Writing " + file.getFileName() + "...");
        int count = jsonService.exportMyReports(actor, file, matches);
        updateProgress(1, 1);
        return count;
    }
}
