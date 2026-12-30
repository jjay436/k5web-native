package com.k5web.app;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;

/**
 * 信道 ⇄ k5web 的 xlsx 表格（Sheet1，表头第 1 行，数据第 2..201 行）。
 * 列：A序号 B名字 C带宽 D接收 E发射 F功率 G收亚音类型 H收CTCSS I收DCS
 *     J发亚音类型 K发CTCSS L发DCS M步进 N倒频 O扰频 P忙锁 Q PTT-ID R模式 S DTMF T扫描
 * 这套列跟 k5web 的 K5Channel.xlsx 模板一致，网站和 App 之间可以互相倒。
 */
public final class ChSheet {
    private ChSheet() { }

    private static final String H_BW = "25KHz";
    private static final String H_TONE = "亚音频";
    private static final String H_DCS = "数字亚音";
    private static final String H_DCS_I = "反向数字亚音";
    private static final String ON = "开";
    private static final String OFF = "关";

    public static int importXlsx(byte[] data) throws Exception {
        Map<String, String> cells = Xlsx.read(data);
        if (cells.isEmpty()) throw new Exception("这个 xlsx 里没读到单元格，可能不是 K5 的信道包。");
        String[] name = Xlsx.column(cells, "B", 200);
        String[] bw = Xlsx.column(cells, "C", 200);
        String[] rx = Xlsx.column(cells, "D", 200);
        String[] tx = Xlsx.column(cells, "E", 200);
        String[] pw = Xlsx.column(cells, "F", 200);
        String[] rxType = Xlsx.column(cells, "G", 200);
        String[] rxCt = Xlsx.column(cells, "H", 200);
        String[] rxDc = Xlsx.column(cells, "I", 200);
        String[] txType = Xlsx.column(cells, "J", 200);
        String[] txCt = Xlsx.column(cells, "K", 200);
        String[] txDc = Xlsx.column(cells, "L", 200);
        String[] step = Xlsx.column(cells, "M", 200);
        String[] rev = Xlsx.column(cells, "N", 200);
        String[] scr = Xlsx.column(cells, "O", 200);
        String[] busy = Xlsx.column(cells, "P", 200);
        String[] ptt = Xlsx.column(cells, "Q", 200);
        String[] mode = Xlsx.column(cells, "R", 200);
        String[] dtmf = Xlsx.column(cells, "S", 200);
        String[] scan = Xlsx.column(cells, "T", 200);

        int count = 0;
        while (Data.channels.size() < 200) Data.channels.add(new Codeplug.Ch());
        for (int i = 0; i < 200; i++) {
            double r = num(rx[i], 0), t = num(tx[i], 0);
            if (r <= 0 && t <= 0 && empty(name[i])) continue;
            Codeplug.Ch c = new Codeplug.Ch();
            c.used = true;
            c.name = name[i] == null ? "" : name[i].trim();
            c.rx = r > 0 ? r : t;
            c.tx = t > 0 ? t : c.rx;
            c.bandwidth = H_BW.equals(bwText(bw[i])) ? 1 : 0;
            c.power = powerIndex(pw[i]);
            c.rxTone = 0;
            c.rxToneIdx = -1;
            c.txTone = 0;
            c.txToneIdx = -1;
            applyTone(c, true, rxType[i], rxCt[i], rxDc[i]);
            applyTone(c, false, txType[i], txCt[i], txDc[i]);
            c.step = stepIndex(num(step[i], 12.5));
            c.reverse = onOff(rev[i]);
            c.scramb = (int) num(scr[i], 0);
            c.busy = onOff(busy[i]);
            c.pttid = pttIndex(ptt[i]);
            c.mode = modeIndex(mode[i]);
            c.dtmf = onOff(dtmf[i]);
            String sc = scan[i] == null ? "" : scan[i];
            c.scanI = sc.contains("I") && !sc.contains("II");
            c.scanII = sc.contains("II");
            if (sc.contains("I") && sc.contains("II")) {
                c.scanI = true;
                c.scanII = true;
            }
            Data.channels.set(i, c);
            Data.channelsLoaded = true;
            count++;
        }
        if (count == 0) throw new Exception("表格里没有可用的信道行（接收/发射频率都是空的）。");
        return count;
    }

