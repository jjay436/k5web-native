package com.k5web.app;

import java.io.ByteArrayOutputStream;
import java.io.InputStream;
import java.io.OutputStream;
import java.net.HttpURLConnection;
import java.net.URL;
import java.net.URLEncoder;
import java.util.ArrayList;
import java.util.List;

/**
 * 分享码：信道包 / 开机图用一种紧凑格式打包成字符串，上传到分享码服务器换回一串数字，
 * 对方输入数字即可取回。格式与 k5web 的 utils/channel-share.ts 完全一致，双向互通。
 *
 * 信道：version(1) | count(2) | [index(2) | bitmap(8) | 非零字节…] × count | crc32(4)
 * 开机图：version(1) | bitmap(1024) | crc32(4)
 */
public final class Share {
    public static final int SLOT = 64;
    public static final int IMG = 1024;
    private static final String HOST = "https://api.vicicode.cn/procps/";

    private Share() { }

    // ---------- 基础 ----------

    static String b64(byte[] b) {
        return android.util.Base64.encodeToString(b,
                android.util.Base64.URL_SAFE | android.util.Base64.NO_WRAP | android.util.Base64.NO_PADDING);
    }

    static byte[] unb64(String s) {
        String t = String.valueOf(s == null ? "" : s).trim();
        while (t.length() % 4 != 0) t += "=";
        try {
            // 站点用的是 base64url（- 与 _），不能再换成 + 与 /，否则解出来是错的
            return android.util.Base64.decode(t, android.util.Base64.URL_SAFE | android.util.Base64.NO_WRAP);
        } catch (Exception e) {
            return android.util.Base64.decode(t, android.util.Base64.DEFAULT);
        }
    }

    static long crc32(byte[] b, int len) {
        long crc = 0xFFFFFFFFL;
        for (int i = 0; i < len; i++) {
            crc ^= (b[i] & 0xFF);
            for (int k = 0; k < 8; k++) {
                crc = (crc >>> 1) ^ (0xEDB88320L & (-(crc & 1)));
            }
        }
        return (crc ^ 0xFFFFFFFFL) & 0xFFFFFFFFL;
    }

    private static int u16(byte[] b, int o) { return (b[o] & 0xFF) | ((b[o + 1] & 0xFF) << 8); }

    private static long u32(byte[] b, int o) {
        return ((long) (b[o] & 0xFF)) | ((long) (b[o + 1] & 0xFF) << 8)
                | ((long) (b[o + 2] & 0xFF) << 16) | ((long) (b[o + 3] & 0xFF) << 24);
    }

    private static void put32(byte[] b, int o, long v) {
        b[o] = (byte) (v & 0xFF);
        b[o + 1] = (byte) ((v >>> 8) & 0xFF);
        b[o + 2] = (byte) ((v >>> 16) & 0xFF);
        b[o + 3] = (byte) ((v >>> 24) & 0xFF);
    }

    private static byte[] finish(byte[] body) {
        long crc = crc32(body, body.length);
        byte[] out = new byte[body.length + 4];
        System.arraycopy(body, 0, out, 0, body.length);
        put32(out, body.length, crc);
        return out;
    }

    // ---------- 信道包 ----------

    public static class Item {
        public int index;
        public Codeplug.Ch ch;
    }

    public static String encodeChannels(List<Codeplug.Ch> channels) throws Exception {
        List<byte[]> raws = new ArrayList<byte[]>();
        List<Integer> idx = new ArrayList<Integer>();
        for (int i = 0; i < channels.size(); i++) {
            Codeplug.Ch c = channels.get(i);
            if (c == null || !c.used) continue;
            raws.add(pack(c));
            idx.add(i);
        }
        if (raws.isEmpty()) throw new Exception("没有可分享的信道");
        ByteArrayOutputStream body = new ByteArrayOutputStream();
        body.write(1);
        body.write(raws.size() & 0xFF);
        body.write((raws.size() >> 8) & 0xFF);
        for (int n = 0; n < raws.size(); n++) {
            int i = idx.get(n);
            body.write(i & 0xFF);
            body.write((i >> 8) & 0xFF);
            byte[] raw = raws.get(n);
            byte[] bm = new byte[8];
            ByteArrayOutputStream nz = new ByteArrayOutputStream();
            for (int b = 0; b < SLOT; b++) {
                if (raw[b] != 0) {
                    bm[b >> 3] |= (1 << (b & 7));
                    nz.write(raw[b]);
                }
            }
            body.write(bm, 0, 8);
            byte[] nzb = nz.toByteArray();
            body.write(nzb, 0, nzb.length);
        }
        return b64(finish(body.toByteArray()));
    }

