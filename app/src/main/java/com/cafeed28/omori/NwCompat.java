package com.cafeed28.omori;

import android.util.Log;
import android.webkit.JavascriptInterface;
import android.webkit.WebView;

import org.json.JSONException;
import org.json.JSONObject;

import java.io.File;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.LinkOption;
import java.nio.file.NoSuchFileException;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.util.ArrayList;
import java.util.Base64;
import java.util.List;
import java.util.Locale;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

public class NwCompat {
    public static final String INTERFACE = "nwcompat";
    private static final ExecutorService IO_EXECUTOR = Executors.newFixedThreadPool(2);

    private final WebView mView;
    private final String mDataDirectory;
    private final String mGameDirectory;
    private final String mKey;

    private final Base64.Decoder mDecoder = Base64.getDecoder();
    private final Base64.Encoder mEncoder = Base64.getEncoder();

    public NwCompat(WebView view, String dataDirectory, String gameDirectory, String key) {
        mView = view;
        mDataDirectory = dataDirectory;
        mGameDirectory = gameDirectory;
        mKey = key;
    }

    @JavascriptInterface
    public void asyncCall(int id, String methodName, String args) {
        if (!"fsReadFileAsync".equals(methodName)) {
            jsResolve(id, false, "Unsupported asynchronous filesystem method");
            return;
        }
        IO_EXECUTOR.execute(() -> {
            try {
                JSONObject params = new JSONObject(args);
                String result = fsReadFileAsync(params);
                jsResolve(id, true, result);
            } catch (Exception e) {
                jsResolve(id, false, e.toString());
            }
        });
    }

    private void jsResolve(int id, boolean success, String result) {
        var formattedResult = result == null ? "null" : JSONObject.quote(result);
        var code = String.format(Locale.ROOT, "nwcompat.async.callback(%d, %b, %s)", id, success, formattedResult);
        Debug.i().log(Log.DEBUG, code);
        mView.post(() -> mView.evaluateJavascript(code, null));
    }

    public String fsReadFileAsync(JSONObject args) throws JSONException {
        return fsReadFile(args.getString("path"));
    }

    @JavascriptInterface
    public String getNativeInfo() {
        var webViewPackage = WebView.getCurrentWebViewPackage();

        try {
            JSONObject result = new JSONObject();
            result.put("dataDirectory", mDataDirectory);
            result.put("gameDirectory", mGameDirectory);
            result.put("key", mKey);

            if (webViewPackage != null) {
                result.put("webViewPackage", webViewPackage.packageName);
                result.put("webViewVersion", webViewPackage.versionName);
            } else {
                result.put("webViewPackage", "unknown");
                result.put("webViewVersion", "unknown");
            }

            result.put("hostVersion", BuildConfig.VERSION_NAME);
            return result.toString();
        } catch (JSONException e) {
            e.printStackTrace();
            return "{}";
        }
    }

    private Path resolveAllowedPath(String rawPath) throws IOException {
        if (rawPath == null || rawPath.trim().isEmpty() || mGameDirectory == null || mGameDirectory.isEmpty()) {
            throw new IOException("Invalid filesystem path");
        }
        final Path gameBase;
        final Path dataBase;
        final Path supplied;
        try {
            gameBase = Paths.get(mGameDirectory).toAbsolutePath().normalize();
            dataBase = Paths.get(mDataDirectory).toAbsolutePath().normalize();
            supplied = Paths.get(rawPath);
        } catch (RuntimeException invalidPath) {
            throw new IOException("Invalid filesystem path", invalidPath);
        }

        Path candidate = (supplied.isAbsolute() ? supplied : gameBase.resolve(supplied)).normalize();
        if (!candidate.startsWith(gameBase) && !candidate.startsWith(dataBase)) {
            throw new IOException("Filesystem access outside the game and app data directories is blocked");
        }

        Path gameReal = gameBase.toRealPath();
        Path dataReal = dataBase.toRealPath();
        Path existing = candidate;
        while (existing != null && !Files.exists(existing, LinkOption.NOFOLLOW_LINKS)) {
            existing = existing.getParent();
        }
        if (existing == null) throw new IOException("Filesystem path has no existing parent");
        Path realExisting = existing.toRealPath();
        if (!realExisting.startsWith(gameReal) && !realExisting.startsWith(dataReal)) {
            throw new IOException("Filesystem symlink escape is blocked");
        }
        if (Files.exists(candidate, LinkOption.NOFOLLOW_LINKS)) {
            Path realCandidate = candidate.toRealPath();
            if (!realCandidate.startsWith(gameReal) && !realCandidate.startsWith(dataReal)) {
                throw new IOException("Filesystem symlink escape is blocked");
            }
        }
        return candidate;
    }

    /**
     * @return -1: error or file not found; 1: file; 2: directory
     */
    @JavascriptInterface
    public int fsStat(String path) {
        try {
            Path resolved = resolveAllowedPath(path);
            if (Files.isRegularFile(resolved)) return 1;
            if (Files.isDirectory(resolved)) return 2;
        } catch (IOException e) {
            if (!(e instanceof NoSuchFileException)) Debug.i().log(Log.WARN, e.toString());
        }
        return -1;
    }

    @JavascriptInterface
    public String fsReadDir(String path) {
        List<String> list = new ArrayList<>();
        try {
            File[] files = resolveAllowedPath(path).toFile().listFiles();
            if (files != null) {
                for (File file : files) list.add(file.getName());
            }
        } catch (IOException e) {
            Debug.i().log(Log.WARN, e.toString());
        }
        return String.join(":", list);
    }

    @JavascriptInterface
    public void fsMkDir(String path) {
        try {
            Files.createDirectory(resolveAllowedPath(path));
        } catch (IOException e) {
            Debug.i().log(Log.ERROR, e.toString());
        }
    }

    @JavascriptInterface
    public String fsReadFile(String path) {
        try {
            return mEncoder.encodeToString(Files.readAllBytes(resolveAllowedPath(path)));
        } catch (IOException e) {
            if (!(e instanceof NoSuchFileException)) {
                Debug.i().log(Log.ERROR, e.toString());
                e.printStackTrace();
            }
            return null;
        }
    }

    @JavascriptInterface
    public void fsWriteFile(String path, byte[] data) {
        try {
            if (data == null) throw new IOException("Missing file data");
            Files.write(resolveAllowedPath(path), data);
        } catch (IOException e) {
            Debug.i().log(Log.ERROR, e.toString());
            e.printStackTrace();
        }
    }

    @JavascriptInterface
    public void fsUnlink(String path) {
        try {
            Files.deleteIfExists(resolveAllowedPath(path));
        } catch (IOException e) {
            Debug.i().log(Log.ERROR, e.toString());
            e.printStackTrace();
        }
    }

    @JavascriptInterface
    public void fsRename(String path, String newPath) {
        try {
            Files.move(resolveAllowedPath(path), resolveAllowedPath(newPath));
        } catch (IOException e) {
            Debug.i().log(Log.ERROR, e.toString());
            e.printStackTrace();
        }
    }
}
