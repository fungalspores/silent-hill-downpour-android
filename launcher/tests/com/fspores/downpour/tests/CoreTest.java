package com.fspores.downpour.tests;

import com.fspores.downpour.core.Io;
import com.fspores.downpour.core.TomlEditor;

import java.io.File;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.util.List;

/** Pure launcher logic that must keep working on every refactor: the TOML editor and file helpers. */
public final class CoreTest {

    public static void main(String[] args) throws Exception {
        tests();
        System.exit(TestKit.exit());
    }

    static void tests() throws Exception {
        TestKit.run("toml: set keeps comments and other keys, appends new keys, reads back", CoreTest::toml);
        TestKit.run("io: copy and recursive delete", CoreTest::io);
    }

    static void toml() throws IOException {
        File f = Files.createTempFile("shd", ".toml").toFile();
        Files.write(f.toPath(), List.of(
                "# format: 2",
                "# user language (Xbox locale id)",
                "user_language = 1   # English",
                "draw_resolution_percent = 100",
                "present_effect = \"bilinear\""), StandardCharsets.UTF_8);
        try {
            TomlEditor t = new TomlEditor(f);
            TestKit.checkEquals("1", t.get("user_language"), "get strips comment and spaces");
            TestKit.checkEquals("bilinear", t.get("present_effect"), "quotes stripped");
            TestKit.check(t.get("missing") == null, "missing key -> null");
            TestKit.check(TomlEditor.fileContains(f, "# format: 2"), "format marker found");
            TestKit.check(!TomlEditor.fileContains(f, "# format: 3"), "unknown marker not found");

            t.set("user_language", "2");
            TestKit.checkEquals("2", t.get("user_language"), "value replaced");
            List<String> lines = Files.readAllLines(f.toPath(), StandardCharsets.UTF_8);
            TestKit.check(lines.get(0).equals("# format: 2") && lines.get(1).startsWith("# user language"),
                    "comments preserved: " + lines);
            TestKit.check(lines.size() == 5, "no duplicate key after set: " + lines);
            TestKit.check(lines.get(2).equals("user_language = 2"), "the key line itself: " + lines.get(2));

            t.set("souls_drs_steps", "50,70,90,100");
            TestKit.checkEquals("50,70,90,100", t.get("souls_drs_steps"), "new key appended");
            TestKit.checkEquals(100, TomlEditor.getInt(f, "draw_resolution_percent", 0), "getInt");
            TestKit.checkEquals(7, TomlEditor.getInt(f, "nope", 7), "getInt default");
            TomlEditor.setInt(f, "target_fps", 30);
            TestKit.checkEquals(30, TomlEditor.getInt(f, "target_fps", 0), "setInt/getInt round trip");
            TomlEditor.setBool(f, "fps_overlay", true);
            TestKit.check(TomlEditor.getBool(f, "fps_overlay", false), "setBool/getBool round trip");
        } finally {
            //noinspection ResultOfMethodCallIgnored
            f.delete();
        }
    }

    static void io() throws IOException {
        File dir = Files.createTempDirectory("io-test").toFile();
        File sub = new File(dir, "a/b");
        TestKit.check(sub.mkdirs(), "mkdirs");
        File src = new File(dir, "src.bin");
        Files.write(src.toPath(), new byte[100_000]);
        File dst = new File(sub, "dst.bin");
        Io.copy(src, dst);
        TestKit.checkEquals(100_000L, dst.length(), "copied size");
        TestKit.checkEquals(100_000, Io.readAll(dst).length, "readAll");
        Io.writeAll(dst, new byte[] {1, 2, 3});
        TestKit.checkEquals(3, Io.readStream(Files.newInputStream(dst.toPath()), 1 << 20).length, "readStream");
        Io.deleteRecursively(dir);
        TestKit.check(!dir.exists(), "tree deleted");
        Io.deleteRecursively(new File(dir, "never-existed"));   // must not throw
    }
}
