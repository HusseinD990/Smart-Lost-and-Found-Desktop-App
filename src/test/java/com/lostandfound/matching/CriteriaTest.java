package com.lostandfound.matching;

import com.lostandfound.model.FoundReport;
import com.lostandfound.model.ItemReport;
import com.lostandfound.model.LostReport;
import org.junit.jupiter.api.Test;

import java.util.Set;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

class CriteriaTest {

    private static ItemReport withColor(ItemReport r, String color) { r.setColor(color); return r; }
    private static ItemReport withBrand(ItemReport r, String brand) { r.setBrand(brand); return r; }
    private static ItemReport withLocation(ItemReport r, String loc) { r.setLocation(loc); return r; }

    @Test
    void colorSynonymsAndFamilies()
    {
        ColorCriterion c = new ColorCriterion();
        assertEquals(1.0, c.score(withColor(new LostReport(), "Gray"), withColor(new FoundReport(), "grey")));
        assertEquals(1.0, c.score(withColor(new LostReport(), "Navy"), withColor(new FoundReport(), "blue")));
        assertEquals(1.0, c.score(withColor(new LostReport(), "dark blue"), withColor(new FoundReport(), "Blue")));
        assertEquals(0.9, c.score(withColor(new LostReport(), "black and white"), withColor(new FoundReport(), "black")));
        assertEquals(0.5, c.score(withColor(new LostReport(), "black"), withColor(new FoundReport(), "grey")));
        assertEquals(0.0, c.score(withColor(new LostReport(), "red"), withColor(new FoundReport(), "green")));
        assertTrue(Double.isNaN(c.score(withColor(new LostReport(), null), withColor(new FoundReport(), "red"))));
    }

    @Test
    void brandTyposAndContains()
    {
        BrandCriterion b = new BrandCriterion();
        assertEquals(1.0, b.score(withBrand(new LostReport(), "Hewlett-Packard"), withBrand(new FoundReport(), "hewlett packard")));
        assertEquals(0.85, b.score(withBrand(new LostReport(), "Apple"), withBrand(new FoundReport(), "Apple iPhone")));
        double typo = b.score(withBrand(new LostReport(), "Samsung"), withBrand(new FoundReport(), "Samsnug"));
        assertTrue(typo > 0.7 && typo < 1.0, "typo similarity was " + typo);
        assertEquals(0.0, b.score(withBrand(new LostReport(), "Nike"), withBrand(new FoundReport(), "Adidas")));
    }

    @Test
    void locationWordOverlap()
    {
        LocationCriterion l = new LocationCriterion();
        assertEquals(1.0, l.score(withLocation(new LostReport(), "Library"), withLocation(new FoundReport(), "Library, 2nd floor")));
        assertEquals(1.0, l.score(withLocation(new LostReport(), "Gym"), withLocation(new FoundReport(), "gym")));
        assertEquals(0.0, l.score(withLocation(new LostReport(), "Cafeteria"), withLocation(new FoundReport(), "Parking lot")));
    }

    @Test
    void keywordsIgnoreStopWordsAndPlurals()
    {
        Set<String> words = TextSimilarity.keywords("The black phones, with a cracked screen!");
        assertEquals(Set.of("black", "phone", "cracked", "screen"), words);
        assertEquals(Set.of("glass", "key"), TextSimilarity.keywords("glasses keys"));
    }

    @Test
    void levenshteinDistance()
    {
        assertEquals(0, TextSimilarity.levenshtein("wallet", "wallet"));
        assertEquals(1, TextSimilarity.levenshtein("wallet", "walet"));
        assertEquals(3, TextSimilarity.levenshtein("kitten", "sitting"));
    }
}
