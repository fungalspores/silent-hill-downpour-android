package com.fspores.downpour.drivers;

import android.content.Context;
import android.os.Build;
import org.json.JSONArray;
import org.json.JSONObject;
import java.io.*;
import java.net.HttpURLConnection;
import java.net.URL;
import java.util.*;
import java.util.zip.*;
import com.fspores.downpour.*;
import com.fspores.downpour.core.*;
import com.fspores.downpour.drivers.*;

/**
 * Driver manager following the Bonfire/ADPKG conventions:
 * - installed drivers live in <externalFilesDir>/drivers/<name>/
 * - the active one is staged in <externalFilesDir>/driver/ (+ .active_name marker)
 * - GameActivity copies .so files into filesDir/driver/ and sets REX_VULKAN_DRIVER_DIR/NAME
 *
 * ZIP format accepted: ADPKG (meta.json + libvulkan_freedreno.so) or any ZIP
 * that simply contains .so files (per user request: ANY driver).
 */
public final class DriverRepository {

    public static final class Source {
        public final String owner, repo, label;
        Source(String owner, String repo, String label) {
            this.owner = owner; this.repo = repo; this.label = label;
        }
    }

    public static final class Release {
        public String tag;
        public final List<Asset> assets = new ArrayList<>();
    }

    public static final class Asset {
        public String name, url;
        public long size;
    }

    public static final class Installed {
        public String name;         // directory name
        public String libraryName;  // main .so
        public String meta;         // driverVersion/vendor from meta.json (may be null)
    }

    public static final Source[] SOURCES = {
        new Source("K11MCH1", "AdrenoToolsDrivers", "Turnip — K11MCH1 (ADPKG)"),
        new Source("StevenMXZ", "Adreno-Tools-Drivers", "Turnip R6 — StevenMXZ"),
        new Source("MrPurple666", "purple-turnip", "Turnip — Mr. Purple"),
        new Source("Vauzi-17", "710", "Turnip 7xx — Vauzi"),
        new Source("bmdhacks", "armsx2-turnip", "Turnip — bmdhacks"),
        new Source("WinNative-Emu", "Drivers", "Мульти — WinNative-Emu"),
        new Source("JimVulkan", "radv-xclipse", "RADV Xclipse — JimVulkan"),
        new Source("JimVulkan", "mali-panvk", "PanVK Mali — JimVulkan"),
        new Source("chendo24", "turnip-adreno722-duo", "Turnip Duo (Adreno 722 / Retroid Duo) — chendo24"),
    };

    /** Vulkan 1.1 as reported by PackageManager (android.hardware.vulkan.version). */
    public static final int VULKAN_1_1 = 0x00401000;

    private final File driversDir;   // <appDir>/drivers
    private final File activeDir;    // <appDir>/driver

    public DriverRepository(Context ctx) {
        File appDir = ctx.getExternalFilesDir(null);
        this.driversDir = new File(appDir, "drivers");
        this.activeDir = new File(appDir, "driver");
    }

    // ---------- active driver ----------

    public String activeDriverName() {
        File marker = new File(activeDir, ".active_name");
        if (!marker.isFile()) return null;
        try {
            String s = new String(Io.readAll(marker)).trim();
            return s.isEmpty() ? null : s;
        } catch (IOException e) {
            return null;
        }
    }

    public boolean hasActiveDriver() {
        File[] sos = activeDir.listFiles((d, n) -> n.endsWith(".so") && !n.startsWith("."));
        return sos != null && sos.length > 0;
    }

    /** Activate an installed driver dir: stage its .so files into activeDir. */
    public void activate(String name) throws IOException {
        File src = new File(driversDir, name);
        File[] sos = src.listFiles((d, n) -> n.endsWith(".so") && !n.startsWith("."));
        if (sos == null || sos.length == 0) throw new IOException("нет .so в " + name);
        Io.deleteRecursively(activeDir);
        activeDir.mkdirs();
        for (File so : sos) Io.copy(so, new File(activeDir, so.getName()));
        Io.writeAll(new File(activeDir, ".active_name"), name.getBytes("UTF-8"));
    }

    public void clearActive() {
        Io.deleteRecursively(activeDir);
    }

    /** Reason of the last failed driver load (set by GameActivity when the game rejects it). */
    public String consumeFailedMarker() {
        File f = new File(activeDir, ".failed");
        if (!f.isFile()) return null;
        try {
            String s = new String(Io.readAll(f)).trim();
            f.delete();
            return s;
        } catch (IOException e) {
            return null;
        }
    }

    // ---------- installed drivers ----------

    public List<Installed> listInstalled() {
        List<Installed> out = new ArrayList<>();
        File[] dirs = driversDir.listFiles(File::isDirectory);
        if (dirs == null) return out;
        Arrays.sort(dirs, Comparator.comparing(File::getName));
        for (File d : dirs) {
            Installed in = new Installed();
            in.name = d.getName();
            File[] sos = d.listFiles((x, n) -> n.endsWith(".so") && !n.startsWith("."));
            if (sos == null || sos.length == 0) continue;
            in.libraryName = sos[0].getName();
            for (File so : sos) if (so.getName().startsWith("libvulkan")) in.libraryName = so.getName();
            File meta = new File(d, "meta.json");
            if (meta.isFile()) {
                try {
                    JSONObject m = new JSONObject(new String(Io.readAll(meta)));
                    in.meta = m.optString("vendor", "") + " " + m.optString("driverVersion", "");
                } catch (Exception ignored) { }
            }
            out.add(in);
        }
        return out;
    }

