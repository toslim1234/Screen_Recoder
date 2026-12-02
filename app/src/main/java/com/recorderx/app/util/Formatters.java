package com.recorderx.app.util;

import java.text.DateFormat;
import java.util.Date;
import java.util.Locale;

public final class Formatters {
    private Formatters() { }
    public static String size(long bytes) {
        if (bytes < 1024) return bytes + " B";
        if (bytes < 1024L * 1024) return String.format(Locale.US, "%.0f KB", bytes / 1024f);
        return String.format(Locale.US, "%.1f MB", bytes / 1048576f);
    }
    public static String date(long epochSeconds) {
        return DateFormat.getDateTimeInstance(DateFormat.MEDIUM, DateFormat.SHORT).format(new Date(epochSeconds * 1000L));
    }
}
