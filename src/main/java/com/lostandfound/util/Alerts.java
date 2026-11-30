package com.lostandfound.util;

import javafx.scene.control.Alert;
import javafx.scene.control.ButtonType;

/**
 * Small pop-up messages used by every screen.
 */
public final class Alerts {

    private Alerts() {}

    public static void error(String message)
    {
        new Alert(Alert.AlertType.ERROR, message).showAndWait();
    }

    public static void info(String message)
    {
        new Alert(Alert.AlertType.INFORMATION, message).showAndWait();
    }

    /** Returns true if the user clicked OK. */
    public static boolean confirm(String message)
    {
        Alert alert = new Alert(Alert.AlertType.CONFIRMATION, message);
        return alert.showAndWait().orElse(ButtonType.CANCEL) == ButtonType.OK;
    }
}
