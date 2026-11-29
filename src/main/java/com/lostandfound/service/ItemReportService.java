package com.lostandfound.service;

import com.lostandfound.dao.ActivityDAO;
import com.lostandfound.dao.CategoryDAO;
import com.lostandfound.dao.ClaimDAO;
import com.lostandfound.dao.ItemReportDAO;
import com.lostandfound.model.Activity;
import com.lostandfound.model.Category;
import com.lostandfound.model.Claim;
import com.lostandfound.model.ClaimStatus;
import com.lostandfound.model.ItemReport;
import com.lostandfound.model.ReportStatus;
import com.lostandfound.model.ReportType;
import com.lostandfound.model.User;

import java.time.LocalDate;
import java.util.List;

public class ItemReportService {

    private final ItemReportDAO reportDAO = new ItemReportDAO();
    private final CategoryDAO categoryDAO = new CategoryDAO();
    private final ClaimDAO claimDAO = new ClaimDAO();
    private final ActivityDAO activityDAO = new ActivityDAO();

    // ---------- Create ----------

    /** The owner is always the logged-in user and the status always starts as OPEN. */
    public ItemReport createReport(User actor, ItemReport report)
    {
        requireLoggedIn(actor);

        report.setUserId(actor.getUserId());
        report.setStatus(ReportStatus.OPEN);
        validate(report);

        reportDAO.insert(report);
        log(actor, "REPORT_CREATED",
            report.getReportType() + " report: " + report.getTitle(), report.getReportId());
        return report;
    }

    // ---------- Read ----------

    public ItemReport getReport(int reportId)
    {
        return reportDAO.findById(reportId)
                        .orElseThrow(() -> new ServiceException("Report not found"));
    }

    public List<ItemReport> getMyReports(User actor)
    {
        requireLoggedIn(actor);
        return reportDAO.findByUser(actor.getUserId());
    }

    public List<ItemReport> getOpenReports(ReportType type)
    {
        return reportDAO.findByType(type, ReportStatus.OPEN);
    }

    /** Every filter is optional: pass null to ignore it. */
    public List<ItemReport> search(String keyword, Integer categoryId, LocalDate from, LocalDate to,
                                   String location, String color, ReportStatus status, ReportType type)
    {
        if (from != null && to != null && from.isAfter(to))
        {
            throw new ServiceException("The start date must be before the end date");
        }
        return reportDAO.search(keyword, categoryId, from, to, location, color, status, type);
    }

    public List<Category> getCategories()
    {
        return categoryDAO.findAll();
    }

    // ---------- Update ----------

    /**
     * Only the descriptive fields can change. Owner, type and status are never taken
     * from the object passed in, so the UI can't change them by accident.
     */
    public ItemReport updateReport(User actor, ItemReport changes)
    {
        requireLoggedIn(actor);
        ItemReport existing = getReport(changes.getReportId());
        requireOwnerOrAdmin(actor, existing);

        existing.setCategoryId(changes.getCategoryId());
        existing.setTitle(changes.getTitle());
        existing.setDescription(changes.getDescription());
        existing.setColor(changes.getColor());
        existing.setBrand(changes.getBrand());
        existing.setDistinguishingFeatures(changes.getDistinguishingFeatures());
        existing.setEventDate(changes.getEventDate());
        existing.setLocation(changes.getLocation());
        existing.setImagePath(changes.getImagePath());
        validate(existing);

        reportDAO.update(existing);
        log(actor, "REPORT_UPDATED", "Updated report: " + existing.getTitle(), existing.getReportId());
        return getReport(existing.getReportId());
    }

    /**
     * Owners may reopen, resolve or close their own reports.
     * RETURNED and EXPIRED are reserved for administrators.
     */
    public void changeStatus(User actor, int reportId, ReportStatus newStatus)
    {
        requireLoggedIn(actor);
        ItemReport report = getReport(reportId);
        requireOwnerOrAdmin(actor, report);

        boolean adminOnly = newStatus == ReportStatus.RETURNED || newStatus == ReportStatus.EXPIRED;
        if (adminOnly && !actor.isAdmin())
        {
            throw new AuthorizationException("Only administrators can mark a report as " + newStatus);
        }

        ReportStatus old = report.getStatus();
        reportDAO.updateStatus(reportId, newStatus);
        log(actor, "REPORT_STATUS_CHANGED",
            "\"" + report.getTitle() + "\": " + old + " -> " + newStatus, reportId);
    }

    // ---------- Delete ----------

    public void deleteReport(User actor, int reportId)
    {
        requireLoggedIn(actor);
        ItemReport report = getReport(reportId);
        requireOwnerOrAdmin(actor, report);

        for (Claim claim : claimDAO.findByFoundReport(reportId))
        {
            ClaimStatus s = claim.getStatus();
            if (s == ClaimStatus.PENDING || s == ClaimStatus.UNDER_REVIEW || s == ClaimStatus.APPROVED)
            {
                throw new ServiceException("This report has an active claim and cannot be deleted");
            }
        }

        reportDAO.delete(reportId);
        // The report is gone, so the activity row has no report id to point to
        log(actor, "REPORT_DELETED", "Deleted report #" + reportId + ": " + report.getTitle(), null);
    }

    // ---------- Helpers ----------

    private void requireLoggedIn(User actor)
    {
        if (actor == null)
        {
            throw new AuthorizationException("You must be logged in");
        }
    }

    private void requireOwnerOrAdmin(User actor, ItemReport report)
    {
        boolean isOwner = report.getUserId() == actor.getUserId();
        if (!isOwner && !actor.isAdmin())
        {
            throw new AuthorizationException("You can only manage your own reports");
        }
    }

    private void validate(ItemReport report)
    {
        try
        {
            report.validate();
        }
        catch (IllegalArgumentException e)
        {
            throw new ServiceException(e.getMessage());
        }
        if (categoryDAO.findById(report.getCategoryId()).isEmpty())
        {
            throw new ServiceException("The selected category does not exist");
        }
    }

    private void log(User actor, String action, String details, Integer reportId)
    {
        activityDAO.insert(new Activity(actor.getUserId(), action, details, reportId, null));
    }
}