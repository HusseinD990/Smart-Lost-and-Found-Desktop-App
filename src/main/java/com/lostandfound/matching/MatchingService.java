package com.lostandfound.matching;

import com.lostandfound.model.ItemReport;
import com.lostandfound.model.MatchResult;
import com.lostandfound.model.ReportType;
import com.lostandfound.model.User;
import com.lostandfound.service.ItemReportService;
import com.lostandfound.service.MatchDismissalService;
import com.lostandfound.service.NotificationService;
import com.lostandfound.service.ProgressCallback;
import com.lostandfound.service.ServiceException;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Set;

/**
 * Finds possible matches between lost and found reports.
 *
 * These methods read the database and can take a while, so the UI calls them from a
 * background task (see tasks/MatchingTask). Results are suggestions only: they never
 * change a report or a claim by themselves.
 */
public class MatchingService {

    private final MatchScorer scorer;
    private final ItemReportService reportService = new ItemReportService();
    private final MatchDismissalService dismissalService = new MatchDismissalService();
    private final NotificationService notificationService = new NotificationService();

    public MatchingService()
    {
        this(new MatchScorer());
    }

    public MatchingService(MatchScorer scorer)
    {
        this.scorer = scorer;
    }

    public MatchScorer getScorer()
    {
        return scorer;
    }

    /**
     * Ranked found-report candidates for one of the user's lost reports, best first.
     * Skips the user's own found reports and the ones they marked as "not a match".
     *
     * @param progress reports progress after each candidate and is checked for cancellation
     */
    public List<MatchResult> findMatches(User actor, ItemReport lost, ProgressCallback progress)
    {
        if (lost.getReportType() != ReportType.LOST)
        {
            throw new ServiceException("Matches are searched for lost-item reports");
        }
        Set<Integer> dismissed = dismissalService.getDismissedFoundIds(actor, lost.getReportId());
        List<ItemReport> candidates = reportService.getOpenReports(ReportType.FOUND);

        List<MatchResult> results = new ArrayList<>();
        int done = 0;
        for (ItemReport found : candidates)
        {
            if (progress.isCancelled())
            {
                break;
            }
            boolean skip = found.getUserId() == lost.getUserId() || dismissed.contains(found.getReportId());
            if (!skip)
            {
                MatchResult r = scorer.score(lost, found);
                if (r.getTotalScore() >= MatchScorer.MIN_SCORE)
                {
                    results.add(r);
                }
            }
            done++;
            progress.onProgress(done, candidates.size());
        }
        Collections.sort(results); // MatchResult sorts highest score first
        return results;
    }

    /**
     * Called after a found report is created or edited: tells the owners of open lost
     * reports that look like a good match. Returns how many people were notified.
     */
    public int notifyPossibleOwners(ItemReport found)
    {
        if (found.getReportType() != ReportType.FOUND || !found.isOpen())
        {
            return 0;
        }
        int notified = 0;
        for (ItemReport lost : reportService.getOpenReports(ReportType.LOST))
        {
            if (lost.getUserId() == found.getUserId())
            {
                continue;
            }
            MatchResult r = scorer.score(lost, found);
            if (r.getTotalScore() >= MatchScorer.NOTIFY_SCORE)
            {
                int percent = (int) Math.round(r.getTotalScore() * 100);
                notificationService.notifyPossibleMatch(lost.getUserId(),
                        "Possible match (" + percent + "%) for your \"" + lost.getTitle() + "\": " + found.getTitle(),
                        found.getReportId());
                notified++;
            }
        }
        return notified;
    }

    /** The user says this found item is not theirs; it won't be suggested again. */
    public void dismiss(User actor, int lostReportId, int foundReportId)
    {
        dismissalService.dismiss(actor, lostReportId, foundReportId);
    }

    public List<CriterionResult> explain(MatchResult result)
    {
        return scorer.explain(result);
    }
}
