package com.cafeed28.omori;

import android.app.Activity;
import android.app.AlertDialog;
import android.content.ContentUris;
import android.content.Intent;
import android.database.Cursor;
import android.graphics.Bitmap;
import android.graphics.BitmapFactory;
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

import java.io.InputStream;
import java.util.ArrayList;
import java.util.List;

public class ScreenshotGalleryActivity extends Activity {
    private final List<Uri> images = new ArrayList<>();
    private GridView grid;
    private TextView empty;

    private int dp(float value) { return Math.round(value * getResources().getDisplayMetrics().density); }

    @Override
    protected void onCreate(Bundle state) {
        super.onCreate(state);
        getWindow().setStatusBarColor(0xFFF2EFE6);
        getWindow().setNavigationBarColor(0xFFF2EFE6);
        getWindow().getDecorView().setSystemUiVisibility(0x00002000 | 0x00000010);

        LinearLayout page = new LinearLayout(this);
        page.setOrientation(LinearLayout.VERTICAL);
        page.setPadding(dp(16), dp(18), dp(16), dp(12));
        page.setBackgroundColor(0xFFF2EFE6);
        TextView eyebrow = new TextView(this);
        eyebrow.setText("YOUR COLLECTION");
        eyebrow.setTextColor(0xFFD95C59);
        eyebrow.setTextSize(11);
        eyebrow.setLetterSpacing(0.12f);
        eyebrow.setTypeface(null, 1);
        page.addView(eyebrow);
        TextView title = new TextView(this);
        title.setText("Screenshot Gallery");
        title.setTextColor(0xFF20232B);
        title.setTextSize(26);
        title.setTypeface(null, 1);
        title.setPadding(0, dp(5), 0, dp(3));
        page.addView(title);
        TextView hint = new TextView(this);
        hint.setText("Long-press an image to share or delete it.");
        hint.setTextColor(0xFF666A73);
        hint.setTextSize(12);
        page.addView(hint);

        empty = new TextView(this);
        empty.setText("No screenshots yet. Take one from the in-game menu.");
        empty.setTextColor(0xFF666A73);
        empty.setTextSize(14);
        empty.setGravity(17);
        page.addView(empty, new LinearLayout.LayoutParams(-1, 0, 1));

        grid = new GridView(this);
        grid.setNumColumns(2);
        grid.setHorizontalSpacing(dp(8));
        grid.setVerticalSpacing(dp(8));
        grid.setStretchMode(GridView.STRETCH_COLUMN_WIDTH);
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
        try (InputStream input = getContentResolver().openInputStream(uri)) {
            BitmapFactory.Options options = new BitmapFactory.Options();
            options.inSampleSize = 4;
            return BitmapFactory.decodeStream(input, null, options);
        } catch (Exception ignored) { return null; }
    }

    private void showPreview(int position) {
        ImageView image = new ImageView(this);
        image.setAdjustViewBounds(true);
        image.setScaleType(ImageView.ScaleType.FIT_CENTER);
        image.setImageURI(images.get(position));
        new AlertDialog.Builder(this).setView(image).setPositiveButton("Close", null).show();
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

    private class ImageAdapter extends BaseAdapter {
        @Override public int getCount() { return images.size(); }
        @Override public Object getItem(int position) { return images.get(position); }
        @Override public long getItemId(int position) { return position; }
        @Override public View getView(int position, View convertView, ViewGroup parent) {
            ImageView image = convertView instanceof ImageView ? (ImageView) convertView : new ImageView(ScreenshotGalleryActivity.this);
            image.setLayoutParams(new GridView.LayoutParams(-1, dp(150)));
            image.setScaleType(ImageView.ScaleType.CENTER_CROP);
            image.setBackgroundColor(0xFF20232B);
            Bitmap bitmap = thumbnail(images.get(position));
            image.setImageBitmap(bitmap);
            return image;
        }
    }
}
