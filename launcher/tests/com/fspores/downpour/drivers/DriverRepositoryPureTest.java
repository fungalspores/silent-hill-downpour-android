package com.fspores.downpour.drivers;

import com.fspores.downpour.tests.TestKit;

import java.io.File;
import java.nio.file.Files;

/** Package-private pure helpers of the driver manager (no Android, no network). */
public final class DriverRepositoryPureTest {

    public static void main(String[] args) throws Exception {
        tests();
        System.exit(TestKit.exit());
    }

    public static void tests() throws Exception {
        TestKit.run("drivers: name sanitizing and unique directories", DriverRepositoryPureTest::run);
    }

    static void run() throws Exception {
        TestKit.checkEquals("Turnip_Gen8_V41", DriverRepository.sanitize("Turnip Gen8 V41"), "spaces -> _");
        TestKit.checkEquals("a_b_c_d_e_f_g_h_i_j", DriverRepository.sanitize("a/b\\c:d*e?f\"g<h>i|j"), "illegal chars");
        File dir = Files.createTempDirectory("drivers").toFile();
        try {
            File first = new File(dir, "gen8");
            TestKit.checkEquals(first, DriverRepository.uniqueDir(first), "free name kept");
            TestKit.check(first.mkdirs(), "mkdir");
            TestKit.checkEquals(new File(dir, "gen8-2"), DriverRepository.uniqueDir(first), "collision -> -2");
        } finally {
            com.fspores.downpour.core.Io.deleteRecursively(dir);
        }
        TestKit.checkEquals(0x00401000, DriverRepository.VULKAN_1_1, "Vulkan 1.1 version constant");
    }
}
