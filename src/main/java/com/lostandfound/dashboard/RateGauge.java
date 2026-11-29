package com.lostandfound.dashboard;

import javafx.animation.Interpolator;
import javafx.animation.KeyFrame;
import javafx.animation.KeyValue;
import javafx.animation.Timeline;
import javafx.beans.property.DoubleProperty;
import javafx.beans.property.SimpleDoubleProperty;
import javafx.geometry.VPos;
import javafx.scene.canvas.Canvas;
import javafx.scene.canvas.GraphicsContext;
import javafx.scene.paint.Color;
import javafx.scene.shape.ArcType;
import javafx.scene.shape.StrokeLineCap;
import javafx.scene.text.Font;
import javafx.scene.text.FontWeight;
import javafx.scene.text.TextAlignment;
import javafx.util.Duration;

/**
 * Custom visualization drawn by hand on a Canvas with GraphicsContext:
 * a half-circle gauge for a rate between 0 and 1 (item return rate, claim approval rate).
 *
 *   - grey track from 180° to 0°, with tick marks every 10%
 *   - colored value arc: red below 40%, amber below 70%, green above
 *   - a needle pointing at the value, calculated with sin/cos
 *   - the percentage and a caption in the middle
 *
 * The value is animated with a Timeline; every change of "shown" redraws the canvas.
 */
public class RateGauge extends Canvas {

    private static final Color TRACK = Color.web("#e2e8f0");
    private static final Color TEXT = Color.web("#0f172a");
    private static final Color MUTED = Color.web("#64748b");
    private static final Color RED = Color.web("#ef4444");
    private static final Color AMBER = Color.web("#f59e0b");
    private static final Color GREEN = Color.web("#16a34a");

    private final String title;
    private String caption = "";
    private final DoubleProperty shown = new SimpleDoubleProperty(0);
    private Timeline tween;

    public RateGauge(String title, double width, double height)
    {
        super(width, height);
        this.title = title;
        shown.addListener((obs, old, value) -> draw());
        draw();
    }

    /** @param rate 0..1   @param caption e.g. "3 of 10 found items returned" */
    public void setValue(double rate, String caption)
    {
        this.caption = caption;
        double target = Math.max(0, Math.min(1, rate));
        if (tween != null)
        {
            tween.stop();
        }
        tween = new Timeline(new KeyFrame(Duration.millis(900),
                new KeyValue(shown, target, Interpolator.EASE_OUT)));
        tween.play();
    }

    private void draw()
    {
        GraphicsContext g = getGraphicsContext2D();
        double w = getWidth();
        double h = getHeight();
        g.clearRect(0, 0, w, h);

        double value = shown.get();
        double thickness = 16;
        double radius = Math.min(w / 2 - thickness, h - 62);
        double cx = w / 2;
        double cy = 30 + radius + thickness / 2;

        // Title
        g.setFill(TEXT);
        g.setFont(Font.font("System", FontWeight.BOLD, 14));
        g.setTextAlign(TextAlignment.CENTER);
        g.setTextBaseline(VPos.TOP);
        g.fillText(title, cx, 2);

        // Track: half circle from 180° (left) to 0° (right)
        g.setLineCap(StrokeLineCap.ROUND);
        g.setLineWidth(thickness);
        g.setStroke(TRACK);
        g.strokeArc(cx - radius, cy - radius, radius * 2, radius * 2, 180, -180, ArcType.OPEN);

        // Value arc
        if (value > 0.001)
        {
            g.setStroke(colorFor(value));
            g.strokeArc(cx - radius, cy - radius, radius * 2, radius * 2, 180, -180 * value, ArcType.OPEN);
        }

        // Tick marks every 10%
        g.setLineCap(StrokeLineCap.BUTT);
        g.setStroke(Color.web("#cbd5e1"));
        for (int i = 0; i <= 10; i++)
        {
            double angle = Math.PI - Math.PI * i / 10.0;
            double inner = radius - thickness / 2 - (i % 5 == 0 ? 10 : 6);
            double outer = radius - thickness / 2 - 2;
            g.setLineWidth(i % 5 == 0 ? 2 : 1);
            g.strokeLine(cx + inner * Math.cos(angle), cy - inner * Math.sin(angle),
                         cx + outer * Math.cos(angle), cy - outer * Math.sin(angle));
        }

        // Needle: angle goes from 180° (0%) to 0° (100%)
        double needleAngle = Math.PI - Math.PI * value;
        double needleLength = radius - thickness - 6;
        g.setStroke(TEXT);
        g.setLineWidth(3);
        g.setLineCap(StrokeLineCap.ROUND);
        g.strokeLine(cx, cy, cx + needleLength * Math.cos(needleAngle), cy - needleLength * Math.sin(needleAngle));
        g.setFill(TEXT);
        g.fillOval(cx - 6, cy - 6, 12, 12);

        // Percentage and caption under the needle
        g.setTextBaseline(VPos.TOP);
        g.setFill(colorFor(value));
        g.setFont(Font.font("System", FontWeight.BOLD, 22));
        g.fillText(Math.round(value * 100) + "%", cx, cy + 10);
        g.setFill(MUTED);
        g.setFont(Font.font("System", 12));
        g.fillText(caption, cx, cy + 38);

        // 0% and 100% labels at the ends
        g.setFont(Font.font("System", 11));
        g.fillText("0%", cx - radius, cy + 10);
        g.fillText("100%", cx + radius, cy + 10);
    }

    private static Color colorFor(double value)
    {
        if (value < 0.4)
        {
            return RED;
        }
        if (value < 0.7)
        {
            return AMBER;
        }
        return GREEN;
    }
}