    public static List<Item> decodeChannels(String payload) throws Exception {
        byte[] b = unb64(payload);
        if (b.length < 7) throw new Exception("分享数据为空");
        if (b[0] != 1) throw new Exception("分享数据版本不支持");
        int bodyLen = b.length - 4;
        if (u32(b, bodyLen) != crc32(b, bodyLen)) throw new Exception("分享数据不完整，分享码可能已失效");
        int count = u16(b, 1);
        if (count < 1) throw new Exception("分享数据里的信道数量异常");
        List<Item> out = new ArrayList<Item>();
        int p = 3;
        for (int n = 0; n < count; n++) {
            if (p + 10 > bodyLen) throw new Exception("分享数据不完整");
            Item item = new Item();
            item.index = u16(b, p);
            p += 2;
            byte[] bm = new byte[8];
            System.arraycopy(b, p, bm, 0, 8);
            p += 8;
            byte[] raw = new byte[SLOT];
            for (int byteIdx = 0; byteIdx < SLOT; byteIdx++) {
                if ((bm[byteIdx >> 3] & (1 << (byteIdx & 7))) != 0) {
                    if (p >= bodyLen) throw new Exception("分享数据不完整");
                    raw[byteIdx] = b[p++];
                }
            }
            item.ch = unpack(raw);
            out.add(item);
        }
        if (p != bodyLen) throw new Exception("分享数据格式不对");
        return out;
    }

    // ---------- 信道 64 字节布局 ----------

    static byte[] pack(Codeplug.Ch ch) throws Exception {
        byte[] o = new byte[SLOT];
        long rx = Math.round(ch.rx * 100000);
        long tx = Math.round(ch.tx * 100000);
        put32(o, 0, rx);
        if (rx != 0 && tx != 0) put32(o, 4, Math.abs(tx - rx));
        boolean rxEff = ch.rxToneIdx >= 0;
        boolean txEff = ch.txToneIdx >= 0;
        o[10] = (byte) (rxEff ? (ch.rxTone & 0x0F) : 0);
        o[11] = (byte) (txEff ? (ch.txTone & 0x0F) : 0);
        o[12] = (byte) (rx != 0 && tx != 0 && tx < rx ? 2 : 0);
        o[13] = (byte) ch.bandwidth;
        o[14] = (byte) k8Step(stepKhz(ch.step));
        o[15] = (byte) ch.scramb;
        o[16] = (byte) (ch.power >= 2 ? 1 : 0);
        o[17] = (byte) (ch.busy ? 1 : 0);
        o[18] = (byte) (ch.reverse ? 1 : 0);
        o[19] = (byte) (ch.dtmf ? 1 : 0);
        o[20] = (byte) Math.max(0, Math.min(3, ch.pttid));
        o[21] = (byte) (ch.mode == 1 ? 1 : 0);
        o[22] = (byte) (ch.scanI ? 1 : (ch.scanII ? 2 : 0));
        o[23] = 4;
        byte[] name = Charset.encode(ch.name, "gb2312");
        for (int i = 0; i < 16 && i < name.length; i++) o[24 + i] = name[i];
        if (rxEff) put32(o, 40, toneRaw(ch.rxTone, ch.rxToneIdx));
        if (txEff) put32(o, 44, toneRaw(ch.txTone, ch.txToneIdx));
        return o;
    }

    static Codeplug.Ch unpack(byte[] b) {
        Codeplug.Ch ch = new Codeplug.Ch();
        ch.used = true;
        double rx = u32(b, 0) / 100000.0;
        long diff = u32(b, 4);
        int dir = b[12] & 0x0F;
        double tx = dir == 2 ? rx - diff / 100000.0 : rx + diff / 100000.0;
        ch.rx = round5(rx);
        ch.tx = round5(tx);
        ch.rxTone = b[10] & 0x0F;
        ch.txTone = b[11] & 0x0F;
        long rRx = u32(b, 40), rTx = u32(b, 44);
        ch.rxToneIdx = toneIdx(ch.rxTone, rRx);
        ch.txToneIdx = toneIdx(ch.txTone, rTx);
        ch.bandwidth = b[13] & 0xFF;
        ch.step = stepIdx(k8StepKhz(b[14] & 0xFF));
        ch.scramb = b[15] & 0xFF;
        ch.power = (b[16] & 0x0F) == 1 ? 3 : 0;
        ch.busy = b[17] != 0;
        ch.reverse = b[18] != 0;
        ch.dtmf = b[19] != 0;
        ch.pttid = b[20] & 0x0F;
        ch.mode = (b[21] & 0x0F) == 1 ? 1 : 0;
        ch.scanII = (b[22] & 0x0F) == 2;
        ch.scanI = (b[22] & 0x0F) == 1;
        byte[] name = new byte[16];
        System.arraycopy(b, 24, name, 0, 16);
        ch.name = Charset.decode(name, "gb2312");
        return ch;
    }

