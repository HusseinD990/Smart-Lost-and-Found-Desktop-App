package com.lostandfound.matching;

import com.lostandfound.model.ItemReport;

import java.util.Set;

/**
 * Compares the place descriptions word by word ("Library 2nd floor" / "library study area").
 */
public class LocationCriterion implements MatchingStrategy {

    @Override
    public String name()
    {
        return "Location";
    }

    @Override
    public double weight()
    {
        return 0.10;
    }

    @Override
    public double score(ItemReport lost, ItemReport found)
    {
        if (TextSimilarity.isBlank(lost.getLocation()) || TextSimilarity.isBlank(found.getLocation()))
        {
            return MISSING;
        }
        String a = TextSimilarity.normalize(lost.getLocation());
        String b = TextSimilarity.normalize(found.getLocation());
        if (a.equals(b))
        {
            return 1.0;
        }
        Set<String> wa = TextSimilarity.keywords(lost.getLocation());
        Set<String> wb = TextSimilarity.keywords(found.getLocation());
        if (wa.isEmpty() || wb.isEmpty())
        {
            return MISSING;
        }
        // Overlap relative to the shorter description: "Library" fully matches "Library, 2nd floor"
        int shared = TextSimilarity.shared(wa, wb).size();
        return (double) shared / Math.min(wa.size(), wb.size());
    }

    @Override
    public String explain(ItemReport lost, ItemReport found, double score)
    {
        if (MatchingStrategy.isMissing(score))
        {
            return "Location not given on " + (TextSimilarity.isBlank(lost.getLocation()) ? "the lost report" : "the found report");
        }
        if (score >= 1.0 && TextSimilarity.normalize(lost.getLocation()).equals(TextSimilarity.normalize(found.getLocation())))
        {
            return "Same place: " + lost.getLocation().trim();
        }
        Set<String> shared = TextSimilarity.shared(TextSimilarity.keywords(lost.getLocation()),
                                                   TextSimilarity.keywords(found.getLocation()));
        if (shared.isEmpty())
        {
            return "Different places: \"" + lost.getLocation().trim() + "\" vs \"" + found.getLocation().trim() + "\"";
        }
        return "Nearby: both mention " + String.join(", ", shared);
    }
}
