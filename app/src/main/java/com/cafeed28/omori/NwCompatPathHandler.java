package com.cafeed28.omori;

import android.content.res.AssetManager;
import android.util.Log;
import android.webkit.MimeTypeMap;
import android.webkit.WebResourceResponse;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;

import java.io.ByteArrayInputStream;
import java.io.FileNotFoundException;
import java.io.IOException;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.NoSuchFileException;
import java.nio.file.Paths;
import java.util.Arrays;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

public class NwCompatPathHandler {
    private final String TAG = this.getClass().getSimpleName();

    private final AssetManager mAssets;
    private final String mDirectory;

    // Install before game scripts so every Web Audio context can be tracked.
    private static final String AUDIO_LIFECYCLE_SCRIPT =
            "(function(){"
            + "if(window.__omoriAudioLifecycleInstalled)return;"
            + "window.__omoriAudioLifecycleInstalled=true;"
            + "var contexts=new Set(),resumeOnForeground=new Set(),paused=false;"
            + "function wrap(name){var Native=window[name];"
            + "if(typeof Native!=='function'||Native.__omoriWrapped)return;"
            + "var Wrapped=new Proxy(Native,{construct:function(target,args){"
            + "var context=Reflect.construct(target,args,target);contexts.add(context);"
            + "if(paused&&context.state!=='closed'){try{context.suspend().catch(function(){});}catch(e){}}"
            + "return context;}});"
            + "try{Object.defineProperty(Wrapped,'__omoriWrapped',{value:true});window[name]=Wrapped;}catch(e){}"
            + "}"
            + "wrap('AudioContext');"
            + "if(window.AudioContext)window.webkitAudioContext=window.AudioContext;"
            + "window.addEventListener('omori-native-pause',function(){"
            + "if(paused)return;paused=true;"
            + "contexts.forEach(function(context){"
            + "if(context.state==='running'||context.state==='suspending')resumeOnForeground.add(context);"
            + "if(context.state!=='closed'){try{context.suspend().catch(function(){});}catch(e){}}"
            + "});"
            + "});"
            + "window.addEventListener('omori-native-resume',function(){"
            + "if(!paused)return;paused=false;"
            + "var pending=Array.from(resumeOnForeground);resumeOnForeground.clear();"
            + "pending.forEach(function(context){if(context.state!=='closed'&&context.state!=='running'){"
            + "try{context.resume().catch(function(){});}catch(e){}}});"
            + "});"
            + "})();";

    private static InputStream injectAudioLifecycle(InputStream source) throws IOException {
        byte[] original;
        try (InputStream input = source) {
            original = input.readAllBytes();
        }
        String html = new String(original, StandardCharsets.UTF_8);
        Matcher head = Pattern.compile("(?i)<head\\b[^>]*>").matcher(html);
        if (!head.find()) return new ByteArrayInputStream(original);

        String scriptTag = "<script>" + AUDIO_LIFECYCLE_SCRIPT + "</script>";
        StringBuffer injected = new StringBuffer(html.length() + scriptTag.length());
        head.appendReplacement(injected, Matcher.quoteReplacement(head.group() + scriptTag));
        head.appendTail(injected);
        return new ByteArrayInputStream(injected.toString().getBytes(StandardCharsets.UTF_8));
    }

    private static final List<String> mOneLoaderBlockList = Arrays.asList(
            "js/libs/pixi.js",
            "js/libs/pixi-tilemap.js",
            "js/libs/pixi-picture.js"
    );

    public NwCompatPathHandler(AssetManager assets, String directory) {
        mAssets = assets;
        mDirectory = directory;
    }

    private static String getMimeType(@NonNull String path) {
        int lastIndexOf = path.lastIndexOf(".");
        String extension = "";
        if (lastIndexOf != -1) {
            extension = path.substring(lastIndexOf + 1).toLowerCase();
        }

        return MimeTypeMap.getSingleton().getMimeTypeFromExtension(extension);
    }

    @Nullable
    private InputStream handleGame(String path) {
        try {
            if (mDirectory == null || mDirectory.isEmpty()) return null;
            Path root = Paths.get(mDirectory).toRealPath();
            Path candidate = root.resolve(path).normalize();
            if (!candidate.startsWith(root)) {
                Debug.i().log(Log.WARN, "blocked game resource path outside game directory: %s", path);
                return null;
            }
            // Resolve symlinks as well as '..' segments before opening the file.
            Path resolved = candidate.toRealPath();
            if (!resolved.startsWith(root)) {
                Debug.i().log(Log.WARN, "blocked game resource symlink outside game directory: %s", path);
                return null;
            }
            return Files.newInputStream(resolved);
        } catch (IOException e) {
            if (!(e instanceof NoSuchFileException)) {
                Debug.i().log(Log.ERROR, e.toString());
                e.printStackTrace();
            }
        }
        return null;
    }

    @Nullable
    private InputStream handleAsset(String path) {
        InputStream is = null;

        if (BuildConfig.DEBUG) {
            try {
                is = Files.newInputStream(Paths.get(mDirectory, "assets", path));
            } catch (IOException e) {
                if (!(e instanceof NoSuchFileException)) {
                    Debug.i().log(Log.ERROR, e.toString());
                    e.printStackTrace();
                }
            }
        }

        if (is == null) {
            try {
                is = mAssets.open(path);
            } catch (IOException e) {
                if (!(e instanceof FileNotFoundException)) {
                    Debug.i().log(Log.ERROR, e.toString());
                    e.printStackTrace();
                }
            }
        }

        return is;
    }

    public WebResourceResponse handle(String path, boolean oneLoader) {
        if (path == null || path.isEmpty()) return null;
        Path relative;
        try {
            relative = Paths.get(path).normalize();
        } catch (RuntimeException invalidPath) {
            Debug.i().log(Log.WARN, "blocked invalid game resource path: %s", path);
            return null;
        }
        if (relative.isAbsolute() || relative.startsWith("..")) {
            Debug.i().log(Log.WARN, "blocked game resource traversal: %s", path);
            return null;
        }
        path = relative.toString();
        boolean block = false;
        if (oneLoader) {
            block = mOneLoaderBlockList.contains(path);
            path = path.replace("index.html", "index-oneloader.html");
        }

        InputStream is;
        if (block) {
            is = new ByteArrayInputStream("".getBytes(StandardCharsets.UTF_8));
        } else {
            is = handleAsset(path);
            if (is == null) is = handleGame(path);
            if (is == null) {
                Debug.i().log(Log.INFO, "%s: file not found: '%s' ('%s')", TAG, path, mDirectory);
                return null;
            }
        }

        if ("index.html".equals(path) || "index-oneloader.html".equals(path)) {
            try {
                is = injectAudioLifecycle(is);
            } catch (IOException e) {
                Debug.i().log(Log.WARN, "could not inject Web Audio lifecycle handler: %s", e.toString());
            }
        }

        Map<String, String> headers = new HashMap<>(2);
        headers.put("Pragma", "no-cache");
        headers.put("Cache-Control", "no-cache");

        WebResourceResponse response = new WebResourceResponse(getMimeType(path), null, is);
        response.setResponseHeaders(headers);
        return response;
    }
}