package com.recorderx.app;

import android.app.Activity;
import android.content.Intent;
import android.graphics.Bitmap;
import android.graphics.drawable.GradientDrawable;
import android.net.Uri;
import android.os.Bundle;
import android.view.Gravity;
import android.view.View;
import android.widget.Button;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;
import android.widget.Toast;
import android.os.Handler;
import android.os.Looper;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

import androidx.core.content.FileProvider;
import androidx.core.view.ViewCompat;
import androidx.core.view.WindowInsetsCompat;

import com.recorderx.app.data.RecordingRepository;
import com.recorderx.app.util.Formatters;

import java.io.File;
import java.util.List;

/** Local recording library backed by MediaStore on Android 10+ and legacy files on Android 9. */
public class GalleryActivity extends Activity {
    private static final int BG = 0xFF0D1114, PANEL = 0xFF151B1F, TEXT = 0xFFEAF0ED,
            MUTED = 0xFF899791, ACCENT = 0xFFB7F36B;
    private LinearLayout list;
    private RecordingRepository repository;
    private final ExecutorService thumbnailExecutor = Executors.newSingleThreadExecutor();
    private final Handler mainHandler = new Handler(Looper.getMainLooper());

    @Override protected void onCreate(Bundle state) {
        super.onCreate(state);
        getWindow().setStatusBarColor(BG);
        getWindow().setNavigationBarColor(BG);
        repository = new RecordingRepository(this);
        repository.cleanupStalePending();
        ScrollView scroll = new ScrollView(this);
        scroll.setBackgroundColor(BG);
        scroll.setFillViewport(true);
        list = new LinearLayout(this);
        list.setOrientation(LinearLayout.VERTICAL);
        list.setPadding(dp(20), dp(20), dp(20), dp(28));
        scroll.addView(list);
        ViewCompat.setOnApplyWindowInsetsListener(scroll, (view, insets) -> {
            androidx.core.graphics.Insets bars = insets.getInsets(WindowInsetsCompat.Type.systemBars());
            view.setPadding(0, bars.top, 0, bars.bottom);
            return insets;
        });
        setContentView(scroll);
        render();
    }

    @Override protected void onResume() { super.onResume(); if (list != null) render(); }

    private void render() {
        list.removeAllViews();
        LinearLayout top = row();
        TextView back = text("‹", 32, TEXT, false);
        top.addView(back, new LinearLayout.LayoutParams(dp(40), dp(42)));
        back.setGravity(Gravity.CENTER);
        back.setOnClickListener(v -> finish());
        LinearLayout title = new LinearLayout(this);
        title.setOrientation(LinearLayout.VERTICAL);
        title.addView(text("YOUR LIBRARY", 20, TEXT, true));
        title.addView(text("RECORDER X  /  LOCAL MEDIA", 9, MUTED, true));
        top.addView(title, new LinearLayout.LayoutParams(0, -2, 1));
        list.addView(top, lp(0, 0, 0, dp(24)));
        list.addView(text("Recordings", 25, TEXT, true));
        list.addView(text("Your saved screen captures", 12, MUTED, false), lp(0, dp(4), 0, dp(17)));

        List<RecordingRepository.Recording> recordings = repository.getAll();
        LinearLayout toolbar = row();
        toolbar.addView(text(recordings.size() + " VIDEOS", 10, MUTED, true), new LinearLayout.LayoutParams(0, -2, 1));
        Button refresh = button("Refresh");
        toolbar.addView(refresh);
        refresh.setOnClickListener(v -> render());
        list.addView(toolbar, lp(0, 0, 0, dp(12)));
        View line = new View(this);
        line.setBackgroundColor(0xFF29343A);
        list.addView(line, new LinearLayout.LayoutParams(-1, dp(1)));

        if (recordings.isEmpty()) {
            LinearLayout empty = new LinearLayout(this);
            empty.setOrientation(LinearLayout.VERTICAL);
            empty.setGravity(Gravity.CENTER);
            empty.setPadding(dp(20), dp(36), dp(20), dp(36));
            empty.setBackground(shape(PANEL, 0xFF29343A, 17));
            empty.addView(text("▣", 34, ACCENT, true));
            empty.addView(text("Nothing recorded yet", 16, TEXT, true), lp(0, dp(10), 0, dp(5)));
            TextView note = text("Your saved MP4 videos will appear here.", 11, MUTED, false);
            note.setGravity(Gravity.CENTER);
            empty.addView(note);
            list.addView(empty, lp(0, dp(18), 0, 0));
            return;
        }
        for (RecordingRepository.Recording recording : recordings) addVideoCard(recording);
    }

