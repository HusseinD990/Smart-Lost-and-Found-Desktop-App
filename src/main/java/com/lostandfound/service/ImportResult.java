package com.lostandfound.service;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

public class ImportResult {
    private final int total;
    private int imported;
    private int duplicates;
    private boolean cancelled;
    private final List<String> errors = new ArrayList<>();

    public ImportResult(int total)
    {
        this.total = total;
    }

    void addImported()
    {
        imported++;
    }

    void addDuplicate()
    {
        duplicates++;
    }

    void addError(String message)
    {
        errors.add(message);
    }

    void markCancelled()
    {
        cancelled = true;
    }

    public int getTotal()
    {
        return total;
    }

    public int getImported()
    {
        return imported;
    }

    public int getDuplicates()
    {
        return duplicates;
    }

    public boolean isCancelled()
    {
        return cancelled;
    }

    public List<String> getErrors()
    {
        return Collections.unmodifiableList(errors);
    }

    public String summary()
    {
        return String.format("total=%d, imported=%d, duplicates=%d, errors=%d, cancelled=%b",
                             total, imported, duplicates, errors.size(), cancelled);
    }
}