package com.cafeed28.omori;

import android.content.Context;
import android.content.SharedPreferences;

import androidx.preference.PreferenceManager;

import java.io.File;
import java.io.FileInputStream;
import java.io.FileOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;
import java.nio.file.Files;
import java.nio.file.LinkOption;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.util.HashSet;
import java.util.Set;
import java.nio.file.StandardCopyOption;
import java.text.SimpleDateFormat;
import java.util.ArrayList;
import java.util.Collections;
import java.util.Comparator;
import java.util.Date;
import java.util.List;
import java.util.Locale;
import java.util.zip.ZipEntry;
import java.util.zip.ZipFile;
import java.util.zip.ZipOutputStream;

/** Safe snapshots of RPG Maker save files. NWCompat settings are deliberately excluded. */
public final class SaveManager {
    private static final String NWCOMPAT_CONFIG = "nwcompat.json";
    private static final String MANIFEST = "omori-backup.json";
    private static final int MAX_BACKUPS = 24;
    private static final long MAX_RESTORE_BYTES = 512L * 1024L * 1024L;

    private SaveManager() {}

    private static File saveDirectory(Context context) {
        SharedPreferences preferences = PreferenceManager.getDefaultSharedPreferences(context);
        String gameDirectory = preferences.getString(context.getString(R.string.preference_directory), null);
        if (gameDirectory == null || gameDirectory.trim().isEmpty()) return null;
        return new File(gameDirectory, "save");
    }

    private static File backupDirectory(Context context) {
        return new File(context.getFilesDir(), "save-backups");
    }

    private static boolean isSafeSaveDirectory(File source) {
        if (source == null) return false;
        try {
            Path savePath = source.toPath().toAbsolutePath().normalize();
            Path gameRoot = source.getParentFile().toPath().toRealPath();
            if (Files.isSymbolicLink(savePath)) return false;
            if (!Files.exists(savePath, LinkOption.NOFOLLOW_LINKS)) {
                return savePath.getParent() != null && savePath.getParent().toRealPath().equals(gameRoot);
            }
            if (!Files.isDirectory(savePath, LinkOption.NOFOLLOW_LINKS)) return false;
            Path realSave = savePath.toRealPath();
            return realSave.getParent() != null && realSave.getParent().equals(gameRoot);
        } catch (IOException | RuntimeException ignored) {
            return false;
        }
    }

    public static boolean hasSaveData(Context context) {
        File directory = saveDirectory(context);
        if (directory == null || !isSafeSaveDirectory(directory) || !directory.isDirectory()) return false;
        File[] files = directory.listFiles();
        if (files == null) return false;
        for (File file : files) {
            Path path = file.toPath();
            if (Files.isSymbolicLink(path)) continue;
            if (Files.isRegularFile(path, LinkOption.NOFOLLOW_LINKS)
                    && !NWCOMPAT_CONFIG.equals(file.getName())) return true;
            if (Files.isDirectory(path, LinkOption.NOFOLLOW_LINKS) && containsGameSave(file)) return true;
        }
        return false;
    }

    private static boolean containsGameSave(File directory) {
        File[] files = directory.listFiles();
        if (files == null) return false;
        for (File file : files) {
            Path path = file.toPath();
            if (Files.isSymbolicLink(path)) continue;
            if (Files.isRegularFile(path, LinkOption.NOFOLLOW_LINKS)
                    && !NWCOMPAT_CONFIG.equals(file.getName())) return true;
            if (Files.isDirectory(path, LinkOption.NOFOLLOW_LINKS) && containsGameSave(file)) return true;
        }
        return false;
    }

