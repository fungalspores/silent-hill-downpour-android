package com.fspores.downpour.tests;

import com.fspores.downpour.core.GdfxExtractor;

import java.io.File;
import java.io.IOException;
import java.io.RandomAccessFile;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.util.ArrayList;
import java.util.List;

/**
 * GdfxExtractor against a synthetic XDVDFS image built exactly as the extractor documents the
 * format (and as it was verified against the real Downpour ISO): 14-byte entry header, left/right
 * as WORD offsets from the start of the current directory's tree, 0x0000 and 0xFFFF both meaning
 * "no child", 0x80 in the name length meaning UTF-16LE.
 */
public final class GdfxExtractorTest {

    private static final int SECTOR = 2048;

    private static final class Entry {
        final String name;
        final boolean dir;
        final long sector;
        final long size;
        int left = -1, right = -1;      // word offsets, -1 = none (encoded as 0 / 0xFFFF)
        Entry(String name, boolean dir, long sector, long size) {
            this.name = name;
            this.dir = dir;
            this.sector = sector;
            this.size = size;
        }
    }

    public static void main(String[] args) throws Exception {
        tests();
        System.exit(TestKit.exit());
    }

    static void tests() throws Exception {
        TestKit.run("gdfx: tree with both no-child encodings and a nested directory", GdfxExtractorTest::extract);
    }

    static void extract() throws Exception {
        File iso = Files.createTempFile("synthetic", ".iso").toFile();
        File out = Files.createTempDirectory("gdfx-out").toFile();
        try {
            byte[] image = new byte[300 * SECTOR];
            // volume descriptor (sector 32)
            System.arraycopy("MICROSOFT*XBOX*MEDIA".getBytes(StandardCharsets.US_ASCII), 0, image, 32 * SECTOR, 20);
            u32(image, 32 * SECTOR + 0x14, 100);          // root tree sector

            // root tree: "b.txt" is the BST root, left -> "default.xex" (right pointer 0xFFFF), right -> "SHGame"
            Entry b = new Entry("b.txt", false, 201, 3);
            Entry xex = new Entry("default.xex", false, 200, 11);
            Entry shgame = new Entry("SHGame", true, 101, 0);
            b.left = 1;
            b.right = 2;
            u32(image, 32 * SECTOR + 0x18, writeTree(image, 100, List.of(b, xex, shgame)));   // root size

            // SHGame/CookedXenon/Loc_General-eng_SF.xxx (both 0 and 0xFFFF for "no child")
            writeTree(image, 101, List.of(new Entry("CookedXenon", true, 102, 0)));
            Entry loc = new Entry("Loc_General-eng_SF.xxx", false, 203, 5);
            loc.right = -1;
            writeTree(image, 102, List.of(loc));

            put(image, 200, "hello xex!!");
            put(image, 201, "abc");
            put(image, 203, "12345");
            Files.write(iso.toPath(), image);

            List<String> seen = new ArrayList<>();
            long[] total = {-1};
            try (RandomAccessFile raf = new RandomAccessFile(iso, "r")) {
                GdfxExtractor.validate(raf);
                GdfxExtractor.extractAll(raf, out, (path, done, t) -> {
                    seen.add(path);
                    total[0] = t;
                });
            }
            TestKit.checkEquals(3L, total[0], "file count reported");
            TestKit.checkEquals("hello xex!!", read(new File(out, "default.xex")), "default.xex content");
            TestKit.checkEquals("abc", read(new File(out, "b.txt")), "b.txt content");
            TestKit.checkEquals("12345", read(new File(out, "SHGame/CookedXenon/Loc_General-eng_SF.xxx")),
                    "nested file content");
            TestKit.check(seen.size() == 3, "progress callback per file: " + seen);

            // a non-GDFX image must be rejected by validate()
            byte[] bad = new byte[64 * SECTOR];
            Files.write(iso.toPath(), bad);
            try (RandomAccessFile raf = new RandomAccessFile(iso, "r")) {
                GdfxExtractor.validate(raf);
                throw new AssertionError("validate accepted a non-XDVDFS image");
            } catch (IOException expected) {
                TestKit.check(expected.getMessage().contains("GDFX"), "rejection message: " + expected.getMessage());
            }
        } finally {
            //noinspection ResultOfMethodCallIgnored
            iso.delete();
            com.fspores.downpour.core.Io.deleteRecursively(out);
        }
    }

    /** Writes the directory tree at {@code sector}; entries are linked by word offsets. Returns the tree size. */
    private static int writeTree(byte[] image, int sector, List<Entry> entries) throws IOException {
        int base = sector * SECTOR;
        int[] offsets = new int[entries.size()];
        int off = 0;
        for (int i = 0; i < entries.size(); i++) {
            offsets[i] = off;
            off += 14 + entries.get(i).name.getBytes(StandardCharsets.UTF_16LE).length;
            off = (off + 3) & ~3;                    // entries are 4-byte aligned (word offsets)
        }
        for (int i = 0; i < entries.size(); i++) {
            Entry e = entries.get(i);
            int p = base + offsets[i];
            byte[] name = e.name.getBytes(StandardCharsets.UTF_16LE);
            u16(image, p, e.left < 0 ? 0 : offsets[e.left] / 4);
            u16(image, p + 2, e.right < 0 ? 0xFFFF : offsets[e.right] / 4);
            u32(image, p + 4, e.sector);
            u32(image, p + 8, e.size);
            image[p + 12] = (byte) (e.dir ? 0x10 : 0x20);
            image[p + 13] = (byte) (0x80 | name.length);
            System.arraycopy(name, 0, image, p + 14, name.length);
        }
        return off;
    }

    private static void put(byte[] image, int sector, String ascii) {
        System.arraycopy(ascii.getBytes(StandardCharsets.US_ASCII), 0, image, sector * SECTOR, ascii.length());
    }

    private static void u16(byte[] b, int off, int v) {
        b[off] = (byte) v;
        b[off + 1] = (byte) (v >> 8);
    }

    private static void u32(byte[] b, int off, long v) {
        b[off] = (byte) v;
        b[off + 1] = (byte) (v >> 8);
        b[off + 2] = (byte) (v >> 16);
        b[off + 3] = (byte) (v >> 24);
    }

    private static String read(File f) throws IOException {
        return new String(Files.readAllBytes(f.toPath()), StandardCharsets.US_ASCII);
    }
}
