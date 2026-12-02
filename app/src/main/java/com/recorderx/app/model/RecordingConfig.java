package com.recorderx.app.model;

/** Immutable capture configuration validated before the recording service starts. */
public final class RecordingConfig {
    public final String resolution;
    public final int fps;
    public final int bitrate;
    public final int countdownSeconds;
    public final int maxDurationMinutes;

    public RecordingConfig(String resolution, int fps, int bitrate, int countdownSeconds, int maxDurationMinutes) {
        this.resolution = "1080p".equals(resolution) ? "1080p" : "720p".equals(resolution) ? "720p" : "480p";
        this.fps = fps == 24 || fps == 60 ? fps : 30;
        this.bitrate = Math.max(500_000, Math.min(20_000_000, bitrate));
        this.countdownSeconds = Math.max(0, Math.min(10, countdownSeconds));
        this.maxDurationMinutes = Math.max(0, Math.min(240, maxDurationMinutes));
    }

    public int maxEdge() {
        return "1080p".equals(resolution) ? 1920 : "720p".equals(resolution) ? 1280 : 854;
    }

    public String summary() {
        return resolution + " · " + fps + " FPS · " + (bitrate / 1_000_000f) + " Mbps";
    }
}
