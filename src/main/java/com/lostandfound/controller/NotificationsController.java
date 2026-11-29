package com.lostandfound.controller;

import com.lostandfound.model.Notification;
import com.lostandfound.model.NotificationType;
import com.lostandfound.service.NotificationService;
import com.lostandfound.util.FxUtil;
import com.lostandfound.util.Session;
import com.lostandfound.view.components.ActivityTimeline;
import javafx.fxml.FXML;
import javafx.geometry.Pos;
import javafx.scene.control.Button;
import javafx.scene.control.Label;
import javafx.scene.control.ListCell;
import javafx.scene.control.ListView;
import javafx.scene.control.ToggleButton;
import javafx.scene.layout.HBox;
import javafx.scene.layout.Priority;
import javafx.scene.layout.Region;
import javafx.scene.layout.StackPane;
import javafx.scene.layout.VBox;
import javafx.scene.shape.Circle;

import java.util.ArrayList;
import java.util.List;

/**
 * Notification center: possible matches, claim updates and report updates,
 * with read/unread indicators.
 */
public class NotificationsController {

    @FXML private Label summaryLabel;
    @FXML private ToggleButton unreadOnlyToggle;
    @FXML private Button markAllButton;
    @FXML private ListView<Notification> notificationList;

    private final NotificationService notificationService = new NotificationService();
    private List<Notification> all = new ArrayList<>();

    @FXML
    private void initialize()
    {
        notificationList.setCellFactory(list -> new NotificationCell());
        unreadOnlyToggle.selectedProperty().addListener((obs, old, on) -> applyFilter());
        load();
    }

    private void load()
    {
        FxUtil.runInBackground(() -> notificationService.getMyNotifications(Session.getCurrentUser()), list -> {
            all = list;
            applyFilter();
            MainController.get().setUnreadCount(unreadCount());
        });
    }

    private void applyFilter()
    {
        List<Notification> shown = unreadOnlyToggle.isSelected()
                ? all.stream().filter(n -> !n.isRead()).toList()
                : all;
        notificationList.getItems().setAll(shown);
        int unread = unreadCount();
        summaryLabel.setText(all.isEmpty() ? "No notifications yet."
                : unread == 0 ? "Everything is read." : unread + " unread of " + all.size());
        markAllButton.setDisable(unread == 0);
    }

    private int unreadCount()
    {
        return (int) all.stream().filter(n -> !n.isRead()).count();
    }

    @FXML
    private void onMarkAllRead()
    {
        FxUtil.runInBackground(() -> {
            notificationService.markAllAsRead(Session.getCurrentUser());
            return null;
        }, ignored -> load());
    }

    private void delete(Notification n)
    {
        FxUtil.runInBackground(() -> {
            notificationService.delete(Session.getCurrentUser(), n.getNotificationId());
            return null;
        }, ignored -> load());
    }

    /** Marks it as read and opens whatever it is about. */
    private void open(Notification n)
    {
        if (!n.isRead())
        {
            FxUtil.runInBackground(() -> {
                notificationService.markAsRead(Session.getCurrentUser(), n.getNotificationId());
                return null;
            }, ignored -> MainController.get().refreshUnreadCount(), error -> { });
        }
        Integer related = n.getRelatedId();
        if (related == null)
        {
            load();
            return;
        }
        MainController main = MainController.get();
        switch (n.getType())
        {
            // relatedId is a report id
            case POSSIBLE_MATCH, REPORT_UPDATE -> main.openReportDetail(related);
            // relatedId is a claim id: admins review it, claimants follow it in My Claims.
            // The finder of the item can't open the claim itself (private), so show their reports.
            case CLAIM_UPDATE -> {
                if (Session.isAdmin())
                {
                    main.showReviewClaims(related);
                }
                else if (n.getMessage().startsWith("New claim"))
                {
                    main.showMyReports();
                }
                else
                {
                    main.showClaims(related);
                }
            }
        }
    }

    // ---- List cell -------------------------------------------------------

    private class NotificationCell extends ListCell<Notification> {
        @Override
        protected void updateItem(Notification n, boolean empty)
        {
            super.updateItem(n, empty);
            getStyleClass().remove("unread");
            if (empty || n == null)
            {
                setGraphic(null);
                setText(null);
                return;
            }

            // Unread dot
            Circle dot = new Circle(4);
            dot.getStyleClass().add("unread-dot");
            dot.setVisible(!n.isRead());

            // Icon by type
            Label icon = new Label(iconFor(n.getType()));
            icon.getStyleClass().addAll("notification-icon", "notification-icon-" + n.getType().name().toLowerCase().replace('_', '-'));
            StackPane iconBox = new StackPane(icon);
            iconBox.setMinWidth(34);

            Label message = new Label(n.getMessage());
            message.setWrapText(true);
            message.getStyleClass().add(n.isRead() ? "notification-read" : "notification-unread");
            Label meta = new Label(labelFor(n.getType()) + "  ·  " + ActivityTimeline.relativeTime(n.getCreatedAt()));
            meta.getStyleClass().add("hint");
            VBox text = new VBox(2, message, meta);
            HBox.setHgrow(text, Priority.ALWAYS);

            Button remove = new Button("✕");
            remove.getStyleClass().add("icon-button");
            remove.setOnAction(e -> delete(n));
            remove.setOnMouseClicked(e -> e.consume()); // don't also open the notification

            Region spacer = new Region();
            HBox.setHgrow(spacer, Priority.SOMETIMES);
            HBox row = new HBox(12, dot, iconBox, text, spacer, remove);
            row.setAlignment(Pos.CENTER_LEFT);
            row.setOnMouseClicked(e -> open(n));
            if (!n.isRead())
            {
                getStyleClass().add("unread");
            }
            setText(null);
            setGraphic(row);
        }
    }

    private static String iconFor(NotificationType type)
    {
        return switch (type)
        {
            case POSSIBLE_MATCH -> "★";
            case CLAIM_UPDATE -> "✓";
            case REPORT_UPDATE -> "✎";
        };
    }

    private static String labelFor(NotificationType type)
    {
        return switch (type)
        {
            case POSSIBLE_MATCH -> "Possible match";
            case CLAIM_UPDATE -> "Claim update";
            case REPORT_UPDATE -> "Report update";
        };
    }
}
