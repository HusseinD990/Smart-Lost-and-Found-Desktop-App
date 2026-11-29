package com.lostandfound.animation;

import javafx.animation.Animation;
import javafx.animation.FadeTransition;
import javafx.animation.Interpolator;
import javafx.animation.ParallelTransition;
import javafx.animation.RotateTransition;
import javafx.animation.ScaleTransition;
import javafx.animation.Timeline;
import javafx.animation.KeyFrame;
import javafx.animation.KeyValue;
import javafx.beans.property.DoubleProperty;
import javafx.beans.property.SimpleDoubleProperty;
import javafx.concurrent.Task;
import javafx.concurrent.Worker;
import javafx.scene.Group;
import javafx.scene.control.Label;
import javafx.scene.paint.Color;
import javafx.scene.layout.StackPane;
import javafx.scene.layout.VBox;
import javafx.scene.shape.Arc;
import javafx.scene.shape.ArcType;
import javafx.scene.shape.Circle;
import javafx.util.Duration;

/**
 * A "radar" animation shown while the matching engine compares reports.
 *
 *  - a sweep arc rotates continuously (RotateTransition)
 *  - a ring pulses outwards (ScaleTransition + FadeTransition)
 *  - a progress arc around the edge follows the REAL progress of the background task
 *    (a Timeline animates it smoothly to each new value)
 *
 * When the task ends the indicator shows success, failure or cancellation.
 * Everything here runs on the JavaFX Application Thread; the work itself is in the Task.
 */
public class ScanningIndicator extends VBox {

    private static final double RADIUS = 46;

    private final Arc sweep = new Arc(0, 0, RADIUS - 6, RADIUS - 6, 90, 70);
    private final Circle pulse = new Circle(RADIUS - 6);
    private final Arc progressArc = new Arc(0, 0, RADIUS, RADIUS, 90, 0);
    private final Label centerLabel = new Label();
    private final Label messageLabel = new Label();

    private final Group sweepGroup;
    private final RotateTransition rotate;
    private final ParallelTransition pulsing;
    private final DoubleProperty shownProgress = new SimpleDoubleProperty(0);
    private Timeline progressTween;

    public ScanningIndicator()
    {
        getStyleClass().add("scanning-indicator");
        setSpacing(10);
        setAlignment(javafx.geometry.Pos.CENTER);

        Circle track = new Circle(RADIUS);
        track.getStyleClass().add("scan-track");

        pulse.getStyleClass().add("scan-pulse");
        sweep.setType(ArcType.ROUND);
        sweep.getStyleClass().add("scan-sweep");

        progressArc.setType(ArcType.OPEN);
        progressArc.getStyleClass().add("scan-progress");
        // the arc length follows shownProgress (0..1 -> 0..-360 degrees, clockwise)
        progressArc.lengthProperty().bind(shownProgress.multiply(-360));

        centerLabel.getStyleClass().add("scan-center");
        messageLabel.getStyleClass().add("hint");

        // The sweep turns around the circle's center: put it in a Group with an invisible
        // full circle, so the Group's center (the rotation pivot) is the circle's center.
        Circle sweepBounds = new Circle(RADIUS - 6, Color.TRANSPARENT);
        sweepGroup = new Group(sweepBounds, sweep);

        // All shapes share the center (0, 0); the Group keeps them aligned
        Group radarShapes = new Group(track, pulse, sweepGroup, progressArc);
        StackPane radar = new StackPane(radarShapes, centerLabel);
        radar.setMinSize(RADIUS * 2 + 12, RADIUS * 2 + 12);
        radar.setMaxSize(RADIUS * 2 + 12, RADIUS * 2 + 12);
        getChildren().addAll(radar, messageLabel);

        rotate = new RotateTransition(Duration.seconds(1.4), sweepGroup);
        rotate.setByAngle(360);
        rotate.setInterpolator(Interpolator.LINEAR);
        rotate.setCycleCount(Animation.INDEFINITE);

        ScaleTransition grow = new ScaleTransition(Duration.seconds(1.2), pulse);
        grow.setFromX(0.4);
        grow.setFromY(0.4);
        grow.setToX(1.15);
        grow.setToY(1.15);
        FadeTransition fade = new FadeTransition(Duration.seconds(1.2), pulse);
        fade.setFromValue(0.7);
        fade.setToValue(0);
        pulsing = new ParallelTransition(grow, fade);
        pulsing.setCycleCount(Animation.INDEFINITE);

        setVisible(false);
        setManaged(false);
    }

    /**
     * Starts the animation and follows the task until it finishes.
     * Call this before the task is submitted to the executor.
     */
    public void track(Task<?> task)
    {
        start();
        task.progressProperty().addListener((obs, old, value) -> animateTo(value.doubleValue()));
        task.messageProperty().addListener((obs, old, msg) -> messageLabel.setText(msg));
        task.stateProperty().addListener((obs, old, state) -> {
            if (state == Worker.State.SUCCEEDED)
            {
                finish("✓", "scan-success", task.getMessage());
            }
            else if (state == Worker.State.FAILED)
            {
                finish("!", "scan-failed", "Scan failed");
            }
            else if (state == Worker.State.CANCELLED)
            {
                finish("✕", "scan-cancelled", "Scan cancelled");
            }
        });
    }

    private void start()
    {
        getStyleClass().removeAll("scan-success", "scan-failed", "scan-cancelled");
        shownProgress.set(0);
        centerLabel.setText("");
        messageLabel.setText("Starting...");
        sweep.setVisible(true);
        pulse.setVisible(true);
        setOpacity(1);
        setVisible(true);
        setManaged(true);
        rotate.playFromStart();
        pulsing.playFromStart();
    }

    /** Moves the progress arc smoothly to the new value instead of jumping. */
    private void animateTo(double progress)
    {
        if (progress < 0)
        {
            centerLabel.setText("…"); // unknown amount of work yet
            return;
        }
        centerLabel.setText(Math.round(progress * 100) + "%");
        if (progressTween != null)
        {
            progressTween.stop();
        }
        progressTween = new Timeline(new KeyFrame(Duration.millis(250),
                new KeyValue(shownProgress, progress, Interpolator.EASE_OUT)));
        progressTween.play();
    }

    private void finish(String symbol, String styleClass, String message)
    {
        rotate.stop();
        pulsing.stop();
        sweep.setVisible(false);
        pulse.setVisible(false);
        if ("scan-success".equals(styleClass))
        {
            animateTo(1);
        }
        centerLabel.setText(symbol);
        messageLabel.setText(message);
        getStyleClass().add(styleClass);

        // A little "pop" so the result is noticed
        ScaleTransition pop = new ScaleTransition(Duration.millis(180), centerLabel);
        pop.setFromX(0.6);
        pop.setFromY(0.6);
        pop.setToX(1);
        pop.setToY(1);
        pop.play();
    }

    /** Fades the indicator out (e.g. once the results are shown). */
    public void hide()
    {
        FadeTransition out = new FadeTransition(Duration.millis(300), this);
        out.setToValue(0);
        out.setOnFinished(e -> {
            setVisible(false);
            setManaged(false);
        });
        out.play();
    }
}
