package com.lostandfound.tasks;

import com.lostandfound.util.ImageUtil;
import javafx.application.Platform;
import javafx.scene.image.Image;

import java.nio.file.Path;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.function.Consumer;

/**
 * Loads and scales item photos into small thumbnails on background threads, so a
 * gallery with many photos opens instantly and fills in the pictures as they arrive.
 *
 * Thumbnails are cached: opening the gallery again doesn't read the files again.
 * The cache is a ConcurrentHashMap because several worker threads write to it at once.
 */
public final class ThumbnailLoader {

    private static final ExecutorService POOL = Executors.newFixedThreadPool(3, BackgroundExecutor.named("thumbnail"));
    private static final Map<String, Image> CACHE = new ConcurrentHashMap<>();
    private static final int MAX_CACHE = 300;

    private ThumbnailLoader() {}

    /**
     * Loads the picture scaled to fit width x height and gives it to onLoaded on the
     * JavaFX Application Thread. Nothing happens if the file doesn't exist.
     */
    public static void load(String path, double width, double height, Consumer<Image> onLoaded)
    {
        if (path == null || path.isBlank())
        {
            return;
        }
        String key = path + "@" + (int) width + "x" + (int) height;
        Image cached = CACHE.get(key);
        if (cached != null)
        {
            onLoaded.accept(cached); // already on the FX thread (called from the UI)
            return;
        }

        POOL.execute(() -> {
            Path file = ImageUtil.resolve(path); // "uploads/x.png" -> real file, or null if missing
            if (file == null)
            {
                return;
            }
            // backgroundLoading = false: this worker thread does the decoding itself
            Image image = new Image(file.toUri().toString(), width, height, true, true, false);
            if (image.isError())
            {
                return;
            }
            if (CACHE.size() > MAX_CACHE)
            {
                CACHE.clear(); // simple limit so the cache can't grow forever
            }
            CACHE.put(key, image);
            // UI objects may only be changed on the JavaFX Application Thread
            Platform.runLater(() -> onLoaded.accept(image));
        });
    }

    public static void shutdown()
    {
        POOL.shutdownNow();
    }
}
