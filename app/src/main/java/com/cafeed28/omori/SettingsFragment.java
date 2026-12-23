package com.cafeed28.omori;

import android.Manifest;
import android.app.Activity;
import android.app.Dialog;
import android.content.Context;
import android.database.Cursor;
import android.content.Intent;
import android.content.SharedPreferences;
import android.content.pm.PackageManager;
import android.net.Uri;
import android.os.Build;
import android.os.Bundle;
import android.os.Environment;
import android.provider.Settings;
import android.provider.DocumentsContract;
import android.util.Log;
import android.view.View;
import android.widget.Toast;
import android.widget.SeekBar;
import android.widget.LinearLayout;
import android.widget.TextView;
import android.widget.CheckBox;

import androidx.activity.result.ActivityResultLauncher;
import androidx.activity.result.contract.ActivityResultContracts;
import androidx.annotation.NonNull;
import androidx.appcompat.app.AlertDialog;
import androidx.preference.Preference;
import androidx.preference.PreferenceFragmentCompat;
import androidx.preference.PreferenceManager;

import org.json.JSONObject;

import java.io.File;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Paths;
import java.util.Arrays;

public class SettingsFragment extends PreferenceFragmentCompat {
    public interface OnPreferencesUpdateListener {
        void onPreferencesUpdate(SharedPreferences preferences);
    }

    private OnPreferencesUpdateListener mListener;
    private final SharedPreferences.OnSharedPreferenceChangeListener prefListener =
            (preferences, key) -> updatePreferences(preferences);

    public static String PREFERENCE_DIRECTORY;
    public static String PREFERENCE_KEY;
    public static String PREFERENCE_ONELOADER;
    public static String PREFERENCE_LOGS;
    public static String PREFERENCE_LOGS_CLEAR;
    public static String PREFERENCE_MOD_MANAGER;
    public static String PREFERENCE_SAVE_MANAGER;

    private SharedPreferences mPreferences;
    private ActivityResultLauncher<Uri> mOpenDocumentTree;
    private ActivityResultLauncher<String> mRequestPermission;
    private Dialog mOneLoaderDialog;
    private Activity mActivity;

    public void setOnPreferencesUpdateListener(OnPreferencesUpdateListener listener) {
        mListener = listener;
    }

