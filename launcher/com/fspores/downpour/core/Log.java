package com.fspores.downpour.core;

import android.content.Context;
import java.io.File;
import java.io.FileOutputStream;
import java.io.PrintWriter;
import java.io.StringWriter;
import java.text.SimpleDateFormat;
import java.util.Date;
import java.util.Locale;
import com.fspores.downpour.*;
import com.fspores.downpour.core.*;

/** Persistent file logger (HONOR encrypts logcat). File: <appDir>/logs/launcher.log */
public final class Log {
    private static File file;

    public static void init(Context ctx) {
        try {
            File dir = new File(ctx.getExternalFilesDir(null), "logs");
            //noinspection ResultOfMethodCallIgnored
            dir.mkdirs();
            file = new File(dir, "launcher.log");
        } catch (Exception ignored) { }
        // logcat is unreadable on some devices (HONOR encrypts it): keep Java crash stack traces too
        final Thread.UncaughtExceptionHandler previous = Thread.getDefaultUncaughtExceptionHandler();
        Thread.setDefaultUncaughtExceptionHandler((thread, e) -> {
            write("E", "CRASH", "uncaught exception in " + thread.getName() + ": " + e, e);
            if (previous != null) previous.uncaughtException(thread, e);
        });
    }

    public static void d(String tag, String msg) {
        android.util.Log.d(tag, msg);
    }

    public static void i(String tag, String msg) {
        android.util.Log.i(tag, msg);
        write("I", tag, msg, null);
    }

    public static void e(String tag, String msg, Throwable t) {
        android.util.Log.e(tag, msg, t);
        write("E", tag, msg, t);
    }

    private static synchronized void write(String lvl, String tag, String msg, Throwable t) {
        if (file == null) return;
        try (FileOutputStream out = new FileOutputStream(file, true)) {
            String ts = new SimpleDateFormat("MM-dd HH:mm:ss.SSS", Locale.US).format(new Date());
            String line = ts + " " + lvl + "/" + tag + ": " + msg + "\n";
            out.write(line.getBytes("UTF-8"));
            if (t != null) {
                StringWriter sw = new StringWriter();
                t.printStackTrace(new PrintWriter(sw));
                out.write(sw.toString().getBytes("UTF-8"));
            }
        } catch (Exception ignored) { }
    }
}
