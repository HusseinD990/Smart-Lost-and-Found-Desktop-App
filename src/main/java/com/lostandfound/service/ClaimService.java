package com.lostandfound.service;

import com.lostandfound.dao.ActivityDAO;
import com.lostandfound.dao.ClaimDAO;
import com.lostandfound.dao.ItemReportDAO;
import com.lostandfound.dao.NotificationDAO;
import com.lostandfound.dao.UserDAO;
import com.lostandfound.model.Activity;
import com.lostandfound.model.Claim;
import com.lostandfound.model.ClaimStatus;
import com.lostandfound.model.ItemReport;
import com.lostandfound.model.Notification;
import com.lostandfound.model.NotificationType;
import com.lostandfound.model.ReportStatus;
import com.lostandfound.model.ReportType;
import com.lostandfound.model.User;

import java.util.List;
import java.util.stream.Collectors;

public class ClaimService {

    private final ClaimDAO claimDAO = new ClaimDAO();
    private final ItemReportDAO reportDAO = new ItemReportDAO();
    private final UserDAO userDAO = new UserDAO();
    private final NotificationDAO notificationDAO = new NotificationDAO();
    private final ActivityDAO activityDAO = new ActivityDAO();

    // ---------- Submit ----------

    public Claim submitClaim(User actor, int foundReportId, String ownershipDetails)
    {
        requireLoggedIn(actor);

        ItemReport report = reportDAO.findById(foundReportId)
                                     .orElseThrow(() -> new ServiceException("Report not found"));
        if (report.getReportType() != ReportType.FOUND)
        {
            throw new ServiceException("Claims can only be submitted on found-item reports");
        }
        if (!report.isOpen())
        {
            throw new ServiceException("This report is no longer open for claims");
        }
        if (report.getUserId() == actor.getUserId())
        {
            throw new ServiceException("You cannot claim an item you reported as found");
        }
        if (claimDAO.existsActiveClaim(actor.getUserId(), foundReportId))
        {
            throw new ServiceException("You already have an active claim on this item");
        }

        String details = ownershipDetails == null ? null : ownershipDetails.trim();
        Claim claim = new Claim(foundReportId, actor.getUserId(), details);
        try
        {
            claim.validate();
        }
        catch (IllegalArgumentException e)
        {
            throw new ServiceException(e.getMessage());
        }

        claimDAO.insert(claim);
        log(actor, "CLAIM_SUBMITTED", "Claim submitted on: " + report.getTitle(), foundReportId, claim.getClaimId());

        // Tell the finder (no evidence in the message) and every admin
        String message = "New claim on found item: " + report.getTitle();
        notifyUser(report.getUserId(), message, claim.getClaimId());
        for (User u : userDAO.findAll())
        {
            if (u.isAdmin() && u.getUserId() != report.getUserId() && u.getUserId() != actor.getUserId())
            {
                notifyUser(u.getUserId(), message, claim.getClaimId());
            }
        }
        return claim;
    }

    // ---------- Read (evidence protection lives here) ----------

    /** Claimant or admin only: this is the only method that returns evidence for one claim. */
    public Claim getClaim(User actor, int claimId)
    {
        requireLoggedIn(actor);
        Claim claim = load(claimId);
        requireClaimantOrAdmin(actor, claim);
        return claim;
    }

    public List<Claim> getMyClaims(User actor)
    {
        requireLoggedIn(actor);
        return claimDAO.findByClaimant(actor.getUserId());
    }

    /**
     * The finder (or an admin) can see the claims on a found report.
     * The finder gets copies WITHOUT the evidence and without the decision reason.
     */
    public List<Claim> getClaimsOnReport(User actor, int foundReportId)
    {
        requireLoggedIn(actor);
        ItemReport report = reportDAO.findById(foundReportId)
                                     .orElseThrow(() -> new ServiceException("Report not found"));
        boolean isFinder = report.getUserId() == actor.getUserId();
        if (!isFinder && !actor.isAdmin())
        {
            throw new AuthorizationException("You can only view claims on your own reports");
        }

        List<Claim> claims = claimDAO.findByFoundReport(foundReportId);
        if (actor.isAdmin())
        {
            return claims;
        }
        return claims.stream().map(this::redact).collect(Collectors.toList());
    }

