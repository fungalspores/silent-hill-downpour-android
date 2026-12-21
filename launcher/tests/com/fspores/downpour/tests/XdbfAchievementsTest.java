package com.fspores.downpour.tests;

import com.fspores.downpour.achievements.XdbfAchievements;

import java.io.File;

/**
 * Parses the exported achievements file when one is available (-Dshd.xdbf=/path/to/title.xdbf,
 * exported by the runtime from the game); otherwise the test is skipped. Expected values are
 * those of Silent Hill: Downpour's title XDBF (NTSC): 41 achievements, 1000 G.
 */
public final class XdbfAchievementsTest {

    public static void main(String[] args) throws Exception {
        tests();
        System.exit(TestKit.exit());
    }

    static void tests() throws Exception {
        TestKit.run("xdbf: Downpour title achievements", XdbfAchievementsTest::parse);
    }

    static void parse() throws Exception {
        String path = System.getProperty("shd.xdbf");
        if (path == null || !new File(path).isFile()) {
            System.out.println("     skipped: -Dshd.xdbf not set to an exported title.xdbf");
            return;
        }
        XdbfAchievements.Parsed p = XdbfAchievements.parse(new File(path), 1);
        TestKit.checkEquals("Silent Hill Downpour", p.title, "title");
        TestKit.checkEquals(41, p.achievements.size(), "achievement count");
        int gs = 0;
        for (XdbfAchievements.Achievement a : p.achievements) {
            gs += a.gamerscore;
            TestKit.check(a.label != null && !a.label.isEmpty(), "label of #" + a.id);
        }
        TestKit.checkEquals(1000, gs, "total gamerscore");
        TestKit.check(p.languages.contains(1), "English strings present: " + p.languages);
    }
}
