package com.fspores.downpour.core;

import android.app.Activity;
import android.content.Context;
import android.content.ContextWrapper;
import android.content.res.Configuration;
import android.content.SharedPreferences;
import java.util.Locale;
import com.fspores.downpour.*;
import com.fspores.downpour.core.*;

/**
 * Per-app language: "" = follow the system, otherwise a language tag ("en", "ru", ...).
 * New languages only need a res/values-<tag>/strings.xml folder.
 */
public final class LocaleHelper {

    private static final String PREFS = "shd_settings";
    private static final String KEY = "app_language";

    public static String getSaved(Context ctx) {
        return ctx.getSharedPreferences(PREFS, Context.MODE_PRIVATE).getString(KEY, "");
    }

    public static void setSaved(Context ctx, String tag) {
        ctx.getSharedPreferences(PREFS, Context.MODE_PRIVATE).edit().putString(KEY, tag).apply();
    }

    public static Context wrap(Context base) {
        String tag = getSaved(base);
        if (tag == null || tag.isEmpty()) return base;
        Locale locale = Locale.forLanguageTag(tag);
        Locale.setDefault(locale);
        Configuration config = new Configuration(base.getResources().getConfiguration());
        config.setLocale(locale);
        config.setLayoutDirection(locale);
        return new ContextWrapper(base.createConfigurationContext(config));
    }

    /** Base activity applying the saved locale before any view inflation. */
    public abstract static class LocalizedActivity extends Activity {
        @Override
        protected void attachBaseContext(Context newBase) {
            super.attachBaseContext(wrap(newBase));
        }
    }
}