    public List<Claim> getAllClaims(User actor)
    {
        requireAdmin(actor);
        return claimDAO.findAll();
    }

    public List<Claim> getClaimsByStatus(User actor, ClaimStatus status)
    {
        requireAdmin(actor);
        return claimDAO.findByStatus(status);
    }

    public List<Activity> getClaimHistory(User actor, int claimId)
    {
        requireLoggedIn(actor);
        Claim claim = load(claimId);
        requireClaimantOrAdmin(actor, claim);
        return activityDAO.findByClaim(claimId);
    }

    // ---------- Review workflow (admin only) ----------

    public void startReview(User admin, int claimId)
    {
        requireAdmin(admin);
        Claim claim = load(claimId);
        requireNotOwnClaim(admin, claim);
        requireStatus(claim, ClaimStatus.PENDING);

        claimDAO.updateStatus(claimId, ClaimStatus.UNDER_REVIEW);
        String title = titleOf(claim.getFoundReportId());
        log(admin, "CLAIM_REVIEW_STARTED", "Started reviewing claim on: " + title, claim.getFoundReportId(), claimId);
        notifyUser(claim.getClaimantId(), "Your claim on \"" + title + "\" is now under review", claimId);
    }

    public void approve(User admin, int claimId, String reason)
    {
        requireAdmin(admin);
        Claim claim = load(claimId);
        requireNotOwnClaim(admin, claim);
        requireStatus(claim, ClaimStatus.UNDER_REVIEW);
        String cleanReason = requireReason(reason);

        for (Claim other : claimDAO.findByFoundReport(claim.getFoundReportId()))
        {
            if (other.getStatus() == ClaimStatus.APPROVED)
            {
                throw new ServiceException("Another claim has already been approved for this item");
            }
        }

        claimDAO.recordDecision(claimId, ClaimStatus.APPROVED, admin.getUserId(), cleanReason);
        String title = titleOf(claim.getFoundReportId());
        log(admin, "CLAIM_APPROVED", "Approved claim on: " + title, claim.getFoundReportId(), claimId);
        notifyUser(claim.getClaimantId(), "Your claim on \"" + title + "\" was approved", claimId);
    }

    public void reject(User admin, int claimId, String reason)
    {
        requireAdmin(admin);
        Claim claim = load(claimId);
        requireNotOwnClaim(admin, claim);
        requireStatus(claim, ClaimStatus.UNDER_REVIEW);
        String cleanReason = requireReason(reason);

        claimDAO.recordDecision(claimId, ClaimStatus.REJECTED, admin.getUserId(), cleanReason);
        String title = titleOf(claim.getFoundReportId());
        log(admin, "CLAIM_REJECTED", "Rejected claim on: " + title, claim.getFoundReportId(), claimId);
        notifyUser(claim.getClaimantId(), "Your claim on \"" + title + "\" was rejected", claimId);
    }

    /** The item was physically handed over: closes the claim and the report. */
    public void markReturned(User admin, int claimId)
    {
        requireAdmin(admin);
        Claim claim = load(claimId);
        requireNotOwnClaim(admin, claim);
        requireStatus(claim, ClaimStatus.APPROVED);

        int reportId = claim.getFoundReportId();
        String title = titleOf(reportId);

        claimDAO.updateStatus(claimId, ClaimStatus.RETURNED);
        reportDAO.updateStatus(reportId, ReportStatus.RETURNED);
        log(admin, "ITEM_RETURNED", "Item returned: " + title, reportId, claimId);
        notifyUser(claim.getClaimantId(), "The item \"" + title + "\" was marked as returned to you", claimId);

        // Any other claim still open on this item can no longer succeed
        for (Claim other : claimDAO.findByFoundReport(reportId))
        {
            ClaimStatus s = other.getStatus();
            if (s == ClaimStatus.PENDING || s == ClaimStatus.UNDER_REVIEW)
            {
                claimDAO.recordDecision(other.getClaimId(), ClaimStatus.REJECTED, admin.getUserId(),
                                        "The item was returned to another claimant");
                log(admin, "CLAIM_REJECTED", "Auto-rejected claim on: " + title, reportId, other.getClaimId());
                notifyUser(other.getClaimantId(), "Your claim on \"" + title + "\" was rejected", other.getClaimId());
            }
        }
    }

