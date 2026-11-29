package com.lostandfound.view.components;

import com.lostandfound.model.ItemReport;
import com.lostandfound.tasks.ThumbnailLoader;
import javafx.animation.FadeTransition;
import javafx.geometry.Insets;
import javafx.geometry.Pos;
import javafx.scene.control.Label;
import javafx.scene.image.Image;
import javafx.scene.image.ImageView;
import javafx.scene.layout.HBox;
import javafx.scene.layout.Region;
import javafx.scene.layout.StackPane;
import javafx.scene.layout.VBox;
import javafx.scene.shape.Rectangle;

import javafx.util.Duration;

import java.time.format.DateTimeFormatter;
import java.util.function.Consumer;

/**
 * A clickable card showing one report in the gallery:
 * photo, title, category, location, date, type and status.
 */
public class ReportCard extends VBox {

    public static final double WIDTH = 240;
    public static final double IMAGE_HEIGHT = 150;

    private static final DateTimeFormatter DATE = DateTimeFormatter.ofPattern("d MMM yyyy");

    private final ItemReport report;
    private final ImageView imageView = new ImageView();
    private final StackPane imageBox;

    public ReportCard(ItemReport report, Consumer<ItemReport> onOpen)
    {
        this.report = report;
        getStyleClass().add("report-card");
        setPrefWidth(WIDTH);
        setMaxWidth(WIDTH);

        imageBox = buildImageBox();

        Label title = new Label(report.getTitle());
        title.getStyleClass().add("card-title");
        title.setWrapText(false);

        Label category = new Label(report.getCategoryName() == null ? "" : report.getCategoryName());
        category.getStyleClass().add("hint");

        Label place = new Label((report.getLocation() == null ? "Unknown location" : report.getLocation())
                + "  ·  " + report.getEventDate().format(DATE));
        place.getStyleClass().add("hint");

        Region spacer = new Region();
        HBox.setHgrow(spacer, javafx.scene.layout.Priority.ALWAYS);
        HBox badges = new HBox(6, Badges.forType(report.getReportType()), spacer, Badges.forStatus(report.getStatus()));
        badges.setAlignment(Pos.CENTER_LEFT);

        VBox text = new VBox(4, title, category, place, badges);
        text.setPadding(new Insets(10, 12, 12, 12));

        getChildren().addAll(imageBox, text);
        setOnMouseClicked(e -> onOpen.accept(report));
    }

    public ItemReport getReport()
    {
        return report;
    }

    /** Lets other code (like the background thumbnail loader) put the picture in later. */
    public void setImage(Image image)
    {
        imageView.setImage(image);
        imageBox.getChildren().get(0).setVisible(image == null);
    }

    private StackPane buildImageBox()
    {
        // Placeholder: the first letter of the category on a colored background
        String letter = report.getCategoryName() == null || report.getCategoryName().isEmpty()
                ? "?" : report.getCategoryName().substring(0, 1);
        Label placeholder = new Label(letter);
        placeholder.getStyleClass().add("card-placeholder");

        imageView.setFitWidth(WIDTH);
        imageView.setFitHeight(IMAGE_HEIGHT);
        imageView.setPreserveRatio(true);

        StackPane box = new StackPane(placeholder, imageView);
        box.getStyleClass().add("card-image");
        box.setPrefSize(WIDTH, IMAGE_HEIGHT);
        box.setMinHeight(IMAGE_HEIGHT);
        box.setMaxHeight(IMAGE_HEIGHT);

        // Round the top corners of the picture
        Rectangle clip = new Rectangle(WIDTH, IMAGE_HEIGHT);
        clip.setArcWidth(20);
        clip.setArcHeight(20);
        box.setClip(clip);

        // The photo is read and scaled on a background thread; the placeholder shows until then
        ThumbnailLoader.load(report.getImagePath(), WIDTH * 2, IMAGE_HEIGHT * 2, image -> {
            imageView.setImage(image);
            placeholder.setVisible(false);
            FadeTransition fadeIn = new FadeTransition(Duration.millis(250), imageView);
            fadeIn.setFromValue(0);
            fadeIn.setToValue(1);
            fadeIn.play();
        });
        return box;
    }
}
