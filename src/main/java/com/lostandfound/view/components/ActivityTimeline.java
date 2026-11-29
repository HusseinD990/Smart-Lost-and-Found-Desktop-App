package com.lostandfound.view.components;

import com.lostandfound.model.Activity;
import javafx.geometry.Pos;
import javafx.scene.control.Label;
import javafx.scene.layout.HBox;
import javafx.scene.layout.Priority;
import javafx.scene.layout.Region;
import javafx.scene.layout.VBox;
import javafx.scene.shape.Circle;

import java.time.Duration;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.List;
import java.util.Locale;

/**
 * A vertical timeline of activity entries (newest first):
 *   ●  Claim approved                 2 h ago
 *   │  Approved claim on: Brown wallet
 */
public class ActivityTimeline extends VBox {

    private static final DateTimeFormatter DATE = DateTimeFormatter.ofPattern("d MMM yyyy");

    public ActivityTimeline()
    {
        getStyleClass().add("timeline");
    }

    public void setActivities(List<Activity> activities)
    {
        getChildren().clear();
        if (activities.isEmpty())
        {
            Label empty = new Label("No activity yet.");
            empty.getStyleClass().add("muted");
            getChildren().add(empty);
            return;
        }
        for (int i = 0; i < activities.size(); i++)
        {
            getChildren().add(entry(activities.get(i), i == activities.size() - 1));
        }
    }

    private HBox entry(Activity a, boolean last)
    {
        // Left column: a dot and a line going down to the next entry
        Circle dot = new Circle(5);
        dot.getStyleClass().addAll("timeline-dot", "timeline-dot-" + colorFor(a.getAction()));
        Region line = new Region();
        line.getStyleClass().add("timeline-line");
        line.setVisible(!last);
        VBox.setVgrow(line, Priority.ALWAYS);
        VBox rail = new VBox(dot, line);
        rail.setAlignment(Pos.TOP_CENTER);
        rail.setMinWidth(14);

        Label action = new Label(prettyAction(a.getAction()));
        action.getStyleClass().add("timeline-action");
        Region spacer = new Region();
        HBox.setHgrow(spacer, Priority.ALWAYS);
        Label time = new Label(relativeTime(a.getCreatedAt()));
        time.getStyleClass().add("hint");
        HBox top = new HBox(8, action, spacer, time);

        Label details = new Label(a.getDetails() == null ? "" : a.getDetails());
        details.getStyleClass().add("muted");
        details.setWrapText(true);

        VBox text = new VBox(2, top, details);
        text.getStyleClass().add("timeline-text");
        HBox.setHgrow(text, Priority.ALWAYS);

        HBox row = new HBox(10, rail, text);
        row.setFillHeight(true);
        return row;
    }

    /** "CLAIM_REVIEW_STARTED" -> "Claim review started" */
    public static String prettyAction(String action)
    {
        if (action == null || action.isEmpty())
        {
            return "";
        }
        String s = action.replace('_', ' ').toLowerCase(Locale.ROOT);
        return Character.toUpperCase(s.charAt(0)) + s.substring(1);
    }

    private static String colorFor(String action)
    {
        if (action == null)
        {
            return "neutral";
        }
        if (action.contains("APPROVED") || action.contains("RETURNED"))
        {
            return "good";
        }
        if (action.contains("REJECTED") || action.contains("DELETED") || action.contains("WITHDRAWN"))
        {
            return "bad";
        }
        if (action.startsWith("CLAIM"))
        {
            return "claim";
        }
        return "neutral";
    }

    /** "just now", "5 min ago", "3 h ago", "yesterday", "12 Nov 2026" */
    public static String relativeTime(LocalDateTime time)
    {
        if (time == null)
        {
            return "";
        }
        Duration d = Duration.between(time, LocalDateTime.now());
        long minutes = d.toMinutes();
        if (minutes < 1)
        {
            return "just now";
        }
        if (minutes < 60)
        {
            return minutes + " min ago";
        }
        long hours = d.toHours();
        if (hours < 24)
        {
            return hours + " h ago";
        }
        if (hours < 48)
        {
            return "yesterday";
        }
        return time.format(DATE);
    }
}
