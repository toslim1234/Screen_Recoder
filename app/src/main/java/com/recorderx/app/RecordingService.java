package com.recorderx.app;

import android.app.Notification;
import android.app.NotificationChannel;
import android.app.PendingIntent;
import android.app.NotificationManager;
import android.app.Service;
import android.content.Context;
import android.content.Intent;
import android.content.pm.ServiceInfo;
import android.hardware.display.DisplayManager;
import android.hardware.display.VirtualDisplay;
import android.media.MediaRecorder;
import android.media.projection.MediaProjection;
import android.media.projection.MediaProjectionManager;
import android.os.Build;
import android.os.Handler;
import android.os.IBinder;
import android.os.Looper;
import android.os.SystemClock;
import android.util.DisplayMetrics;
import android.view.WindowManager;
import com.recorderx.app.data.RecordingOutput;
import com.recorderx.app.model.RecordingConfig;

import java.util.Locale;

public class RecordingService extends Service {
    public static final String ACTION_START = "recorderx.START";
    public static final String ACTION_PAUSE = "recorderx.PAUSE";
    public static final String ACTION_RESUME = "recorderx.RESUME";
    public static final String ACTION_STOP = "recorderx.STOP";
    public static final String ACTION_STATUS = "recorderx.STATUS";
    public static final String ACTION_QUERY = "recorderx.QUERY";
    public static final String EXTRA_STATUS = "status";
    public static final String EXTRA_TIMER = "timer";
    public static final String EXTRA_RESULT_CODE = "resultCode";
    public static final String EXTRA_DATA = "captureData";
    public static final String EXTRA_PROFILE = "profile";
    public static final String EXTRA_FPS = "fps";
    public static final String EXTRA_BITRATE = "bitrate";
    public static final String EXTRA_COUNTDOWN = "countdownSeconds";
    public static final String EXTRA_MAX_DURATION = "maxDurationMinutes";
    public static final String EXTRA_MICROPHONE = "microphoneEnabled";

    private static final String CHANNEL_ID = "recorderx_capture";
    private MediaProjection projection;
    private MediaRecorder recorder;
    private VirtualDisplay virtualDisplay;
    private RecordingOutput output;
    private long startElapsed, pausedDuration, pauseStarted;
    private boolean paused, stopping, captureStarted;
    private String lastStatus = "Ready to record";
    private String lastTimer = "00:00:00";
    private int targetFps = 30;
    private int countdownSeconds = 0, maxDurationMinutes = 0;
    private boolean microphoneEnabled = false;
    private long countdownStartMs;
    private final Runnable countdownRunnable = new Runnable() {
        @Override public void run() {
            if (projection == null || stopping || recorder == null) return;
            long left = countdownSeconds - ((SystemClock.elapsedRealtime() - countdownStartMs) / 1000);
            if (left > 0) {
                broadcastStatus("Starting in " + left, "00:00:00");
                timerHandler.postDelayed(this, 500);
            } else {
                try {
                    recorder.start();
                    captureStarted = true;
                    startElapsed = SystemClock.elapsedRealtime();
                    pausedDuration = 0;
                    paused = false;
                    stopping = false;
                    timerHandler.removeCallbacks(timerRunnable);
                    timerHandler.post(timerRunnable);
                    broadcastStatus("Recording", "00:00:00");
                    updateNotification("Recording screen · " + targetFps + " FPS target");
                    if (maxDurationMinutes > 0) timerHandler.postDelayed(autoStopRunnable, maxDurationMinutes * 60L * 1000L);
                } catch (Exception e) {
                    broadcastStatus("Recording start failed: " + readableError(e), "00:00:00");
                    stopRecording(false);
                }
            }
        }
    };
    private final Runnable autoStopRunnable = new Runnable() {
        @Override public void run() {
            if (recorder != null && !stopping) {
                broadcastStatus("Auto-stop limit reached", formattedElapsed());
                stopRecording(true);
            }
        }
    };
    private final Handler timerHandler = new Handler(Looper.getMainLooper());
    private final Runnable timerRunnable = new Runnable() {
        @Override public void run() {
            if (projection == null || stopping) return;
            broadcastStatus(paused ? "Paused" : "Recording", formattedElapsed());
            timerHandler.postDelayed(this, 1000);
        }
    };


    @Override public int onStartCommand(Intent intent, int flags, int startId) {
        if (intent == null || intent.getAction() == null) return START_NOT_STICKY;
        String action = intent.getAction();
        if (ACTION_START.equals(action)) {
            boolean wantsMic = intent.getBooleanExtra(EXTRA_MICROPHONE, false);
            if (Build.VERSION.SDK_INT >= 29) {
                int serviceTypes = ServiceInfo.FOREGROUND_SERVICE_TYPE_MEDIA_PROJECTION;
                if (wantsMic && Build.VERSION.SDK_INT >= 30) serviceTypes |= ServiceInfo.FOREGROUND_SERVICE_TYPE_MICROPHONE;
                startForeground(42, buildNotification("Preparing screen capture"), serviceTypes);
            } else {
                startForeground(42, buildNotification("Preparing screen capture"));
            }
            beginRecording(intent);
        } else if (ACTION_PAUSE.equals(action)) {
            pauseRecording();
        } else if (ACTION_RESUME.equals(action)) {
            resumeRecording();
        } else if (ACTION_STOP.equals(action)) {
            stopRecording(true);
        } else if (ACTION_QUERY.equals(action)) {
            broadcastStatus(lastStatus, lastTimer);
            if (projection == null) stopSelf(startId);
        }
        return START_NOT_STICKY;
    }