    private static double round5(double v) { return Math.round(v * 100000.0) / 100000.0; }

    private static final double[] K8_STEP = {1, 1.5, 2, 2.5, 5, 6.25, 8.33, 9, 10, 12.5, 15, 20, 25};

    private static double stepKhz(int idx) {
        if (idx < 0 || idx >= Codeplug.STEP.length) return 0;
        return Codeplug.STEP[idx];
    }

    private static int k8Step(double khz) {
        if (khz <= 0) return 0;
        for (int i = 0; i < K8_STEP.length; i++) if (Math.abs(K8_STEP[i] - khz) < 0.005) return i;
        int best = 0;
        double bd = Double.MAX_VALUE;
        for (int i = 0; i < K8_STEP.length; i++) {
            double d = Math.abs(K8_STEP[i] - khz);
            if (d < bd) { bd = d; best = i; }
        }
        return best;
    }

    private static double k8StepKhz(int i) { return (i >= 0 && i < K8_STEP.length) ? K8_STEP[i] : 0; }

    private static int stepIdx(double khz) {
        int best = 0;
        double bd = Double.MAX_VALUE;
        for (int i = 0; i < Codeplug.STEP.length; i++) {
            double d = Math.abs(Codeplug.STEP[i] - khz);
            if (d < bd) { bd = d; best = i; }
        }
        return best;
    }

    private static long toneRaw(int type, int idx) {
        if (idx < 0) return 0;
        if (type == 1) {
            if (idx >= Codeplug.CTCSS.length) return 0;
            return Math.round(Codeplug.CTCSS[idx] * 10);
        }
        if (type == 2 || type == 3) {
            if (idx >= Codeplug.DCS.length) return 0;
            String d = String.format("%03d", Codeplug.DCS[idx]);
            long v = 0;
            for (int i = 0; i < 3; i++) v |= (long) ((d.charAt(i) - '0') & 7) << (3 * (2 - i));
            return v;
        }
        return 0;
    }

    private static int toneIdx(int type, long raw) {
        if (type == 1) {
            double f = raw / 10.0;
            if (f <= 0) return -1;
            int best = -1;
            double bd = Double.MAX_VALUE;
            for (int i = 0; i < Codeplug.CTCSS.length; i++) {
                double d = Math.abs(Codeplug.CTCSS[i] - f);
                if (d < bd) { bd = d; best = i; }
            }
            return bd < 1.5 ? best : -1;
        }
        if (type == 2 || type == 3) {
            if (raw <= 0) return -1;
            int num = 0;
            for (int i = 0; i < 3; i++) num = num * 10 + (int) ((raw >>> (3 * (2 - i))) & 7);
            for (int i = 0; i < Codeplug.DCS.length; i++) if (Codeplug.DCS[i] == num) return i;
            return -1;
        }
        return -1;
    }

    // ---------- 开机图 ----------

    /** 128×64 像素（ARGB，黑为点） → 1024B 位图，与站点 packImage 一致：每列 8 像素 1 字节。 */
    public static byte[] packImage(int[] argb, int w, int h) {
        byte[] out = new byte[IMG];
        int p = 0;
        for (int y = 0; y < 64; y += 8) {
            for (int x = 0; x < 128; x++) {
                int v = 0;
                for (int j = 0; j < 8; j++) {
                    int yy = y + j;
                    if (yy >= h || x >= w) continue;
                    int c = argb[yy * w + x];
                    int lum = ((c >> 16 & 0xFF) * 299 + (c >> 8 & 0xFF) * 587 + (c & 0xFF) * 114) / 1000;
                    if (lum < 128) v |= (1 << j);
                }
                out[p++] = (byte) v;
            }
        }
        return out;
    }