    @Override
    public void onAttach(@NonNull Context context) {
        super.onAttach(context);
        mActivity = getActivity();

        PREFERENCE_DIRECTORY = getString(R.string.preference_directory);
        PREFERENCE_KEY = getString(R.string.preference_key);
        PREFERENCE_ONELOADER = getString(R.string.preference_oneloader);
        PREFERENCE_LOGS = getString(R.string.preference_logs);
        PREFERENCE_LOGS_CLEAR = getString(R.string.preference_logs_clear);
        PREFERENCE_MOD_MANAGER = getString(R.string.preference_mod_manager);
        PREFERENCE_SAVE_MANAGER = getString(R.string.preference_save_manager);

        mPreferences = PreferenceManager.getDefaultSharedPreferences(context);
        mPreferences.registerOnSharedPreferenceChangeListener(prefListener);

        mOpenDocumentTree = registerForActivityResult(new ActivityResultContracts.OpenDocumentTree(), uri -> {
            if (uri == null) return;

            try {
                // Keep the SAF grant for future access, even though the current game
                // runtime uses a filesystem path after validating the selected volume.
                try {
                    context.getContentResolver().takePersistableUriPermission(
                            uri,
                            Intent.FLAG_GRANT_READ_URI_PERMISSION | Intent.FLAG_GRANT_WRITE_URI_PERMISSION
                    );
                } catch (SecurityException grantError) {
                    Log.w("omori", "Could not persist folder picker permission", grantError);
                }

                if (!DocumentsContract.isTreeUri(uri)
                        || !"com.android.externalstorage.documents".equals(uri.getAuthority())) {
                    Toast.makeText(context,
                            "Please choose a folder from Internal storage or an SD card.",
                            Toast.LENGTH_LONG).show();
                    return;
                }

                String selectedDocumentId = DocumentsContract.getTreeDocumentId(uri);
                if (selectedDocumentId == null || !isSafDirectory(context, uri, selectedDocumentId)) {
                    Toast.makeText(context, "The selected folder could not be read through Android's folder access.", Toast.LENGTH_LONG).show();
                    return;
                }

                // Validate through SAF; File.canRead() does not test a SAF grant.
                String gameDocumentId = selectedDocumentId;
                Uri indexUri = findSafChild(context, uri, gameDocumentId, "index.html", false);
                if (indexUri == null) {
                    String wwwDocumentId = findSafChildDocumentId(context, uri, gameDocumentId, "www", true);
                    if (wwwDocumentId != null) {
                        Uri wwwIndex = findSafChild(context, uri, wwwDocumentId, "index.html", false);
                        if (wwwIndex != null) {
                            gameDocumentId = wwwDocumentId;
                            indexUri = wwwIndex;
                        }
                    }
                }

                if (indexUri == null || !isSafFileReadable(context, indexUri)) {
                    Toast.makeText(context,
                            "OMORI game files not found or index.html is unreadable. Select the folder containing index.html, or its OMORI parent folder.",
                            Toast.LENGTH_LONG).show();
                    return;
                }

                // NWCompat currently uses filesystem paths, so map the validated
                // external-storage document ID to its mounted path for game runtime.
                int separator = gameDocumentId.indexOf(':');
                if (separator <= 0) {
                    Toast.makeText(context, "Unable to resolve the selected storage volume.", Toast.LENGTH_LONG).show();
                    return;
                }
                String volumeId = gameDocumentId.substring(0, separator);
                String relativePath = gameDocumentId.substring(separator + 1);
                File volumeRoot = "primary".equalsIgnoreCase(volumeId)
                        ? Environment.getExternalStorageDirectory()
                        : new File("/storage", volumeId);
                File canonicalRoot = volumeRoot.getCanonicalFile();
                File gameDirectory = relativePath.isEmpty()
                        ? canonicalRoot
                        : new File(canonicalRoot, relativePath).getCanonicalFile();
                if (!gameDirectory.toPath().startsWith(canonicalRoot.toPath())) {
                    Toast.makeText(context, "The selected folder resolves outside its storage volume.", Toast.LENGTH_LONG).show();
                    return;
                }

                String directory = gameDirectory.getAbsolutePath();
                Uri gameTreeUri = DocumentsContract.buildTreeDocumentUri(uri.getAuthority(), gameDocumentId);
                mPreferences.edit()
                        .putString(PREFERENCE_DIRECTORY, directory)
                        .putString("game_directory_tree_uri", gameTreeUri.toString())
                        .apply();

                Log.i("omori", "Selected game directory: " + directory);
                updatePreferences(mPreferences);
                Toast.makeText(context, "Game folder added successfully.", Toast.LENGTH_SHORT).show();
            } catch (Exception e) {
                Log.e("omori", "Failed to process selected game folder", e);
                Toast.makeText(context,
                        "Could not add game folder: " + e.getClass().getSimpleName()
                                + (e.getMessage() == null ? "" : " — " + e.getMessage()),
                        Toast.LENGTH_LONG).show();
            }
        });

        mRequestPermission = registerForActivityResult(new ActivityResultContracts.RequestPermission(), granted -> {
            if (!granted) {
                Toast.makeText(mActivity, "Storage permission is required", Toast.LENGTH_LONG).show();
            } else {
                Toast.makeText(mActivity, "Storage access granted", Toast.LENGTH_SHORT).show();
            }
            updatePreferences(mPreferences);
        });

        mOneLoaderDialog = new AlertDialog.Builder(context)
                .setTitle("OneLoader is not installed")
                .setMessage("To use OneLoader, you must install it first")
                .setPositiveButton("Install", (d, w) -> startActivity(new Intent(Intent.ACTION_VIEW, Uri.parse("https://mods.one/mod/oneloader"))))
                .setNegativeButton("Cancel", (d, w) -> d.cancel())
                .create();
    }

