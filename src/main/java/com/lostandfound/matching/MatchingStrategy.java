package com.lostandfound.matching;

import com.lostandfound.model.ItemReport;

/**
 * One way of comparing a lost report with a found report (category, color, date, ...).
 * Each criterion returns a normalized score between 0 (no match) and 1 (perfect match).
 *
 * If one of the reports doesn't have the information (for example no brand given),
 * the criterion returns {@link #MISSING} so it is left out of the total instead of
 * counting as a mismatch.
 */
public interface MatchingStrategy {

    /** Returned by score() when the reports don't contain enough data to compare. */
    double MISSING = Double.NaN;

    /** Short name shown in the explanation panel, e.g. "Color". */
    String name();

    /** How important this criterion is compared to the others (the weights add up to 1). */
    double weight();

    /** A value in [0, 1], or MISSING. */
    double score(ItemReport lost, ItemReport found);

    /** One sentence explaining the score, e.g. "Both are black". */
    String explain(ItemReport lost, ItemReport found, double score);

    static boolean isMissing(double score)
    {
        return Double.isNaN(score);
    }
}
