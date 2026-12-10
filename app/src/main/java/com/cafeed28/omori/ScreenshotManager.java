package com.cafeed28.omori;

import android.app.Activity;
import android.content.ContentValues;
import android.graphics.Bitmap;
import android.graphics.PixelCopy;
import android.net.Uri;
import android.os.Build;
import android.os.Environment;
import android.os.Handler;
import android.os.Looper;
import android.provider.MediaStore;
import android.widget.Toast;

import java.io.File;
import java.io.FileOutputStream;
import java.io.OutputStream;
import java.text.SimpleDateFormat;
import java.util.Date;
import java.util.Locale;

public final class ScreenshotManager {
    private ScreenshotManager() {}

    public static void capture(Activity activity) {
        int width = activity.getWindow().getDecorView().getWidth();
        int height = activity.getWindow().getDecorView().getHeight();
        if (width <= 0 || height <= 0) {
            Toast.makeText(activity, "Screenshot unavailable", Toast.LENGTH_SHORT).show();
            return;
        }
        Bitmap bitmap = Bitmap.createBitmap(width, height, Bitmap.Config.ARGB_8888);
        PixelCopy.request(activity.getWindow(), bitmap, result -> {
            if (result != PixelCopy.SUCCESS) {
                bitmap.recycle();
                Toast.makeText(activity, "Screenshot failed (" + result + ")", Toast.LENGTH_LONG).show();
                return;
            }
            try {
                Uri saved = save(activity, bitmap);
                if (saved == null) throw new IllegalStateException("Storage provider returned no image");
                AchievementManager.unlock(activity, "photographer");
                Toast.makeText(activity, "Screenshot saved to Pictures/OMORI Android", Toast.LENGTH_SHORT).show();
            } catch (Exception error) {
                Toast.makeText(activity, "Could not save screenshot: " + error.getMessage(), Toast.LENGTH_LONG).show();
            } finally {
                bitmap.recycle();
            }
        }, new Handler(Looper.getMainLooper()));
    }

    private static Uri save(Activity activity, Bitmap bitmap) throws Exception {
        String stamp = new SimpleDateFormat("yyyyMMdd_HHmmss", Locale.US).format(new Date());
        String name = "OMORI_" + stamp + ".png";
        if (Build.VERSION.SDK_INT >= 29) {
            ContentValues values = new ContentValues();
            values.put(MediaStore.Images.Media.DISPLAY_NAME, name);
            values.put(MediaStore.Images.Media.MIME_TYPE, "image/png");
            values.put(MediaStore.Images.Media.RELATIVE_PATH, Environment.DIRECTORY_PICTURES + "/OMORI Android");
            values.put(MediaStore.Images.Media.IS_PENDING, 1);
            Uri uri = activity.getContentResolver().insert(MediaStore.Images.Media.EXTERNAL_CONTENT_URI, values);
            if (uri == null) return null;
            try (OutputStream output = activity.getContentResolver().openOutputStream(uri)) {
                if (output == null || !bitmap.compress(Bitmap.CompressFormat.PNG, 100, output)) {
                    throw new IllegalStateException("Image encoding failed");
                }
            } catch (Exception e) {
                activity.getContentResolver().delete(uri, null, null);
                throw e;
            }
            ContentValues ready = new ContentValues();
            ready.put(MediaStore.Images.Media.IS_PENDING, 0);
            activity.getContentResolver().update(uri, ready, null, null);
            return uri;
        }
        File directory = new File(Environment.getExternalStoragePublicDirectory(Environment.DIRECTORY_PICTURES), "OMORI Android");
        if (!directory.exists() && !directory.mkdirs()) throw new IllegalStateException("Cannot create screenshot folder");
        File file = new File(directory, name);
        try (FileOutputStream output = new FileOutputStream(file)) {
            bitmap.compress(Bitmap.CompressFormat.PNG, 100, output);
        }
        activity.sendBroadcast(new android.content.Intent(android.content.Intent.ACTION_MEDIA_SCANNER_SCAN_FILE, Uri.fromFile(file)));
        return Uri.fromFile(file);
    }
}
