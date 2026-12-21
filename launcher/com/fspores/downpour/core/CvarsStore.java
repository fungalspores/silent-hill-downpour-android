package com.fspores.downpour.core;

import android.content.Context;
import android.content.SharedPreferences;
import java.io.File;
import java.io.FileOutputStream;
import java.io.OutputStreamWriter;
import java.util.ArrayList;
import java.util.List;
import com.fspores.downpour.*;
import com.fspores.downpour.core.*;

/**
 * Graphics/tuning settings -> cvars.txt + env, Bonfire format:
 *   env:NAME=value       -> setenv(NAME, value)
 *   name=value           -> setenv("REX_" + NAME.toUpperCase(), value)
 */
public final class CvarsStore {

    private static final String PREFS = "shd_settings";

    private final SharedPreferences sp;

    public CvarsStore(Context ctx) {
        sp = ctx.getSharedPreferences(PREFS, Context.MODE_PRIVATE);
    }

    public static boolean get(Context ctx, String key, boolean def) {
        return ctx.getSharedPreferences(PREFS, Context.MODE_PRIVATE).getBoolean(key, def);
    }

    public static void set(Context ctx, String key, boolean v) {
        ctx.getSharedPreferences(PREFS, Context.MODE_PRIVATE).edit().putBoolean(key, v).apply();
    }

    public static String getStr(Context ctx, String key, String def) {
        return ctx.getSharedPreferences(PREFS, Context.MODE_PRIVATE).getString(key, def);
    }

    public static void setStr(Context ctx, String key, String v) {
        ctx.getSharedPreferences(PREFS, Context.MODE_PRIVATE).edit().putString(key, v).apply();
    }

    /** Settings reach the runtime as CLI arguments (GameActivity.getArguments); the old cvars.txt file is removed. */
    public static void removeLegacyCvarsFile(Context ctx, File appDir) {
        //noinspection ResultOfMethodCallIgnored
        new File(appDir, "cvars.txt").delete();
    }
}
