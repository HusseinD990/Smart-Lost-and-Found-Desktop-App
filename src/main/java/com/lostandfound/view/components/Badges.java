package com.lostandfound.view.components;

import com.lostandfound.model.ClaimStatus;
import com.lostandfound.model.ReportStatus;
import com.lostandfound.model.ReportType;
import com.lostandfound.util.FxUtil;
import javafx.scene.control.Label;

import java.util.Locale;

/**
 * Small colored labels ("pills") used everywhere a type or status is shown,
 * so the same status always has the same color. Colors are in styles.css
 * (.badge-open, .badge-lost, .badge-approved, ...).
 */
public final class Badges {

    private Badges() {}

    public static Label forType(ReportType type)
    {
        return make(type == ReportType.LOST ? "Lost" : "Found", type.name());
    }

    public static Label forStatus(ReportStatus status)
    {
        return make(FxUtil.pretty(status), status.name());
    }

    public static Label forClaim(ClaimStatus status)
    {
        return make(FxUtil.pretty(status), status.name());
    }

    private static Label make(String text, String key)
    {
        Label badge = new Label(text);
        badge.getStyleClass().addAll("badge", "badge-" + key.toLowerCase(Locale.ROOT).replace('_', '-'));
        badge.setMinWidth(Label.USE_PREF_SIZE);
        return badge;
    }
}
