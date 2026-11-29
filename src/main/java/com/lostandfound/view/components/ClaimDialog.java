package com.lostandfound.view.components;

import com.lostandfound.model.ItemReport;
import com.lostandfound.view.SceneManager;
import javafx.scene.Node;
import javafx.scene.control.ButtonBar;
import javafx.scene.control.ButtonType;
import javafx.scene.control.Dialog;
import javafx.scene.control.Label;
import javafx.scene.control.TextArea;
import javafx.scene.layout.VBox;

import java.util.Optional;

/**
 * Asks the user to prove the found item is theirs.
 * The explanation is private: only administrators (and the claimant) can read it.
 */
public class ClaimDialog extends Dialog<String> {

    private static final int MIN_LENGTH = 10;

    public ClaimDialog(ItemReport foundReport)
    {
        setTitle("Claim this item");
        setHeaderText("Is \"" + foundReport.getTitle() + "\" yours?");

        Label intro = new Label("Explain how you can prove it belongs to you. Mention details only the owner "
                + "would know: what is inside, marks, serial numbers, where and when you lost it.");
        intro.setWrapText(true);

        TextArea explanation = new TextArea();
        explanation.setId("ownershipArea");
        explanation.setPromptText("e.g. It has my initials H.H. engraved inside, and a photo of my family in the card slot...");
        explanation.setWrapText(true);
        explanation.setPrefRowCount(6);

        Label privacy = new Label("🔒 Private: only administrators reviewing the claim can see this. The finder cannot.");
        privacy.getStyleClass().add("hint");
        privacy.setWrapText(true);

        Label counter = new Label();
        counter.getStyleClass().add("hint");

        VBox content = new VBox(10, intro, explanation, counter, privacy);
        content.setPrefWidth(480);
        getDialogPane().setContent(content);
        getDialogPane().getStylesheets().add(SceneManager.stylesheetUrl());
        getDialogPane().getStyleClass().add("app-dialog");

        ButtonType submit = new ButtonType("Submit claim", ButtonBar.ButtonData.OK_DONE);
        getDialogPane().getButtonTypes().addAll(submit, ButtonType.CANCEL);

        // Submit stays disabled until the explanation is long enough (same rule as Claim.validate)
        Node submitButton = getDialogPane().lookupButton(submit);
        submitButton.getStyleClass().add("primary-button");
        submitButton.setDisable(true);
        explanation.textProperty().addListener((obs, old, text) -> {
            int length = text.trim().length();
            submitButton.setDisable(length < MIN_LENGTH);
            counter.setText(length < MIN_LENGTH ? "At least " + MIN_LENGTH + " characters (" + length + " so far)" : "");
        });
        counter.setText("At least " + MIN_LENGTH + " characters");

        setResultConverter(button -> button == submit ? explanation.getText().trim() : null);
    }

    /** Shows the dialog and returns the explanation, or empty if the user cancelled. */
    public Optional<String> ask()
    {
        initOwner(SceneManager.getStage());
        return showAndWait();
    }
}