    public void delete(String name) {
        Io.deleteRecursively(new File(driversDir, name));
    }

    // ---------- install ----------

    /**
     * Install a driver ZIP (ADPKG or plain .so zip). Returns the installed name,
     * or null if the zip contained no usable .so (with err[0] set to the reason).
     */
    public String installZip(InputStream zipIn, String suggestedName, String[] err) throws IOException {
        err[0] = null;
        String name = suggestedName == null || suggestedName.trim().isEmpty()
                ? "driver-" + System.currentTimeMillis() : sanitize(suggestedName);
        File outDir = uniqueDir(new File(driversDir, name));
        Io.deleteRecursively(outDir);
        outDir.mkdirs();

        String metaJson = null, libraryName = null;
        int soCount = 0;
        long total = 0;
        List<String> extracted = new ArrayList<>();

        try (ZipInputStream zis = new ZipInputStream(zipIn)) {
            ZipEntry e;
            while ((e = zis.getNextEntry()) != null) {
                String en = e.getName();
                // ZipSlip / symlink protection
                if (en.startsWith("/") || en.contains("..")) { err[0] = "недопустимый путь: " + en; break; }
                if (e.isDirectory()) continue;
                total += e.getSize();
                if (total > 400L * 1024 * 1024) { err[0] = "ZIP слишком большой"; break; }
                if (extracted.size() > 300) { err[0] = "слишком много файлов в ZIP"; break; }
                String flat = en.substring(en.lastIndexOf('/') + 1);

                if (flat.equals("meta.json")) {
                    metaJson = new String(Io.readStream(zis, (int) Math.min(e.getSize(), 1 << 20)), "UTF-8");
                    continue;
                }
                if (!flat.endsWith(".so")) continue;

                File out = new File(outDir, flat);
                try (FileOutputStream fos = new FileOutputStream(out)) {
                    Io.pipe(zis, fos);
                }
                out.setReadable(true, false);
                out.setExecutable(true, false);
                extracted.add(flat);
                if (flat.startsWith("libvulkan")) libraryName = flat;
                soCount++;
            }
        } catch (ZipException ze) {
            err[0] = "битый ZIP: " + ze.getMessage();
        }

        if (err[0] != null || soCount == 0) {
            Io.deleteRecursively(outDir);
            if (err[0] == null) err[0] = "в ZIP нет .so файлов";
            return null;
        }
        if (libraryName == null) libraryName = extracted.get(0);

        // ADPKG meta validation (soft: warnings only, "any driver" per user)
        if (metaJson != null) {
            try {
                JSONObject m = new JSONObject(metaJson);
                String lib = m.optString("libraryName", null);
                if (lib != null && !lib.isEmpty() && new File(outDir, lib).isFile()) libraryName = lib;
                int minApi = m.optInt("minApi", 0);
                if (minApi > 0 && minApi > Build.VERSION.SDK_INT) {
                    Io.deleteRecursively(outDir);
                    err[0] = "драйверу нужен Android API " + minApi + " (у вас " + Build.VERSION.SDK_INT + ")";
                    return null;
                }
                Io.writeAll(new File(outDir, "meta.json"), metaJson.getBytes("UTF-8"));
            } catch (Exception ignored) { }
        }
        return outDir.getName();
    }

    /** Install a bare .so file (Turnip single-file releases). */
    public String installSo(String fileName, InputStream in) throws IOException {
        String name = sanitize(fileName.replaceAll("\\.so$", ""));
        File outDir = uniqueDir(new File(driversDir, name));
        outDir.mkdirs();
        File out = new File(outDir, sanitize(fileName));
        try (FileOutputStream fos = new FileOutputStream(out)) {
            Io.pipe(in, fos);
        }
        out.setReadable(true, false);
        out.setExecutable(true, false);
        return outDir.getName();
    }

    // ---------- GitHub releases ----------

