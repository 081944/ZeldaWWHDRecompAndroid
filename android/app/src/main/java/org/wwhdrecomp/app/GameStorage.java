package org.wwhdrecomp.app;

import android.Manifest;
import android.content.Context;
import android.content.pm.PackageManager;
import android.os.Build;
import android.os.Environment;

import java.io.File;
import java.io.FileInputStream;
import java.io.FileOutputStream;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.util.Locale;

/**
 * Unified external storage layout matching FF13LRPort / P5RNX2A / RE4NX2A:
 * <ol>
 *   <li>When All files access is granted, scans {@code /sdcard/Games/*} for a folder with
 *       {@code titleid.txt} matching Wind Waker HD or containing {@code game/code/cking.rpx}
 *       (or {@code code/cking.rpx}), defaulting to {@code /sdcard/Games/ZeldaWWHD/}.
 *       Game files ({@code game/}), saves ({@code save/}), save states ({@code states/}),
 *       mod packs, and logs all live under this folder and survive APK uninstall/reinstall.</li>
 *   <li>Fallback when All files access is not granted: {@code Android/data/<package>/files/}.</li>
 * </ol>
 */
final class GameStorage {
    static final String DEFAULT_FOLDER_NAME = "ZeldaWWHD";
    static final String TITLE_ID = "zeldawhd";
    private static final String[] TITLE_IDS = {
        "zeldawhd", "zeldawvhd", "wwhd", "twwhd",
        "0005000010143500", "0005000010143600", "0005000010143400"
    };

    private GameStorage() {}

    static boolean hasAllFilesAccess(Context context) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
            return Environment.isExternalStorageManager();
        }
        return context.checkSelfPermission(Manifest.permission.READ_EXTERNAL_STORAGE)
                == PackageManager.PERMISSION_GRANTED
                && context.checkSelfPermission(Manifest.permission.WRITE_EXTERNAL_STORAGE)
                == PackageManager.PERMISSION_GRANTED;
    }

    /** {@code /storage/emulated/0/Games} on Thor's internal shared storage. */
    static File externalGamesBase() {
        return new File(Environment.getExternalStorageDirectory(), "Games");
    }

    /** Default unified game root: {@code /storage/emulated/0/Games/ZeldaWWHD}. */
    static File defaultExternalGameRoot() {
        return new File(externalGamesBase(), DEFAULT_FOLDER_NAME);
    }

    static boolean hasRpx(File dir) {
        return dir != null && new File(dir, "code/cking.rpx").isFile();
    }

    /** Returns the extracted game directory inside {@code root} ({@code root/game} or {@code root}), or null. */
    static File gameDirInside(File root) {
        if (root == null || !root.isDirectory()) return null;
        File sub = new File(root, "game");
        if (hasRpx(sub)) return sub;
        if (hasRpx(root)) return root;
        return null;
    }

    private static boolean matchesTitleId(File dir) {
        File f = new File(dir, "titleid.txt");
        if (!f.isFile()) return false;
        byte[] buf = new byte[128];
        try (FileInputStream in = new FileInputStream(f)) {
            int n = in.read(buf);
            if (n <= 0) return false;
            String s = new String(buf, 0, n, StandardCharsets.UTF_8).trim().toLowerCase(Locale.ROOT);
            int sp = 0;
            while (sp < s.length() && !Character.isWhitespace(s.charAt(sp))) ++sp;
            s = s.substring(0, sp);
            for (String id : TITLE_IDS) {
                if (id.equals(s)) return true;
            }
        } catch (IOException ignored) {
        }
        return false;
    }

    /**
     * Scans {@code /sdcard/Games/*} for this game's unified root directory.
     * Prefers a folder with matching {@code titleid.txt} and valid game files,
     * then any folder with valid game files, then a folder with matching {@code titleid.txt}.
     */
    static File findExternalGameRoot(Context context) {
        if (!hasAllFilesAccess(context)) return null;
        File base = externalGamesBase();
        File[] children = base.listFiles();
        if (children == null) return null;
        File fallbackWithGame = null;
        File fallbackByTitleId = null;
        for (File cand : children) {
            if (!cand.isDirectory() || cand.getName().startsWith(".")) continue;
            boolean idMatch = matchesTitleId(cand);
            boolean hasGame = gameDirInside(cand) != null;
            if (idMatch && hasGame) return cand;
            if (hasGame && fallbackWithGame == null) fallbackWithGame = cand;
            if (idMatch && fallbackByTitleId == null) fallbackByTitleId = cand;
        }
        if (fallbackWithGame != null) return fallbackWithGame;
        return fallbackByTitleId;
    }

    /** App-private fallback directory when All files access is unavailable. */
    static File appFallbackDir(Context context) {
        File f = context.getExternalFilesDir(null);
        return f != null ? f : context.getFilesDir();
    }

    /**
     * Unified data root holding {@code game/}, {@code save/}, {@code states/}, {@code packs/},
     * {@code rando/}, {@code captures/}, etc. Uses {@code /sdcard/Games/<GameName>/} when All files
     * access is granted; otherwise falls back to the app folder.
     */
    static File baseDir(Context context) {
        if (hasAllFilesAccess(context)) {
            File ext = findExternalGameRoot(context);
            if (ext != null) return ext;
            File def = defaultExternalGameRoot();
            if (def.isDirectory() || def.mkdirs()) {
                ensureTitleId(def);
                return def;
            }
        }
        return appFallbackDir(context);
    }

    /** Returns the game data directory inside {@link #baseDir(Context)} ({@code game/} or root if flat). */
    static File gameDir(Context context) {
        File base = baseDir(context);
        File existing = gameDirInside(base);
        return existing != null ? existing : new File(base, "game");
    }

    private static void ensureTitleId(File root) {
        File f = new File(root, "titleid.txt");
        if (f.exists()) return;
        try (FileOutputStream out = new FileOutputStream(f)) {
            out.write((TITLE_ID + "\n").getBytes(StandardCharsets.UTF_8));
        } catch (IOException ignored) {
        }
    }
}
