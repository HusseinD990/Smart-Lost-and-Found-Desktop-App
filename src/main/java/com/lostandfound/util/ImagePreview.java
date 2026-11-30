package com.lostandfound.util;

import javafx.scene.image.Image;
import javafx.stage.FileChooser;

import java.io.File;
import java.nio.file.Path;
import java.util.Locale;

/**
 * UI helpers for item photos: the file-chooser filter, a quick check when the user picks a
 * file, and loading a stored photo into a JavaFX Image.
 *
 * Saving and full validation (type, size, file header) are done by ImageUtil (Student 1),
 * which copies the picture into uploads/ and returns the path stored on the report.
 */
public final class ImagePreview {

    private ImagePreview() {}

    /** Same formats ImageUtil accepts. */
    public static FileChooser.ExtensionFilter imageFilter()
    {
        return new FileChooser.ExtensionFilter("Images (PNG, JPG, GIF)", "*.png", "*.jpg", "*.jpeg", "*.gif");
    }

    /**
     * Instant feedback when a file is picked; returns an error message or null.
     * ImageUtil.saveImage checks everything again (including the file header) when saving.
     */
    public static String quickCheck(File file)
    {
        if (file == null || !file.isFile())
        {
            return "The selected file does not exist.";
        }
        String name = file.getName().toLowerCase(Locale.ROOT);
        if (!(name.endsWith(".png") || name.endsWith(".jpg") || name.endsWith(".jpeg") || name.endsWith(".gif")))
        {
            return "Please choose a PNG, JPG or GIF image.";
        }
        if (file.length() > 5L * 1024 * 1024)
        {
            return "The image is larger than 5 MB. Please choose a smaller one.";
        }
        return null;
    }

    /**
     * Loads a stored photo (e.g. "uploads/3f2a.png") scaled to fit width x height.
     * backgroundLoading = true: JavaFX reads the file on its own thread.
     * Returns null if the report has no photo or the file is missing.
     */
    public static Image load(String storedPath, double width, double height)
    {
        Path file = ImageUtil.resolve(storedPath);
        if (file == null)
        {
            return null;
        }
        return new Image(file.toUri().toString(), width, height, true, true, true);
    }

    /** Loads a picture the user just picked (not saved yet) for the preview. */
    public static Image loadPicked(File file, double width, double height)
    {
        return new Image(file.toURI().toString(), width, height, true, true, true);
    }
}
