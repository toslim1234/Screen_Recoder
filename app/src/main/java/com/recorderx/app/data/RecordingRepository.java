package com.recorderx.app.data;

import android.content.ContentUris;
import android.content.Context;
import android.database.Cursor;
import android.net.Uri;
import android.os.Build;
import android.os.Environment;
import android.provider.MediaStore;

import java.io.File;
import java.util.ArrayList;
import java.util.List;

/** Read-only media catalogue for the app's own Movies/RecorderX collection. */
public final class RecordingRepository {
    public static final class Recording {
        public final Uri uri;
        public final String name;
        public final long size;
        public final long dateAdded;
        Recording(Uri uri, String name, long size, long dateAdded) {
            this.uri = uri; this.name = name; this.size = size; this.dateAdded = dateAdded;
        }
    }

    private final Context context;
    public RecordingRepository(Context context) { this.context = context.getApplicationContext(); }

    public List<Recording> getAll() {
        List<Recording> items = new ArrayList<>();
        if (Build.VERSION.SDK_INT >= 29) queryMediaStore(items);
        else queryLegacyFiles(items);
        return items;
    }

    private void queryMediaStore(List<Recording> items) {
        Uri collection = MediaStore.Video.Media.getContentUri(MediaStore.VOLUME_EXTERNAL);
        String[] projection = {MediaStore.Video.Media._ID, MediaStore.Video.Media.DISPLAY_NAME,
                MediaStore.Video.Media.SIZE, MediaStore.Video.Media.DATE_ADDED};
        String selection = MediaStore.Video.Media.RELATIVE_PATH + "=?";
        String[] args = {Environment.DIRECTORY_MOVIES + "/RecorderX/"};
        try (Cursor cursor = context.getContentResolver().query(collection, projection, selection, args,
                MediaStore.Video.Media.DATE_ADDED + " DESC")) {
            if (cursor == null) return;
            int idCol = cursor.getColumnIndexOrThrow(MediaStore.Video.Media._ID);
            int nameCol = cursor.getColumnIndexOrThrow(MediaStore.Video.Media.DISPLAY_NAME);
            int sizeCol = cursor.getColumnIndexOrThrow(MediaStore.Video.Media.SIZE);
            int dateCol = cursor.getColumnIndexOrThrow(MediaStore.Video.Media.DATE_ADDED);
            while (cursor.moveToNext()) {
                Uri itemUri = ContentUris.withAppendedId(collection, cursor.getLong(idCol));
                items.add(new Recording(itemUri, cursor.getString(nameCol), cursor.getLong(sizeCol), cursor.getLong(dateCol)));
            }
        } catch (RuntimeException ignored) {
            // Keep the library screen usable if a device media provider temporarily fails.
        }
    }

    @SuppressWarnings("deprecation")
    private void queryLegacyFiles(List<Recording> items) {
        File directory = new File(Environment.getExternalStoragePublicDirectory(Environment.DIRECTORY_MOVIES), "RecorderX");
        File[] files = directory.listFiles((dir, name) -> name.toLowerCase(java.util.Locale.US).endsWith(".mp4"));
        if (files == null) return;
        java.util.Arrays.sort(files, (a, b) -> Long.compare(b.lastModified(), a.lastModified()));
        for (File file : files) items.add(new Recording(Uri.fromFile(file), file.getName(), file.length(), file.lastModified() / 1000));
    }


    /** Removes abandoned, unpublished rows left by an app/process crash after 24 hours. */
    public int cleanupStalePending() {
        if (Build.VERSION.SDK_INT < 29) return 0;
        Uri collection = MediaStore.Video.Media.getContentUri(MediaStore.VOLUME_EXTERNAL);
        long cutoff = (System.currentTimeMillis() / 1000L) - 24L * 60L * 60L;
        String selection = MediaStore.Video.Media.RELATIVE_PATH + "=? AND " +
                MediaStore.Video.Media.IS_PENDING + "=1 AND " + MediaStore.Video.Media.DATE_ADDED + "<?";
        String[] args = {Environment.DIRECTORY_MOVIES + "/RecorderX/", String.valueOf(cutoff)};
        try { return context.getContentResolver().delete(collection, selection, args); }
        catch (Exception ignored) { return 0; }
    }

    public boolean delete(Recording recording) {
        try {
            if ("file".equals(recording.uri.getScheme())) return new File(recording.uri.getPath()).delete();
            return context.getContentResolver().delete(recording.uri, null, null) > 0;
        } catch (Exception e) { return false; }
    }
}