    private void beginRecording(Intent intent) {
        if (projection != null) return;
        try {
            microphoneEnabled = intent.getBooleanExtra(EXTRA_MICROPHONE, false);
            int resultCode = intent.getIntExtra(EXTRA_RESULT_CODE, 0);
            Intent data;
            if (Build.VERSION.SDK_INT >= 33) data = intent.getParcelableExtra(EXTRA_DATA, Intent.class);
            else data = intent.getParcelableExtra(EXTRA_DATA);
            MediaProjectionManager manager = (MediaProjectionManager)getSystemService(Context.MEDIA_PROJECTION_SERVICE);
            projection = manager.getMediaProjection(resultCode, data);
            if (projection == null) throw new IllegalStateException("Screen capture session unavailable");

            DisplayMetrics metrics = new DisplayMetrics();
            WindowManager wm = (WindowManager)getSystemService(WINDOW_SERVICE);
            wm.getDefaultDisplay().getRealMetrics(metrics);
            RecordingConfig config = new RecordingConfig(intent.getStringExtra(EXTRA_PROFILE),
                    intent.getIntExtra(EXTRA_FPS, 30), intent.getIntExtra(EXTRA_BITRATE, 1_500_000),
                    intent.getIntExtra(EXTRA_COUNTDOWN, 0), intent.getIntExtra(EXTRA_MAX_DURATION, 0));
            float scale = Math.min(1f, config.maxEdge() / (float)Math.max(metrics.widthPixels, metrics.heightPixels));
            int width = Math.max(2, ((int)(metrics.widthPixels * scale)) & ~1);
            int height = Math.max(2, ((int)(metrics.heightPixels * scale)) & ~1);
            int density = metrics.densityDpi;
            int bitrate = config.bitrate;
            int fps = config.fps;
            countdownSeconds = config.countdownSeconds;
            maxDurationMinutes = config.maxDurationMinutes;
            targetFps = fps;
            output = RecordingOutput.create(this);

            recorder = new MediaRecorder();
            if (microphoneEnabled) {
                recorder.setAudioSource(MediaRecorder.AudioSource.MIC);
            }
            recorder.setVideoSource(MediaRecorder.VideoSource.SURFACE);
            recorder.setOutputFormat(MediaRecorder.OutputFormat.MPEG_4);
            recorder.setVideoEncoder(MediaRecorder.VideoEncoder.H264);
            recorder.setVideoSize(width, height);
            recorder.setVideoFrameRate(fps);
            recorder.setVideoEncodingBitRate(bitrate);
            if (microphoneEnabled) {
                recorder.setAudioEncoder(MediaRecorder.AudioEncoder.AAC);
                recorder.setAudioEncodingBitRate(128_000);
                recorder.setAudioSamplingRate(44_100);
            }
            output.setOutput(recorder);
            recorder.prepare();
            projection.registerCallback(new MediaProjection.Callback() {
                @Override public void onStop() { if (!stopping) stopRecording(true); }
            }, timerHandler);
            virtualDisplay = projection.createVirtualDisplay("RecorderX", width, height, density,
                    DisplayManager.VIRTUAL_DISPLAY_FLAG_AUTO_MIRROR, recorder.getSurface(), null, null);
            pausedDuration = 0; paused = false; stopping = false;
            if (countdownSeconds > 0) {
                countdownStartMs = SystemClock.elapsedRealtime();
                broadcastStatus("Starting in " + countdownSeconds, "00:00:00");
                updateNotification("Starting countdown");
                timerHandler.removeCallbacks(countdownRunnable);
                timerHandler.post(countdownRunnable);
            } else countdownRunnable.run();
        } catch (Exception e) {
            broadcastStatus("Could not start: " + readableError(e), "00:00:00");
            stopRecording(false);
        }
    }

    private void pauseRecording() {
        if (recorder == null || !captureStarted || paused || stopping) return;
        try {
            if (Build.VERSION.SDK_INT >= 24) {
                recorder.pause();
                paused = true;
                pauseStarted = SystemClock.elapsedRealtime();
                broadcastStatus("Paused", formattedElapsed());
                updateNotification("Recording paused");
            } else broadcastStatus("Pause unsupported on this Android version", formattedElapsed());
        } catch (Exception e) { broadcastStatus("Pause failed", formattedElapsed()); }
    }

