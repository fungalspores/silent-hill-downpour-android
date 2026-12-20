package com.fspores.downpour;

import android.content.Context;
import android.content.SharedPreferences;
import android.os.StatFs;
import java.io.File;
import java.io.IOException;
import java.util.ArrayList;
import java.util.List;

/**
 * Where the extracted game lives: internal storage by default, or the
 * app-specific folder on a removable card (no permissions needed — the native
 * runtime opens the files by their real paths with the app's own uid).
 */
public final class GameLocation {

    private static final String PREFS = "shd_settings";
    private static final String KEY = "game_dir";

    public static final class Volume {
        public final File gamesDir;     // <volume app files>/games
        public final String label;      // "Internal storage" / "SD card"
        public final long freeBytes;
        public final boolean removable;
        Volume(File gamesDir, String label, long freeBytes, boolean removable) {
            this.gamesDir = gamesDir; this.label = label; this.freeBytes = freeBytes; this.removable = removable;
        }
    }

    /** Chosen (or default) game directory: <games>/downpour-game. */
    public static File gameDir(Context ctx) {
        String p = ctx.getSharedPreferences(PREFS, Context.MODE_PRIVATE).getString(KEY, "");
        return p.isEmpty()
                ? new File(ctx.getExternalFilesDir(null), "games/downpour-game")
                : new File(p);
    }

    public static void setGameDir(Context ctx, File dir) {
        ctx.getSharedPreferences(PREFS, Context.MODE_PRIVATE).edit()
                .putString(KEY, dir.getAbsolutePath()).apply();
    }

    public static void reset(Context ctx) {
        ctx.getSharedPreferences(PREFS, Context.MODE_PRIVATE).edit().remove(KEY).apply();
    }

    /** Internal storage first, then every mounted removable volume (SD card). */
    public static List<Volume> volumes(Context ctx) {
        List<Volume> out = new ArrayList<>();
        File[] dirs = ctx.getExternalFilesDirs(null);
        if (dirs == null) return out;
        for (int i = 0; i < dirs.length; i++) {
            File d = dirs[i];
            if (d == null) continue;
            File games = new File(d, "games");
            long free = 0;
            try {
                if (!games.isDirectory()) games.mkdirs();
                StatFs st = new StatFs(games.getAbsolutePath());
                free = st.getAvailableBytes();
            } catch (Exception ignored) { }
            out.add(new Volume(games, i == 0 ? "internal" : "sdcard", free, i > 0));
        }
        return out;
    }

    /** Move the extracted game between volumes (copy tree + delete source). */
    public static long moveTree(File src, File dst, java.util.function.LongConsumer progress) throws IOException {
        long total = countFiles(src);
        long[] done = {0};
        copyTree(src, dst, done, progress);
        deleteRecursively(src);
        return total;
    }

    private static long countFiles(File f) {
        File[] ch = f.listFiles();
        long n = 0;
        if (ch != null) for (File c : ch) n += c.isDirectory() ? countFiles(c) : 1;
        return n;
    }

    private static void copyTree(File src, File dst, long[] done, java.util.function.LongConsumer progress) throws IOException {
        if (src.isDirectory()) {
            if (!dst.isDirectory() && !dst.mkdirs()) throw new IOException("mkdir failed: " + dst);
            File[] ch = src.listFiles();
            if (ch == null) throw new IOException("listFiles failed: " + src);
            for (File c : ch) copyTree(c, new File(dst, c.getName()), done, progress);
        } else {
            DriverRepository.copy(src, dst);
            done[0]++;
            if (progress != null) progress.accept(done[0]);
        }
    }

    /** Depth-first search for a file name (case-insensitive) under dir, up to depth 4. */
    public static File findFile(File dir, String name, int depth) {
        if (dir == null || depth > 4) return null;
        File[] ch = dir.listFiles();
        if (ch == null) return null;
        for (File f : ch) if (f.isFile() && f.getName().equalsIgnoreCase(name)) return f;
        for (File f : ch) if (f.isDirectory()) {
            File r = findFile(f, name, depth + 1);
            if (r != null) return r;
        }
        return null;
    }

    static void deleteRecursively(File f) {
        File[] ch = f.listFiles();
        if (ch != null) for (File c : ch) deleteRecursively(c);
        //noinspection ResultOfMethodCallIgnored
        f.delete();
    }
}
