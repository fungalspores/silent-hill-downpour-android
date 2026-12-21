package com.fspores.downpour.tests;

/** Runs every test in one JVM: java -cp ... com.fspores.downpour.tests.All */
public final class All {
    public static void main(String[] args) throws Exception {
        GdfxExtractorTest.tests();
        CoreTest.tests();
        XdbfAchievementsTest.tests();
        try {
            Class.forName("com.fspores.downpour.drivers.DriverRepositoryPureTest")
                    .getMethod("tests").invoke(null);
        } catch (ClassNotFoundException e) {
            System.out.println("skip drivers test (class not on the classpath)");
        }
        System.exit(TestKit.exit());
    }
}
