package com.recorderx.app.data;

import android.content.ContentValues;
import android.content.Context;
import android.net.Uri;
import android.os.Build;
import android.os.Environment;
import android.os.ParcelFileDescriptor;
import android.provider.MediaStore;

import java.io.File;
import java.io.FileOutputStream;
import java.io.IOException;
import java.text.SimpleDateFormat;
import java.util.Date;
import java.util.Locale;

/** Owns one output destination and publishes it only after MediaRecorder finalizes the MP4. */
public final class RecordingOutput implements AutoCloseable {
    private final Context context;
    private Uri uri;
    private File legacyFile;
    private ParcelFileDescriptor descriptor;
    private FileOutputStream legacyStream;
    private boolean published;

    private RecordingOutput(Context context) { this.context = context.getApplicationContext(); }

    public static RecordingOutput create(Context context) throws IOException {
        RecordingOutput output = new RecordingOutput(context);
        String name = "REC_" + new SimpleDateFormat("yyyyMMdd_HHmmss_SSS", Locale.US).format(new Date()) + ".mp4";
        if (Build.VERSION.SDK_INT >= 29) {
            ContentValues values = new ContentValues();
            values.put(MediaStore.Video.Media.DISPLAY_NAME, name);
            values.put(MediaStore.Video.Media.MIME_TYPE, "video/mp4");
            values.put(MediaStore.Video.Media.RELATIVE_PATH, Environment.DIRECTORY_MOVIES + "/RecorderX");
            values.put(MediaStore.Video.Media.IS_PENDING, 1);
            Uri collection = MediaStore.Video.Media.getContentUri(MediaStore.VOLUME_EXTERNAL_PRIMARY);
            output.uri = context.getContentResolver().insert(collection, values);
            if (output.uri == null) throw new IOException("Unable to create media library entry");
            try {
                output.descriptor = context.getContentResolver().openFileDescriptor(output.uri, "w");
                if (output.descriptor == null) throw new IOException("Unable to open recording output");
            } catch (IOException error) {
                context.getContentResolver().delete(output.uri, null, null);
                throw error;
            } catch (RuntimeException error) {
                context.getContentResolver().delete(output.uri, null, null);
                throw error;
            }
        } else {
            File directory = new File(Environment.getExternalStoragePublicDirectory(Environment.DIRECTORY_MOVIES), "RecorderX");
            if (!directory.exists() && !directory.mkdirs()) throw new IOException("Unable to create Movies/RecorderX folder");
            output.legacyFile = new File(directory, name);
            output.legacyStream = new FileOutputStream(output.legacyFile);
        }
        return output;
    }

    public void setOutput(android.media.MediaRecorder recorder) throws IOException {
        if (Build.VERSION.SDK_INT >= 29) recorder.setOutputFile(descriptor.getFileDescriptor());
        else recorder.setOutputFile(legacyStream.getFD());
    }

    public Uri getUri() { return uri; }
    public File getLegacyFile() { return legacyFile; }

    public void publish() throws IOException {
        closeDescriptors();
        if (Build.VERSION.SDK_INT >= 29 && uri != null) {
            ContentValues values = new ContentValues();
            values.put(MediaStore.Video.Media.IS_PENDING, 0);
            int updated = context.getContentResolver().update(uri, values, null, null);
            if (updated <= 0) throw new IOException("Unable to publish recording to media library");
        }
        published = true;
    }

    public void discard() {
        try { closeDescriptors(); } catch (Exception ignored) { }
        try {
            if (uri != null) context.getContentResolver().delete(uri, null, null);
            if (legacyFile != null && legacyFile.exists()) legacyFile.delete();
        } catch (Exception ignored) { }
    }

    private void closeDescriptors() throws IOException {
        if (legacyStream != null) { legacyStream.close(); legacyStream = null; }
        if (descriptor != null) { descriptor.close(); descriptor = null; }
    }

    @Override public void close() throws IOException { closeDescriptors(); }
    public boolean isPublished() { return published; }
}
