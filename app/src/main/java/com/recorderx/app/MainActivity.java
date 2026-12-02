package com.recorderx.app;

import android.Manifest;
import android.app.Activity;
import android.content.BroadcastReceiver;
import android.content.Context;
import android.content.Intent;
import android.content.IntentFilter;
import android.content.pm.PackageManager;
import android.graphics.Typeface;
import android.graphics.drawable.GradientDrawable;
import android.media.projection.MediaProjectionManager;
import android.os.Build;
import android.os.Bundle;
import android.view.Gravity;
import android.view.View;
import android.widget.AdapterView;
import android.widget.ArrayAdapter;
import android.widget.Button;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.Spinner;
import android.widget.TextView;
import android.widget.Switch;
import android.widget.SeekBar;
import java.util.Locale;
import androidx.core.view.ViewCompat;
import androidx.core.view.WindowInsetsCompat;
import com.recorderx.app.security.SecurityGate;
import com.recorderx.app.security.SecurePrefs;

public class MainActivity extends Activity {
    private static final int REQUEST_CAPTURE = 501, REQUEST_STORAGE = 502, REQUEST_NOTIFICATIONS = 503, REQUEST_MICROPHONE = 504;
    private static final int BG = 0xFF0D1114, PANEL = 0xFF151B1F, PANEL_ALT = 0xFF1B2328;
    private static final int TEXT = 0xFFEAF0ED, MUTED = 0xFF899791, ACCENT = 0xFFB7F36B, LINE = 0xFF29343A;
    private TextView statusText, timerText, profileText, profileStatValue;
    private Button recordButton, pauseButton, stopButton;
    private String profile = "480p";
    private int fps = 30, bitrate = 1500000, countdownSeconds = 0, maxDurationMinutes = 0;
    private boolean paused = false, recording = false, microphoneEnabled = false;
    private SecurePrefs securePrefs;
    private Switch microphoneSwitch;
    private boolean pendingStartAfterMicPermission = false;

    private final BroadcastReceiver statusReceiver = new BroadcastReceiver() {
        @Override public void onReceive(Context context, Intent intent) {
            String state = intent.getStringExtra(RecordingService.EXTRA_STATUS);
            String timer = intent.getStringExtra(RecordingService.EXTRA_TIMER);
            if (state != null) {
                statusText.setText(state);
                recording = state.startsWith("Recording") || state.startsWith("Paused") || state.startsWith("Starting in");
                paused = state.startsWith("Paused");
                refreshButtons();
            }
            if (timer != null) timerText.setText(timer);
        }
    };

