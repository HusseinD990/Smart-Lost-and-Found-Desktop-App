package com.lostandfound.service;

import com.lostandfound.dao.NotificationDAO;
import com.lostandfound.model.Notification;
import com.lostandfound.model.NotificationType;
import com.lostandfound.model.User;

import java.util.List;

public class NotificationService {

    private final NotificationDAO notificationDAO = new NotificationDAO();

    // ---------- Read ----------

    public List<Notification> getMyNotifications(User actor)
    {
        requireLoggedIn(actor);
        return notificationDAO.findByUser(actor.getUserId());
    }

    public int getUnreadCount(User actor)
    {
        requireLoggedIn(actor);
        return notificationDAO.countUnread(actor.getUserId());
    }

    // ---------- Update ----------

    public void markAsRead(User actor, int notificationId)
    {
        requireLoggedIn(actor);
        requireOwner(actor, load(notificationId));
        notificationDAO.markAsRead(notificationId);
    }

    public void markAllAsRead(User actor)
    {
        requireLoggedIn(actor);
        notificationDAO.markAllAsRead(actor.getUserId());
    }

    public void delete(User actor, int notificationId)
    {
        requireLoggedIn(actor);
        requireOwner(actor, load(notificationId));
        notificationDAO.delete(notificationId);
    }

    // ---------- Create (called by other services and by Student 2's matching code) ----------

    /** relatedReportId is the found report that may match the user's lost report. */
    public void notifyPossibleMatch(int userId, String message, int relatedReportId)
    {
        create(userId, NotificationType.POSSIBLE_MATCH, message, relatedReportId);
    }

    public void notifyReportUpdate(int userId, String message, int reportId)
    {
        create(userId, NotificationType.REPORT_UPDATE, message, reportId);
    }

    // ---------- Helpers ----------

    private void create(int userId, NotificationType type, String message, int relatedId)
    {
        if (message == null || message.isBlank())
        {
            throw new ServiceException("A notification needs a message");
        }
        String clean = message.trim();
        if (clean.length() > 255)
        {
            clean = clean.substring(0, 255);   // the column is VARCHAR(255)
        }
        notificationDAO.insert(new Notification(userId, type, clean, relatedId));
    }

    private Notification load(int notificationId)
    {
        return notificationDAO.findById(notificationId)
                              .orElseThrow(() -> new ServiceException("Notification not found"));
    }

    private void requireLoggedIn(User actor)
    {
        if (actor == null)
        {
            throw new AuthorizationException("You must be logged in");
        }
    }

    private void requireOwner(User actor, Notification n)
    {
        if (n.getUserId() != actor.getUserId())
        {
            throw new AuthorizationException("You can only manage your own notifications");
        }
    }
}