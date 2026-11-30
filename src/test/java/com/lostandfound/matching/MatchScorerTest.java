package com.lostandfound.matching;

import com.lostandfound.model.FoundReport;
import com.lostandfound.model.ItemReport;
import com.lostandfound.model.LostReport;
import com.lostandfound.model.MatchResult;
import org.junit.jupiter.api.Test;

import java.time.LocalDate;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

class MatchScorerTest {

    private static final LocalDate DAY = LocalDate.of(2026, 11, 20);
    private final MatchScorer scorer = new MatchScorer();

    private static ItemReport lost(String title, int category, String color, String brand, String location, LocalDate date, String description)
    {
        return fill(new LostReport(), title, category, color, brand, location, date, description);
    }

    private static ItemReport found(String title, int category, String color, String brand, String location, LocalDate date, String description)
    {
        return fill(new FoundReport(), title, category, color, brand, location, date, description);
    }

    private static ItemReport fill(ItemReport r, String title, int category, String color, String brand,
                                   String location, LocalDate date, String description)
    {
        r.setTitle(title);
        r.setCategoryId(category);
        r.setColor(color);
        r.setBrand(brand);
        r.setLocation(location);
        r.setEventDate(date);
        r.setDescription(description);
        return r;
    }

    @Test
    void theSameItemScoresHigh()
    {
        ItemReport l = lost("Black Samsung phone", 1, "Black", "Samsung", "Library 2nd floor", DAY, "Galaxy S23 in a clear case");
        ItemReport f = found("Samsung phone with clear case", 1, "black", "SAMSUNG", "Library, study area", DAY.plusDays(1), "Phone in a clear case");

        MatchResult r = scorer.score(l, f);

        assertTrue(r.getTotalScore() >= 0.75, "expected a high score but was " + r.getTotalScore());
        assertEquals("High", MatchScorer.confidenceLabel(r.getTotalScore()));
    }

    @Test
    void differentCategoryIsHalved()
    {
        ItemReport l = lost("Black wallet", 2, "Black", null, "Cafeteria", DAY, "Leather wallet");
        ItemReport sameCat = found("Black wallet", 2, "Black", null, "Cafeteria", DAY, "Leather wallet");
        ItemReport otherCat = found("Black wallet", 3, "Black", null, "Cafeteria", DAY, "Leather wallet");

        double same = scorer.score(l, sameCat).getTotalScore();
        double other = scorer.score(l, otherCat).getTotalScore();

        assertTrue(other < same / 1.9, "category mismatch should roughly halve the score");
        assertTrue(other < MatchScorer.MIN_SCORE + 0.1);
    }

    @Test
    void foundBeforeLostIsImpossible()
    {
        ItemReport l = lost("Keys", 2, null, null, null, DAY, null);
        ItemReport f = found("Keys", 2, null, null, null, DAY.minusDays(5), null);

        MatchResult r = scorer.score(l, f);

        assertEquals(0.0, r.getBreakdown().get("Date"));
        assertTrue(r.getTotalScore() < 0.5);
    }

    @Test
    void dateScoreDropsWithTime()
    {
        DateCriterion date = new DateCriterion();
        ItemReport l = lost("x", 1, null, null, null, DAY, null);

        assertEquals(1.0, date.score(l, found("x", 1, null, null, null, DAY, null)));
        assertEquals(0.5, date.score(l, found("x", 1, null, null, null, DAY.plusDays(15), null)), 1e-9);
        assertEquals(0.0, date.score(l, found("x", 1, null, null, null, DAY.plusDays(40), null)));
        // one day of tolerance for a wrong date
        assertEquals(1.0, date.score(l, found("x", 1, null, null, null, DAY.minusDays(1), null)));
    }

    @Test
    void missingInformationIsNotAMismatch()
    {
        ItemReport l = lost("Umbrella", 2, null, null, null, DAY, null);
        ItemReport f = found("Umbrella", 2, "Red", "Totes", "Gate", DAY, null);

        MatchResult r = scorer.score(l, f);

        assertTrue(Double.isNaN(r.getBreakdown().get("Color")));
        assertTrue(Double.isNaN(r.getBreakdown().get("Brand")));
        assertTrue(Double.isNaN(r.getBreakdown().get("Location")));
        // but with half the data missing it can't reach a perfect score
        assertTrue(r.getTotalScore() < 0.9 && r.getTotalScore() > 0.6, "was " + r.getTotalScore());
        assertTrue(scorer.coverage(r) < 0.7);
    }

    @Test
    void scoresAreAlwaysNormalized()
    {
        ItemReport l = lost("A", 1, "Blue", "X", "Here", DAY, "words words");
        ItemReport f = found("B", 2, "Orange", "Y", "There", DAY.minusDays(30), "other text");

        MatchResult r = scorer.score(l, f);

        assertTrue(r.getTotalScore() >= 0 && r.getTotalScore() <= 1);
        for (Double s : r.getBreakdown().values())
        {
            assertTrue(s.isNaN() || (s >= 0 && s <= 1));
        }
    }

    @Test
    void resultsSortBestFirst()
    {
        ItemReport l = lost("Blue backpack", 2, "Blue", "Jansport", "Engineering building", DAY, "Navy backpack with laptop sleeve");
        List<MatchResult> results = new ArrayList<>();
        results.add(scorer.score(l, found("Grey hoodie", 2, "Grey", null, "Auditorium", DAY, "Hoodie")));
        results.add(scorer.score(l, found("Navy Jansport backpack", 2, "Navy", "JanSport", "Engineering bldg", DAY.plusDays(1), "Backpack with laptop sleeve")));
        results.add(scorer.score(l, found("Blue bag", 2, "Blue", null, "Library", DAY.plusDays(3), "A bag")));

        Collections.sort(results);

        assertEquals("Navy Jansport backpack", results.get(0).getFoundReport().getTitle());
        assertEquals("Grey hoodie", results.get(2).getFoundReport().getTitle());
    }

    @Test
    void explanationCoversEveryCriterion()
    {
        ItemReport l = lost("Black Samsung phone", 1, "Black", "Samsung", "Library", DAY, "clear case");
        ItemReport f = found("Samsung phone", 1, "White", null, "Library", DAY.plusDays(2), "clear case");

        List<CriterionResult> explanation = scorer.explain(scorer.score(l, f));

        assertEquals(scorer.getCriteria().size(), explanation.size());
        CriterionResult color = explanation.stream().filter(c -> c.name().equals("Color")).findFirst().orElseThrow();
        CriterionResult brand = explanation.stream().filter(c -> c.name().equals("Brand")).findFirst().orElseThrow();
        CriterionResult category = explanation.stream().filter(c -> c.name().equals("Category")).findFirst().orElseThrow();
        assertEquals(CriterionResult.Effect.NEGATIVE, color.effect());
        assertEquals(CriterionResult.Effect.MISSING, brand.effect());
        assertEquals(CriterionResult.Effect.POSITIVE, category.effect());
        assertTrue(color.explanation().contains("Different colors"));
    }

    @Test
    void weightsAddUpToOne()
    {
        double sum = scorer.getCriteria().stream().mapToDouble(MatchingStrategy::weight).sum();
        assertEquals(1.0, sum, 1e-9);
    }
}
