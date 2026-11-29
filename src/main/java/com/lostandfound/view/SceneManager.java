package com.lostandfound.view;

import javafx.fxml.FXMLLoader;
import javafx.scene.Parent;
import javafx.scene.Scene;
import javafx.stage.Stage;

import java.io.IOException;
import java.net.URL;

/**
 * Handles navigation between full-window screens (login, register, main).
 * The app uses one Scene and only swaps its root, so the window keeps its size
 * and the stylesheet is loaded once.
 */
public final class SceneManager {

    private static final String STYLESHEET = "/css/styles.css";

    private static Stage stage;
    private static Scene scene;

    private SceneManager() {}

    public static void init(Stage primaryStage)
    {
        stage = primaryStage;
    }

    public static Stage getStage()
    {
        return stage;
    }

    /** Replaces the whole window content with the given view. */
    public static void show(View view)
    {
        Parent root = load(view.getFxmlPath()).root();

        if (scene == null)
        {
            scene = new Scene(root, 1180, 740);
            scene.getStylesheets().add(stylesheetUrl());
            stage.setScene(scene);
        }
        else
        {
            scene.setRoot(root);
        }
    }

    /** The stylesheet, so dialogs opened in their own window can use the same theme. */
    public static String stylesheetUrl()
    {
        return resource(STYLESHEET).toExternalForm();
    }

    /**
     * Loads an FXML file from resources (for example "/fxml/dashboard.fxml") and returns
     * both the UI and its controller, so the caller can pass data to the controller.
     */
    public static <C> Loaded<C> load(String path)
    {
        try
        {
            FXMLLoader loader = new FXMLLoader(resource(path));
            Parent root = loader.load();
            return new Loaded<>(root, loader.getController());
        }
        catch (IOException e)
        {
            throw new IllegalStateException("Could not load " + path, e);
        }
    }

    private static URL resource(String path)
    {
        URL url = SceneManager.class.getResource(path);
        if (url == null)
        {
            throw new IllegalStateException("Resource not found: " + path);
        }
        return url;
    }

    /** The result of loading an FXML file: its root node and its controller. */
    public record Loaded<C>(Parent root, C controller) {}
}
