package com.lostandfound.matching;

import com.lostandfound.model.ItemReport;

import java.util.Set;

/**
 * Compares the words of the title, description and distinguishing features.
 */
public class KeywordCriterion implements MatchingStrategy {

    @Override
    public String name()
    {
        return "Description";
    }

    @Override
    public double weight()
    {
        return 0.25;
    }

    @Override
    public double score(ItemReport lost, ItemReport found)
    {
        Set<String> a = words(lost);
        Set<String> b = words(found);
        if (a.isEmpty() || b.isEmpty())
        {
            return MISSING;
        }
        return TextSimilarity.setSimilarity(a, b);
    }

    @Override
    public String explain(ItemReport lost, ItemReport found, double score)
    {
        if (MatchingStrategy.isMissing(score))
        {
            return "Not enough description to compare";
        }
        Set<String> shared = TextSimilarity.shared(words(lost), words(found));
        if (shared.isEmpty())
        {
            return "No words in common";
        }
        return "Shared words: " + String.join(", ", shared.stream().limit(6).toList());
    }

    private static Set<String> words(ItemReport r)
    {
        return TextSimilarity.keywords(r.getTitle(), r.getDescription(), r.getDistinguishingFeatures());
    }
}