    public static int[] unpackImage(byte[] b) {
        int[] argb = new int[128 * 64];
        int p = 0;
        for (int y = 0; y < 64; y += 8) {
            for (int x = 0; x < 128; x++) {
                int v = b[p++] & 0xFF;
                for (int j = 0; j < 8; j++) {
                    argb[(y + j) * 128 + x] = ((v >> j) & 1) != 0 ? 0xFF000000 : 0xFFFFFFFF;
                }
            }
        }
        return argb;
    }

    public static String encodeImage(byte[] bits) {
        ByteArrayOutputStream body = new ByteArrayOutputStream();
        body.write(1);
        byte[] tail = new byte[IMG];
        System.arraycopy(bits, 0, tail, 0, Math.min(bits.length, IMG));
        body.write(tail, 0, IMG);
        return b64(finish(body.toByteArray()));
    }

    public static byte[] decodeImage(String payload) throws Exception {
        byte[] b = unb64(payload);
        if (b.length != 1 + IMG + 4) throw new Exception("不是开机图分享数据");
        if (b[0] != 1) throw new Exception("分享数据版本不支持");
        if (u32(b, 1 + IMG) != crc32(b, 1 + IMG)) throw new Exception("分享数据不完整");
        byte[] img = new byte[IMG];
        System.arraycopy(b, 1, img, 0, IMG);
        return img;
    }

    // ---------- 服务器 ----------

    /** 上传分享数据 → 数字分享码。数据量大时服务器先返回 trace_id，这里会等一会儿再取。 */
    public static String publish(String payload) throws Exception {
        String body = "info=" + URLEncoder.encode(payload, "UTF-8");
        String text = post(body);
        for (int i = 0; i < 6; i++) {
            java.util.regex.Matcher mi = java.util.regex.Pattern.compile("\"id\"\\s*:\\s*\"?([0-9]+)\"?").matcher(text);
            if (mi.find()) return mi.group(1);
            java.util.regex.Matcher mt = java.util.regex.Pattern.compile("\"trace_id\"\\s*:\\s*\"([^\"]+)\"?").matcher(text);
            if (!mt.find()) break;
            Thread.sleep(1500);
            text = get(HOST + "?trace_id=" + URLEncoder.encode(mt.group(1), "UTF-8"));
        }
        throw new Exception("服务器没有返回分享码：" + trim(text, 80));
    }

    /** 数字分享码 → 分享数据。 */
    public static String fetch(long code) throws Exception {
        String info = get(HOST + "?id=" + code).trim();
        if (info.isEmpty()) throw new Exception("分享码不存在或已失效");
        if (!info.matches("[A-Za-z0-9_-]+")) throw new Exception("分享码已失效，取回的不是有效数据");
        return info;
    }

    private static String post(String body) throws Exception {
        HttpURLConnection c = (HttpURLConnection) new URL(HOST).openConnection();
        c.setConnectTimeout(15000);
        c.setReadTimeout(20000);
        c.setRequestMethod("POST");
        c.setDoOutput(true);
        c.setRequestProperty("content-type", "application/x-www-form-urlencoded");
        OutputStream out = c.getOutputStream();
        out.write(body.getBytes("UTF-8"));
        out.close();
        int code = c.getResponseCode();
        String text = readAll(code >= 400 ? c.getErrorStream() : c.getInputStream());
        if (code < 200 || code >= 300) throw new Exception("服务器返回 HTTP " + code + "：" + trim(text, 60));
        return text;
    }

    private static String get(String url) throws Exception {
        HttpURLConnection c = (HttpURLConnection) new URL(url).openConnection();
        c.setConnectTimeout(15000);
        c.setReadTimeout(20000);
        int code = c.getResponseCode();
        String text = readAll(code >= 400 ? c.getErrorStream() : c.getInputStream());
        if (code < 200 || code >= 300) throw new Exception("服务器返回 HTTP " + code);
        return text;
    }

    private static String readAll(InputStream in) throws Exception {
        if (in == null) return "";
        ByteArrayOutputStream bo = new ByteArrayOutputStream();
        byte[] buf = new byte[4096];
        int n;
        while ((n = in.read(buf)) > 0) bo.write(buf, 0, n);
        in.close();
        return new String(bo.toByteArray(), "UTF-8");
    }

    private static String trim(String s, int n) {
        if (s == null) return "";
        return s.length() <= n ? s : s.substring(0, n);
    }
}
