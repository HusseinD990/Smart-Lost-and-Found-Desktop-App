package com.lostandfound.dashboard;

import javafx.scene.canvas.Canvas;
import javafx.scene.canvas.GraphicsContext;
import javafx.scene.paint.Color;
import javafx.scene.shape.ArcType;
import javafx.scene.text.Font;
import javafx.scene.text.TextAlignment;

/**
 * Custom visualization drawn by hand on a Canvas:
 * a ring that is filled according to the item return rate (0% to 100%).
 */
public class ReturnRateChart extends Canvas {

    public ReturnRateChart()
    {
        super(200, 200);
        draw(0);
    }

    /** rate is between 0 and 1 (e.g. 0.25 = 25% of found items were returned) */
    public void draw(double rate)
    {
        GraphicsContext g = getGraphicsContext2D();
        g.clearRect(0, 0, getWidth(), getHeight());

        double size = 140;                       // diameter of the ring
        double x = (getWidth() - size) / 2;      // top-left corner of the ring's square
        double y = 20;

        // Grey full ring (the background)
        g.setLineWidth(18);
        g.setStroke(Color.LIGHTGRAY);
        g.strokeOval(x, y, size, size);

        // Colored part: starts at the top (90 degrees) and goes clockwise (negative angle)
        g.setStroke(Color.web("#0f766e"));
        g.strokeArc(x, y, size, size, 90, -360 * rate, ArcType.OPEN);

        // Percentage in the middle and a caption under the ring
        g.setFill(Color.BLACK);
        g.setTextAlign(TextAlignment.CENTER);
        g.setFont(Font.font(24));
        g.fillText(Math.round(rate * 100) + "%", getWidth() / 2, y + size / 2 + 8);
        g.setFont(Font.font(12));
        g.fillText("of found items returned", getWidth() / 2, y + size + 30);
    }
}