    @Override protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        getWindow().setStatusBarColor(BG);
        getWindow().setNavigationBarColor(BG);
        if (!SecurityGate.verify(this)) {
            new android.app.AlertDialog.Builder(this)
                    .setTitle("Security verification failed")
                    .setMessage("This installation could not be verified. Install the original, correctly signed RECORDER X release.")
                    .setCancelable(false)
                    .setPositiveButton("Close", (dialog, which) -> finish())
                    .show();
            return;
        }
        securePrefs = new SecurePrefs(this);
        migrateLegacySettings();
        profile = securePrefs.getString("profile", "480p");
        fps = securePrefs.getInt("fps", 30);
        bitrate = securePrefs.getInt("bitrate", 1_500_000);
        countdownSeconds = securePrefs.getInt("countdown", 0);
        maxDurationMinutes = securePrefs.getInt("max_duration", 0);
        microphoneEnabled = securePrefs.getInt("microphone", 0) == 1;
        buildUi();
        IntentFilter filter = new IntentFilter(RecordingService.ACTION_STATUS);
        if (Build.VERSION.SDK_INT >= 33) registerReceiver(statusReceiver, filter, Context.RECEIVER_NOT_EXPORTED);
        else registerReceiver(statusReceiver, filter);
    }

    private void buildUi() {
        ScrollView scroll = new ScrollView(this);
        scroll.setFillViewport(true);
        scroll.setBackgroundColor(BG);
        scroll.setClipToPadding(false);
        LinearLayout page = new LinearLayout(this);
        page.setOrientation(LinearLayout.VERTICAL);
        page.setPadding(dp(20), dp(18), dp(20), dp(30));
        scroll.addView(page);

        LinearLayout top = row();
        LinearLayout brand = new LinearLayout(this); brand.setOrientation(LinearLayout.VERTICAL);
        TextView wordmark = text("RECORDER", 21, TEXT, true); wordmark.setLetterSpacing(.10f);
        TextView edition = text("SCREEN CAPTURE STUDIO", 9, MUTED, true); edition.setLetterSpacing(.16f);
        brand.addView(wordmark); brand.addView(edition, margin(0, dp(2), 0, 0));
        top.addView(brand, new LinearLayout.LayoutParams(0, -2, 1));
        top.addView(pill("●  READY", 0xFF202B20, ACCENT));
        page.addView(top, margin(0, 0, 0, dp(24)));

        TextView eyebrow = text("WORKSPACE  /  CAPTURE", 10, ACCENT, true); eyebrow.setLetterSpacing(.14f);
        page.addView(eyebrow, margin(0, 0, 0, dp(7)));
        page.addView(text("Record your screen.\nKeep every detail.", 27, TEXT, true), margin(0, 0, 0, dp(18)));

        LinearLayout capture = panel();
        capture.setPadding(dp(18), dp(18), dp(18), dp(18));
        page.addView(capture, margin(0, 0, 0, dp(14)));
        LinearLayout captureHead = row();
        captureHead.addView(text("CAPTURE SESSION", 10, MUTED, true), new LinearLayout.LayoutParams(0, -2, 1));
        captureHead.addView(pill("LOCAL · MP4", 0xFF20292E, 0xFFB5C4BD));
        capture.addView(captureHead);
        LinearLayout statusRow = row();
        View dot = new View(this); dot.setBackground(circle(ACCENT));
        LinearLayout.LayoutParams dotP = new LinearLayout.LayoutParams(dp(7), dp(7)); dotP.rightMargin = dp(9); statusRow.addView(dot, dotP);
        statusText = text("Ready to record", 14, TEXT, true); statusRow.addView(statusText);
        capture.addView(statusRow, margin(0, dp(22), 0, dp(3)));
        timerText = text("00:00:00", 43, TEXT, true); timerText.setTypeface(Typeface.create("sans-serif-light", Typeface.NORMAL)); timerText.setLetterSpacing(.04f);
        capture.addView(timerText, margin(0, 0, 0, dp(17)));
        recordButton = actionButton("●   Start recording", ACCENT, 0xFF14200B, 54);
        capture.addView(recordButton, match());
        recordButton.setOnClickListener(v -> checkStorageAndStart());
        LinearLayout controls = row();
        pauseButton = actionButton("Pause", PANEL_ALT, TEXT, 46);
        stopButton = actionButton("Stop & save", PANEL_ALT, TEXT, 46);
        LinearLayout.LayoutParams c1 = new LinearLayout.LayoutParams(0, dp(46), 1); c1.rightMargin = dp(6);
        LinearLayout.LayoutParams c2 = new LinearLayout.LayoutParams(0, dp(46), 1); c2.leftMargin = dp(6);
        controls.addView(pauseButton, c1); controls.addView(stopButton, c2);
        capture.addView(controls, margin(0, dp(9), 0, 0));
        pauseButton.setOnClickListener(v -> sendAction(paused ? RecordingService.ACTION_RESUME : RecordingService.ACTION_PAUSE));
        stopButton.setOnClickListener(v -> sendAction(RecordingService.ACTION_STOP));

        LinearLayout quickStats = row();
        quickStats.addView(stat("FORMAT", "MP4", "H.264 video"), new LinearLayout.LayoutParams(0, -2, 1));
        LinearLayout.LayoutParams statGap = new LinearLayout.LayoutParams(0, -2, 1); statGap.leftMargin = dp(10);
        LinearLayout profileStat = stat("PROFILE", "480p", "Low-load preset");
        profileStatValue = (TextView) profileStat.getChildAt(1);
        quickStats.addView(profileStat, statGap);
        page.addView(quickStats, margin(0, 0, 0, dp(22)));

        sectionHeading(page, "Recording settings", "01  /  QUALITY & TIMING");
        LinearLayout settings = panel(); settings.setPadding(dp(16), dp(16), dp(16), dp(16));
        page.addView(settings, margin(0, 0, 0, dp(14)));
        settings.addView(settingLabel("Resolution", "Choose output dimensions"));
        Spinner resolution = spinner(new String[]{"480p    ·    Low load", "720p    ·    Balanced", "1080p   ·    High detail"});
        resolution.setSelection("1080p".equals(profile) ? 2 : "720p".equals(profile) ? 1 : 0);
        settings.addView(resolution, margin(0, dp(8), 0, dp(16)));
        resolution.setOnItemSelectedListener(listener(pos -> { profile = pos == 0 ? "480p" : pos == 1 ? "720p" : "1080p"; updateProfile(); saveSettings(); }));
        settings.addView(settingLabel("Frame rate", "Higher frame rates need more processing"));
        Spinner frame = spinner(new String[]{"24 FPS    ·    Efficient", "30 FPS    ·    Balanced", "60 FPS    ·    High motion"});
        frame.setSelection(fps == 24 ? 0 : fps == 60 ? 2 : 1); settings.addView(frame, margin(0, dp(8), 0, dp(16)));
        frame.setOnItemSelectedListener(listener(pos -> { fps = pos == 0 ? 24 : pos == 1 ? 30 : 60; updateProfile(); saveSettings(); }));
        settings.addView(settingLabel("Video bitrate", "Manual range · 1 to 12 Mbps"));
        TextView bitrateValue = text("", 12, ACCENT, true);
        settings.addView(bitrateValue, margin(0, dp(8), 0, dp(2)));
        SeekBar bitrateSlider = new SeekBar(this);
        bitrateSlider.setMax(22);
        bitrateSlider.setProgress(Math.max(0, Math.min(22, Math.round((bitrate - 1_000_000) / 500_000f))));
        settings.addView(bitrateSlider, margin(0, 0, 0, dp(8)));
        bitrateValue.setText(String.format(Locale.US, "%.1f Mbps", bitrate / 1_000_000f));
        bitrateSlider.setOnSeekBarChangeListener(new SeekBar.OnSeekBarChangeListener() {
            @Override public void onProgressChanged(SeekBar bar, int progress, boolean fromUser) {
                bitrate = 1_000_000 + progress * 500_000;
                bitrateValue.setText(String.format(Locale.US, "%.1f Mbps", bitrate / 1_000_000f));
                updateProfile();
            }
            @Override public void onStartTrackingTouch(SeekBar bar) { }
            @Override public void onStopTrackingTouch(SeekBar bar) { saveSettings(); }
        });
        settings.addView(settingLabel("Audio recording", "Optional microphone audio · AAC track"), margin(0, dp(12), 0, dp(5)));
        microphoneSwitch = new Switch(this);
        microphoneSwitch.setText("Include microphone");
        microphoneSwitch.setTextColor(TEXT);
        microphoneSwitch.setTextSize(13);
        microphoneSwitch.setChecked(microphoneEnabled);
        settings.addView(microphoneSwitch, margin(0, dp(2), 0, dp(6)));
        TextView audioNote = text("System/internal app audio is not enabled in this version. Android 10+ supports it only through a separate capture-and-mux pipeline, and some apps prohibit playback capture.", 10, MUTED, false);
        audioNote.setLineSpacing(dp(2), 1f);
        settings.addView(audioNote, margin(0, 0, 0, dp(12)));
        microphoneSwitch.setOnCheckedChangeListener((button, checked) -> {
            microphoneEnabled = checked;
            saveSettings();
            if (checked && Build.VERSION.SDK_INT >= 23 && checkSelfPermission(Manifest.permission.RECORD_AUDIO) != PackageManager.PERMISSION_GRANTED) {
                requestPermissions(new String[]{Manifest.permission.RECORD_AUDIO}, REQUEST_MICROPHONE);
            }
        });
        profileText = text("480p  /  30 FPS  /  1.5 Mbps", 11, ACCENT, true);
        settings.addView(profileText, margin(0, dp(8), 0, 0));
        updateProfile();

        sectionHeading(page, "Session controls", "02  /  AUTOMATION");
        LinearLayout automation = panel(); automation.setPadding(dp(16), dp(16), dp(16), dp(16));
        page.addView(automation, margin(0, 0, 0, dp(14)));
        automation.addView(settingLabel("Start delay", "Give yourself time before capture"));
        Spinner countdown = spinner(new String[]{"Start immediately", "3-second countdown", "5-second countdown", "10-second countdown"});
        countdown.setSelection(countdownSeconds == 3 ? 1 : countdownSeconds == 5 ? 2 : countdownSeconds == 10 ? 3 : 0);
        automation.addView(countdown, margin(0, dp(8), 0, dp(16)));
        countdown.setOnItemSelectedListener(listener(pos -> { countdownSeconds = pos == 1 ? 3 : pos == 2 ? 5 : pos == 3 ? 10 : 0; saveSettings(); }));
        automation.addView(settingLabel("Automatic stop", "Recording saves when the limit is reached"));
        Spinner duration = spinner(new String[]{"No time limit", "5 minutes", "10 minutes", "30 minutes", "60 minutes"});
        duration.setSelection(maxDurationMinutes == 5 ? 1 : maxDurationMinutes == 10 ? 2 : maxDurationMinutes == 30 ? 3 : maxDurationMinutes == 60 ? 4 : 0);
        automation.addView(duration, margin(0, dp(8), 0, 0));
        duration.setOnItemSelectedListener(listener(pos -> { maxDurationMinutes = pos == 1 ? 5 : pos == 2 ? 10 : pos == 3 ? 30 : pos == 4 ? 60 : 0; saveSettings(); }));

        LinearLayout library = panel(); library.setPadding(dp(16), dp(15), dp(16), dp(15));
        page.addView(library, margin(0, 0, 0, dp(14)));
        LinearLayout libRow = row();
        LinearLayout libText = new LinearLayout(this); libText.setOrientation(LinearLayout.VERTICAL);
        libText.addView(text("Your recordings", 15, TEXT, true));
        libText.addView(text("Browse and manage saved MP4 files", 11, MUTED, false), margin(0, dp(4), 0, 0));
        libRow.addView(libText, new LinearLayout.LayoutParams(0, -2, 1));
        Button open = actionButton("Open library  →", PANEL_ALT, TEXT, 42); libRow.addView(open);
        library.addView(libRow); open.setOnClickListener(v -> startActivity(new Intent(this, GalleryActivity.class)));

        page.addView(text("Capture is always user-initiated. Android displays its screen-sharing permission prompt and an ongoing notification while recording.", 10, MUTED, false), margin(dp(2), dp(3), dp(2), dp(8)));
        page.addView(text("RECORDER X     •     VERSION 3.0.0", 9, 0xFF65736D, true), margin(0, dp(15), 0, dp(8)));
        Button privacy = actionButton("Privacy & permissions", PANEL_ALT, TEXT, 40);
        page.addView(privacy, margin(0, 0, 0, dp(10)));
        privacy.setOnClickListener(v -> new android.app.AlertDialog.Builder(this)
                .setTitle("Privacy & permissions")
                .setMessage(getString(com.recorderx.app.R.string.privacy_summary) + "\n\nAndroid asks for screen-capture approval before each session. The persistent notification lets you stop an active recording.")
                .setPositiveButton("Got it", null).show());
        ViewCompat.setOnApplyWindowInsetsListener(scroll, (view, insets) -> {
            androidx.core.graphics.Insets bars = insets.getInsets(WindowInsetsCompat.Type.systemBars());
            view.setPadding(0, bars.top, 0, bars.bottom);
            return insets;
        });
        setContentView(scroll); refreshButtons();
    }

    private interface IntAction { void run(int position); }
    private AdapterView.OnItemSelectedListener listener(IntAction action) {
        return new AdapterView.OnItemSelectedListener() {
            public void onItemSelected(AdapterView<?> p, View v, int pos, long id) { action.run(pos); }
            public void onNothingSelected(AdapterView<?> p) { }
        };
    }
    private void updateProfile() {
        String rate = String.format(Locale.US, "%.1f", bitrate / 1_000_000f);
        if (rate.endsWith(".0")) rate = rate.substring(0, rate.length() - 2);
        if (profileText != null) profileText.setText(profile + "  /  " + fps + " FPS  /  " + rate + " Mbps");
        if (profileStatValue != null) profileStatValue.setText(profile);
    }
    private void sectionHeading(LinearLayout parent, String title, String index) {
        LinearLayout h = row();
        h.addView(text(title, 17, TEXT, true), new LinearLayout.LayoutParams(0, -2, 1));
        h.addView(text(index, 9, MUTED, true));
        parent.addView(h, margin(0, dp(6), 0, dp(11)));
    }
    private LinearLayout stat(String label, String value, String hint) {
        LinearLayout box = panel(); box.setPadding(dp(13), dp(12), dp(13), dp(12));
        box.addView(text(label, 9, MUTED, true));
        box.addView(text(value, 17, TEXT, true), margin(0, dp(5), 0, dp(2)));
        box.addView(text(hint, 10, MUTED, false)); return box;
    }
    private TextView settingLabel(String title, String hint) {
        android.text.SpannableString label = new android.text.SpannableString(title + "\n" + hint);
        label.setSpan(new android.text.style.ForegroundColorSpan(TEXT), 0, title.length(), android.text.Spanned.SPAN_EXCLUSIVE_EXCLUSIVE);
        label.setSpan(new android.text.style.StyleSpan(Typeface.BOLD), 0, title.length(), android.text.Spanned.SPAN_EXCLUSIVE_EXCLUSIVE);
        label.setSpan(new android.text.style.RelativeSizeSpan(1.0f), 0, title.length(), android.text.Spanned.SPAN_EXCLUSIVE_EXCLUSIVE);
        label.setSpan(new android.text.style.ForegroundColorSpan(MUTED), title.length() + 1, label.length(), android.text.Spanned.SPAN_EXCLUSIVE_EXCLUSIVE);
        label.setSpan(new android.text.style.RelativeSizeSpan(.82f), title.length() + 1, label.length(), android.text.Spanned.SPAN_EXCLUSIVE_EXCLUSIVE);
        TextView t = text("", 12, TEXT, false); t.setText(label); t.setLineSpacing(dp(2), 1f); return t;
    }
    private Spinner spinner(String[] values) {
        Spinner s = new Spinner(this);
        ArrayAdapter<String> a = new ArrayAdapter<String>(this, android.R.layout.simple_spinner_item, values) {
            @Override public android.view.View getView(int position, android.view.View convertView, android.view.ViewGroup parent) {
                TextView v = (TextView) super.getView(position, convertView, parent); v.setTextColor(TEXT); v.setTextSize(12); v.setPadding(dp(10), dp(9), dp(8), dp(9)); return v;
            }
            @Override public android.view.View getDropDownView(int position, android.view.View convertView, android.view.ViewGroup parent) {
                TextView v = (TextView) super.getDropDownView(position, convertView, parent); v.setTextColor(TEXT); v.setTextSize(13); v.setPadding(dp(14), dp(12), dp(14), dp(12)); v.setBackgroundColor(PANEL_ALT); return v;
            }
        };
        a.setDropDownViewResource(android.R.layout.simple_spinner_dropdown_item); s.setAdapter(a);
        s.setBackground(shape(PANEL_ALT, LINE, 11)); s.setPadding(dp(7), dp(2), dp(7), dp(2)); return s;
    }
    private void checkStorageAndStart() {
        if (recording) return;
        android.os.StatFs storage = new android.os.StatFs(android.os.Environment.getExternalStorageDirectory().getPath());
        long freeBytes = storage.getAvailableBytes();
        if (microphoneEnabled && Build.VERSION.SDK_INT >= 23 && checkSelfPermission(Manifest.permission.RECORD_AUDIO) != PackageManager.PERMISSION_GRANTED) {
            pendingStartAfterMicPermission = true;
            requestPermissions(new String[]{Manifest.permission.RECORD_AUDIO}, REQUEST_MICROPHONE);
            return;
        }
        if (freeBytes < 250L * 1024L * 1024L) {
            new android.app.AlertDialog.Builder(this).setTitle("Low storage space")
                    .setMessage("Less than 250 MB is available. Free some space before recording to avoid an incomplete video.")
                    .setPositiveButton("OK", null).show();
            return;
        }
        if (Build.VERSION.SDK_INT <= 28 && checkSelfPermission(Manifest.permission.WRITE_EXTERNAL_STORAGE) != PackageManager.PERMISSION_GRANTED) {
            requestPermissions(new String[]{Manifest.permission.WRITE_EXTERNAL_STORAGE}, REQUEST_STORAGE);
            return;
        }
        requestCapture();
    }
    @Override public void onRequestPermissionsResult(int requestCode, String[] permissions, int[] grantResults) {
        super.onRequestPermissionsResult(requestCode, permissions, grantResults);
        boolean granted = grantResults.length > 0 && grantResults[0] == PackageManager.PERMISSION_GRANTED;
        if (requestCode == REQUEST_STORAGE) {
            if (granted) requestCapture(); else statusText.setText("Storage permission is required on Android 6–9");
        } else if (requestCode == REQUEST_NOTIFICATIONS) {
            launchCapturePrompt();
        } else if (requestCode == REQUEST_MICROPHONE) {
            microphoneEnabled = granted;
            securePrefs.putInt("microphone", granted ? 1 : 0);
            if (microphoneSwitch != null) microphoneSwitch.setChecked(granted);
            if (granted && pendingStartAfterMicPermission) {
                pendingStartAfterMicPermission = false;
                checkStorageAndStart();
            } else if (!granted) {
                pendingStartAfterMicPermission = false;
                statusText.setText("Microphone permission denied · enable video-only mode to continue");
            }
        }
    }
    private void requestCapture() {
        if (Build.VERSION.SDK_INT >= 33 && checkSelfPermission(Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED) {
            requestPermissions(new String[]{Manifest.permission.POST_NOTIFICATIONS}, REQUEST_NOTIFICATIONS);
            return;
        }
        launchCapturePrompt();
    }
    private void launchCapturePrompt() {
        MediaProjectionManager manager = (MediaProjectionManager)getSystemService(Context.MEDIA_PROJECTION_SERVICE);
        startActivityForResult(manager.createScreenCaptureIntent(), REQUEST_CAPTURE);
    }
    private void migrateLegacySettings() {
        if (securePrefs.contains("profile")) return;
        android.content.SharedPreferences legacy = getSharedPreferences("recorderx_settings", MODE_PRIVATE);
        if (legacy.contains("profile")) {
            securePrefs.putString("profile", legacy.getString("profile", "480p"));
            securePrefs.putInt("fps", legacy.getInt("fps", 30));
            securePrefs.putInt("bitrate", legacy.getInt("bitrate", 1_500_000));
            securePrefs.putInt("countdown", legacy.getInt("countdown", 0));
            securePrefs.putInt("max_duration", legacy.getInt("max_duration", 0));
            legacy.edit().clear().apply();
        }
    }

    private void saveSettings() {
        securePrefs.putString("profile", profile);
        securePrefs.putInt("fps", fps);
        securePrefs.putInt("bitrate", bitrate);
        securePrefs.putInt("countdown", countdownSeconds);
        securePrefs.putInt("max_duration", maxDurationMinutes);
        securePrefs.putInt("microphone", microphoneEnabled ? 1 : 0);
    }
    @Override protected void onActivityResult(int requestCode, int resultCode, Intent data) {
        super.onActivityResult(requestCode, resultCode, data);
        if (requestCode == REQUEST_CAPTURE) {
            if (resultCode == RESULT_OK && data != null) {
                Intent service = new Intent(this, RecordingService.class); service.setAction(RecordingService.ACTION_START);
                service.putExtra(RecordingService.EXTRA_RESULT_CODE, resultCode); service.putExtra(RecordingService.EXTRA_DATA, data);
                service.putExtra(RecordingService.EXTRA_PROFILE, profile); service.putExtra(RecordingService.EXTRA_FPS, fps);
                service.putExtra(RecordingService.EXTRA_BITRATE, bitrate); service.putExtra(RecordingService.EXTRA_COUNTDOWN, countdownSeconds);
                service.putExtra(RecordingService.EXTRA_MAX_DURATION, maxDurationMinutes);
                service.putExtra(RecordingService.EXTRA_MICROPHONE, microphoneEnabled && checkSelfPermission(Manifest.permission.RECORD_AUDIO) == PackageManager.PERMISSION_GRANTED);
                if (Build.VERSION.SDK_INT >= 26) startForegroundService(service); else startService(service);
            } else statusText.setText("Screen capture permission was not granted");
        }
    }
    private void sendAction(String action) {
        Intent i = new Intent(this, RecordingService.class); i.setAction(action);
        if (Build.VERSION.SDK_INT >= 26 && !RecordingService.ACTION_STOP.equals(action)) startForegroundService(i); else startService(i);
    }
    private void refreshButtons() {
        if (recordButton == null) return;
        recordButton.setText(recording ? "●   Recording in progress" : "●   Start recording");
        recordButton.setEnabled(!recording); recordButton.setAlpha(recording ? .55f : 1f);
        pauseButton.setEnabled(recording); stopButton.setEnabled(recording);
        pauseButton.setText(paused ? "Resume" : "Pause");
        pauseButton.setAlpha(recording ? 1f : .42f); stopButton.setAlpha(recording ? 1f : .42f);
    }
    private LinearLayout panel() { LinearLayout l = new LinearLayout(this); l.setOrientation(LinearLayout.VERTICAL); l.setBackground(shape(PANEL, LINE, 17)); return l; }
    private LinearLayout row() { LinearLayout l = new LinearLayout(this); l.setOrientation(LinearLayout.HORIZONTAL); l.setGravity(Gravity.CENTER_VERTICAL); return l; }
    private TextView text(String value, float size, int color, boolean bold) { TextView t = new TextView(this); t.setText(value); t.setTextSize(size); t.setTextColor(color); if (bold) t.setTypeface(Typeface.create("sans-serif-medium", Typeface.NORMAL)); return t; }
    private TextView pill(String value, int bg, int fg) { TextView t = text(value, 9, fg, true); t.setPadding(dp(10), dp(7), dp(10), dp(7)); t.setBackground(shape(bg, bg, 30)); return t; }
    private Button actionButton(String value, int bg, int fg, int height) { Button b = new Button(this); b.setText(value); b.setTextColor(fg); b.setTextSize(12); b.setTypeface(Typeface.create("sans-serif-medium", Typeface.NORMAL)); b.setAllCaps(false); b.setMinHeight(0); b.setMinimumHeight(0); b.setPadding(dp(12), 0, dp(12), 0); b.setBackground(shape(bg, bg, 12)); return b; }
    private GradientDrawable shape(int color, int stroke, int radius) { GradientDrawable d = new GradientDrawable(); d.setColor(color); d.setCornerRadius(dp(radius)); d.setStroke(dp(1), stroke); return d; }
    private GradientDrawable circle(int color) { GradientDrawable d = new GradientDrawable(); d.setColor(color); d.setShape(GradientDrawable.OVAL); return d; }
    private LinearLayout.LayoutParams match() { return new LinearLayout.LayoutParams(-1, -2); }
    private LinearLayout.LayoutParams margin(int l, int t, int r, int b) { LinearLayout.LayoutParams p = match(); p.setMargins(l, t, r, b); return p; }
    private int dp(float n) { return (int)(n * getResources().getDisplayMetrics().density + .5f); }
    @Override protected void onResume() {
        super.onResume();
        Intent query = new Intent(this, RecordingService.class).setAction(RecordingService.ACTION_QUERY);
        try { startService(query); } catch (Exception ignored) { }
    }
    @Override protected void onDestroy() { try { unregisterReceiver(statusReceiver); } catch (Exception ignored) { } super.onDestroy(); }
}
