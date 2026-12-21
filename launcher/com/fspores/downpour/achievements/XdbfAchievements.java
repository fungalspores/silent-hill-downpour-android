package com.fspores.downpour.achievements;

import java.io.File;
import java.io.FileInputStream;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import com.fspores.downpour.*;
import com.fspores.downpour.achievements.*;

/**
 * Pure-Java reader of the Xbox 360 XDBF (achievements, string tables, images)
 * embedded into default.xex. Mirrors rex::util::XdbfWrapper (big-endian).
 * No Android dependencies — testable on a desktop JVM: java ...XdbfAchievements default.xex
 */
public final class XdbfAchievements {

    public static final class Achievement {
        public int id;
        public int labelId, descriptionId, unachievedId;
        public long imageId;
        public int gamerscore;
        public long flags;
        public String label = "", description = "", unachievedDescription = "";
        public boolean unlocked;
        public long unlockTime;  // FILETIME (100 ns since 1601), 0 if locked
    }

    public static final class Parsed {
        public String title = "";
        public List<Achievement> achievements = new ArrayList<>();
        public Map<Long, byte[]> images = new HashMap<>();     // image id -> bytes
        public byte[] titleIcon;                                // XDBF id 0x8000
        public List<Integer> languages = new ArrayList<>();      // string-table language ids present
    }

    private final byte[] data;
    private final int xdbf;          // XDBF start in the file
    private final int entryCount, entryUsed, freeCount;
    private final int contentOffset;

    private XdbfAchievements(byte[] data, int xdbf) throws IOException {
        this.data = data;
        this.xdbf = xdbf;
        if (u32(xdbf) != 0x58444246) throw new IOException("not XDBF");  // 'XDBF'
        long version = u32(xdbf + 4);
        // real files carry 0x00010000 (major<<16); the SDK only checks the magic
        if (version == 0 || (version >> 16) > 0x100) throw new IOException("XDBF version " + version);
        entryCount = u32(xdbf + 8);
        entryUsed = u32(xdbf + 12);
        freeCount = u32(xdbf + 16);
        if (entryCount <= 0 || entryCount > 100000 || entryCount < entryUsed) throw new IOException("bad entry count " + entryCount);
        contentOffset = xdbf + 24 + 18 * entryCount + 8 * freeCount;
        if (contentOffset <= 0 || contentOffset > data.length) throw new IOException("bad content offset");
    }

    /** Locate the XDBF inside an XEX2 file by scanning for the magic and validating the header. */
    public static Parsed parse(File xex, int language) throws IOException {
        byte[] all = new byte[(int) xex.length()];
        try (FileInputStream in = new FileInputStream(xex)) {
            int r = in.read(all);
            if (r != all.length) throw new IOException("short read of " + xex);
        }
        return parse(all, language);
    }

    public static Parsed parse(byte[] xex, int language) throws IOException {
        IOException last = null;
        for (int i = 0; i <= xex.length - 24; i++) {
            if (xex[i] == 'X' && xex[i + 1] == 'D' && xex[i + 2] == 'B' && xex[i + 3] == 'F') {
                try {
                    XdbfAchievements x = new XdbfAchievements(xex, i);
                    return x.read(language);
                } catch (IOException e) {
                    last = e;
                }
            }
        }
        throw last != null ? last : new IOException("XDBF not found");
    }

    private Parsed read(int language) throws IOException {
        Parsed out = new Parsed();
        // index entries
        List<long[]> entries = new ArrayList<>();  // {section, id, offset, size}
        for (int i = 0; i < entryUsed && i < entryCount; i++) {
            int p = xdbf + 24 + i * 18;
            long section = u16(p);
            long id = u64(p + 2);
            long off = u32(p + 10);
            long size = u32(p + 14);
            if (contentOffset + off + size > data.length) continue;
            entries.add(new long[]{section, id, off, size});
            if (section == 3) out.languages.add((int) id);
        }
        // string tables per language
        Map<Integer, Map<Integer, String>> tables = new HashMap<>();
        for (long[] e : entries) {
            if (e[0] != 3) continue;
            tables.put((int) e[1], readStringTable((int) (contentOffset + e[2]), (int) e[3]));
        }
        // choose language: requested if present, else English (1), else any
        int lang = language;
        if (!tables.containsKey(lang)) lang = tables.containsKey(1) ? 1 : (out.languages.isEmpty() ? 1 : out.languages.get(0));
        Map<Integer, String> st = tables.getOrDefault(lang, new HashMap<>());
        out.title = safe(st.get(0x8000));
        // achievements table: metadata id 'XACH'
        for (long[] e : entries) {
            if (e[0] == 1 && e[1] == 0x58414348L) {
                int p = (int) (contentOffset + e[2]);
                if (u32(p) != 0x58414348) continue;   // 'XACH'
                int count = u16(p + 12);
                int q = p + 14;
                for (int i = 0; i < count && q + 36 <= p + e[3]; i++, q += 36) {
                    Achievement a = new Achievement();
                    a.id = u16(q);
                    a.labelId = u16(q + 2);
                    a.descriptionId = u16(q + 4);
                    a.unachievedId = u16(q + 6);
                    a.imageId = u32(q + 8) & 0xFFFFFFFFL;
                    a.gamerscore = u16(q + 12);
                    a.flags = u32(q + 16) & 0xFFFFFFFFL;
                    a.label = safe(st.get(a.labelId));
                    a.description = safe(st.get(a.descriptionId));
                    a.unachievedDescription = safe(st.get(a.unachievedId));
                    out.achievements.add(a);
                }
            }
        }
        // images
        for (long[] e : entries) {
            if (e[0] != 2) continue;
            int from = (int) (contentOffset + e[2]);
            int len = (int) e[3];
            byte[] img = new byte[len];
            System.arraycopy(data, from, img, 0, len);
            if (e[1] == 0x8000L) out.titleIcon = img; else out.images.put(e[1], img);
        }
        return out;
    }

