package com.fspores.downpour.diag;

import android.graphics.Bitmap;
import android.graphics.Rect;
import android.os.Handler;
import android.os.Looper;
import android.view.PixelCopy;
import android.view.SurfaceView;
import android.view.View;
import android.view.ViewGroup;

import java.util.Locale;
import com.fspores.downpour.*;
import com.fspores.downpour.core.*;
import com.fspores.downpour.diag.*;

/**
 * Diagnostics for the "white band at the bottom of the picture" report: every tick copies the
 * bottom rows of the game picture (PixelCopy, no hooks into the renderer) and logs their mean
 * luminance next to the current dynamic-resolution percent, so one run of the game tells which
 * DRS steps leave the band. Off by default ("band_detect" setting or the --ez band_detect extra).
 *
 * Rows (bottom of the SDL surface): [ 6 bands above the picture bottom | picture bottom band |
 * letterbox bar (only when the screen is not 16:9) ]. The picture is the 16:9 guest output the
 * presenter letterboxes into the surface; the band reported by users sits at its bottom edge.
 */
public final class BandDetector {
    private static final String TAG = "Band";
    private static final long TICK_MS = 700;
    private static final long OK_LOG_EVERY_MS = 15000;

    private final GameActivity activity;
    private final Handler handler = new Handler(Looper.getMainLooper());
    private final SurfaceView surface;
    private int lastDrs = -1;
    private long lastOkLog;

    private BandDetector(GameActivity activity, SurfaceView surface) {
        this.activity = activity;
        this.surface = surface;
    }

    /** Finds the SDL surface and starts sampling; returns false when there is no surface yet. */
    public static boolean start(GameActivity activity) {
        SurfaceView sv = findSurface(activity.getWindow().getDecorView());
        if (sv == null) {
            Log.i(TAG, "no SurfaceView yet");
            return false;
        }
        BandDetector d = new BandDetector(activity, sv);
        Log.i(TAG, "started (surface " + sv.getWidth() + "x" + sv.getHeight() + ")");
        d.tick();
        return true;
    }

    private static SurfaceView findSurface(View v) {
        if (v instanceof SurfaceView) return (SurfaceView) v;
        if (v instanceof ViewGroup) {
            ViewGroup g = (ViewGroup) v;
            for (int i = 0; i < g.getChildCount(); i++) {
                SurfaceView s = findSurface(g.getChildAt(i));
                if (s != null) return s;
            }
        }
        return null;
    }

    private void tick() {
        int w = surface.getWidth(), h = surface.getHeight();
        if (w > 0 && h > 0) {
            try {
                sample(w, h);
            } catch (Throwable t) {
                Log.d(TAG, "sample failed: " + t);
            }
        }
        handler.postDelayed(this::tick, TICK_MS);
    }

    private void sample(int w, int h) {
        // 16:9 picture centered in the surface; the rest is the letterbox bar.
        int imgH = Math.min(h, (int) Math.round(w * 9.0 / 16.0));
        int barTop = (h - imgH) / 2;            // picture top
        int imgBottom = barTop + imgH;          // exclusive
        int band = Math.max(4, imgH / 180);     // 4 px at 720p, 9 px at 1688p (3000x1920)
        int x0 = w / 10, x1 = w - w / 10;       // middle 80%, away from side effects
        Rect r = new Rect(x0, Math.max(0, imgBottom - band * 6), x1, h);
        final Bitmap bmp = Bitmap.createBitmap(r.width(), r.height(), Bitmap.Config.ARGB_8888);
        final int fBand = band, fImgBottom = imgBottom;
        try {
            PixelCopy.request(surface, r, bmp, result -> {
                if (result == PixelCopy.SUCCESS) analyze(bmp, fBand, fImgBottom, r.top);
                bmp.recycle();
            }, handler);
        } catch (Throwable t) {
            bmp.recycle();
            Log.d(TAG, "PixelCopy failed: " + t);
        }
    }

    private void analyze(Bitmap bmp, int band, int imgBottom, int top) {
        int w = bmp.getWidth(), h = bmp.getHeight();
        int[] px = new int[w * h];
        bmp.getPixels(px, 0, w, 0, 0, w, h);
        // picture bottom band = rows just above imgBottom
        int bottomRows0 = imgBottom - top - band;
        int aboveRows0 = bottomRows0 - band * 3;      // 3 bands higher: bloom bands are thin
        float bottom = meanLum(px, w, Math.max(0, bottomRows0), imgBottom - top);
        float above = meanLum(px, w, Math.max(0, aboveRows0), Math.max(0, bottomRows0 - band));
        float bar = imgBottom - top < h ? meanLum(px, w, imgBottom - top, h) : 0f;
        int drs = GameActivity.nativeDrsPercent();
        String verdict;
        if (bar > 60f) verdict = "BAR-LIGHT";
        else if (bottom > above * 1.8f + 30f && bottom > 80f) verdict = "BAND";
        else verdict = "ok";
        String line = String.format(Locale.US, "drs=%d%% bottom=%.0f above=%.0f bar=%.0f -> %s",
                drs, bottom, above, bar, verdict);
        long now = System.currentTimeMillis();
        if (!verdict.equals("ok")) {
            Log.i(TAG, line);
        } else if (drs != lastDrs || now - lastOkLog > OK_LOG_EVERY_MS) {
            Log.i(TAG, line);
            lastOkLog = now;
        }
        lastDrs = drs;
    }

    private static float meanLum(int[] px, int w, int y0, int y1) {
        if (y1 <= y0) return 0f;
        double sum = 0;
        for (int y = y0; y < y1; y++) {
            int row = y * w;
            for (int x = 0; x < w; x++) {
                int p = px[row + x];
                sum += 0.299 * ((p >> 16) & 255) + 0.587 * ((p >> 8) & 255) + 0.114 * (p & 255);
            }
        }
        return (float) (sum / (double) ((y1 - y0) * w));
    }
}
