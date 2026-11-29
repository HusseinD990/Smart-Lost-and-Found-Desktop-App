package com.lostandfound.matching;

/**
 * How one criterion contributed to a match, for the explanation panel.
 *
 * @param name        "Color", "Date", ...
 * @param weight      the criterion's weight (0-1)
 * @param score       0-1, or NaN when the information was missing
 * @param explanation a human sentence, e.g. "Same color: black"
 */
public record CriterionResult(String name, double weight, double score, String explanation) {

    /** Positive, negative, partial or missing: used to color the explanation. */
    public enum Effect { POSITIVE, PARTIAL, NEGATIVE, MISSING }

    public boolean isMissing()
    {
        return Double.isNaN(score);
    }

    public Effect effect()
    {
        if (isMissing())
        {
            return Effect.MISSING;
        }
        if (score >= 0.7)
        {
            return Effect.POSITIVE;
        }
        if (score >= 0.3)
        {
            return Effect.PARTIAL;
        }
        return Effect.NEGATIVE;
    }

    /** Points this criterion adds to the total (before the coverage adjustment). */
    public double contribution()
    {
        return isMissing() ? 0 : weight * score;
    }
}
