package de.mts.syscore.core.manual;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

class AddonManualTest {

    private static String json(String chapterId, int sort) {
        return "{\"chapterId\":\"" + chapterId + "\",\"sortOrder\":" + sort + ",\"title\":\"T\",\"pages\":[]}";
    }

    @Test
    void addonChaptersDoNotCollideWithCoreChapters() {
        ManualRegistry r = new ManualRegistry();
        r.loadFromJson("en_us", json("01_getting_started", 1), "syscore");
        r.loadFromJson("en_us", json("01_getting_started", 1), "syscore_power_grid");
        r.loadFromJson("en_us", json("02_extra", 99), "syscore_power_grid");
        var chapters = r.getChapters("en_us");
        assertEquals(3, chapters.size());
        assertEquals("syscore", chapters.get(0).namespace());
        assertEquals("syscore_power_grid", chapters.get(1).namespace());
        assertEquals("02_extra", chapters.get(2).chapterId());
    }
}
