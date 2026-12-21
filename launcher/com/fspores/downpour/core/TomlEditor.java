package com.fspores.downpour.core;

import java.io.File;
import java.io.FileInputStream;
import java.io.FileOutputStream;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.List;
import java.util.regex.Pattern;
import com.fspores.downpour.*;
import com.fspores.downpour.core.*;

/** Minimal line-based TOML editor for the runtime config (shd.toml): keeps comments, sets key = value. */
public final class TomlEditor {

    private final File file;

    public TomlEditor(File file) { this.file = file; }

    public synchronized String get(String key) {
        try {
            for (String line : readLines()) {
                String v = match(line, key);
                if (v != null) return v;
            }
        } catch (Exception ignored) { }
        return null;
    }

    public synchronized void set(String key, String value) {
        try {
            List<String> lines = readLines();
            boolean found = false;
            for (int i = 0; i < lines.size(); i++) {
                if (match(lines.get(i), key) != null) {
                    lines.set(i, key + " = " + value);
                    found = true;
                }
            }
            if (!found) lines.add(key + " = " + value);
            try (FileOutputStream out = new FileOutputStream(file)) {
                for (String l : lines) {
                    out.write(l.getBytes(StandardCharsets.UTF_8));
                    out.write('\n');
                }
            }
        } catch (Exception e) {
            Log.e("Toml", "set " + key, e);
        }
    }

    public static void setBool(File f, String key, boolean v) { new TomlEditor(f).set(key, v ? "true" : "false"); }
    public static void setInt(File f, String key, int v) { new TomlEditor(f).set(key, Integer.toString(v)); }

    public static boolean fileContains(File f, String needle) {
        try (FileInputStream in = new FileInputStream(f)) {
            byte[] all = new byte[(int) Math.min(f.length(), 1 << 20)];
            int r = in.read(all);
            return r > 0 && new String(all, 0, r, StandardCharsets.UTF_8).contains(needle);
        } catch (Exception e) {
            return false;
        }
    }
    public static boolean getBool(File f, String key, boolean def) {
        String v = new TomlEditor(f).get(key);
        return v == null ? def : v.equalsIgnoreCase("true");
    }
    public static int getInt(File f, String key, int def) {
        try {
            String v = new TomlEditor(f).get(key);
            return v == null ? def : Integer.parseInt(v.trim());
        } catch (Exception e) { return def; }
    }

    private static final Pattern KEY = Pattern.compile("^\\s*([A-Za-z0-9_]+)\\s*=\\s*(.*?)\\s*(#.*)?$");

    private static String match(String line, String key) {
        java.util.regex.Matcher m = KEY.matcher(line);
        if (!m.matches()) return null;
        if (!m.group(1).equals(key)) return null;
        String v = m.group(2).trim();
        if (v.length() >= 2 && v.startsWith("\"") && v.endsWith("\"")) v = v.substring(1, v.length() - 1);
        return v;
    }

    private List<String> readLines() throws Exception {
        List<String> lines = new ArrayList<>();
        if (!file.isFile()) return lines;
        try (FileInputStream in = new FileInputStream(file)) {
            byte[] all = new byte[(int) file.length()];
            int r = in.read(all);
            if (r <= 0) return lines;
            for (String l : new String(all, 0, r, StandardCharsets.UTF_8).split("\n")) {
                lines.add(l.endsWith("\r") ? l.substring(0, l.length() - 1) : l);
            }
        }
        // drop trailing empty lines (rewritten anyway)
        while (!lines.isEmpty() && lines.get(lines.size() - 1).trim().isEmpty()) lines.remove(lines.size() - 1);
        return lines;
    }
}
