package com.lostandfound.matching;

import com.lostandfound.model.ItemReport;

/**
 * Same brand = 1, one contains the other ("Apple" / "Apple iPhone") = 0.85,
 * small typos ("Samsung" / "Samsnug") score by edit distance, otherwise 0.
 */
public class BrandCriterion implements MatchingStrategy {

    @Override
    public String name()
    {
        return "Brand";
    }

    @Override
    public double weight()
    {
        return 0.10;
    }

    @Override
    public double score(ItemReport lost, ItemReport found)
    {
        String a = TextSimilarity.normalize(lost.getBrand());
        String b = TextSimilarity.normalize(found.getBrand());
        if (a.isEmpty() || b.isEmpty())
        {
            return MISSING;
        }
        if (a.equals(b))
        {
            return 1.0;
        }
        if (a.contains(b) || b.contains(a))
        {
            return 0.85;
        }
        double similarity = TextSimilarity.stringSimilarity(a, b);
        return similarity >= 0.7 ? similarity : 0.0;
    }

    @Override
    public String explain(ItemReport lost, ItemReport found, double score)
    {
        if (MatchingStrategy.isMissing(score))
        {
            return "Brand not given on " + (TextSimilarity.isBlank(lost.getBrand()) ? "the lost report" : "the found report");
        }
        if (score >= 1.0)
        {
            return "Same brand: " + lost.getBrand().trim();
        }
        if (score > 0)
        {
            return "Similar brand: \"" + lost.getBrand().trim() + "\" vs \"" + found.getBrand().trim() + "\"";
        }
        return "Different brands: \"" + lost.getBrand().trim() + "\" vs \"" + found.getBrand().trim() + "\"";
    }
}
