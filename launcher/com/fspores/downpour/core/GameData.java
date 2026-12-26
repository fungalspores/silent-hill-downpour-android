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

    /** Size reported by the document provider through OpenableColumns.SIZE, or -1 when unknown. */
    static long documentSize(Context c, Uri uri) {
        android.database.Cursor q = null;
        try {
            q = c.getContentResolver().query(uri, new String[]{android.provider.OpenableColumns.SIZE}, null, null, null);
            if (q != null && q.moveToFirst() && !q.isNull(0)) return q.getLong(0);
        } catch (Exception e) {
            Log.d("Import", "size query failed: " + e);
        } finally {
            if (q != null) q.close();
        }
        return -1;
    }

    /** Display name from the provider, falling back to the last path segment. */
    static String displayName(Context c, Uri uri) {
        android.database.Cursor q = null;
        try {
            q = c.getContentResolver().query(uri, new String[]{android.provider.OpenableColumns.DISPLAY_NAME}, null, null, null);
            if (q != null && q.moveToFirst() && !q.isNull(0)) return q.getString(0);
        } catch (Exception ignored) {
        } finally {
            if (q != null) q.close();
        }
        return uri.getLastPathSegment() == null ? "" : uri.getLastPathSegment();
    }

    /**
     * Zips the launcher's logs (launcher.log, shd_last.log, stderr*.log, mesa.log, shd.toml) into
     * the public Downloads folder via MediaStore — no permission needed — and returns its
     * content Uri for a share intent. Used by "Send logs" so a report is one tap away.
     */
    public static Uri exportLogs(Context c) throws IOException {
        File logs = new File(c.getExternalFilesDir(null), "logs");
        java.io.ByteArrayOutputStream bos = new java.io.ByteArrayOutputStream();
        java.util.zip.ZipOutputStream zip = new java.util.zip.ZipOutputStream(bos);
        String[] names = {"launcher.log", "shd_last.log", "stderr.log", "stderr_copy.log", "mesa.log",
                "shd_cbtrace.log", "shd_light.log"};
        int n = 0;
        if (logs.isDirectory()) {
            File[] files = logs.listFiles();
            if (files != null) {
                java.util.Arrays.sort(files);
                for (File f : files) {
                    if (!f.isFile()) continue;
                    // the live stderr.log is held open by the game; the copy is what we want anyway
                    if (f.getName().equals("stderr.log") && new File(logs, "stderr_copy.log").isFile()) continue;
                    zip.putNextEntry(new java.util.zip.ZipEntry(f.getName()));
                    try (InputStream in = new java.io.FileInputStream(f)) { Io.pipe(in, zip); }
                    zip.closeEntry();
                    n++;
                }
            }
        }
        File toml = new File(c.getExternalFilesDir(null), "shd.toml");
        if (toml.isFile()) {
            zip.putNextEntry(new java.util.zip.ZipEntry("shd.toml"));
            try (InputStream in = new java.io.FileInputStream(toml)) { Io.pipe(in, zip); }
            zip.closeEntry();
            n++;
        }
        zip.close();
        String name = "downpour-logs-" + new java.text.SimpleDateFormat("yyyyMMdd-HHmmss", java.util.Locale.US)
                .format(new java.util.Date()) + ".zip";
        android.content.ContentValues cv = new android.content.ContentValues();
        cv.put(android.provider.MediaStore.Downloads.DISPLAY_NAME, name);
        cv.put(android.provider.MediaStore.Downloads.MIME_TYPE, "application/zip");
        cv.put(android.provider.MediaStore.Downloads.RELATIVE_PATH, "Download/");
        android.net.Uri uri = c.getContentResolver().insert(android.provider.MediaStore.Downloads.EXTERNAL_CONTENT_URI, cv);
        if (uri == null) throw new IOException("MediaStore refused the zip");
        try (java.io.OutputStream out = c.getContentResolver().openOutputStream(uri)) { out.write(bos.toByteArray()); }
        Log.i("Logs", "exported " + n + " files, " + bos.size() + " bytes -> " + uri);
        return uri;
    }

    /**
     * Copies an already extracted game (a folder holding default.xex and SHGame, possibly one level
     * deeper) from a SAF document tree into the game folder. Runs on a worker thread.
     * @throws NotAnIsoException with reason SINGLE_FILE/EMPTY_OR_TRUNCATED when no default.xex is found.
     */
    public static void importFolder(Context c, Uri tree, Progress progress) throws IOException {
        android.content.ContentResolver r = c.getContentResolver();
        String treeId;
        try {
            treeId = android.provider.DocumentsContract.getTreeDocumentId(tree);
        } catch (IllegalArgumentException e) {
            throw new IOException("not a folder: " + tree);
        }
        File dst = gameDir(c);
        //noinspection ResultOfMethodCallIgnored
        dst.mkdirs();
        long t0 = System.currentTimeMillis();
        // Find the folder that holds default.xex: the picked one, or one of its children.
        Uri root = android.provider.DocumentsContract.buildDocumentUriUsingTree(tree, treeId);
        Uri src = findGameRoot(r, tree, root, treeId);
        if (src == null) {
            throw new NotAnIsoException(NotAnIsoException.Reason.NO_GAME_IN_FOLDER, "no default.xex in the picked folder");
        }
        String srcId = android.provider.DocumentsContract.getDocumentId(src);
        Log.i("Import", "folder: source doc=" + srcId + " free=" + dst.getFreeSpace()
                + " -> " + dst);
        long[] count = {0};
        long[] bytes = {0};
        long total = countTree(r, tree, src);
        progress.update(c.getString(R.string.import_copying, 0));
        copyTree(c, r, tree, src, dst, count, bytes, total, progress);
        Log.i("Import", "folder: copied " + count[0] + " files, " + bytes[0] + " bytes in "
                + (System.currentTimeMillis() - t0) + " ms");
        if (!isReady(c)) {
            throw new IOException("default.xex and SHGame were not found after copying");
        }
    }

    /** The picked folder, or its direct child, that contains default.xex. */
    private static Uri findGameRoot(android.content.ContentResolver r, Uri tree, Uri doc, String docId) {
        if (hasChild(r, tree, doc, docId, "default.xex")) return doc;
        for (DocInfo d : listDocs(r, tree, doc)) {
            if (!d.dir) continue;
            Uri child = android.provider.DocumentsContract.buildDocumentUriUsingTree(tree, d.id);
            if (hasChild(r, tree, child, d.id, "default.xex")) return child;
        }
        return null;
    }

    private static boolean hasChild(android.content.ContentResolver r, Uri tree, Uri doc, String docId, String name) {
        android.database.Cursor q = null;
        try {
            android.net.Uri childrenUri = android.provider.DocumentsContract.buildChildDocumentsUriUsingTree(tree, docId);
            final String[] cols = new String[]{android.provider.DocumentsContract.Document.COLUMN_DISPLAY_NAME};
            q = r.query(childrenUri, cols, null, null, null);
            while (q != null && q.moveToNext()) {
                if (name.equalsIgnoreCase(q.getString(0))) return true;
            }
        } catch (Exception e) {
            Log.d("Import", "hasChild query failed: " + e);
        } finally {
            if (q != null) q.close();
        }
        return false;
    }

    private static final class DocInfo {
        final String id, name;
        final boolean dir;
        final long size;
        DocInfo(String id, String name, boolean dir, long size) { this.id = id; this.name = name; this.dir = dir; this.size = size; }
    }

    private static java.util.List<DocInfo> listDocs(android.content.ContentResolver r, Uri tree, Uri doc) {
        java.util.List<DocInfo> out = new java.util.ArrayList<>();
        android.database.Cursor q = null;
        try {
            android.net.Uri childrenUri = android.provider.DocumentsContract.buildChildDocumentsUriUsingTree(tree,
                    android.provider.DocumentsContract.getDocumentId(doc));
            final String[] cols = new String[]{
                    android.provider.DocumentsContract.Document.COLUMN_DOCUMENT_ID,
                    android.provider.DocumentsContract.Document.COLUMN_DISPLAY_NAME,
                    android.provider.DocumentsContract.Document.COLUMN_MIME_TYPE,
                    android.provider.DocumentsContract.Document.COLUMN_SIZE};
            q = r.query(childrenUri, cols, null, null, null);
            while (q != null && q.moveToNext()) {
                String mime = q.getString(2);
                out.add(new DocInfo(q.getString(0), q.getString(1),
                        android.provider.DocumentsContract.Document.MIME_TYPE_DIR.equals(mime), q.getLong(3)));
            }
        } finally {
            if (q != null) q.close();
        }
        return out;
    }

    private static long countTree(android.content.ContentResolver r, Uri tree, Uri doc) {
        long n = 0;
        for (DocInfo d : listDocs(r, tree, doc)) {
            if (d.dir) n += countTree(r, tree, android.provider.DocumentsContract.buildDocumentUriUsingTree(tree, d.id));
            else n++;
        }
        return n;
    }

    private static void copyTree(Context c, android.content.ContentResolver r, Uri tree, Uri doc, File dst,
                                 long[] count, long[] bytes, long total, Progress progress) throws IOException {
        //noinspection ResultOfMethodCallIgnored
        dst.mkdirs();
        for (DocInfo d : listDocs(r, tree, doc)) {
            String safe = d.name.replaceAll("[/\\\\:*?\"<>|\\x00-\\x1f]", "_").trim();
            if (safe.isEmpty()) safe = "_";
            File out = new File(dst, safe);
            Uri u = android.provider.DocumentsContract.buildDocumentUriUsingTree(tree, d.id);
            if (d.dir) {
                copyTree(c, r, tree, u, out, count, bytes, total, progress);
                continue;
            }
            long free = dst.getFreeSpace();
            if (d.size > 0 && free > 0 && free < d.size + (64L << 20)) {
                throw new NoSpaceException(free, d.size);
            }
            try (InputStream in = r.openInputStream(u); FileOutputStream fos = new FileOutputStream(out)) {
                Io.pipe(in, fos);
            }
            count[0]++;
            bytes[0] += Math.max(0, out.length());
            if (count[0] % 25 == 0 || count[0] == total) {
                progress.update(c.getString(R.string.import_progress, count[0], total, safe));
                Log.i("Import", "folder: " + count[0] + "/" + total + " files, " + (bytes[0] >> 20) + " MB");
            }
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
        long srcSize = documentSize(c, uri);
        if (srcSize < 0) {
            // Some providers do not report SIZE; available() is a fallback (may be a tiny buffer size)
            try (InputStream probe = c.getContentResolver().openInputStream(uri)) {
                if (probe != null && probe.available() > srcSize) srcSize = probe.available();
            } catch (IOException ignored) { }
        }
        String srcName = displayName(c, uri);
        String srcNameLower = srcName.toLowerCase(java.util.Locale.ROOT);
        Log.i("Import", "source: name=" + srcName + " size=" + srcSize + " free=" + games.getFreeSpace()
                + " display=" + c.getContentResolver().getType(uri));
        // An archive is an archive whatever its size or what the provider reports: say so up front
        // (the 7.8 GB "(E)" zip going around was reported as "too small" by some pickers).
        if (srcNameLower.endsWith(".zip") || srcNameLower.endsWith(".rar") || srcNameLower.endsWith(".7z")
                || srcNameLower.endsWith(".001")) {
            throw new NotAnIsoException(NotAnIsoException.Reason.ARCHIVE, srcName + " " + srcSize + " bytes");
        }
        if (srcSize >= 0 && srcSize < 64L << 20) {
            throw new NotAnIsoException(
                    srcNameLower.endsWith(".xex") ? NotAnIsoException.Reason.SINGLE_FILE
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
