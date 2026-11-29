package com.lostandfound.animation;

import javafx.animation.Interpolator;
import javafx.animation.KeyFrame;
import javafx.animation.KeyValue;
import javafx.animation.Timeline;
import javafx.concurrent.Task;
import javafx.concurrent.Worker;
import javafx.scene.control.ProgressBar;
import javafx.util.Duration;

/**
 * A progress bar that glides to each new value of a background task instead of jumping,
 * and turns green / red / grey when the task succeeds, fails or is cancelled.
 *
 * The task reports progress from its worker thread with updateProgress(); JavaFX delivers
 * those changes on the Application Thread, where this Timeline animates the bar.
 */
public class AnimatedProgressBar extends ProgressBar {

    private Timeline tween;

    public AnimatedProgressBar()
    {
        getStyleClass().add("animated-progress");
        setMaxWidth(Double.MAX_VALUE);
        setProgress(0);
    }

    public void track(Task<?> task)
    {
        getStyleClass().removeAll("progress-success", "progress-failed", "progress-cancelled");
        setProgress(0);
        task.progressProperty().addListener((obs, old, value) -> animateTo(value.doubleValue()));
        task.stateProperty().addListener((obs, old, state) -> {
            if (state == Worker.State.SUCCEEDED)
            {
                animateTo(1);
                getStyleClass().add("progress-success");
            }
            else if (state == Worker.State.FAILED)
            {
                stopTween();
                getStyleClass().add("progress-failed");
                if (getProgress() < 0)
                {
                    setProgress(1);
                }
            }
            else if (state == Worker.State.CANCELLED)
            {
                stopTween();
                getStyleClass().add("progress-cancelled");
                if (getProgress() < 0)
                {
                    setProgress(0);
                }
            }
        });
    }

    private void animateTo(double value)
    {
        stopTween();
        if (value < 0)
        {
            setProgress(INDETERMINATE_PROGRESS); // unknown: JavaFX shows a moving stripe
            return;
        }
        double from = getProgress() < 0 ? 0 : getProgress();
        setProgress(from);
        tween = new Timeline(new KeyFrame(Duration.millis(300),
                new KeyValue(progressProperty(), value, Interpolator.EASE_BOTH)));
        tween.play();
    }

    private void stopTween()
    {
        if (tween != null)
        {
            tween.stop();
        }
    }
}
