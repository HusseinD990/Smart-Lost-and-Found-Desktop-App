package com.lostandfound.util;

import com.lostandfound.service.ServiceException;

import java.io.IOException;
import java.io.InputStream;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.nio.file.StandardCopyOption;
import java.util.Locale;
import java.util.Set;
import java.util.UUID;

public final class ImageUtil {

    public static final Path UPLOAD_DIR = Paths.get("uploads");
    private static final long MAX_BYTES = 5L * 1024 * 1024;
    private static final Set<String> EXTENSIONS = Set.of("jpg", "jpeg", "png", "gif");

    private ImageUtil() {}

    /**
     * Validates the picked file and copies it into uploads/.
     * Returns the path to store in ItemReport.imagePath, for example "uploads/3f2a...png".
     */
    public static String saveImage(Path source)
    {
        validate(source);
        String name = UUID.randomUUID() + "." + extension(source);
        try
        {
            Files.createDirectories(UPLOAD_DIR);
            Files.copy(source, UPLOAD_DIR.resolve(name), StandardCopyOption.REPLACE_EXISTING);
        }
        catch (IOException e)
        {
            throw new ServiceException("Could not save the image: " + e.getMessage());
        }
        return "uploads/" + name;
    }

    /** The real file for a stored path, or null if it is missing or outside uploads/. */
    public static Path resolve(String storedPath)
    {
        if (storedPath == null || storedPath.isBlank())
        {
            return null;
        }
        Path p = Paths.get(storedPath).normalize();
        if (!p.startsWith(UPLOAD_DIR))
        {
            return null;
        }
        return Files.isRegularFile(p) ? p : null;
    }

    /** Removes a stored image. Does nothing if it is already gone. */
    public static void delete(String storedPath)
    {
        Path p = resolve(storedPath);
        if (p != null)
        {
            try
            {
                Files.deleteIfExists(p);
            }
            catch (IOException ignored)
            {
                // a leftover file is harmless
            }
        }
    }

    private static void validate(Path file)
    {
        if (file == null || !Files.isRegularFile(file))
        {
            throw new ServiceException("The image file was not found");
        }
        if (!EXTENSIONS.contains(extension(file)))
        {
            throw new ServiceException("Only JPG, PNG and GIF images are supported");
        }
        try
        {
            long size = Files.size(file);
            if (size == 0 || size > MAX_BYTES)
            {
                throw new ServiceException("The image must be between 1 byte and 5 MB");
            }
            if (!hasImageSignature(file))
            {
                throw new ServiceException("The file is not a valid image");
            }
        }
        catch (IOException e)
        {
            throw new ServiceException("Could not read the image: " + e.getMessage());
        }
    }

    private static String extension(Path file)
    {
        String name = file.getFileName().toString().toLowerCase(Locale.ROOT);
        int dot = name.lastIndexOf('.');
        return dot < 0 ? "" : name.substring(dot + 1);
    }

    /** Checks the first bytes: PNG, JPEG and GIF each start with a fixed signature. */
    private static boolean hasImageSignature(Path file) throws IOException
    {
        byte[] h = new byte[8];
        int n;
        try (InputStream in = Files.newInputStream(file))
        {
            n = in.readNBytes(h, 0, h.length);
        }
        boolean png = n >= 8 && (h[0] & 0xFF) == 0x89 && h[1] == 'P' && h[2] == 'N' && h[3] == 'G';
        boolean jpeg = n >= 3 && (h[0] & 0xFF) == 0xFF && (h[1] & 0xFF) == 0xD8 && (h[2] & 0xFF) == 0xFF;
        boolean gif = n >= 4 && h[0] == 'G' && h[1] == 'I' && h[2] == 'F' && h[3] == '8';
        return png || jpeg || gif;
    }
}