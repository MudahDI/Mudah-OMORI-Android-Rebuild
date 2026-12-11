package com.cafeed28.omori;

import android.app.Activity;
import android.app.AlertDialog;
import android.content.ContentUris;
import android.content.Intent;
import android.content.res.Configuration;
import android.database.Cursor;
import android.graphics.Bitmap;
import android.graphics.BitmapFactory;
import android.graphics.Typeface;
import android.net.Uri;
import android.os.Build;
import android.os.Bundle;
import android.provider.MediaStore;
import android.view.View;
import android.view.ViewGroup;
import android.widget.BaseAdapter;
import android.widget.GridView;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.TextView;
import android.widget.Toast;

import android.util.LruCache;

import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

import java.io.InputStream;
import java.util.ArrayList;
import java.util.List;

public class ScreenshotGalleryActivity extends Activity {
    private final List<Uri> images = new ArrayList<>();
    private GridView grid;
    private TextView empty;
    private final ExecutorService imageExecutor = Executors.newFixedThreadPool(2);
    private final LruCache<String, Bitmap> thumbnailCache =
            new LruCache<String, Bitmap>((int) Math.max(1024, Runtime.getRuntime().maxMemory() / 8192)) {
                @Override protected int sizeOf(String key, Bitmap value) {
                    return Math.max(1, value.getByteCount() / 1024);
                }
            };

    private int dp(float value) { return Math.round(value * getResources().getDisplayMetrics().density); }

    private boolean isDarkTheme() {
        return (getResources().getConfiguration().uiMode & Configuration.UI_MODE_NIGHT_MASK)
                == Configuration.UI_MODE_NIGHT_YES;
    }

    @Override
    protected void onCreate(Bundle state) {
        super.onCreate(state);
        getWindow().setStatusBarColor(getColor(R.color.app_background));
        getWindow().setNavigationBarColor(getColor(R.color.app_background));
        getWindow().getDecorView().setSystemUiVisibility(isDarkTheme() ? 0
                : View.SYSTEM_UI_FLAG_LIGHT_STATUS_BAR | View.SYSTEM_UI_FLAG_LIGHT_NAVIGATION_BAR);

        LinearLayout page = new LinearLayout(this);
        page.setOrientation(LinearLayout.VERTICAL);
        page.setPadding(dp(16), dp(18), dp(16), dp(12));
        page.setBackgroundColor(getColor(R.color.app_background));

        TextView eyebrow = new TextView(this);
        eyebrow.setText("YOUR COLLECTION");
        eyebrow.setTextColor(getColor(R.color.app_accent));
        eyebrow.setTextSize(11);
        eyebrow.setLetterSpacing(0.12f);
        eyebrow.setTypeface(null, Typeface.BOLD);
        page.addView(eyebrow);

        TextView title = new TextView(this);
        title.setText("Screenshot Gallery");
        title.setTextColor(getColor(R.color.app_text_primary));
        title.setTextSize(26);
        title.setTypeface(null, Typeface.BOLD);
        title.setPadding(0, dp(5), 0, dp(3));
        page.addView(title);

        TextView hint = new TextView(this);
        hint.setText("Tap to preview · Long-press to share or delete");
        hint.setTextColor(getColor(R.color.app_text_secondary));
        hint.setTextSize(12);
        page.addView(hint);

        empty = new TextView(this);
        empty.setText("No screenshots yet. Take one from the in-game menu.");
        empty.setTextColor(getColor(R.color.app_text_secondary));
        empty.setTextSize(14);
        empty.setGravity(17);
        page.addView(empty, new LinearLayout.LayoutParams(-1, 0, 1));

        grid = new GridView(this);
        grid.setNumColumns(2);
        grid.setHorizontalSpacing(dp(10));
        grid.setVerticalSpacing(dp(10));
        grid.setStretchMode(GridView.STRETCH_COLUMN_WIDTH);
        grid.setSelector(android.R.color.transparent);
        page.addView(grid, new LinearLayout.LayoutParams(-1, 0, 1));
        setContentView(page);

        grid.setOnItemClickListener((parent, view, position, id) -> showPreview(position));
        grid.setOnItemLongClickListener((parent, view, position, id) -> {
            showActions(position);
            return true;
        });
        loadImages();
    }

    @Override protected void onResume() { super.onResume(); if (grid != null) loadImages(); }

    private void loadImages() {
        images.clear();
        Uri collection = MediaStore.Images.Media.EXTERNAL_CONTENT_URI;
        String[] projection;
        String selection;
        String[] args;
        if (Build.VERSION.SDK_INT >= 29) {
            projection = new String[]{MediaStore.Images.Media._ID, MediaStore.Images.Media.RELATIVE_PATH};
            selection = MediaStore.Images.Media.RELATIVE_PATH + "=?";
            args = new String[]{"Pictures/OMORI Android/"};
        } else {
            projection = new String[]{MediaStore.Images.Media._ID, MediaStore.Images.Media.DATA};
            selection = MediaStore.Images.Media.DATA + " LIKE ?";
            args = new String[]{"%/Pictures/OMORI Android/%"};
        }
        try (Cursor cursor = getContentResolver().query(collection, projection, selection, args, MediaStore.Images.Media.DATE_ADDED + " DESC")) {
            if (cursor != null) {
                int idColumn = cursor.getColumnIndexOrThrow(MediaStore.Images.Media._ID);
                while (cursor.moveToNext()) {
                    long id = cursor.getLong(idColumn);
                    images.add(ContentUris.withAppendedId(collection, id));
                }
            }
        } catch (Exception e) {
            Toast.makeText(this, "Could not read screenshot folder: " + e.getMessage(), Toast.LENGTH_LONG).show();
        }
        empty.setVisibility(images.isEmpty() ? View.VISIBLE : View.GONE);
        grid.setVisibility(images.isEmpty() ? View.GONE : View.VISIBLE);
        grid.setAdapter(new ImageAdapter());
    }