    private void addVideoCard(RecordingRepository.Recording item) {
        LinearLayout card = row();
        card.setPadding(dp(10), dp(10), dp(10), dp(10));
        card.setBackground(shape(PANEL, 0xFF29343A, 15));
        list.addView(card, lp(0, dp(10), 0, 0));
        ImageView preview = new ImageView(this);
        preview.setScaleType(ImageView.ScaleType.CENTER_CROP);
        preview.setBackground(shape(0xFF20292E, 0xFF354047, 10));
        LinearLayout.LayoutParams imageParams = new LinearLayout.LayoutParams(dp(104), dp(76));
        imageParams.rightMargin = dp(12);
        card.addView(preview, imageParams);
        preview.setTag(item.uri.toString());
        preview.setImageResource(android.R.drawable.ic_media_play);
        preview.setScaleType(ImageView.ScaleType.CENTER);
        preview.setColorFilter(ACCENT);
        thumbnailExecutor.execute(() -> {
            Bitmap thumbnail = makeThumbnail(item.uri);
            if (thumbnail != null) mainHandler.post(() -> {
                if (item.uri.toString().equals(preview.getTag())) {
                    preview.setImageBitmap(thumbnail);
                    preview.setScaleType(ImageView.ScaleType.CENTER_CROP);
                    preview.clearColorFilter();
                } else thumbnail.recycle();
            });
        });

        LinearLayout details = new LinearLayout(this);
        details.setOrientation(LinearLayout.VERTICAL);
        card.addView(details, new LinearLayout.LayoutParams(0, -2, 1));
        TextView name = text(item.name, 12, TEXT, true);
        name.setMaxLines(2);
        name.setEllipsize(android.text.TextUtils.TruncateAt.END);
        details.addView(name);
        details.addView(text(Formatters.size(item.size) + "  ·  " + Formatters.date(item.dateAdded), 10, MUTED, false), lp(0, dp(5), 0, dp(9)));
        LinearLayout actions = row();
        Button play = button("Play");
        Button share = button("Share");
        Button delete = button("Delete");
        actions.addView(play, new LinearLayout.LayoutParams(0, dp(36), 1));
        LinearLayout.LayoutParams shareParams = new LinearLayout.LayoutParams(0, dp(36), 1);
        shareParams.leftMargin = dp(5);
        actions.addView(share, shareParams);
        LinearLayout.LayoutParams del = new LinearLayout.LayoutParams(0, dp(36), 1);
        del.leftMargin = dp(5);
        actions.addView(delete, del);
        details.addView(actions);
        play.setOnClickListener(v -> openVideo(item));
        share.setOnClickListener(v -> shareVideo(item));
        delete.setOnClickListener(v -> new android.app.AlertDialog.Builder(this)
                .setTitle("Delete recording?")
                .setMessage("This video will be removed from your device.")
                .setNegativeButton("Cancel", null)
                .setPositiveButton("Delete", (dialog, which) -> {
                    if (repository.delete(item)) { Toast.makeText(this, "Recording deleted", Toast.LENGTH_SHORT).show(); render(); }
                    else Toast.makeText(this, "Could not delete video", Toast.LENGTH_SHORT).show();
                }).show());
    }

    private Bitmap makeThumbnail(Uri uri) {
        android.media.MediaMetadataRetriever retriever = new android.media.MediaMetadataRetriever();
        try { retriever.setDataSource(this, uri); return retriever.getFrameAtTime(1_000_000, android.media.MediaMetadataRetriever.OPTION_CLOSEST_SYNC); }
        catch (Exception ignored) { return null; }
        finally { try { retriever.release(); } catch (Exception ignored) { } }
    }

    private void shareVideo(RecordingRepository.Recording item) {
        try {
            Uri uri = item.uri;
            if ("file".equals(uri.getScheme())) uri = FileProvider.getUriForFile(this, getPackageName() + ".files", new File(uri.getPath()));
            Intent share = new Intent(Intent.ACTION_SEND);
            share.setType("video/mp4");
            share.putExtra(Intent.EXTRA_STREAM, uri);
            share.addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION);
            startActivity(Intent.createChooser(share, "Share recording"));
        } catch (Exception e) { Toast.makeText(this, "Unable to share this recording", Toast.LENGTH_SHORT).show(); }
    }

    private void openVideo(RecordingRepository.Recording item) {
        try {
            Uri uri = item.uri;
            if ("file".equals(uri.getScheme())) uri = FileProvider.getUriForFile(this, getPackageName() + ".files", new File(uri.getPath()));
            Intent intent = new Intent(Intent.ACTION_VIEW);
            intent.setDataAndType(uri, "video/mp4");
            intent.addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION);
            startActivity(intent);
        } catch (Exception e) { Toast.makeText(this, "No compatible video player found", Toast.LENGTH_SHORT).show(); }
    }

    private LinearLayout row() { LinearLayout view = new LinearLayout(this); view.setOrientation(LinearLayout.HORIZONTAL); view.setGravity(Gravity.CENTER_VERTICAL); return view; }
    private TextView text(String value, float size, int color, boolean bold) { TextView view = new TextView(this); view.setText(value); view.setTextSize(size); view.setTextColor(color); if (bold) view.setTypeface(android.graphics.Typeface.create("sans-serif-medium", 0)); return view; }
    private Button button(String value) { Button view = new Button(this); view.setText(value); view.setTextSize(11); view.setTextColor(TEXT); view.setAllCaps(false); view.setMinHeight(0); view.setMinimumHeight(0); view.setPadding(dp(10), 0, dp(10), 0); view.setBackground(shape(0xFF20292E, 0xFF354047, 9)); view.setLayoutParams(new LinearLayout.LayoutParams(-2, dp(36))); return view; }
    private GradientDrawable shape(int color, int stroke, int radius) { GradientDrawable drawable = new GradientDrawable(); drawable.setColor(color); drawable.setCornerRadius(dp(radius)); drawable.setStroke(dp(1), stroke); return drawable; }
    private LinearLayout.LayoutParams lp(int l, int t, int r, int b) { LinearLayout.LayoutParams p = new LinearLayout.LayoutParams(-1, -2); p.setMargins(l, t, r, b); return p; }
    private int dp(float value) { return (int)(value * getResources().getDisplayMetrics().density + .5f); }
    @Override protected void onDestroy() { thumbnailExecutor.shutdownNow(); super.onDestroy(); }
}
