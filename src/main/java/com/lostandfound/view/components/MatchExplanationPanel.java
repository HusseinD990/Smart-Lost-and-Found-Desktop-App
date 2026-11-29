package com.lostandfound.view.components;

import com.lostandfound.matching.CriterionResult;
import com.lostandfound.matching.MatchScorer;
import com.lostandfound.model.MatchResult;
import javafx.animation.Interpolator;
import javafx.animation.KeyFrame;
import javafx.animation.KeyValue;
import javafx.animation.Timeline;
import javafx.beans.property.DoubleProperty;
import javafx.beans.property.SimpleDoubleProperty;
import javafx.geometry.Pos;
import javafx.scene.Group;
import javafx.scene.control.Label;
import javafx.scene.layout.HBox;
import javafx.scene.layout.Priority;
import javafx.scene.layout.Region;
import javafx.scene.layout.StackPane;
import javafx.scene.layout.VBox;
import javafx.scene.shape.Arc;
import javafx.scene.shape.ArcType;
import javafx.scene.shape.Circle;
import javafx.util.Duration;

import java.util.List;
import java.util.Locale;
import java.util.stream.Collectors;

/**
 * ORIGINAL FEATURE: "Smart Match Confidence & Explanation Panel".
 *
 * Shows WHY the engine thinks a found item could be the user's lost item:
 *  - an animated confidence ring with the total score and High / Medium / Low label
 *  - how much of the information could be compared ("coverage")
 *  - one bar per criterion: score, weight and the points it added, colored by effect
 *  - three summaries: what matched, what conflicts, and what is missing
 *
 * It is only an explanation of a suggestion: ownership is always decided by an administrator.
 */
public class MatchExplanationPanel extends VBox {

    private static final double RING = 44;

    private final DoubleProperty ringValue = new SimpleDoubleProperty(0);
    private final Arc ringArc = new Arc(0, 0, RING, RING, 90, 0);
    private final Label scoreLabel = new Label();
    private final Label confidenceLabel = new Label();
    private final Label coverageLabel = new Label();
    private final VBox criteriaBox = new VBox(10);
    private final VBox summaryBox = new VBox(8);
    private Timeline ringTween;

    public MatchExplanationPanel()
    {
        getStyleClass().add("explanation-panel");
        setSpacing(16);

        // Confidence ring (all shapes share the center 0,0 inside a Group)
        Circle track = new Circle(RING);
        track.getStyleClass().add("ring-track");
        ringArc.setType(ArcType.OPEN);
        ringArc.getStyleClass().add("ring-value");
        ringArc.lengthProperty().bind(ringValue.multiply(-360));
        scoreLabel.getStyleClass().add("ring-score");
        StackPane ring = new StackPane(new Group(track, ringArc), scoreLabel);
        ring.setMinSize(RING * 2 + 12, RING * 2 + 12);

        Label heading = new Label("Match confidence");
        heading.getStyleClass().add("section-title");
        confidenceLabel.getStyleClass().add("confidence-label");
        coverageLabel.getStyleClass().add("hint");
        coverageLabel.setWrapText(true);
        Label suggestion = new Label("This is a suggestion only. An administrator checks every claim.");
        suggestion.getStyleClass().add("hint");
        suggestion.setWrapText(true);
        VBox headText = new VBox(4, heading, confidenceLabel, coverageLabel, suggestion);
        HBox.setHgrow(headText, Priority.ALWAYS);

        HBox header = new HBox(18, ring, headText);
        header.setAlignment(Pos.CENTER_LEFT);

        Label criteriaTitle = new Label("Score breakdown");
        criteriaTitle.getStyleClass().add("field-label");

        getChildren().addAll(header, criteriaTitle, criteriaBox, summaryBox);
    }