    public static File createBackup(Context context, String reason) throws IOException {
        File source = saveDirectory(context);
        if (source == null || !source.isDirectory()) return null;
        if (!isSafeSaveDirectory(source)) throw new IOException("Save directory is outside the selected game folder or is a symbolic link");

        List<Path> files = new ArrayList<>();
        try (java.util.stream.Stream<Path> stream = Files.walk(source.toPath())) {
            stream.filter(path -> !Files.isSymbolicLink(path))
                    .filter(path -> Files.isRegularFile(path, LinkOption.NOFOLLOW_LINKS))
                    .filter(path -> !NWCOMPAT_CONFIG.equals(path.getFileName().toString()))
                    .forEach(files::add);
        }
        if (files.isEmpty()) return null;
        if (files.size() > 10000) throw new IOException("Save directory contains too many files to back up");

        File directory = backupDirectory(context);
        if (!directory.exists() && !directory.mkdirs()) {
            throw new IOException("Cannot create backup directory");
        }

        String timestamp = new SimpleDateFormat("yyyyMMdd-HHmmss-SSS", Locale.US).format(new Date());
        String safeReason = reason == null ? "manual" : reason.replaceAll("[^a-zA-Z0-9_-]", "-");
        File destination = new File(directory, timestamp + "-" + safeReason + ".zip");
        File temporary = new File(directory, destination.getName() + ".part");

        long totalBytes = 0;
        try (ZipOutputStream zip = new ZipOutputStream(new FileOutputStream(temporary))) {
            for (Path path : files) {
                long fileSize = Files.size(path);
                if (fileSize > MAX_RESTORE_BYTES || totalBytes + fileSize > MAX_RESTORE_BYTES) {
                    throw new IOException("Save data exceeds the 512 MB backup limit");
                }
                totalBytes += fileSize;
                String entryName = source.toPath().relativize(path).toString().replace(File.separatorChar, '/');
                zip.putNextEntry(new ZipEntry(entryName));
                try (InputStream input = Files.newInputStream(path)) {
                    copy(input, zip);
                }
                zip.closeEntry();
            }
            String manifest = "{\"format\":1,\"createdAt\":"
                    + System.currentTimeMillis() + ",\"reason\":\""
                    + safeReason + "\",\"files\":" + files.size() + "}";
            zip.putNextEntry(new ZipEntry(MANIFEST));
            zip.write(manifest.getBytes(java.nio.charset.StandardCharsets.UTF_8));
            zip.closeEntry();
        } catch (IOException e) {
            Files.deleteIfExists(temporary.toPath());
            throw e;
        }

        Files.move(temporary.toPath(), destination.toPath(), StandardCopyOption.REPLACE_EXISTING);
        pruneBackups(context);
        return destination;
    }

    public static List<File> listBackups(Context context) {
        File directory = backupDirectory(context);
        File[] files = directory.listFiles((dir, name) -> name.endsWith(".zip"));
        List<File> result = new ArrayList<>();
        if (files != null) {
            Collections.addAll(result, files);
            result.sort(Comparator.comparingLong(File::lastModified).reversed());
        }
        return result;
    }

    public static void restoreBackup(Context context, File archive) throws IOException {
        File backupDir = backupDirectory(context).getCanonicalFile();
        File selected = archive.getCanonicalFile();
        if (!selected.getParentFile().equals(backupDir) || !selected.isFile() || !selected.getName().endsWith(".zip")) {
            throw new IOException("Invalid backup selection");
        }

        File saveDir = saveDirectory(context);
        if (saveDir == null) throw new IOException("Game directory is not configured");
        if (!isSafeSaveDirectory(saveDir)) throw new IOException("Save directory is outside the selected game folder or is a symbolic link");

        File staging = new File(backupDir, "restore-stage-" + System.nanoTime());
        if (!staging.mkdirs()) throw new IOException("Cannot create restore staging directory");
        File rollback = null;
        try {
            extractValidated(selected, staging);
            if (!containsGameSave(staging)) throw new IOException("Backup contains no game save files");

            boolean hadCurrentSave = hasSaveData(context);
            rollback = createBackup(context, "before-restore");
            if (hadCurrentSave && rollback == null) throw new IOException("Could not create a safety backup");

            if (!saveDir.exists() && !saveDir.mkdirs()) throw new IOException("Cannot create game save directory");
            clearSaveFiles(saveDir);
            copyTree(staging, saveDir);
        } catch (IOException failure) {
            if (rollback != null && rollback.isFile()) {
                File rollbackStage = new File(backupDir, "rollback-stage-" + System.nanoTime());
                try {
                    if (rollbackStage.mkdirs()) {
                        extractValidated(rollback, rollbackStage);
                        clearSaveFiles(saveDir);
                        copyTree(rollbackStage, saveDir);
                    }
                } catch (IOException rollbackFailure) {
                    failure.addSuppressed(rollbackFailure);
                } finally {
                    deleteTree(rollbackStage);
                }
            }
            throw failure;
        } finally {
            deleteTree(staging);
        }
    }

