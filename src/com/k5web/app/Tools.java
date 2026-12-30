package com.k5web.app;

import java.text.SimpleDateFormat;
import java.util.Date;
import java.util.Locale;

/** 零碎小工具。 */
public final class Tools {
    private Tools() { }

    public static String stamp(long ms) {
        return new SimpleDateFormat("MM-dd HH:mm:ss", Locale.US).format(new Date(ms));
    }

    public static String stampFull(long ms) {
        return new SimpleDateFormat("yyyy-MM-dd HH:mm:ss", Locale.US).format(new Date(ms));
    }
}
