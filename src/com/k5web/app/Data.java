package com.k5web.app;

import java.util.ArrayList;
import java.util.List;

/** 内存里的码表副本：页面之间共用，读完再写回电台。 */
public final class Data {
    public static List<Codeplug.Ch> channels = new ArrayList<>();
    public static boolean channelsLoaded;
    public static Codeplug.Settings settings = new Codeplug.Settings();
    public static boolean settingsLoaded;
    public static double[] radio = new double[0];
    public static boolean radioLoaded;
    public static List<Codeplug.Mdc> mdc = new ArrayList<>();
    public static boolean mdcLoaded;
    public static List<Codeplug.Dtmf> dtmf = new ArrayList<>();
    public static boolean dtmfLoaded;
    public static int eepromSize;
    public static double satLng = 0, satLat = 0, satAlt = 0;
    public static String callsign = "";

    private Data() { }

    public static int usedCount() {
        int n = 0;
        for (Codeplug.Ch c : channels) if (c.used) n++;
        return n;
    }
}
