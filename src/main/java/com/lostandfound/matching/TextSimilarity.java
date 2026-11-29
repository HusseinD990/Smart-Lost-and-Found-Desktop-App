package com.lostandfound.matching;

import java.util.LinkedHashSet;
import java.util.Locale;
import java.util.Set;

/**
 * Text helpers for the matching engine: splitting text into keywords and
 * measuring how similar two sets of keywords or two words are.
 */
public final class TextSimilarity {

    /** Common words that say nothing about the item. */
    private static final Set<String> STOP_WORDS = Set.of(
            "a", "an", "the", "and", "or", "of", "in", "on", "at", "to", "for", "with", "without",
            "is", "it", "its", "was", "were", "be", "has", "have", "had", "my", "your", "his", "her",
            "this", "that", "there", "near", "next", "from", "by", "as", "some", "very", "found",
            "lost", "item", "left", "one", "inside", "small", "big");

    private TextSimilarity() {}

    /**
     * "Black Samsung phones, cracked!" -> [black, samsung, phone, cracked]
     * Lowercase, punctuation removed, stop words removed, simple plural -> singular.
     */
    public static Set<String> keywords(String... texts)
    {
        Set<String> words = new LinkedHashSet<>();
        for (String text : texts)
        {
            if (text == null)
            {
                continue;
            }
            for (String raw : text.toLowerCase(Locale.ROOT).split("[^\\p{L}\\p{N}]+"))
            {
                String w = singular(raw);
                if (w.length() >= 2 && !STOP_WORDS.contains(w))
                {
                    words.add(w);
                }
            }
        }
        return words;
    }

    /** Very small stemmer: "phones" -> "phone", "glasses" -> "glass", "keys" -> "key". */
    static String singular(String w)
    {
        if (w.length() > 4 && w.endsWith("sses"))
        {
            return w.substring(0, w.length() - 2);
        }
        if (w.length() > 3 && w.endsWith("s") && !w.endsWith("ss") && !w.endsWith("us"))
        {
            return w.substring(0, w.length() - 1);
        }
        return w;
    }

    /**
     * Similarity of two keyword sets in [0, 1]: the average of
     * Dice (shared words relative to both sizes) and the overlap coefficient
     * (shared words relative to the smaller set, so a short title isn't punished
     * for being compared with a long description).
     */
    public static double setSimilarity(Set<String> a, Set<String> b)
    {
        if (a.isEmpty() || b.isEmpty())
        {
            return 0;
        }
        int shared = shared(a, b).size();
        double dice = 2.0 * shared / (a.size() + b.size());
        double overlap = (double) shared / Math.min(a.size(), b.size());
        return (dice + overlap) / 2;
    }

    public static Set<String> shared(Set<String> a, Set<String> b)
    {
        Set<String> result = new LinkedHashSet<>(a);
        result.retainAll(b);
        return result;
    }

    /** 1 for identical strings, close to 0 for unrelated ones (based on edit distance). */
    public static double stringSimilarity(String a, String b)
    {
        if (a.isEmpty() && b.isEmpty())
        {
            return 1;
        }
        int distance = levenshtein(a, b);
        return 1.0 - (double) distance / Math.max(a.length(), b.length());
    }

    /** Number of single-letter edits needed to turn a into b. */
    public static int levenshtein(String a, String b)
    {
        int[] previous = new int[b.length() + 1];
        int[] current = new int[b.length() + 1];
        for (int j = 0; j <= b.length(); j++)
        {
            previous[j] = j;
        }
        for (int i = 1; i <= a.length(); i++)
        {
            current[0] = i;
            for (int j = 1; j <= b.length(); j++)
            {
                int cost = a.charAt(i - 1) == b.charAt(j - 1) ? 0 : 1;
                current[j] = Math.min(Math.min(current[j - 1] + 1, previous[j] + 1), previous[j - 1] + cost);
            }
            int[] tmp = previous;
            previous = current;
            current = tmp;
        }
        return previous[b.length()];
    }

    /** Lowercase letters and digits only: "Hewlett-Packard " -> "hewlettpackard". */
    public static String normalize(String s)
    {
        return s == null ? "" : s.toLowerCase(Locale.ROOT).replaceAll("[^\\p{L}\\p{N}]", "");
    }

    public static boolean isBlank(String s)
    {
        return s == null || s.isBlank();
    }
}
