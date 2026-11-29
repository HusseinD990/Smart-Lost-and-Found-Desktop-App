package com.lostandfound.matching;

import com.lostandfound.model.ItemReport;

import java.util.List;
import java.util.Map;
import java.util.Set;

/**
 * Same color = 1, a shared color word ("dark blue" / "blue") = 0.9,
 * similar colors ("navy" / "teal") = 0.5, otherwise 0. Synonyms like grey/gray are merged.
 */
public class ColorCriterion implements MatchingStrategy {

    private static final Map<String, String> SYNONYMS = Map.ofEntries(
            Map.entry("gray", "grey"), Map.entry("navy", "blue"), Map.entry("golden", "gold"),
            Map.entry("maroon", "red"), Map.entry("burgundy", "red"), Map.entry("crimson", "red"),
            Map.entry("violet", "purple"), Map.entry("lilac", "purple"), Map.entry("tan", "brown"),
            Map.entry("khaki", "beige"), Map.entry("cream", "beige"), Map.entry("ivory", "white"),
            Map.entry("turquoise", "teal"), Map.entry("cyan", "teal"), Map.entry("charcoal", "grey"),
            Map.entry("rose", "pink"), Map.entry("lime", "green"), Map.entry("olive", "green"));

    /** Colors that people often confuse with each other. */
    private static final List<Set<String>> FAMILIES = List.of(
            Set.of("black", "grey", "silver"),
            Set.of("white", "silver", "grey", "beige"),
            Set.of("red", "pink", "orange"),
            Set.of("brown", "beige", "orange", "gold"),
            Set.of("blue", "teal", "purple"),
            Set.of("green", "teal"),
            Set.of("yellow", "gold", "orange"));

    @Override
    public String name()
    {
        return "Color";
    }

    @Override
    public double weight()
    {
        return 0.15;
    }

    @Override
    public double score(ItemReport lost, ItemReport found)
    {
        if (TextSimilarity.isBlank(lost.getColor()) || TextSimilarity.isBlank(found.getColor()))
        {
            return MISSING;
        }
        Set<String> a = colors(lost.getColor());
        Set<String> b = colors(found.getColor());
        if (a.isEmpty() || b.isEmpty())
        {
            return MISSING;
        }
        if (a.equals(b))
        {
            return 1.0;
        }
        if (!TextSimilarity.shared(a, b).isEmpty())
        {
            return 0.9;
        }
        for (Set<String> family : FAMILIES)
        {
            boolean aIn = a.stream().anyMatch(family::contains);
            boolean bIn = b.stream().anyMatch(family::contains);
            if (aIn && bIn)
            {
                return 0.5;
            }
        }
        return 0.0;
    }

    @Override
    public String explain(ItemReport lost, ItemReport found, double score)
    {
        if (MatchingStrategy.isMissing(score))
        {
            return "Color not given on " + (TextSimilarity.isBlank(lost.getColor()) ? "the lost report" : "the found report");
        }
        String pair = "\"" + lost.getColor().trim() + "\" vs \"" + found.getColor().trim() + "\"";
        if (score >= 1.0)
        {
            boolean sameWords = lost.getColor().trim().equalsIgnoreCase(found.getColor().trim());
            return sameWords ? "Same color: " + lost.getColor().trim() : "Same color: " + pair;
        }
        if (score >= 0.9)
        {
            return "Very close colors: " + pair;
        }
        if (score > 0)
        {
            return "Similar colors: " + pair;
        }
        return "Different colors: " + pair;
    }

    /** "Dark Navy" -> [dark, blue] with synonyms replaced and shades ignored. */
    static Set<String> colors(String text)
    {
        Set<String> words = new java.util.LinkedHashSet<>();
        for (String w : TextSimilarity.keywords(text))
        {
            if (w.equals("dark") || w.equals("light") || w.equals("bright") || w.equals("pale"))
            {
                continue;
            }
            words.add(SYNONYMS.getOrDefault(w, w));
        }
        return words;
    }
}
