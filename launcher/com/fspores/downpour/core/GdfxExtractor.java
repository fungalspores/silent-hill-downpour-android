package com.fspores.downpour.core;

import java.io.EOFException;
import java.io.File;
import java.io.IOException;
import java.io.RandomAccessFile;
import com.fspores.downpour.*;
import com.fspores.downpour.core.*;
import com.fspores.downpour.core.NotAnIsoException.Reason;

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
    private static final String MARKER = "MICROSOFT*XBOX*MEDIA";
    /** A proper image carries the marker at sector 32; shifted/rebuilt ones get scanned up to this many bytes. */
    private static final long SCAN_LIMIT = 512L << 20;
    private final java.util.HashSet<Long> visited = new java.util.HashSet<>();

    /** 0 and 0xFFFF both mean "no child" in XDVDFS trees of this image. */
    private static boolean hasPtr(int v) { return v != 0 && v != 0xFFFF; }
    private static final int MAX_DEPTH = 64;

    private final RandomAccessFile iso;
    private final long isoLength;
    private final long rootTree;
    /**
     * Offset of sector 0 of the XDVDFS image inside the file. 0 for a plain .iso; an image embedded in
     * another container (rebuilt / padded dumps) starts later, and every sector number in the image
     * is relative to that point.
     */
    private final long volumeOffset;

    /**
     * Locates the XDVDFS volume descriptor (sector 32) and returns the offset of sector 0 of the image.
     * A proper dump has the marker at 0x10000; otherwise the beginning of the file is scanned by
     * sector. Throws {@link NotAnIsoException} with the detected format when the file is not a disc image.
     */
    public static long validate(RandomAccessFile iso) throws IOException {
        return findVolume(iso);
    }

    /** @return offset of sector 0 of the image (the marker is at {@code result + 32 * SECTOR}). */
    private static long findVolume(RandomAccessFile iso) throws IOException {
        long len = iso.length();
        byte[] magic = new byte[MARKER.length()];
        iso.seek(32L * SECTOR);
        if (iso.read(magic) == magic.length && MARKER.equals(new String(magic, "ASCII"))) {
            return 0;
        }
        // Shifted / rebuilt volume: scan the beginning of the file by sector for the marker.
        byte[] buf = new byte[SECTOR];
        long limit = Math.min(len, SCAN_LIMIT);
        for (long off = 0; off + SECTOR <= limit; off += SECTOR) {
            iso.seek(off);
            if (iso.read(buf) != SECTOR) break;
            int i = 0;
            while (i + MARKER.length() <= SECTOR) {
                int j = 0;
                while (j < MARKER.length() && buf[i + j] == (byte) MARKER.charAt(j)) j++;
                if (j == MARKER.length()) return off + i - 32L * SECTOR;   // sector 32 is here
                i++;
            }
        }
        // Not a (readable) XDVDFS image — tell the user what it is instead.
        Reason r = detectFormat(iso, len);
        Log.i("Gdfx", "rejected: size=" + len + " reason=" + r
                + " head=" + hex(iso, 0, 32) + " @0x10000=" + hex(iso, 32L * SECTOR, 32)
                + " @16=" + hex(iso, 16L * SECTOR, 8) + " @256=" + hex(iso, 256L * SECTOR, 8));
        throw new NotAnIsoException(r == null ? Reason.UNKNOWN : r,
                "XDVDFS marker not found in the first " + (SCAN_LIMIT >> 20) + " MB (" + len + " bytes)");
    }

    /** Hex dump of {@code n} bytes at {@code off} (never throws; "?" when out of range). */
    private static String hex(RandomAccessFile f, long off, int n) {
        try {
            if (off + n > f.length()) return "?";
            byte[] b = new byte[n];
            f.seek(off);
            if (f.read(b) != n) return "?";
            StringBuilder sb = new StringBuilder(n * 2);
            for (byte x : b) sb.append(String.format("%02x", x & 0xFF));
            return sb.toString();
        } catch (IOException e) {
            return "?";
        }
    }

    /** Best-effort identification of what the user actually picked, for a helpful message. */
    private static Reason detectFormat(RandomAccessFile iso, long len) throws IOException {
        if (len < 1L << 20) return Reason.EMPTY_OR_TRUNCATED;
        byte[] head = new byte[0x40];
        iso.seek(0);
        int n = iso.read(head);
        if (n < 8) return Reason.EMPTY_OR_TRUNCATED;
        String m4 = new String(head, 0, 4, "ASCII");
        if (m4.startsWith("CON") || m4.startsWith("LIVE") || m4.startsWith("PIRS")) return Reason.GOD_CONTAINER;
        if (m4.startsWith("Rar!") || (head[0] == 'P' && head[1] == 'K')
                || (head[0] == '7' && head[1] == 'z') || m4.startsWith("NSIS")) return Reason.ARCHIVE;
        // A plain dump starts with the XSF security sector; a GOD-style raw rip (000D0000 etc.) has no
        // marker at 0x10000 but carries its title id + a block table in the first sectors — we don't
        // support it directly, so classify by "data present at the start, no XDVDFS marker".
        boolean zeros = true;
        for (int i = 0; i < n; i++) if (head[i] != 0) { zeros = false; break; }
        if (zeros) {
            // Real UDF: anchor volume descriptor pointer at sector 256 (NSR02/NSR03 at 16 or 274).
            // UDF: a "NSR02"/"NSR03" volume recognition sequence sits at byte 1 of the descriptor
            // (sector 16, and the anchor at 256). Xbox dumps carry a CD001 stub at 16 but never NSR.
            byte[] d = new byte[8];
            for (long off : new long[]{16L * SECTOR, 256L * SECTOR, 274L * SECTOR}) {
                if (off + d.length > len) continue;
                iso.seek(off);
                if (iso.read(d) == d.length) {
                    String s = new String(d, "ASCII");
                    if (s.contains("NSR02") || s.contains("NSR03")) return Reason.UDF_DISC;
                }
            }
            // All zeros at the start, no UDF, no XDVDFS marker -> a bad/incomplete dump.
            return Reason.EMPTY_OR_TRUNCATED;
        }
        return null;
    }

    public GdfxExtractor(RandomAccessFile iso) throws IOException {
        this.iso = iso;
        this.isoLength = iso.length();
        this.volumeOffset = validate(iso);
        byte[] vd = new byte[SECTOR];
        iso.seek(volumeOffset + 32L * SECTOR);
        iso.readFully(vd);
        long rootSector = u32(vd, 0x14);
        long rootSize = u32(vd, 0x18);
        this.rootTree = rootSector * SECTOR;          // sector numbers are relative to sector 0 of the image
        Log.i("Gdfx", "volume ok: image offset=" + volumeOffset + " root sector=" + rootSector
                + " root size=" + rootSize + " iso length=" + isoLength);
        if (rootSector <= 32 || rootSize <= 0 || rootSize > 1 << 22 || volumeOffset + rootTree + rootSize >= isoLength) {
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
        if (off < 0 || volumeOffset + off + 14 > isoLength) {
            throw new IOException("повреждённое дерево каталогов (offset " + off + ")");
        }
    }

    private Entry readEntry(long off) throws IOException {
        check(off);
        byte[] hdr = new byte[14];
        iso.seek(volumeOffset + off);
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

    private long countTree(long off, long treeBase, int depth) throws IOException {
        if (depth > MAX_DEPTH || !visited.add(off)) return 0;
        Entry e = readEntry(off);
        if (e == null || e.name == null || e.name.isEmpty()) return 0;
        long sum = 0;
        if (e.dir) {
            sum += countTree(e.sector * SECTOR, e.sector * SECTOR, depth + 1);
        } else {
            sum += 1;
        }
        if (hasPtr(e.left)) sum += countTree(treeBase + (long) e.left * 4, treeBase, depth + 1);
        if (hasPtr(e.right)) sum += countTree(treeBase + (long) e.right * 4, treeBase, depth + 1);
        return sum;
    }

    private void walkExtract(long off, long treeBase, String prefix, File outDir, Progress cb,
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
        if (hasPtr(e.left)) walkExtract(treeBase + (long) e.left * 4, treeBase, prefix, outDir, cb, total, done, depth);
        if (hasPtr(e.right)) walkExtract(treeBase + (long) e.right * 4, treeBase, prefix, outDir, cb, total, done, depth);
    }

    private void copyFile(long sector, long size, File dst) throws IOException {
        File parent = dst.getParentFile();
        if (parent != null && !parent.isDirectory() && !parent.mkdirs()) {
            throw new IOException("не удалось создать " + parent);
        }
        long start = volumeOffset + sector * SECTOR;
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
