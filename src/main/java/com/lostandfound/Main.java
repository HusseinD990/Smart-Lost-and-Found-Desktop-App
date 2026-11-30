package com.lostandfound;

import com.lostandfound.dao.DatabaseConnection;
import com.lostandfound.util.Alerts;
import javafx.application.Application;
import javafx.fxml.FXMLLoader;
import javafx.scene.Parent;
import javafx.scene.Scene;
import javafx.stage.Stage;

import java.sql.Connection;

/**
 * Starts the app and switches between the three screens:
 * login.fxml -> register.fxml -> main.fxml (the window with the tabs).
 *
 * Run it with Maven: javafx:run
 */
public class Main extends Application {

    private static Stage stage;

    @Override
    public void start(Stage primaryStage)
    {
        stage = primaryStage;
        stage.setTitle("Smart Lost & Found");
        showScreen("login.fxml", 420, 360);
        stage.show();
        checkDatabase();
    }

    /** Tries one connection at startup so setup problems are explained right away. */
    private void checkDatabase()
    {
        try (Connection connection = DatabaseConnection.getConnection())
        {
            // connected: nothing to do
        }
        catch (Throwable e)
        {
            // Find the most specific reason (e.g. "Access denied" or "config.properties not found")
            Throwable cause = e;
            while (cause.getCause() != null)
            {
                cause = cause.getCause();
            }
            Alerts.error("Cannot connect to the database.\n\n" + cause.getMessage()
                    + "\n\nCheck that MySQL is running, that you ran database/schema.sql, "
                    + "and that src/main/resources/config.properties has the right user and password.");
        }
    }

    /** Loads an FXML file from resources/fxml and shows it in the window. */
    public static void showScreen(String fxmlFile, double width, double height)
    {
        try
        {
            Parent root = FXMLLoader.load(Main.class.getResource("/fxml/" + fxmlFile));
            Scene scene = new Scene(root, width, height);
            scene.getStylesheets().add(Main.class.getResource("/css/style.css").toExternalForm());
            stage.setScene(scene);
            stage.centerOnScreen();
        }
        catch (Exception e)
        {
            throw new RuntimeException("Could not open " + fxmlFile, e);
        }
    }

    public static Stage getStage()
    {
        return stage;
    }

    public static void main(String[] args)
    {
        launch(args);
    }
}
