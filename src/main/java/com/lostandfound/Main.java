package com.lostandfound;

import com.lostandfound.tasks.BackgroundExecutor;
import com.lostandfound.tasks.ThumbnailLoader;
import com.lostandfound.view.SceneManager;
import com.lostandfound.view.View;
import javafx.application.Application;
import javafx.stage.Stage;

/**
 * Entry point of the Smart Lost and Found application.
 * Run it with the Maven goal javafx:run.
 */
public class Main extends Application {

    @Override
    public void start(Stage stage)
    {
        stage.setTitle("Smart Lost & Found");
        stage.setMinWidth(900);
        stage.setMinHeight(620);

        SceneManager.init(stage);
        SceneManager.show(View.LOGIN);

        stage.show();
    }

    /** Called by JavaFX when the window closes: stop the background threads. */
    @Override
    public void stop()
    {
        BackgroundExecutor.shutdown();
        ThumbnailLoader.shutdown();
    }

    public static void main(String[] args)
    {
        launch(args);
    }
}