    private Map<Integer, String> readStringTable(int p, int size) throws IOException {
        Map<Integer, String> out = new HashMap<>();
        if (u32(p) != 0x58535452) return out;   // 'XSTR'
        int count = u16(p + 12);
        int q = p + 14;
        for (int i = 0; i < count && q + 4 <= p + size; i++) {
            int id = u16(q);
            int len = u16(q + 2);
            q += 4;
            if (q + len > p + size) break;
            out.put(id, new String(data, q, len, StandardCharsets.UTF_8));
            q += len;
        }
        return out;
    }

    private static String safe(String s) {
        if (s == null) return "";
        int z = s.indexOf('\0');
        return (z >= 0 ? s.substring(0, z) : s).trim();
    }

    private int u16(int p) { return ((data[p] & 0xFF) << 8) | (data[p + 1] & 0xFF); }
    private int u32(int p) {
        return ((data[p] & 0xFF) << 24) | ((data[p + 1] & 0xFF) << 16) | ((data[p + 2] & 0xFF) << 8) | (data[p + 3] & 0xFF);
    }
    private long u64(int p) { return ((long) u32(p) << 32) | (u32(p + 4) & 0xFFFFFFFFL); }

    /** Apply unlock state from the runtime's TOML: [unlocked.<id>] filetime = N  or  unlocked = [ids]. */
    public static void applyUnlocks(Parsed p, File toml) {
        if (toml == null || !toml.isFile()) return;
        try {
            String text = new String(readAll(toml), StandardCharsets.UTF_8);
            java.util.regex.Matcher m = java.util.regex.Pattern.compile(
                    "\\[unlocked\\.(\\d+)\\]").matcher(text);
            while (m.find()) {
                int id = Integer.parseInt(m.group(1));
                long ft = 0;
                java.util.regex.Matcher f = java.util.regex.Pattern.compile("filetime\\s*=\\s*(\\d+)").matcher(text.substring(m.end()));
                if (f.find() && f.start() < 80) ft = Long.parseLong(f.group(1));
                for (Achievement a : p.achievements) if (a.id == id) { a.unlocked = true; a.unlockTime = ft; }
            }
            java.util.regex.Matcher arr = java.util.regex.Pattern.compile(
                    "unlocked\\s*=\\s*\\[([^\\]]*)\\]").matcher(text);
            while (arr.find()) {
                for (String tok : arr.group(1).split("[,\\s]+")) {
                    if (tok.isEmpty()) continue;
                    try {
                        int id = Integer.parseInt(tok.trim());
                        for (Achievement a : p.achievements) if (a.id == id) a.unlocked = true;
                    } catch (NumberFormatException ignored) { }
                }
            }
        } catch (Exception ignored) { }
    }

    static byte[] readAll(File f) throws IOException {
        byte[] all = new byte[(int) f.length()];
        try (FileInputStream in = new FileInputStream(f)) {
            int r = in.read(all);
            if (r <= 0) return new byte[0];
            if (r != all.length) {
                byte[] out = new byte[r];
                System.arraycopy(all, 0, out, 0, r);
                return out;
            }
        }
        return all;
    }

    /** Desktop test: java com.fspores.downpour.XdbfAchievements default.xex [lang]. */
    public static void main(String[] args) throws Exception {
        Parsed p = parse(new File(args[0]), args.length > 1 ? Integer.parseInt(args[1]) : 1);
        System.out.println("title: " + p.title);
        System.out.println("languages: " + p.languages);
        System.out.println("achievements: " + p.achievements.size() + ", images: " + p.images.size()
                + ", icon: " + (p.titleIcon != null ? p.titleIcon.length : 0) + " bytes");
        int gs = 0;
        for (Achievement a : p.achievements) {
            gs += a.gamerscore;
            if (a.id < 3) System.out.println("  [" + a.id + "] " + a.gamerscore + "G " + a.label + " | " + a.description);
        }
        System.out.println("total gamerscore: " + gs);
    }
}