    /** 把本地信道表导成 k5web 模板样式的 xlsx。 */
    public static byte[] exportXlsx() {
        List<String[]> rows = new ArrayList<String[]>();
        rows.add(new String[]{"序号", "信道名称", "带宽", "接收频率", "发射频率", "功率",
                "接收亚音类型", "接收CTCSS", "接收DCS", "发射亚音类型", "发射CTCSS", "发射DCS",
                "步进频率", "倒频", "扰频", "忙锁", "PTT-ID", "模式", "DTMF", "扫描"});
        for (int i = 0; i < 200; i++) {
            Codeplug.Ch c = i < Data.channels.size() ? Data.channels.get(i) : null;
            String[] r = new String[20];
            r[0] = String.valueOf(i + 1);
            if (c == null || !c.used) {
                rows.add(r);
                continue;
            }
            r[1] = c.name;
            r[2] = c.bandwidth == 1 ? H_BW : "12.5KHz";
            r[3] = fmt(c.rx);
            r[4] = fmt(c.tx);
            r[5] = Codeplug.POWER[Math.max(0, Math.min(3, c.power))];
            r[6] = toneName(c.rxTone);
            if (c.rxTone == 1) r[7] = toneValue(c.rxToneIdx);
            if (c.rxTone == 2 || c.rxTone == 3) r[8] = dcsValue(c.rxToneIdx);
            r[9] = toneName(c.txTone);
            if (c.txTone == 1) r[10] = toneValue(c.txToneIdx);
            if (c.txTone == 2 || c.txTone == 3) r[11] = dcsValue(c.txToneIdx);
            r[12] = String.valueOf(c.step >= 0 && c.step < Codeplug.STEP.length ? Codeplug.STEP[c.step] : 12.5);
            r[13] = c.reverse ? ON : OFF;
            r[14] = String.valueOf(c.scramb);
            r[15] = c.busy ? ON : OFF;
            r[16] = pttName(c.pttid);
            r[17] = c.mode == 0 ? "FM" : (c.mode == 1 ? "AM" : "USB");
            r[18] = c.dtmf ? ON : OFF;
            StringBuilder sc = new StringBuilder();
            if (c.scanI) sc.append("I");
            if (c.scanII) {
                if (sc.length() > 0) sc.append(",");
                sc.append("II");
            }
            r[19] = sc.toString();
            rows.add(r);
        }
        return Xlsx.write(rows, "Sheet1");
    }

    // ---------- 小工具 ----------

    private static boolean empty(String s) {
        return s == null || s.trim().length() == 0;
    }

    private static String bwText(String s) {
        if (s == null) return "";
        return s.replace(" ", "");
    }

    private static int powerIndex(String s) {
        String t = s == null ? "" : s.trim();
        if (t.contains("低") || t.equalsIgnoreCase("low")) return 0;
        if (t.contains("中高")) return 2;
        if (t.contains("中低")) return 1;
        if (t.contains("中") || t.equalsIgnoreCase("med")) return 2;
        if (t.contains("高") || t.equalsIgnoreCase("high")) return 3;
        return 3;
    }

    private static int stepIndex(double khz) {
        int best = 4;
        double bd = Double.MAX_VALUE;
        for (int i = 0; i < Codeplug.STEP.length; i++) {
            double d = Math.abs(Codeplug.STEP[i] - khz);
            if (d < bd) {
                bd = d;
                best = i;
            }
        }
        return best;
    }

    private static boolean onOff(String s) {
        String t = s == null ? "" : s.trim();
        return t.contains("开") || t.equalsIgnoreCase("on") || t.equals("1") || t.equals("是");
    }

    private static int modeIndex(String s) {
        String t = s == null ? "" : s.trim().toUpperCase();
        if (t.contains("AM")) return 1;
        if (t.contains("USB")) return 2;
        return 0;
    }

    private static int pttIndex(String s) {
        String t = s == null ? "" : s.trim();
        if (t.contains("上线") && t.contains("下线")) return 2;
        if (t.contains("下线") || t.toUpperCase().contains("DOWW")) return 1;
        if (t.contains("Quindar")) return 3;
        if (t.contains("上线")) return 0;
        return 0;
    }

    private static String pttName(int idx) {
        switch (idx) {
            case 1: return "下线码";
            case 2: return "上线+下线码";
            case 3: return "Quindar码";
            default: return "上线码";
        }
    }

    private static String toneName(int type) {
        switch (type) {
            case 1: return H_TONE;
            case 2: return H_DCS;
            case 3: return H_DCS_I;
            default: return "";
        }
    }

    private static String toneValue(int idx) {
        if (idx < 0 || idx >= Codeplug.CTCSS.length) return "";
        return String.valueOf(Codeplug.CTCSS[idx]);
    }

    private static String dcsValue(int idx) {
        if (idx < 0 || idx >= Codeplug.DCS.length) return "";
        return String.valueOf(Codeplug.DCS[idx]);
    }

    private static void applyTone(Codeplug.Ch c, boolean rx, String type, String ct, String dc) {
        int t = 0;
        String ts = type == null ? "" : type.trim();
        if (ts.contains("反向") || ts.contains("(I)") || ts.contains("DTCS(I)")) t = 3;
        else if (ts.contains("数字") || ts.contains("DTCS")) t = 2;
        else if (ts.contains("亚音") || ts.equalsIgnoreCase("Tone")) t = 1;
        if (t == 0) return;
        int idx = -1;
        if (t == 1) {
            double v = num(ct, 0);
            if (v > 0) {
                double bd = Double.MAX_VALUE;
                for (int i = 0; i < Codeplug.CTCSS.length; i++) {
                    double d = Math.abs(Codeplug.CTCSS[i] - v);
                    if (d < bd) {
                        bd = d;
                        idx = i;
                    }
                }
            }
        } else {
            int v = (int) num(dc, 0);
            if (v > 0) {
                for (int i = 0; i < Codeplug.DCS.length; i++) {
                    if (Codeplug.DCS[i] == v) {
                        idx = i;
                        break;
                    }
                }
            }
        }
        if (idx < 0) return;
        if (rx) {
            c.rxTone = t;
            c.rxToneIdx = idx;
        } else {
            c.txTone = t;
            c.txToneIdx = idx;
        }
    }

    private static double num(String s, double def) {
        if (s == null) return def;
        try {
            return Double.parseDouble(s.replaceAll("[^0-9.\\-]", ""));
        } catch (Exception e) {
            return def;
        }
    }

    private static String fmt(double v) {
        return String.format(java.util.Locale.US, "%.5f", v);
    }
}