    // ---------- Withdraw (claimant only) ----------

    /** The UI should ask for confirmation before calling this. */
    public void withdrawClaim(User actor, int claimId)
    {
        requireLoggedIn(actor);
        Claim claim = load(claimId);
        if (claim.getClaimantId() != actor.getUserId())
        {
            throw new AuthorizationException("You can only withdraw your own claims");
        }
        if (claim.getStatus() != ClaimStatus.PENDING && claim.getStatus() != ClaimStatus.UNDER_REVIEW)
        {
            throw new ServiceException("Only pending or under-review claims can be withdrawn");
        }

        String title = titleOf(claim.getFoundReportId());
        claimDAO.delete(claimId);
        // The claim row is gone, so the log entry has no claim id
        log(actor, "CLAIM_WITHDRAWN", "Withdrew claim on: " + title, claim.getFoundReportId(), null);
    }

    // ---------- Helpers ----------

    private Claim load(int claimId)
    {
        return claimDAO.findById(claimId).orElseThrow(() -> new ServiceException("Claim not found"));
    }

    private void requireLoggedIn(User actor)
    {
        if (actor == null)
        {
            throw new AuthorizationException("You must be logged in");
        }
    }

    private void requireAdmin(User actor)
    {
        if (actor == null || !actor.isAdmin())
        {
            throw new AuthorizationException("Only administrators can do this");
        }
    }

    private void requireClaimantOrAdmin(User actor, Claim claim)
    {
        if (claim.getClaimantId() != actor.getUserId() && !actor.isAdmin())
        {
            throw new AuthorizationException("You can only view your own claims");
        }
    }

    private void requireNotOwnClaim(User admin, Claim claim)
    {
        if (claim.getClaimantId() == admin.getUserId())
        {
            throw new AuthorizationException("You cannot review your own claim");
        }
    }

    private void requireStatus(Claim claim, ClaimStatus expected)
    {
        if (claim.getStatus() != expected)
        {
            throw new ServiceException("Claim must be " + expected + " for this action (currently "
                                       + claim.getStatus() + ")");
        }
    }

    private String requireReason(String reason)
    {
        if (reason == null || reason.isBlank())
        {
            throw new ServiceException("A reason is required");
        }
        String clean = reason.trim();
        if (clean.length() > 500)
        {
            throw new ServiceException("The reason must be at most 500 characters");
        }
        return clean;
    }

    /** A copy without the private evidence or the decision reason. */
    private Claim redact(Claim c)
    {
        Claim copy = new Claim();
        copy.setClaimId(c.getClaimId());
        copy.setFoundReportId(c.getFoundReportId());
        copy.setClaimantId(c.getClaimantId());
        copy.setStatus(c.getStatus());
        copy.setReviewerId(c.getReviewerId());
        copy.setDecisionDate(c.getDecisionDate());
        copy.setCreatedAt(c.getCreatedAt());
        // ownershipDetails and decisionReason stay null on purpose
        return copy;
    }

    private String titleOf(int reportId)
    {
        return reportDAO.findById(reportId).map(ItemReport::getTitle).orElse("item");
    }

    private void log(User actor, String action, String details, int reportId, Integer claimId)
    {
        activityDAO.insert(new Activity(actor.getUserId(), action, details, reportId, claimId));
    }

    private void notifyUser(int userId, String message, int claimId)
    {
        notificationDAO.insert(new Notification(userId, NotificationType.CLAIM_UPDATE, message, claimId));
    }
}