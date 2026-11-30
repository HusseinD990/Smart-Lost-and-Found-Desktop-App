package com.lostandfound.util;

import com.lostandfound.dao.DataAccessException;
import com.lostandfound.service.ServiceException;
import javafx.concurrent.Task;
import javafx.scene.control.Alert;
import javafx.scene.control.ButtonType;
import javafx.scene.control.TextFormatter;
import javafx.scene.control.TextInputControl;

import java.util.Optional;
import java.util.concurrent.Callable;
import java.util.function.Consumer;

/**
 * Small helpers shared by the JavaFX controllers.
 */
public final class FxUtil {

    private FxUtil() {}

    /**
     * Runs work (usually a service call that hits the database) on a background thread
     * so the window never freezes. onSuccess and onError are called back on the
     * JavaFX Application Thread, so they are allowed to update the UI.
     */
    public static <T> Task<T> runInBackground(Callable<T> work, Consumer<T> onSuccess, Consumer<Throwable> onError)
    {
        Task<T> task = new Task<>() {
            @Override
            protected T call() throws Exception
            {
                return work.call();
            }
        };
        task.setOnSucceeded(e -> onSuccess.accept(task.getValue()));
        task.setOnFailed(e -> onError.accept(task.getException()));

        Thread thread = new Thread(task, "background-task");
        thread.setDaemon(true); // does not keep the app alive after the window closes
        thread.start();
        return task;
    }

    /** Same as above, but any error is shown in an error dialog. */
    public static <T> Task<T> runInBackground(Callable<T> work, Consumer<T> onSuccess)
    {
        return runInBackground(work, onSuccess, FxUtil::showError);
    }

    /** Turns an exception into a message that makes sense to the user. */
    public static String friendlyMessage(Throwable error)
    {
        // A missing config.properties fails inside DatabaseConnection's static block
        if (error instanceof ExceptionInInitializerError && error.getCause() != null)
        {
            error = error.getCause();
        }

        // ServiceException (and AuthorizationException) messages are written for the user by the service layer
        if (error instanceof ServiceException || error instanceof IllegalArgumentException)
        {
            return error.getMessage();
        }
        if (error instanceof DataAccessException)
        {
            return "Could not reach the database. Make sure MySQL is running and config.properties is correct.";
        }
        if (error instanceof IllegalStateException && error.getMessage() != null
                && error.getMessage().contains("config.properties"))
        {
            return error.getMessage();
        }

        error.printStackTrace(); // unexpected: print the details in the IntelliJ console
        return "Something went wrong: " + error.getMessage();
    }

    // ---- Dialogs ---------------------------------------------------------

    public static void showError(Throwable error)
    {
        showError(friendlyMessage(error));
    }

    public static void showError(String message)
    {
        Alert alert = new Alert(Alert.AlertType.ERROR, message, ButtonType.OK);
        alert.setHeaderText(null);
        alert.setTitle("Error");
        alert.showAndWait();
    }

    public static void showInfo(String message)
    {
        Alert alert = new Alert(Alert.AlertType.INFORMATION, message, ButtonType.OK);
        alert.setHeaderText(null);
        alert.setTitle("Smart Lost & Found");
        alert.showAndWait();
    }

    /** Asks a yes/no question. Returns true only if the user clicked OK. */
    public static boolean confirm(String title, String message)
    {
        Alert alert = new Alert(Alert.AlertType.CONFIRMATION, message, ButtonType.OK, ButtonType.CANCEL);
        alert.setHeaderText(null);
        alert.setTitle(title);
        Optional<ButtonType> answer = alert.showAndWait();
        return answer.isPresent() && answer.get() == ButtonType.OK;
    }

    // ---- Text ------------------------------------------------------------

    public static boolean isBlank(String text)
    {
        return text == null || text.trim().isEmpty();
    }

    /** Trims the text and turns an empty string into null (the database stores "no value" as NULL). */
    public static String clean(String text)
    {
        return isBlank(text) ? null : text.trim();
    }

    /** Stops the user from typing more characters than the database column can hold. */
    public static void limitLength(TextInputControl field, int maxLength)
    {
        field.setTextFormatter(new TextFormatter<String>(change ->
                change.getControlNewText().length() <= maxLength ? change : null));
    }

    /** "UNDER_REVIEW" -> "Under review" */
    public static String pretty(Enum<?> value)
    {
        if (value == null)
        {
            return "";
        }
        String s = value.name().replace('_', ' ').toLowerCase();
        return Character.toUpperCase(s.charAt(0)) + s.substring(1);
    }
}
