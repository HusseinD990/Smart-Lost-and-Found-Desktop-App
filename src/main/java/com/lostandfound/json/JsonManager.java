package com.lostandfound.json;

import com.google.gson.Gson;
import com.google.gson.GsonBuilder;

import java.io.IOException;
import java.io.Reader;
import java.io.Writer;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;

/** Reads and writes the JSON file. Knows nothing about the database or permissions. */
public class JsonManager {

    private final Gson gson = new GsonBuilder().setPrettyPrinting().disableHtmlEscaping().create();

    public void write(Path file, ExportFile data) throws IOException
    {
        try (Writer writer = Files.newBufferedWriter(file, StandardCharsets.UTF_8))
        {
            gson.toJson(data, writer);
        }
    }

    /** Returns null for an empty file. Throws JsonParseException for malformed JSON. */
    public ExportFile read(Path file) throws IOException
    {
        try (Reader reader = Files.newBufferedReader(file, StandardCharsets.UTF_8))
        {
            return gson.fromJson(reader, ExportFile.class);
        }
    }
}