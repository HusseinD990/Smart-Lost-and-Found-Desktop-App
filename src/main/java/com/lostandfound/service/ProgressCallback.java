package com.lostandfound.service;

/** Lets a background task watch an import and cancel it. */
@FunctionalInterface
public interface ProgressCallback {

    ProgressCallback NONE = (done, total) -> { };

    /** Called after each record has been processed. Runs on the calling (background) thread. */
    void onProgress(int done, int total);

    /** Checked before each record. */
    default boolean isCancelled()
    {
        return false;
    }
}