    public List<Release> fetchReleases(Source src) throws IOException, org.json.JSONException {
        URL url = new URL("https://api.github.com/repos/" + src.owner + "/" + src.repo
                + "/releases?per_page=20");
        HttpURLConnection c = (HttpURLConnection) url.openConnection();
        c.setRequestProperty("Accept", "application/vnd.github+json");
        c.setConnectTimeout(15000);
        c.setReadTimeout(30000);
        int code = c.getResponseCode();
        if (code == 429) throw new IOException("GitHub лимит — попробуйте позже");
        if (code != 200) throw new IOException("HTTP " + code);
        String body = new String(Io.readStream(c.getInputStream(), 1 << 22), "UTF-8");
        JSONArray arr = new JSONArray(body);
        List<Release> out = new ArrayList<>();
        for (int i = 0; i < arr.length(); i++) {
            JSONObject o = arr.getJSONObject(i);
            Release rel = new Release();
            rel.tag = o.optString("tag_name", "?");
            JSONArray assets = o.optJSONArray("assets");
            if (assets == null) continue;
            for (int j = 0; j < assets.length(); j++) {
                JSONObject a = assets.getJSONObject(j);
                String an = a.optString("name", "");
                if (!an.endsWith(".so") && !an.endsWith(".zip")) continue;
                Asset as = new Asset();
                as.name = an;
                as.url = a.optString("browser_download_url", "");
                as.size = a.optLong("size", 0);
                rel.assets.add(as);
            }
            if (!rel.assets.isEmpty()) out.add(rel);
        }
        return out;
    }

    public InputStream download(String urlStr) throws IOException {
        HttpURLConnection c = (HttpURLConnection) new URL(urlStr).openConnection();
        c.setConnectTimeout(20000);
        c.setReadTimeout(120000);
        // follow redirects to objects.githubusercontent.com
        int code = c.getResponseCode();
        if (code >= 300 && code < 400) {
            String loc = c.getHeaderField("Location");
            if (loc != null) return download(loc);
        }
        if (code != 200) throw new IOException("HTTP " + code);
        return c.getInputStream();
    }

    // ---------- helpers ----------

    public static String gpuModel() {
        try (BufferedReader r = new BufferedReader(new FileReader("/sys/class/kgsl/kgsl-3d0/gpu_model"))) {
            String m = r.readLine();
            if (m != null && !m.trim().isEmpty()) return m.trim();
        } catch (Exception ignored) {
        }
        return glRenderer();
    }

    /** Vendor-neutral GPU name from EGL (works on Mali / PowerVR / older Adreno too). */
    public static String glRenderer() {
        try {
            android.opengl.EGLDisplay d = android.opengl.EGL14.eglGetDisplay(android.opengl.EGL14.EGL_DEFAULT_DISPLAY);
            int[] ver = new int[2];
            if (!android.opengl.EGL14.eglInitialize(d, ver, 0, ver, 1)) return null;
            String r = android.opengl.EGL14.eglQueryString(d, 0x3085 /* EGL_RENDERER */);
            android.opengl.EGL14.eglTerminate(d);
            return r != null && !r.trim().isEmpty() ? r.trim() : null;
        } catch (Throwable t) {
            return null;
        }
    }

    /** Vulkan version reported by the system (e.g. 0x00401000 = 1.1), 0 when absent. */
    public static int vulkanVersion(Context ctx) {
        try {
            for (android.content.pm.FeatureInfo f : ctx.getPackageManager().getSystemAvailableFeatures()) {
                if ("android.hardware.vulkan.version".equals(f.name)) return f.version;
            }
        } catch (Exception ignored) {
        }
        return 0;
    }

    /** Human hint (localized): which Turnip level fits this GPU, or that there is none for it. */
    public static String gpuHintRes(Context ctx) {
        String m = gpuModel();
        if (m == null) return null;
        m = m.toLowerCase(Locale.ROOT);
        if (m.contains("810") || m.contains("820") || m.contains("825") || m.contains("830")
                || m.contains("840") || m.contains("829")) return ctx.getString(R.string.hint_gen8);
        if (m.contains("730") || m.contains("740") || m.contains("750") || m.contains("760")) return ctx.getString(R.string.hint_gen7);
        if (m.contains("620") || m.contains("630") || m.contains("640") || m.contains("650") || m.contains("660")) return ctx.getString(R.string.hint_gen6);
        if (m.contains("mali") || m.contains("midgard") || m.contains("bifrost") || m.contains("valhall") || m.contains("immortalis")) {
            return ctx.getString(R.string.hint_mali, m);
        }
        if (m.contains("powervr") || m.contains("rogue") || m.contains("maleo")) return ctx.getString(R.string.hint_powervr, m);
        return m;
    }

    /** Human hint: which Turnip level fits this GPU. */
    public static String gpuHint() {
        String m = gpuModel();
        if (m == null) return null;
        m = m.toLowerCase(Locale.ROOT);
        if (m.contains("810") || m.contains("820") || m.contains("825") || m.contains("830")
                || m.contains("840") || m.contains("829")) return "Adreno 8xx (Gen8): нужен Turnip Gen8 / Mesa ≥26.3";
        if (m.contains("730") || m.contains("740") || m.contains("750") || m.contains("760")) return "Adreno 7xx (Gen7)";
        if (m.contains("620") || m.contains("630") || m.contains("640") || m.contains("650") || m.contains("660")) return "Adreno 6xx (Gen6)";
        return m;
    }

    static File uniqueDir(File d) {
        File cand = d;
        int i = 1;
        while (cand.exists()) cand = new File(d.getParentFile(), d.getName() + "-" + (++i));
        return cand;
    }

    static String sanitize(String s) {
        return s.replaceAll("[/\\\\:*?\"<>|\\s]+", "_");
    }
}
