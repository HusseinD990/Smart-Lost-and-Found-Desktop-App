package com.lostandfound.matching;

import com.lostandfound.model.ItemReport;

/** Same category = 1, different category = 0. */
public class CategoryCriterion implements MatchingStrategy {

    @Override
    public String name()
    {
        return "Category";
    }

    @Override
    public double weight()
    {
        return 0.25;
    }

    @Override
    public double score(ItemReport lost, ItemReport found)
    {
        if (lost.getCategoryId() <= 0 || found.getCategoryId() <= 0)
        {
            return MISSING;
        }
        return lost.getCategoryId() == found.getCategoryId() ? 1.0 : 0.0;
    }

    @Override
    public String explain(ItemReport lost, ItemReport found, double score)
    {
        if (MatchingStrategy.isMissing(score))
        {
            return "Category not given";
        }
        return score == 1.0
                ? "Both are in " + name(lost)
                : "Different categories: " + name(lost) + " vs " + name(found);
    }

    private static String name(ItemReport r)
    {
        return r.getCategoryName() != null ? r.getCategoryName() : "category #" + r.getCategoryId();
    }
}
