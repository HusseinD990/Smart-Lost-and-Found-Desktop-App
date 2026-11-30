package com.lostandfound.matching;

import com.lostandfound.model.ItemReport;

import java.time.temporal.ChronoUnit;

/**
 * Date proximity. An item is usually found soon after it is lost:
 * same day = 1, then the score drops linearly to 0 after 30 days.
 * Found more than a day BEFORE it was lost is impossible, so it scores 0.
 */
public class DateCriterion implements MatchingStrategy {

    static final int WINDOW_DAYS = 30;

    @Override
    public String name()
    {
        return "Date";
    }

    @Override
    public double weight()
    {
        return 0.15;
    }

    @Override
    public double score(ItemReport lost, ItemReport found)
    {
        if (lost.getEventDate() == null || found.getEventDate() == null)
        {
            return MISSING;
        }
        long days = ChronoUnit.DAYS.between(lost.getEventDate(), found.getEventDate());
        if (days < -1)
        {
            return 0.0; // found before it was lost (one day of tolerance for wrong dates)
        }
        long gap = Math.max(0, days);
        return Math.max(0.0, 1.0 - (double) gap / WINDOW_DAYS);
    }

    @Override
    public String explain(ItemReport lost, ItemReport found, double score)
    {
        if (MatchingStrategy.isMissing(score))
        {
            return "Date not given";
        }
        long days = ChronoUnit.DAYS.between(lost.getEventDate(), found.getEventDate());
        if (days < -1)
        {
            return "Found " + (-days) + " days before it was lost";
        }
        if (days <= 0)
        {
            return "Lost and found on the same day";
        }
        if (days == 1)
        {
            return "Found 1 day after it was lost";
        }
        return "Found " + days + " days after it was lost";
    }
}
