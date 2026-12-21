package com.fspores.downpour.core;

import java.io.ByteArrayOutputStream;
import java.io.File;
import java.io.FileInputStream;
import java.io.FileOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;

/** File helpers shared by the game installer, the driver manager and the launcher. Pure java.io. */
public final class Io {
    private Io() {}

    /** Deletes a file or a directory tree; missing paths are fine. */
    public static void deleteRecursively(File f) {
        if (f == null || !f.exists()) return;
        File[] ch = f.listFiles();
        if (ch != null) for (File c : ch) deleteRecursively(c);
        //noinspection ResultOfMethodCallIgnored
        f.delete();
    }

    /** Copies a file, making the copy readable (the runtime reads it from another process). */
    public static void copy(File src, File dst) throws IOException {
        try (FileInputStream in = new FileInputStream(src); FileOutputStream out = new FileOutputStream(dst)) {
            pipe(in, out);
        }
        dst.setReadable(true, false);
        dst.setExecutable(true, false);
    }

    public static void pipe(InputStream in, OutputStream out) throws IOException {
        byte[] buf = new byte[256 * 1024];
        int r;
        while ((r = in.read(buf)) > 0) out.write(buf, 0, r);
    }

    public static byte[] readAll(File f) throws IOException {
        try (FileInputStream in = new FileInputStream(f);
             ByteArrayOutputStream out = new ByteArrayOutputStream()) {
            pipe(in, out);
            return out.toByteArray();
        }
    }

    public static void writeAll(File f, byte[] data) throws IOException {
        try (FileOutputStream out = new FileOutputStream(f)) {
            out.write(data);
        }
    }

    /** Reads at most {@code limit} bytes (metadata files from downloads and ZIP entries). */
    public static byte[] readStream(InputStream in, int limit) throws IOException {
        ByteArrayOutputStream out = new ByteArrayOutputStream();
        byte[] buf = new byte[64 * 1024];
        int r;
        while ((r = in.read(buf)) > 0 && out.size() < limit) out.write(buf, 0, r);
        return out.toByteArray();
    }
}