    public void show(MatchResult result, List<CriterionResult> criteria, double coverage)
    {
        double total = result.getTotalScore();
        animateRing(total);
        scoreLabel.setText(Math.round(total * 100) + "%");

        String level = MatchScorer.confidenceLabel(total);
        confidenceLabel.setText(level + " confidence");
        getStyleClass().removeAll("confidence-high", "confidence-medium", "confidence-low");
        getStyleClass().add("confidence-" + level.toLowerCase(Locale.ROOT));
        coverageLabel.setText("Based on " + Math.round(coverage * 100) + "% of the information "
                + (coverage < 1 ? "(some details are missing on one of the reports)." : "(everything could be compared)."));

        criteriaBox.getChildren().clear();
        for (CriterionResult c : criteria)
        {
            criteriaBox.getChildren().add(criterionRow(c));
        }
        buildSummary(criteria);
    }

    private VBox criterionRow(CriterionResult c)
    {
        String effect = c.effect().name().toLowerCase(Locale.ROOT);

        Label name = new Label(c.name());
        name.getStyleClass().add("criterion-name");
        Label weight = new Label("weight " + Math.round(c.weight() * 100) + "%");
        weight.getStyleClass().add("hint");
        Region spacer = new Region();
        HBox.setHgrow(spacer, Priority.ALWAYS);
        Label value = new Label(c.isMissing() ? "missing"
                : Math.round(c.score() * 100) + "%  (+" + String.format(Locale.ROOT, "%.1f", c.contribution() * 100) + " pts)");
        value.getStyleClass().addAll("criterion-value", "effect-" + effect);
        HBox top = new HBox(8, name, weight, spacer, value);
        top.setAlignment(Pos.CENTER_LEFT);

        // Bar: the filled part is the criterion's score
        Region fill = new Region();
        fill.getStyleClass().addAll("criterion-fill", "effect-" + effect);
        Region bar = new Region();
        bar.getStyleClass().add("criterion-bar");
        StackPane barBox = new StackPane(bar, fill);
        barBox.setAlignment(Pos.CENTER_LEFT);
        double score = c.isMissing() ? 0 : c.score();
        fill.maxWidthProperty().bind(barBox.widthProperty().multiply(score));
        fill.setMinWidth(0);

        Label explanation = new Label(c.explanation());
        explanation.getStyleClass().add("muted");
        explanation.setWrapText(true);

        return new VBox(4, top, barBox, explanation);
    }

    /** What matched, what conflicts, what's missing. */
    private void buildSummary(List<CriterionResult> criteria)
    {
        summaryBox.getChildren().clear();
        addSummary("✓ Matches", "summary-positive", criteria.stream()
                .filter(c -> c.effect() == CriterionResult.Effect.POSITIVE).collect(Collectors.toList()));
        addSummary("~ Partly matches", "summary-partial", criteria.stream()
                .filter(c -> c.effect() == CriterionResult.Effect.PARTIAL).collect(Collectors.toList()));
        addSummary("✕ Conflicts", "summary-negative", criteria.stream()
                .filter(c -> c.effect() == CriterionResult.Effect.NEGATIVE).collect(Collectors.toList()));
        addSummary("? Missing", "summary-missing", criteria.stream()
                .filter(CriterionResult::isMissing).collect(Collectors.toList()));
    }

    private void addSummary(String title, String styleClass, List<CriterionResult> items)
    {
        if (items.isEmpty())
        {
            return;
        }
        Label label = new Label(title + ": " + items.stream().map(CriterionResult::name).collect(Collectors.joining(", ")));
        label.getStyleClass().addAll("summary-line", styleClass);
        label.setWrapText(true);
        label.setMaxWidth(Double.MAX_VALUE);
        summaryBox.getChildren().add(label);
    }

    private void animateRing(double target)
    {
        if (ringTween != null)
        {
            ringTween.stop();
        }
        ringValue.set(0);
        ringTween = new Timeline(new KeyFrame(Duration.millis(600),
                new KeyValue(ringValue, target, Interpolator.EASE_OUT)));
        ringTween.play();
    }
}