    private void resumeRecording() {
        if (recorder == null || !paused || stopping) return;
        try {
            if (Build.VERSION.SDK_INT >= 24) {
                recorder.resume();
                pausedDuration += SystemClock.elapsedRealtime() - pauseStarted;
                paused = false;
                broadcastStatus("Recording", formattedElapsed());
                updateNotification("Recording screen · " + targetFps + " FPS target");
            }
        } catch (Exception e) { broadcastStatus("Resume failed", formattedElapsed()); }
    }

    private void stopRecording(boolean save) {
        if (stopping) return;
        stopping = true;
        timerHandler.removeCallbacks(timerRunnable);
        timerHandler.removeCallbacks(countdownRunnable);
        timerHandler.removeCallbacks(autoStopRunnable);
        boolean finalized = false;
        try { if (recorder != null) { recorder.stop(); finalized = true; } } catch (Exception ignored) {}
        try { if (recorder != null) recorder.reset(); } catch (Exception ignored) {}
        try { if (recorder != null) recorder.release(); } catch (Exception ignored) {}
        recorder = null;
        try { if (virtualDisplay != null) virtualDisplay.release(); } catch (Exception ignored) {}
        virtualDisplay = null;
        try { if (projection != null) projection.stop(); } catch (Exception ignored) {}
        projection = null;
        if (save && finalized && output != null) {
            try {
                output.publish();
                broadcastStatus("Saved to Movies/RecorderX", formattedElapsed());
            } catch (Exception e) {
                output.discard();
                broadcastStatus("Could not publish recording: " + readableError(e), formattedElapsed());
            }
        } else {
            if (output != null) output.discard();
            broadcastStatus(save ? "Recording too short to save" : "Recording ended", formattedElapsed());
        }
        output = null;
        paused = false;
        captureStarted = false;
        stopForeground(true);
        stopSelf();
    }

    private String formattedElapsed() {
        if (startElapsed <= 0) return "00:00:00";
        long now = paused ? pauseStarted : SystemClock.elapsedRealtime();
        long total = Math.max(0, now - startElapsed - pausedDuration) / 1000;
        long h = total / 3600, m = (total % 3600) / 60, s = total % 60;
        return String.format(Locale.US, "%02d:%02d:%02d", h, m, s);
    }
    private String readableError(Exception e) { String s = e.getMessage(); return s == null ? e.getClass().getSimpleName() : s; }
    private void broadcastStatus(String status, String timer) {
        lastStatus = status;
        lastTimer = timer;
        Intent i = new Intent(ACTION_STATUS).setPackage(getPackageName());
        i.putExtra(EXTRA_STATUS, status); i.putExtra(EXTRA_TIMER, timer); sendBroadcast(i);
    }
    private void updateNotification(String text) {
        NotificationManager nm = (NotificationManager)getSystemService(NOTIFICATION_SERVICE);
        nm.notify(42, buildNotification(text));
    }
    private Notification buildNotification(String text) {
        createChannel();
        Notification.Builder b = Build.VERSION.SDK_INT >= 26 ? new Notification.Builder(this, CHANNEL_ID) : new Notification.Builder(this);
        Intent stopIntent = new Intent(this, RecordingService.class).setAction(ACTION_STOP);
        PendingIntent stopPending = PendingIntent.getService(this, 43, stopIntent,
                PendingIntent.FLAG_UPDATE_CURRENT | (Build.VERSION.SDK_INT >= 23 ? PendingIntent.FLAG_IMMUTABLE : 0));
        Intent toggleIntent = new Intent(this, RecordingService.class).setAction(paused ? ACTION_RESUME : ACTION_PAUSE);
        PendingIntent togglePending = PendingIntent.getService(this, 45, toggleIntent,
                PendingIntent.FLAG_UPDATE_CURRENT | (Build.VERSION.SDK_INT >= 23 ? PendingIntent.FLAG_IMMUTABLE : 0));
        Intent openIntent = new Intent(this, MainActivity.class);
        PendingIntent openPending = PendingIntent.getActivity(this, 44, openIntent,
                PendingIntent.FLAG_UPDATE_CURRENT | (Build.VERSION.SDK_INT >= 23 ? PendingIntent.FLAG_IMMUTABLE : 0));
        b.setContentTitle("Recorder X").setContentText(text)
                .setSmallIcon(android.R.drawable.ic_media_play)
                .setContentIntent(openPending)
                .addAction(paused ? android.R.drawable.ic_media_play : android.R.drawable.ic_media_pause,
                        paused ? "Resume" : "Pause", togglePending)
                .addAction(android.R.drawable.ic_menu_close_clear_cancel, "Stop", stopPending)
                .setOngoing(true).setOnlyAlertOnce(true);
        return b.build();
    }
    private void createChannel() {
        if (Build.VERSION.SDK_INT >= 26) {
            NotificationManager nm = (NotificationManager)getSystemService(NOTIFICATION_SERVICE);
            nm.createNotificationChannel(new NotificationChannel(CHANNEL_ID, "Screen recording", NotificationManager.IMPORTANCE_LOW));
        }
    }
    @Override public void onDestroy() { if (!stopping && (recorder != null || projection != null)) stopRecording(false); super.onDestroy(); }
    @Override public IBinder onBind(Intent intent) { return null; }
}
