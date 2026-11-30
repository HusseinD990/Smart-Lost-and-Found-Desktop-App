package com.lostandfound.matching;

import com.lostandfound.model.ItemReport;
import com.lostandfound.model.MatchResult;

import java.util.ArrayList;
import java.util.List;

/**
 * Combines all criteria into one match score between 0 and 1.
 *
 * Formula:
 *   1. Each criterion i gives a normalized score s_i in [0, 1] (or "missing").
 *   2. weighted = sum(w_i * s_i) / sum(w_i)            over the criteria that are NOT missing
 *   3. coverage = sum(w_i of available criteria) / sum(all w_i)
 *   4. total    = weighted * (0.6 + 0.4 * coverage)
 *
 * Step 4 means a match based on little information can't reach a top score:
 * if half of the weight is missing the best possible score is 80%.
 * Two hard rules: a different category or a found-before-lost date halves the total,
 * because those are strong signs that it's not the same item.
 *
 * The score is only a suggestion. It never approves a claim; an administrator always decides.
 */
public class MatchScorer {

    /** Candidates below this score are not shown at all. */
    public static final double MIN_SCORE = 0.45;

    /** At or above this score the owner of the lost report gets a notification. */
    public static final double NOTIFY_SCORE = 0.60;

    private final List<MatchingStrategy> criteria;

    public MatchScorer()
    {
        this(List.of(new CategoryCriterion(), new KeywordCriterion(), new ColorCriterion(),
                     new BrandCriterion(), new DateCriterion(), new LocationCriterion()));
    }

    /** Lets tests (or a future settings screen) use other criteria or weights. */
    public MatchScorer(List<MatchingStrategy> criteria)
    {
        this.criteria = List.copyOf(criteria);
    }

    public List<MatchingStrategy> getCriteria()
    {
        return criteria;
    }

    /** Scores one lost/found pair. The breakdown holds each criterion's score (NaN = missing). */
    public MatchResult score(ItemReport lost, ItemReport found)
    {
        MatchResult result = new MatchResult(lost, found);

        double weightedSum = 0;
        double availableWeight = 0;
        double totalWeight = 0;
        boolean hardMismatch = false;

        for (MatchingStrategy c : criteria)
        {
            double s = c.score(lost, found);
            result.addCriterion(c.name(), s);
            totalWeight += c.weight();
            if (MatchingStrategy.isMissing(s))
            {
                continue;
            }
            s = Math.max(0, Math.min(1, s)); // safety: keep every score normalized
            weightedSum += c.weight() * s;
            availableWeight += c.weight();

            if ((c instanceof CategoryCriterion || c instanceof DateCriterion) && s == 0)
            {
                hardMismatch = true;
            }
        }

        double total = 0;
        if (availableWeight > 0)
        {
            double weighted = weightedSum / availableWeight;
            double coverage = availableWeight / totalWeight;
            total = weighted * (0.6 + 0.4 * coverage);
        }
        if (hardMismatch)
        {
            total *= 0.5;
        }
        result.setTotalScore(round(total));
        return result;
    }

    /** The per-criterion explanation of a result, in the same order as the criteria. */
    public List<CriterionResult> explain(MatchResult result)
    {
        List<CriterionResult> list = new ArrayList<>();
        for (MatchingStrategy c : criteria)
        {
            Double s = result.getBreakdown().get(c.name());
            double score = s == null ? MatchingStrategy.MISSING : s;
            list.add(new CriterionResult(c.name(), c.weight(), score,
                    c.explain(result.getLostReport(), result.getFoundReport(), score)));
        }
        return list;
    }

    /** Share of the total weight that had data on both reports (0-1). */
    public double coverage(MatchResult result)
    {
        double available = 0;
        double total = 0;
        for (MatchingStrategy c : criteria)
        {
            total += c.weight();
            Double s = result.getBreakdown().get(c.name());
            if (s != null && !s.isNaN())
            {
                available += c.weight();
            }
        }
        return total == 0 ? 0 : available / total;
    }

    /** "High", "Medium" or "Low" confidence for a total score. */
    public static String confidenceLabel(double total)
    {
        if (total >= 0.75)
        {
            return "High";
        }
        if (total >= 0.60)
        {
            return "Medium";
        }
        return "Low";
    }

    private static double round(double v)
    {
        return Math.round(v * 1000) / 1000.0;
    }
}