    private static void extractValidated(File archive, File destination) throws IOException {
        long totalBytes = 0;
        int extractedFiles = 0;
        int entryCount = 0;
        Set<String> seenPaths = new HashSet<>();
        Path root = destination.getCanonicalFile().toPath();
        try (ZipFile zip = new ZipFile(archive)) {
            java.util.Enumeration<? extends ZipEntry> entries = zip.entries();
            while (entries.hasMoreElements()) {
                ZipEntry entry = entries.nextElement();
                if (++entryCount > 10000) throw new IOException("Backup contains too many entries");
                String name = entry.getName().replace('\\', '/');
                if (MANIFEST.equals(name)) continue;
                if (name.isEmpty() || name.indexOf('\0') >= 0 || name.startsWith("/")
                        || name.matches("^[A-Za-z]:.*")
                        || NWCOMPAT_CONFIG.equals(new File(name).getName())) {
                    throw new IOException("Unsafe or unsupported backup entry");
                }
                Path relative;
                try {
                    relative = Paths.get(name).normalize();
                } catch (RuntimeException invalidPath) {
                    throw new IOException("Invalid backup entry path", invalidPath);
                }
                if (relative.isAbsolute() || relative.startsWith("..")) {
                    throw new IOException("Backup path traversal detected");
                }
                String normalizedName = relative.toString();
                if (!seenPaths.add(normalizedName)) throw new IOException("Backup contains duplicate paths");
                Path target = root.resolve(relative).normalize();
                if (!target.startsWith(root)) throw new IOException("Backup path traversal detected");
                if (entry.isDirectory()) {
                    Files.createDirectories(target);
                    continue;
                }
                long size = entry.getSize();
                if (size > MAX_RESTORE_BYTES) throw new IOException("Backup is larger than the restore limit");
                Files.createDirectories(target.getParent());
                try (InputStream input = zip.getInputStream(entry);
                     OutputStream output = Files.newOutputStream(target)) {
                    byte[] buffer = new byte[8192];
                    int read;
                    while ((read = input.read(buffer)) != -1) {
                        totalBytes += read;
                        if (totalBytes > MAX_RESTORE_BYTES) throw new IOException("Backup is larger than the restore limit");
                        output.write(buffer, 0, read);
                    }
                }
                extractedFiles++;
            }
        }
        if (extractedFiles == 0) throw new IOException("Backup is empty");
    }

    private static void clearSaveFiles(File directory) throws IOException {
        File[] children = directory.listFiles();
        if (children == null) return;
        for (File child : children) {
            if (!Files.isSymbolicLink(child.toPath())
                    && Files.isRegularFile(child.toPath(), LinkOption.NOFOLLOW_LINKS)
                    && NWCOMPAT_CONFIG.equals(child.getName())) continue;
            deleteTree(child);
        }
    }

    private static void copyTree(File source, File destination) throws IOException {
        try (java.util.stream.Stream<Path> stream = Files.walk(source.toPath())) {
            for (Path path : (Iterable<Path>) stream::iterator) {
                if (Files.isSymbolicLink(path)) throw new IOException("Symbolic links are not allowed in save backups");
                Path relative = source.toPath().relativize(path);
                Path target = destination.toPath().resolve(relative.toString());
                if (Files.isDirectory(path, LinkOption.NOFOLLOW_LINKS)) Files.createDirectories(target);
                else {
                    Files.createDirectories(target.getParent());
                    Files.copy(path, target, StandardCopyOption.REPLACE_EXISTING);
                }
            }
        }
    }

    private static void pruneBackups(Context context) {
        List<File> backups = listBackups(context);
        for (int i = MAX_BACKUPS; i < backups.size(); i++) {
            // Retain the most recent safety snapshots; older archives are removable.
            backups.get(i).delete();
        }
    }

    private static void deleteTree(File file) throws IOException {
        if (file == null) return;
        Path path = file.toPath();
        if (!Files.exists(path, LinkOption.NOFOLLOW_LINKS)) return;
        // Never follow a symbolic link while clearing a save or staging directory.
        if (Files.isDirectory(path, LinkOption.NOFOLLOW_LINKS)) {
            File[] children = file.listFiles();
            if (children != null) {
                for (File child : children) deleteTree(child);
            }
        }
        Files.deleteIfExists(path);
    }

    private static void copy(InputStream input, OutputStream output) throws IOException {
        byte[] buffer = new byte[8192];
        int read;
        while ((read = input.read(buffer)) != -1) output.write(buffer, 0, read);
    }
}
