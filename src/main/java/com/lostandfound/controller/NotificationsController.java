package com.lostandfound.controller;

import com.lostandfound.model.Activity;
import com.lostandfound.model.Notification;
import com.lostandfound.service.ActivityService;
import com.lostandfound.service.NotificationService;
import com.lostandfound.util.Session;
import javafx.fxml.FXML;
import javafx.scene.control.Label;
import javafx.scene.control.ListCell;
import javafx.scene.control.ListView;

/**
 * notifications.fxml: possible-match and claim-update notifications with read/unread,
 * plus the recent-activity timeline.
 */
public class NotificationsController {

    @FXML private Label unreadLabel;
    @FXML private ListView<Notification> notificationList;
    @FXML private ListView<String> activityList;

    private final NotificationService notificationService = new NotificationService();
    private final ActivityService activityService = new ActivityService();

    @FXML
    private void initialize()
    {
        // Unread notifications start with a dot and are bold
        notificationList.setCellFactory(list -> new ListCell<>() {
            @Override
            protected void updateItem(Notification n, boolean empty)
            {
                super.updateItem(n, empty);
                if (empty || n == null)
                {
                    setText(null);
                    setStyle("");
                    return;
                }
                setText((n.isRead() ? "   " : "●  ") + "[" + n.getType() + "]  " + n.getMessage()
                        + "   (" + n.getCreatedAt().toLocalDate() + ")");
                setStyle(n.isRead() ? "" : "-fx-font-weight: bold;");
            }
        });

        // Clicking a notification marks it as read
        notificationList.setOnMouseClicked(e -> {
            Notification n = notificationList.getSelectionModel().getSelectedItem();
            if (n != null && !n.isRead())
            {
                notificationService.markAsRead(Session.getCurrentUser(), n.getNotificationId());
                refresh();
            }
        });
    }

    /** Called by MainController when the tab is opened. */
    public void refresh()
    {
        notificationList.getItems().setAll(notificationService.getMyNotifications(Session.getCurrentUser()));
        unreadLabel.setText("Notifications (" + notificationService.getUnreadCount(Session.getCurrentUser()) + " unread)");

        activityList.getItems().clear();
        for (Activity a : activityService.getRecentActivity(Session.getCurrentUser(), 20))
        {
            activityList.getItems().add(a.getCreatedAt().toLocalDate() + "  " + a.getAction() + "\n      " + a.getDetails());
        }
    }

    @FXML
    private void onMarkAllRead()
    {
        notificationService.markAllAsRead(Session.getCurrentUser());
        refresh();
    }
}