    @Override
    public void onResume() {
        super.onResume();
        updatePreferences(mPreferences);
        androidx.recyclerview.widget.RecyclerView list = getListView();
        if (list != null) {
            list.setFocusable(true);
            list.setFocusableInTouchMode(false);
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) list.setDefaultFocusHighlightEnabled(true);
            list.post(() -> { if (isAdded() && list.isShown() && !list.hasFocus()) list.requestFocus(); });
            list.setOnKeyListener((view, keyCode, event) -> {
                if (event.getAction() == android.view.KeyEvent.ACTION_UP
                        && (keyCode == android.view.KeyEvent.KEYCODE_ESCAPE
                        || keyCode == android.view.KeyEvent.KEYCODE_BACK
                        || keyCode == android.view.KeyEvent.KEYCODE_BUTTON_B)) {
                    requireActivity().onBackPressed();
                    return true;
                }
                if (event.getAction() == android.view.KeyEvent.ACTION_UP
                        && keyCode == android.view.KeyEvent.KEYCODE_BUTTON_A) {
                    View focused = list.findFocus();
                    if (focused != null) focused.performClick();
                    return true;
                }
                return false;
            });
        }
    }

    @Override
    public void onCreatePreferences(Bundle savedInstanceState, String rootKey) {
        setPreferencesFromResource(R.xml.preferences, rootKey);
        Preference directoryPreference = findPreference(PREFERENCE_DIRECTORY);
        Preference oneLoaderPreference = findPreference(PREFERENCE_ONELOADER);
        Preference logsPreference = findPreference(PREFERENCE_LOGS);
        Preference logsClearPreference = findPreference(PREFERENCE_LOGS_CLEAR);
        Preference modManagerPreference = findPreference(PREFERENCE_MOD_MANAGER);
        Preference saveManagerPreference = findPreference(PREFERENCE_SAVE_MANAGER);
        Preference visualPreference = findPreference("visual_enhancement");
        if (visualPreference != null) visualPreference.setOnPreferenceClickListener(preference -> {
            showVisualEnhancement();
            return true;
        });
        Preference galleryPreference = findPreference("screenshot_gallery");
        Preference achievementsPreference = findPreference("local_achievements");
        if (directoryPreference == null || oneLoaderPreference == null || logsPreference == null
                || logsClearPreference == null || modManagerPreference == null || saveManagerPreference == null) return;

        // SAF folder selection does not require broad all-files access.
        directoryPreference.setOnPreferenceClickListener(preference -> {
            mOpenDocumentTree.launch(null);
            return true;
        });
        logsPreference.setOnPreferenceClickListener(preference -> {
            Debug.i().save(mActivity);
            return true;
        });
        modManagerPreference.setOnPreferenceClickListener(preference -> {
            if (ensureGameAccess(false)) showInstalledMods();
            return true;
        });
        if (galleryPreference != null) galleryPreference.setOnPreferenceClickListener(preference -> {
            startActivity(new Intent(requireContext(), ScreenshotGalleryActivity.class));
            return true;
        });
        if (achievementsPreference != null) achievementsPreference.setOnPreferenceClickListener(preference -> {
            startActivity(new Intent(requireContext(), AchievementActivity.class));
            return true;
        });
        saveManagerPreference.setOnPreferenceClickListener(preference -> {
            if (ensureGameAccess(false)) showSaveManager();
            return true;
        });
        logsClearPreference.setOnPreferenceClickListener(preference -> {
            Debug.i().clear(mActivity, true);
            Toast.makeText(mActivity, "Restart app now", Toast.LENGTH_LONG).show();
            mActivity.finishAndRemoveTask();
            return true;
        });
        // Enabling OneLoader only stores the user's preference.
        // File access and decryption prerequisites are checked when PLAY is pressed.
        oneLoaderPreference.setOnPreferenceChangeListener((preference, newValue) -> true);
        updatePreferences(mPreferences);
    }

    private void updatePreferences(SharedPreferences preferences) {
        if (mListener != null) mListener.onPreferencesUpdate(preferences);
        Preference directoryPreference = findPreference(PREFERENCE_DIRECTORY);
        Preference oneLoaderPreference = findPreference(PREFERENCE_ONELOADER);
        Preference logsPreference = findPreference(PREFERENCE_LOGS);
        Preference logsClearPreference = findPreference(PREFERENCE_LOGS_CLEAR);
        Preference modManagerPreference = findPreference(PREFERENCE_MOD_MANAGER);
        Preference saveManagerPreference = findPreference(PREFERENCE_SAVE_MANAGER);
        if (directoryPreference == null || oneLoaderPreference == null || logsPreference == null
                || logsClearPreference == null || modManagerPreference == null || saveManagerPreference == null) return;

        directoryPreference.setSummary(String.format("Current: %s", preferences.getString(PREFERENCE_DIRECTORY, "not set")));
        String gameDirectory = preferences.getString(PREFERENCE_DIRECTORY, null);
        boolean hasDirectory = gameDirectory != null && !gameDirectory.isEmpty();
        boolean hasAccess = checkPermissions(mActivity);
        // Keep feature rows tappable: explain missing prerequisites when selected.
        modManagerPreference.setEnabled(true);
        saveManagerPreference.setEnabled(true);
        modManagerPreference.setSummary(!hasDirectory ? "Tap to choose the game folder" :
                (!hasAccess ? "Tap to grant file access" : "Review mod folders detected by OneLoader"));
        saveManagerPreference.setSummary(!hasDirectory ? "Tap to choose the game folder" :
                (!hasAccess ? "Tap to grant file access" : "Create, review, and restore save backups"));
        oneLoaderPreference.setEnabled(true);
        if (!hasDirectory) oneLoaderPreference.setSummary("Tap to enable after choosing the game folder");
        else if (!hasAccess) oneLoaderPreference.setSummary("Tap to grant file access before enabling");
        else if (mPreferences.getString(PREFERENCE_KEY, "").isEmpty()) oneLoaderPreference.setSummary("Tap to enter the decryption key");
        else oneLoaderPreference.setSummary("Load compatible game mods at startup");

        boolean filesPermission = checkPermissions(mActivity);
        logsPreference.setEnabled(filesPermission);
        logsClearPreference.setEnabled(filesPermission);
    }



    private boolean ensureGameAccess(boolean requireKey) {
        String directory = mPreferences.getString(PREFERENCE_DIRECTORY, null);
        if (directory == null || directory.trim().isEmpty()) {
            new AlertDialog.Builder(requireContext())
                    .setTitle("Game folder required")
                    .setMessage("Choose the folder containing the game's index.html file first.")
                    .setPositiveButton("Choose folder", (dialog, which) -> mOpenDocumentTree.launch(null))
                    .setNegativeButton("Cancel", null)
                    .show();
            return false;
        }
        if (!checkPermissions(requireContext())) {
            new AlertDialog.Builder(requireContext())
                    .setTitle("File access required")
                    .setMessage("Allow OMORI Android to access game files before using this feature.")
                    .setPositiveButton("Grant access", (dialog, which) -> requestPermissions())
                    .setNegativeButton("Cancel", null)
                    .show();
            return false;
        }
        if (requireKey && mPreferences.getString(PREFERENCE_KEY, "").trim().isEmpty()) {
            new AlertDialog.Builder(requireContext())
                    .setTitle("Decryption key required")
                    .setMessage("Enter the game's decryption key before enabling OneLoader or starting the game.")
                    .setPositiveButton("Enter key", (dialog, which) -> {
                        Preference keyPreference = findPreference(PREFERENCE_KEY);
                        if (keyPreference != null) keyPreference.performClick();
                    })
                    .setNegativeButton("Cancel", null)
                    .show();
            return false;
        }
        return true;
    }

    public void showPlayRequirements() {
        ensureGameAccess(true);
    }

    private void showVisualEnhancement() {
        Context context = requireContext();
        SharedPreferences prefs = PreferenceManager.getDefaultSharedPreferences(context);
        LinearLayout panel = new LinearLayout(context);
        panel.setOrientation(LinearLayout.VERTICAL);
        int pad = Math.round(18 * getResources().getDisplayMetrics().density);
        panel.setPadding(pad, pad, pad, 0);

        int[] values = {
                prefs.getInt("visual_resolution_scale", 100),
                prefs.getInt("visual_saturation", 100),
                prefs.getInt("visual_contrast", 100),
                prefs.getInt("visual_brightness", 100)
        };
        String[] labels = {"Render scale", "Saturation", "Contrast", "Brightness"};
        int[][] ranges = {{50, 200}, {0, 200}, {50, 150}, {50, 150}};
        TextView[] valueLabels = new TextView[4];
        SeekBar[] sliders = new SeekBar[4];
        for (int i = 0; i < labels.length; i++) {
            TextView label = new TextView(context);
            label.setText(labels[i]);
            label.setTextSize(13);
            label.setPadding(0, dpVisual(7), 0, dpVisual(2));
            panel.addView(label);
            valueLabels[i] = new TextView(context);
            valueLabels[i].setText(i == 0 ? String.format(java.util.Locale.US, "%.2fx", values[i] / 100f) : values[i] + "%");
            valueLabels[i].setTextSize(11);
            panel.addView(valueLabels[i]);
            sliders[i] = new SeekBar(context);
            sliders[i].setMax(ranges[i][1] - ranges[i][0]);
            sliders[i].setProgress(Math.max(0, Math.min(sliders[i].getMax(), values[i] - ranges[i][0])));
            final int index = i;
            sliders[i].setOnSeekBarChangeListener(new SeekBar.OnSeekBarChangeListener() {
                @Override public void onProgressChanged(SeekBar bar, int progress, boolean fromUser) {
                    int value = ranges[index][0] + progress;
                    valueLabels[index].setText(index == 0
                            ? String.format(java.util.Locale.US, "%.2fx", value / 100f) : value + "%");
                }
                @Override public void onStartTrackingTouch(SeekBar bar) {}
                @Override public void onStopTrackingTouch(SeekBar bar) {}
            });
            panel.addView(sliders[i]);
        }
        CheckBox smoothing = new CheckBox(context);
        smoothing.setText("Smooth texture filtering");
        smoothing.setChecked(prefs.getBoolean("visual_smoothing", true));
        panel.addView(smoothing);

        new AlertDialog.Builder(context)
                .setTitle("Visual Enhancement")
                .setView(panel)
                .setNeutralButton("Reset", (dialog, which) -> {
                    prefs.edit().putInt("visual_resolution_scale", 100)
                            .putInt("visual_saturation", 100).putInt("visual_contrast", 100)
                            .putInt("visual_brightness", 100).putBoolean("visual_smoothing", true).apply();
                    Toast.makeText(context, "Visual settings reset. Restart the game to apply.", Toast.LENGTH_SHORT).show();
                })
                .setNegativeButton("Cancel", null)
                .setPositiveButton("Save", (dialog, which) -> {
                    prefs.edit()
                            .putInt("visual_resolution_scale", 50 + sliders[0].getProgress())
                            .putInt("visual_saturation", sliders[1].getProgress())
                            .putInt("visual_contrast", 50 + sliders[2].getProgress())
                            .putInt("visual_brightness", 50 + sliders[3].getProgress())
                            .putBoolean("visual_smoothing", smoothing.isChecked()).apply();
                    Toast.makeText(context, "Visual settings saved. Restart the game to apply.", Toast.LENGTH_SHORT).show();
                })
                .show();
    }

    private int dpVisual(float value) {
        return Math.round(value * getResources().getDisplayMetrics().density);
    }

    private void showSaveManager() {
        java.util.List<File> backups = SaveManager.listBackups(requireContext());
        CharSequence[] labels = new CharSequence[backups.size()];
        for (int i = 0; i < backups.size(); i++) {
            File backup = backups.get(i);
            labels[i] = java.text.DateFormat.getDateTimeInstance().format(
                    new java.util.Date(backup.lastModified())) + "  ·  " + backup.getName();
        }
        AlertDialog dialog = new AlertDialog.Builder(requireContext())
                .setTitle("Save Backup Manager")
                .setItems(labels, (d, which) -> confirmRestore(backups.get(which)))
                .setPositiveButton("Backup Now", (d, which) -> createManualBackup())
                .setNegativeButton("Close", null)
                .create();
        dialog.show();
        if (backups.isEmpty()) {
            dialog.setMessage("No backups yet. Select Backup Now to create the first snapshot.");
        }
    }

    private void createManualBackup() {
        Context appContext = requireContext().getApplicationContext();
        new Thread(() -> {
            File backup = null;
            String error = null;
            try {
                backup = SaveManager.createBackup(appContext, "manual");
            } catch (Exception e) {
                error = e.getMessage();
            }
            final File result = backup;
            final String failure = error;
            if (mActivity != null) mActivity.runOnUiThread(() -> {
                if (failure != null) {
                    Toast.makeText(mActivity, "Backup failed: " + failure, Toast.LENGTH_LONG).show();
                } else if (result == null) {
                    Toast.makeText(mActivity, "No save data found yet.", Toast.LENGTH_LONG).show();
                } else {
                    Toast.makeText(mActivity, "Backup created: " + result.getName(), Toast.LENGTH_LONG).show();
                }
            });
        }).start();
    }

    private void showBackupList() {
        java.util.List<File> backups = SaveManager.listBackups(requireContext());
        if (backups.isEmpty()) {
            new AlertDialog.Builder(requireContext())
                    .setTitle("Restore backup")
                    .setMessage("No backups are available yet.")
                    .setPositiveButton("Close", null)
                    .show();
            return;
        }

        CharSequence[] labels = new CharSequence[backups.size()];
        for (int i = 0; i < backups.size(); i++) {
            File backup = backups.get(i);
            labels[i] = java.text.DateFormat.getDateTimeInstance().format(
                    new java.util.Date(backup.lastModified())) + "  ·  " + backup.getName();
        }
        new AlertDialog.Builder(requireContext())
                .setTitle("Choose a backup")
                .setItems(labels, (dialog, which) -> confirmRestore(backups.get(which)))
                .setNegativeButton("Close", null)
                .show();
    }

    private void confirmRestore(File backup) {
        new AlertDialog.Builder(requireContext())
                .setTitle("Restore save backup?")
                .setMessage("The current game save files will be replaced. A safety backup will be created first. NWCompat settings will be preserved.\n\n" + backup.getName())
                .setPositiveButton("Restore", (dialog, which) -> {
                    Context appContext = requireContext().getApplicationContext();
                    new Thread(() -> {
                        String error = null;
                        try {
                            SaveManager.restoreBackup(appContext, backup);
                        } catch (Exception e) {
                            error = e.getMessage();
                        }
                        final String failure = error;
                        if (mActivity != null) mActivity.runOnUiThread(() -> {
                            String message = failure == null ? "Save backup restored. Restart the game to apply it." : "Restore failed: " + failure;
                            Toast.makeText(mActivity, message, Toast.LENGTH_LONG).show();
                        });
                    }).start();
                })
                .setNegativeButton("Cancel", null)
                .show();
    }

    private void showInstalledMods() {
        String directory = mPreferences.getString(PREFERENCE_DIRECTORY, null);
        if (directory == null || directory.isEmpty()) return;
        File modsDirectory = new File(directory, "mods");
        File[] entries = modsDirectory.listFiles();
        StringBuilder report = new StringBuilder();
        int count = 0;
        if (entries != null) {
            Arrays.sort(entries, (a, b) -> a.getName().compareToIgnoreCase(b.getName()));
            for (File entry : entries) {
                if (!entry.isDirectory()) continue;
                File metadata = new File(entry, "mod.json");
                if (!metadata.isFile()) continue;
                try {
                    JSONObject json = new JSONObject(new String(Files.readAllBytes(metadata.toPath()), StandardCharsets.UTF_8));
                    String name = json.optString("name", "");
                    if (name.isEmpty()) name = json.optString("title", "");
                    if (name.isEmpty()) name = json.optString("id", entry.getName());
                    String version = json.optString("version", "");
                    report.append("• ").append(name);
                    if (!version.isEmpty()) report.append(" v").append(version);
                    report.append("\n");
                } catch (Exception e) {
                    report.append("• ").append(entry.getName()).append(" (metadata unreadable)\n");
                }
                count++;
            }
        }
        if (count == 0) report.append("No mod folders containing mod.json were detected.");
        report.append("\nMods are loaded by OneLoader when the game starts. This screen is currently a read-only inventory; it does not rename or disable mod files.");
        new AlertDialog.Builder(requireContext())
                .setTitle("Installed mods (" + count + ")")
                .setMessage(report.toString())
                .setPositiveButton("Close", null)
                .show();
    }

    private boolean isSafDirectory(Context context, Uri treeUri, String documentId) {
        Uri documentUri = DocumentsContract.buildDocumentUriUsingTree(treeUri, documentId);
        try (Cursor cursor = context.getContentResolver().query(
                documentUri, new String[]{DocumentsContract.Document.COLUMN_MIME_TYPE},
                null, null, null)) {
            return cursor != null && cursor.moveToFirst()
                    && DocumentsContract.Document.MIME_TYPE_DIR.equals(cursor.getString(0));
        } catch (Exception e) {
            Log.w("omori", "SAF directory validation failed", e);
            return false;
        }
    }

    private String findSafChildDocumentId(Context context, Uri treeUri, String parentId,
                                          String childName, boolean requireDirectory) {
        Uri childrenUri = DocumentsContract.buildChildDocumentsUriUsingTree(treeUri, parentId);
        try (Cursor cursor = context.getContentResolver().query(
                childrenUri,
                new String[]{DocumentsContract.Document.COLUMN_DOCUMENT_ID,
                        DocumentsContract.Document.COLUMN_DISPLAY_NAME,
                        DocumentsContract.Document.COLUMN_MIME_TYPE},
                null, null, null)) {
            if (cursor == null) return null;
            while (cursor.moveToNext()) {
                String name = cursor.getString(1);
                boolean isDirectory = DocumentsContract.Document.MIME_TYPE_DIR.equals(cursor.getString(2));
                if (childName.equalsIgnoreCase(name) && (!requireDirectory || isDirectory)) {
                    return cursor.getString(0);
                }
            }
        } catch (Exception e) {
            Log.w("omori", "SAF child lookup failed for " + childName, e);
        }
        return null;
    }

    private Uri findSafChild(Context context, Uri treeUri, String parentId,
                             String childName, boolean requireDirectory) {
        String childId = findSafChildDocumentId(context, treeUri, parentId, childName, requireDirectory);
        return childId == null ? null : DocumentsContract.buildDocumentUriUsingTree(treeUri, childId);
    }

    private boolean isSafFileReadable(Context context, Uri documentUri) {
        try (android.os.ParcelFileDescriptor descriptor =
                     context.getContentResolver().openFileDescriptor(documentUri, "r")) {
            return descriptor != null;
        } catch (Exception e) {
            Log.w("omori", "SAF file read test failed", e);
            return false;
        }
    }

    private void requestPermissions() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
            Toast.makeText(mActivity, "Allow all files access", Toast.LENGTH_LONG).show();
            startActivity(new Intent(Settings.ACTION_MANAGE_APP_ALL_FILES_ACCESS_PERMISSION,
                    Uri.parse("package:" + BuildConfig.APPLICATION_ID)));
        } else {
            mRequestPermission.launch(Manifest.permission.WRITE_EXTERNAL_STORAGE);
        }
    }

    private boolean checkPermissions(Context context) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) return Environment.isExternalStorageManager();
        return context.checkSelfPermission(Manifest.permission.WRITE_EXTERNAL_STORAGE) == PackageManager.PERMISSION_GRANTED;
    }

    public boolean canPlay(Context context, SharedPreferences preferences) {
        String directory = preferences.getString(context.getString(R.string.preference_directory), null);
        String key = preferences.getString(context.getString(R.string.preference_key), null);
        return directory != null && !directory.isEmpty() && key != null && !key.trim().isEmpty()
                && (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R
                    ? Environment.isExternalStorageManager()
                    : context.checkSelfPermission(Manifest.permission.WRITE_EXTERNAL_STORAGE) == PackageManager.PERMISSION_GRANTED);
    }

    private boolean isOneLoaderInstalled() {
        String directory = mPreferences.getString(PREFERENCE_DIRECTORY, null);
        return directory != null && Files.exists(Paths.get(directory, "modloader", "early_loader.js"));
    }

    @Override
    public void onDetach() {
        if (mPreferences != null) {
            mPreferences.unregisterOnSharedPreferenceChangeListener(prefListener);
        }
        mListener = null;
        mActivity = null;
        super.onDetach();
    }
}