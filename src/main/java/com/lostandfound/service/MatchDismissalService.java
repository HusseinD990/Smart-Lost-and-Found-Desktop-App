package com.lostandfound.service;

import com.lostandfound.dao.ItemReportDAO;
import com.lostandfound.dao.MatchDismissalDAO;
import com.lostandfound.model.ItemReport;
import com.lostandfound.model.ReportType;
import com.lostandfound.model.User;

import java.util.Set;

public class MatchDismissalService {

    private final MatchDismissalDAO dismissalDAO = new MatchDismissalDAO();
    private final ItemReportDAO reportDAO = new ItemReportDAO();

    /** The user marks a found report as "not a match" for one of their own lost reports. */
    public void dismiss(User actor, int lostReportId, int foundReportId)
    {
        requireLoggedIn(actor);
        ItemReport lost = loadLost(lostReportId);
        loadFound(foundReportId);
        requireOwner(actor, lost);

        dismissalDAO.insert(actor.getUserId(), lostReportId, foundReportId);
    }

    /** Matching code uses this to skip candidates the user already rejected. */
    public Set<Integer> getDismissedFoundIds(User actor, int lostReportId)
    {
        requireLoggedIn(actor);
        ItemReport lost = loadLost(lostReportId);
        requireOwner(actor, lost);

        return dismissalDAO.findDismissedFoundIds(actor.getUserId(), lostReportId);
    }

    public void undoDismiss(User actor, int lostReportId, int foundReportId)
    {
        requireLoggedIn(actor);
        ItemReport lost = loadLost(lostReportId);
        requireOwner(actor, lost);

        dismissalDAO.delete(actor.getUserId(), lostReportId, foundReportId);
    }

    // ---------- Helpers ----------

    private ItemReport loadLost(int reportId)
    {
        ItemReport r = reportDAO.findById(reportId).orElseThrow(() -> new ServiceException("Report not found"));
        if (r.getReportType() != ReportType.LOST)
        {
            throw new ServiceException("The first report must be a lost report");
        }
        return r;
    }

    private void loadFound(int reportId)
    {
        ItemReport r = reportDAO.findById(reportId).orElseThrow(() -> new ServiceException("Report not found"));
        if (r.getReportType() != ReportType.FOUND)
        {
            throw new ServiceException("The second report must be a found report");
        }
    }

    private void requireLoggedIn(User actor)
    {
        if (actor == null)
        {
            throw new AuthorizationException("You must be logged in");
        }
    }

    private void requireOwner(User actor, ItemReport lost)
    {
        if (lost.getUserId() != actor.getUserId())
        {
            throw new AuthorizationException("You can only dismiss matches for your own lost reports");
        }
    }
}