    private Bitmap thumbnail(Uri uri) {
        return decodeSampled(uri, dp(300), dp(300));
    }

    private Bitmap decodeSampled(Uri uri, int maxWidth, int maxHeight) {
        try {
            BitmapFactory.Options bounds = new BitmapFactory.Options();
            bounds.inJustDecodeBounds = true;
            try (InputStream input = getContentResolver().openInputStream(uri)) {
                if (input == null) return null;
                BitmapFactory.decodeStream(input, null, bounds);
            }
            int sample = 1;
            while (bounds.outWidth / (sample * 2) >= maxWidth
                    || bounds.outHeight / (sample * 2) >= maxHeight) {
                sample *= 2;
            }
            BitmapFactory.Options options = new BitmapFactory.Options();
            options.inSampleSize = sample;
            options.inPreferredConfig = Bitmap.Config.RGB_565;
            try (InputStream input = getContentResolver().openInputStream(uri)) {
                return input == null ? null : BitmapFactory.decodeStream(input, null, options);
            }
        } catch (Exception ignored) {
            return null;
        }
    }

    private void showPreview(int position) {
        Uri uri = images.get(position);
        ImageView image = new ImageView(this);
        image.setAdjustViewBounds(true);
        image.setScaleType(ImageView.ScaleType.FIT_CENTER);
        image.setMinimumWidth(dp(240));
        image.setMinimumHeight(dp(180));
        image.setTag(uri.toString());
        new AlertDialog.Builder(this).setView(image).setPositiveButton("Close", null).show();

        int maxWidth = Math.max(480, getResources().getDisplayMetrics().widthPixels);
        int maxHeight = Math.max(480, getResources().getDisplayMetrics().heightPixels);
        imageExecutor.execute(() -> {
            Bitmap bitmap = decodeSampled(uri, maxWidth, maxHeight);
            runOnUiThread(() -> {
                if (bitmap != null && !isFinishing() && !isDestroyed()
                        && uri.toString().equals(image.getTag())) {
                    image.setImageBitmap(bitmap);
                }
            });
        });
    }

    private void showActions(int position) {
        Uri uri = images.get(position);
        new AlertDialog.Builder(this)
                .setItems(new String[]{"Share", "Delete"}, (dialog, which) -> {
                    if (which == 0) {
                        Intent share = new Intent(Intent.ACTION_SEND);
                        share.setType("image/*");
                        share.putExtra(Intent.EXTRA_STREAM, uri);
                        share.addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION);
                        startActivity(Intent.createChooser(share, "Share screenshot"));
                    } else {
                        new AlertDialog.Builder(this)
                                .setMessage("Delete this screenshot?")
                                .setPositiveButton("Delete", (d, w) -> {
                                    getContentResolver().delete(uri, null, null);
                                    loadImages();
                                })
                                .setNegativeButton("Cancel", null)
                                .show();
                    }
                }).show();
    }

    @Override
    protected void onDestroy() {
        imageExecutor.shutdownNow();
        thumbnailCache.evictAll();
        super.onDestroy();
    }

    private class ImageAdapter extends BaseAdapter {
        @Override public int getCount() { return images.size(); }
        @Override public Object getItem(int position) { return images.get(position); }
        @Override public long getItemId(int position) { return position; }
        @Override public View getView(int position, View convertView, ViewGroup parent) {
            ImageView image = convertView instanceof ImageView ? (ImageView) convertView : new ImageView(ScreenshotGalleryActivity.this);
            image.setLayoutParams(new GridView.LayoutParams(-1, dp(150)));
            image.setScaleType(ImageView.ScaleType.CENTER_CROP);
            image.setBackgroundResource(R.drawable.bg_collection_card);
            image.setPadding(dp(2), dp(2), dp(2), dp(2));
            Uri uri = images.get(position);
            String key = uri.toString();
            image.setTag(key);
            Bitmap cached = thumbnailCache.get(key);
            image.setImageBitmap(cached);
            if (cached == null) {
                image.setImageDrawable(null);
                imageExecutor.execute(() -> {
                    Bitmap decoded = thumbnail(uri);
                    if (decoded != null) thumbnailCache.put(key, decoded);
                    runOnUiThread(() -> {
                        if (!isFinishing() && !isDestroyed() && key.equals(image.getTag())) {
                            image.setImageBitmap(decoded);
                        }
                    });
                });
            }
            return image;
        }
    }
}