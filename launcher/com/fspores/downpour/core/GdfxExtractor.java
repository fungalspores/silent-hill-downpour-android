package com.fspores.downpour.core;

import java.io.EOFException;
import java.io.File;
import java.io.IOException;
import java.io.RandomAccessFile;
import com.fspores.downpour.*;
import com.fspores.downpour.core.*;

/**
 * XDVDFS (GDFX) extractor for Xbox 360 ISO images.
 * Directory entries: 14-byte header (left u16, right u16, sector u32, size u32,
 * attrs u8, namelen u8 [0x80 = UTF-16LE]), name follows. left/right are WORD
 * offsets relative to the START OF THE CURRENT DIRECTORY'S TREE (not the root).
 * Verified against Silent Hill: Downpour ISO.
 */
public final class GdfxExtractor {

    public interface Progress {
        void onFile(String path, long done, long total);
    }

    private static final int SECTOR = 2048;
    private final java.util.HashSet<Long> visited = new java.util.HashSet<>();

    /** 0 and 0xFFFF both mean "no child" in XDVDFS trees of this image. */
    private static boolean hasPtr(int v) { return v != 0 && v != 0xFFFF; }
    private static final int MAX_DEPTH = 64;

    private final RandomAccessFile iso;
    private final long isoLength;
    private final long rootTree;

    public static void validate(RandomAccessFile iso) throws IOException {
        byte[] magic = new byte[20];
        iso.seek(32L * SECTOR);
        iso.readFully(magic);
        String m = new String(magic, "ASCII");
        if (!m.equals("MICROSOFT*XBOX*MEDIA")) {
            throw new IOException("Это не X360 ISO (GDFX): " + m.trim());
        }
    }

    public GdfxExtractor(RandomAccessFile iso) throws IOException {
        this.iso = iso;
        this.isoLength = iso.length();
        validate(iso);
        byte[] vd = new byte[SECTOR];
        iso.seek(32L * SECTOR);
        iso.readFully(vd);
        long rootSector = u32(vd, 0x14);
        long rootSize = u32(vd, 0x18);
        this.rootTree = rootSector * SECTOR;
        if (rootSector <= 32 || rootSize <= 0 || rootSize > 1 << 22 || rootTree >= isoLength) {
            throw new IOException("Повреждённый корневой каталог ISO");
        }
    }

    public static void extractAll(RandomAccessFile iso, File outDir, Progress cb) throws IOException {
        if (!outDir.isDirectory() && !outDir.mkdirs()) {
            throw new IOException("не удалось создать " + outDir);
        }
        GdfxExtractor ex = new GdfxExtractor(iso);
        long total = ex.countTree(ex.rootTree, ex.rootTree, 0);
        ex.visited.clear();
        Log.i("Gdfx", "files in ISO: " + total);
        long[] done = {0};
        ex.walkExtract(ex.rootTree, ex.rootTree, "", outDir, cb, total, done, 0);
    }

    // ---- internals ----

    private static long u32(byte[] b, int off) {
        return (b[off] & 0xFFL) | (b[off + 1] & 0xFFL) << 8
                | (b[off + 2] & 0xFFL) << 16 | (b[off + 3] & 0xFFL) << 24;
    }

    private static final class Entry {
        int left, right;
        long sector, size;
        boolean dir;
        String name;
    }

    private void check(long off) throws IOException {
        if (off < 0 || off >= isoLength) {
            throw new IOException("повреждённое дерево каталогов (offset " + off + ")");
        }
    }

    private Entry readEntry(long off) throws IOException {
        check(off);
        byte[] hdr = new byte[14];
        iso.seek(off);
        try {
            iso.readFully(hdr);
        } catch (EOFException e) {
            return null;
        }
        Entry e = new Entry();
        e.left = (hdr[0] & 0xFF) | (hdr[1] & 0xFF) << 8;
        e.right = (hdr[2] & 0xFF) | (hdr[3] & 0xFF) << 8;
        e.sector = u32(hdr, 4);
        e.size = u32(hdr, 8);
        e.dir = (hdr[12] & 0x10) != 0;
        int nl = hdr[13] & 0xFF;
        boolean utf16 = (nl & 0x80) != 0;
        int n = nl & 0x7F;
        if (n == 0) return e;
        byte[] raw = new byte[n];
        iso.readFully(raw);
        e.name = utf16 ? new String(raw, "UTF-16LE") : new String(raw, "ASCII");
        return e;
    }

    private long countTree(long off, long base, int depth) throws IOException {
        if (depth > MAX_DEPTH || !visited.add(off)) return 0;
        Entry e = readEntry(off);
        if (e == null || e.name == null || e.name.isEmpty()) return 0;
        long sum = 0;
        if (e.dir) {
            sum += countTree(e.sector * SECTOR, e.sector * SECTOR, depth + 1);
        } else {
            sum += 1;
        }
        if (hasPtr(e.left)) sum += countTree(base + (long) e.left * 4, base, depth + 1);
        if (hasPtr(e.right)) sum += countTree(base + (long) e.right * 4, base, depth + 1);
        return sum;
    }

    private void walkExtract(long off, long base, String prefix, File outDir, Progress cb,
                             long total, long[] done, int depth) throws IOException {
        if (depth > MAX_DEPTH || !visited.add(off)) return;
        Entry e = readEntry(off);
        if (e == null || e.name == null || e.name.isEmpty()) return;
        String safe = e.name.replaceAll("[/\\\\:*?\"<>|\\x00-\\x1f]", "_").trim();
        if (safe.isEmpty()) safe = "_";
        if (e.dir) {
            File sub = new File(outDir, prefix + safe);
            if (!sub.isDirectory() && !sub.mkdirs()) {
                throw new IOException("не удалось создать " + sub);
            }
            walkExtract(e.sector * SECTOR, e.sector * SECTOR, prefix + safe + "/", outDir, cb, total, done, depth + 1);
        } else {
            copyFile(e.sector, e.size, new File(outDir, prefix + safe));
            done[0]++;
            if (cb != null) cb.onFile(prefix + safe, done[0], total);
        }
        if (hasPtr(e.left)) walkExtract(base + (long) e.left * 4, base, prefix, outDir, cb, total, done, depth);
        if (hasPtr(e.right)) walkExtract(base + (long) e.right * 4, base, prefix, outDir, cb, total, done, depth);
    }

    private void copyFile(long sector, long size, File dst) throws IOException {
        File parent = dst.getParentFile();
        if (parent != null && !parent.isDirectory() && !parent.mkdirs()) {
            throw new IOException("не удалось создать " + parent);
        }
        long start = sector * SECTOR;
        if (start + size > isoLength) {
            throw new IOException("файл " + dst.getName() + " выходит за пределы ISO");
        }
        try (java.io.FileOutputStream fos = new java.io.FileOutputStream(dst)) {
            byte[] buf = new byte[256 * 1024];
            long remaining = size;
            iso.seek(start);
            while (remaining > 0) {
                int chunk = (int) Math.min(buf.length, remaining);
                int r = iso.read(buf, 0, chunk);
                if (r <= 0) throw new EOFException("обрыв ISO в " + dst.getName());
                fos.write(buf, 0, r);
                remaining -= r;
            }
        }
    }
}
