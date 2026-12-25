package com.fspores.downpour.core;

import android.content.Context;
import android.net.Uri;

import com.fspores.downpour.R;

import java.io.File;
import java.io.FileOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.io.RandomAccessFile;

/**
 * The installed game: where it lives, whether it is complete, the bundled runtime config, and
 * the ISO import (copy → GDFX validate → extract). No UI here — callers get progress text
 * through {@link Progress} and show it however they like.
 */
public final class GameData {
    /** Marker line in shd.toml; when it changes the bundled file is deployed again. */
    static final String CONFIG_FORMAT_MARKER = "# format: 2";

    public interface Progress {
        void update(String message);
    }

    private GameData() {}

    public static File gameDir(Context c) {
        return GameLocation.gameDir(c);
    }

    /** default.xex plus the SHGame folder: what the runtime needs to start. */
    public static boolean isReady(Context c) {
        File root = gameDir(c);
        return new File(root, "default.xex").isFile() && new File(root, "SHGame").isDirectory();
    }

    /** Cheap stubs for files the game probes (warnings only, but they were in the working build). */
    public static void prepareStubs(Context c) {
        File root = gameDir(c);
        if (!isReady(c)) return;
        try {
            File binaries = new File(root, "Binaries");
            //noinspection ResultOfMethodCallIgnored
            binaries.mkdirs();
            File epic = new File(binaries, "EpicInternal.txt");
            if (!epic.isFile() && !epic.createNewFile()) Log.e("Data", "EpicInternal.txt", null);

            File cooked = new File(root, "SHGame/CookedXenon");
            File eng = new File(cooked, "Loc_General-eng_SF.xxx");
            File jpn = new File(cooked, "Loc_General-jpn_SF.xxx");
            if (eng.isFile() && !jpn.isFile()) {
                Io.copy(eng, jpn);
                Log.i("Data", "Loc_General-jpn_SF.xxx <- eng");
            }
        } catch (Exception e) {
            Log.e("Data", "stubs", e);
        }
    }

    /** Deploy the bundled shd.toml on first run, or rewrite it when its format marker changes. */
    public static void deployConfig(Context c) {
        try {
            File dst = new File(c.getExternalFilesDir(null), "shd.toml");
            boolean rewrite = !dst.isFile() || !TomlEditor.fileContains(dst, CONFIG_FORMAT_MARKER);
            if (!rewrite) return;
            String lang = null, pct = null;
            if (dst.isFile()) {
                // keep the user's choices that still exist in the new format
                TomlEditor old = new TomlEditor(dst);
                lang = old.get("user_language");
                pct = old.get("draw_resolution_percent");
            }
            try (InputStream in = c.getAssets().open("shd.toml");
                 FileOutputStream out = new FileOutputStream(dst)) {
                Io.pipe(in, out);
            }
            TomlEditor t = new TomlEditor(dst);
            if (lang != null) t.set("user_language", lang);
            if (pct != null) t.set("draw_resolution_percent", pct);
            Log.i("Launcher", "shd.toml deployed (" + CONFIG_FORMAT_MARKER + ")");
        } catch (Exception e) {
            Log.e("Launcher", "config deploy", e);
        }
    }

    /**
     * Copies the picked ISO into app storage (SAF streams are not seekable), validates the
     * GDFX layout and extracts it into the game folder; the copy is removed in the end.
     * Runs on a worker thread; every message is localized and ready to show.
     */
    public static void importIso(Context c, Uri uri, Progress progress) throws IOException {
        File games = gameDir(c).getParentFile();
        //noinspection ResultOfMethodCallIgnored
        games.mkdirs();
        File isoCopy = new File(games, "import.iso");
        // Fail fast before copying gigabytes: a disc image is never small, and the copy needs room.
        long srcSize = -1;
        try (InputStream probe = c.getContentResolver().openInputStream(uri)) {
            if (probe != null) srcSize = probe.available();
        } catch (IOException ignored) { }
        String srcName = uri.getLastPathSegment() == null ? "" : uri.getLastPathSegment().toLowerCase(java.util.Locale.ROOT);
        Log.i("Import", "source: name=" + srcName + " size=" + srcSize + " free=" + games.getFreeSpace()
                + " display=" + c.getContentResolver().getType(uri));
        if (srcSize >= 0 && srcSize < 64L << 20) {
            throw new NotAnIsoException(
                    srcName.endsWith(".xex") ? NotAnIsoException.Reason.SINGLE_FILE
                            : NotAnIsoException.Reason.TOO_SMALL,
                    srcSize + " bytes");
        }
        if (srcSize > 0) {
            long free = games.getFreeSpace();
            if (free > 0 && free < srcSize + (256L << 20)) {
                throw new NoSpaceException(free, srcSize);
            }
        }
        try {
            long t0 = System.currentTimeMillis();
            try (InputStream in = c.getContentResolver().openInputStream(uri);
                 FileOutputStream out = new FileOutputStream(isoCopy)) {
                if (in == null) throw new IOException("openInputStream returned null for " + uri);
                byte[] buf = new byte[1024 * 1024];
                long total = 0;
                int r;
                long nextLog = 256L << 20;
                while ((r = in.read(buf)) > 0) {
                    out.write(buf, 0, r);
                    total += r;
                    if (total >= nextLog) {
                        Log.i("Import", "copying: " + (total >> 20) + " MB, free " + (games.getFreeSpace() >> 20) + " MB");
                        nextLog += 256L << 20;
                    }
                    progress.update(c.getString(R.string.import_copying, total / 1048576));
                }
                Log.i("Import", "copied " + total + " bytes in " + (System.currentTimeMillis() - t0) + " ms");
            }
            progress.update(c.getString(R.string.import_gdfx));
            try (RandomAccessFile raf = new RandomAccessFile(isoCopy, "r")) {
                long vol = GdfxExtractor.validate(raf);
                if (vol != 0) Log.i("Import", "XDVDFS image starts at offset " + vol + " (embedded/shifted)");
            }
            Log.i("Import", "GDFX valid, extracting to " + gameDir(c));
            progress.update(c.getString(R.string.import_extracting));
            final long[] last = {0};
            try (RandomAccessFile raf = new RandomAccessFile(isoCopy, "r")) {
                GdfxExtractor.extractAll(raf, gameDir(c), (path, done, total) -> {
                    long now = System.currentTimeMillis();
                    if (now - last[0] > 250) {
                        last[0] = now;
                        progress.update(c.getString(R.string.import_progress, done, total, path));
                    }
                });
            }
            Log.i("Import", "extract done");
        } finally {
            // keep only the extracted files
            //noinspection ResultOfMethodCallIgnored
            isoCopy.delete();
        }
    }
}
