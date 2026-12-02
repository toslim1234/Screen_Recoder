package com.recorderx.app.model;

import org.junit.Test;
import static org.junit.Assert.*;

public class RecordingConfigTest {
    @Test public void acceptsSupportedCaptureValues() {
        RecordingConfig config = new RecordingConfig("720p", 60, 6_000_000, 5, 30);
        assertEquals("720p", config.resolution);
        assertEquals(60, config.fps);
        assertEquals(1280, config.maxEdge());
        assertEquals(5, config.countdownSeconds);
    }

    @Test public void clampsUnsupportedValuesToSafeDefaults() {
        RecordingConfig config = new RecordingConfig("4K", 120, 100_000_000, -2, 999);
        assertEquals("480p", config.resolution);
        assertEquals(30, config.fps);
        assertEquals(20_000_000, config.bitrate);
        assertEquals(0, config.countdownSeconds);
        assertEquals(240, config.maxDurationMinutes);
    }
}
