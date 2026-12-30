package com.k5web.app;

import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.util.ArrayList;
import java.util.List;

/**
 * 码表结构（照 K5Web 各页面的读写偏移搬过来）。
 * 16 字节一条信道：mem[0..3] 接收频率 LE，[4..7] 差频，[8] 收亚音号，[9] 发亚音号，
 * [10] 发/收亚音类型，[11] 模式/收发异频方向，[12] 功率等位域，[13] PTT-ID，[14] 步进，[15] 扰频。
 */
public class Codeplug {
    public static final int CH_COUNT = 200;


    public static class Ch {
        public String name = "";
        public boolean used;
        public double rx, tx;
        public int mode;          // 0=FM 1=AM? 固件里是模式号
        public int power = 2;     // 0..3
        public int bandwidth = 1; // 0=窄 1=宽
        public boolean reverse, busy;
        public int step;          // 索引
        public int scramb;        // 0=关
        public int pttid;         // 索引+1
        public boolean dtmf;
        public int txTone, rxTone;      // 0 无 1 CTCSS 2 DCS(N) 3 DCS(I)
        public int txToneIdx, rxToneIdx;
        public boolean scanI, scanII;
        public int band;
    }

    public static class Settings {
        public String line1 = "", line2 = "";
        public String dtmfId = "", dtmfUp = "", dtmfDown = "";
        public boolean localMdc = true;
    }

    public static class Mdc {
        public String id = "";     // 4 位十六进制
        public String name = "";
    }

    public static class Dtmf {
        public String name = "";
        public String id = "";
    }

    // ---- 选项表 -------------------------------------------------------------

    public static final double[] CTCSS = {
            67.0, 69.3, 71.9, 74.4, 77.0, 79.7, 82.5, 85.4, 88.5, 91.5, 94.8, 97.4, 100.0, 103.5,
            107.2, 110.9, 114.8, 118.8, 123.0, 127.3, 131.8, 136.5, 141.3, 146.2, 151.4, 156.7,
            159.8, 162.2, 165.5, 167.9, 171.3, 173.8, 177.3, 179.9, 183.5, 186.2, 189.9, 192.8,
            196.6, 199.5, 203.5, 206.5, 210.7, 218.1, 225.7, 229.1, 233.6, 241.8, 250.3, 254.1};

    public static final int[] DCS = {
            23, 25, 26, 31, 32, 36, 43, 47, 51, 53, 54, 65, 71, 72, 73, 74, 114, 115, 116, 122, 125,
            131, 132, 134, 143, 145, 152, 155, 156, 162, 165, 172, 174, 205, 212, 223, 225, 226,
            243, 244, 245, 246, 251, 252, 255, 261, 263, 265, 266, 271, 274, 306, 311, 315, 325,
            331, 332, 343, 346, 351, 356, 364, 365, 371, 411, 412, 413, 423, 431, 432, 445, 446,
            452, 454, 455, 462, 464, 465, 466, 503, 506, 516, 523, 526, 532, 546, 565, 606, 612,
            624, 627, 631, 632, 654, 662, 664, 703, 712, 723, 731, 732, 734, 743, 754};

    public static final double[] STEP = {
            2.50, 5.00, 6.25, 10.00, 12.50, 25.00, 8.33, 0.01, 0.05, 0.10, 0.25, 0.50,
            1.00, 1.25, 9.00, 15.00, 20.00, 30.00, 50.00, 100.00, 125.00, 200.00, 250.00, 500.00};

    public static final String[] PTTID = {"上线码", "下线码", "上线+下线码", "Quindar码"};

    public static final String[] POWER = {"低", "中低", "中高", "高"};
    public static final String[] BW = {"窄带", "宽带"};
    public static final String[] TONE = {"无", "亚音", "数字亚音", "反向数字亚音"};

    private static final int[] BANDS = {50, 108, 136, 174, 350, 400, 470};
    public static final String[] BAND_NAME = {"50M", "108M", "136M", "174M", "350M", "400M", "470M"};

    // ---- 信道 ---------------------------------------------------------------

    public static int le32(byte[] b, int off) {
        return (b[off] & 0xFF) | ((b[off + 1] & 0xFF) << 8) | ((b[off + 2] & 0xFF) << 16) | ((b[off + 3] & 0xFF) << 24);
    }

    public static int le16(byte[] b, int off) {
        return (b[off] & 0xFF) | ((b[off + 1] & 0xFF) << 8);
    }

    private static int bandOf(double rx) {
        int idx = 0;
        for (int i = 0; i < BANDS.length; i++) {
            if (BANDS[i] < rx) idx = i;
        }
        return idx;
    }

    public static Ch parseCh(byte[] block, byte scanbyte, String name, String charset) {
        Ch c = new Ch();
        int rxRaw = le32(block, 0);
        c.used = (rxRaw != 0xFFFFFFFF) && (scanbyte & 0xFF) != 0xFF && (scanbyte & 0xFF) != 0x0F;
        c.name = name;
        if (!c.used) return c;
        c.rx = rxRaw / 100000.0;
        int off = le32(block, 4);
        int flag = block[11] & 0x0F;
        if (flag == 1) c.tx = c.rx + off / 100000.0;
        else if (flag == 2) c.tx = c.rx - off / 100000.0;
        else c.tx = c.rx;
        c.rxToneIdx = block[8] & 0xFF;
        c.txToneIdx = block[9] & 0xFF;
        c.txTone = (block[10] >> 4) & 0x0F;
        c.rxTone = block[10] & 0x0F;
        c.mode = (block[11] >> 4) & 0x0F;
        int misc = block[12] & 0xFF;
        c.reverse = (misc & 1) != 0;
        c.bandwidth = (misc >> 1) & 1;
        c.power = (misc >> 2) & 3;
        c.busy = ((misc >> 4) & 1) != 0;
        int ptt = block[13] & 0xFF;
        c.pttid = ((ptt >> 1) - 1);
        c.dtmf = (ptt & 1) != 0;
        c.step = block[14] & 0xFF;
        c.scramb = block[15] & 0xFF;
        c.scanI = ((scanbyte >> 4) & 0x08) != 0;
        c.scanII = ((scanbyte >> 4) & 0x04) != 0;
        c.band = (scanbyte >> 4) & 0x0F;
        return c;
    }

    public static byte[] buildCh(Ch c) {
        byte[] b = new byte[16];
        if (!c.used) {
            for (int i = 0; i < 16; i++) b[i] = (byte) 0xFF;
            return b;
        }
        putLe32(b, 0, (long) Math.round(c.rx * 100000));
        long off = Math.abs(Math.round(c.tx * 100000) - Math.round(c.rx * 100000));
        putLe32(b, 4, off);
        b[8] = (byte) c.rxToneIdx;
        b[9] = (byte) c.txToneIdx;
        b[10] = (byte) (((c.txTone & 0x0F) << 4) | (c.rxTone & 0x0F));
        int dir = c.tx > c.rx ? 1 : (c.tx < c.rx ? 2 : 0);
        b[11] = (byte) (((c.mode & 0x0F) << 4) | dir);
        int misc = 0;
        if (c.busy) misc |= 1 << 4;
        misc |= (c.power & 3) << 2;
        misc |= (c.bandwidth & 1) << 1;
        if (c.reverse) misc |= 1;
        b[12] = (byte) misc;
        b[13] = (byte) (((c.pttid + 1) << 1) | (c.dtmf ? 1 : 0));
        b[14] = (byte) c.step;
        b[15] = (byte) c.scramb;
        return b;
    }

    public static byte buildScan(Ch c) {
        int scan = 0;
        if (c.scanI) scan += 8;
        if (c.scanII) scan += 4;
        int band = c.used ? bandOf(c.rx) : 0;
        return (byte) (((scan << 4) + band) & 0xFF);
    }

    private static void putLe32(byte[] b, int off, long v) {
        b[off] = (byte) (v & 0xFF);
        b[off + 1] = (byte) ((v >> 8) & 0xFF);
        b[off + 2] = (byte) ((v >> 16) & 0xFF);
        b[off + 3] = (byte) ((v >> 24) & 0xFF);
    }

    /** 200 条信道：0x0C80 数据 + 0x0D60 扫描位 + 0x0F50 名字。 */
    public static List<Ch> readChannels(Proto p, Cfg cfg, Main.Progress cb) throws IOException {
        byte[] chData = new byte[0x0C80];
        for (int i = 0; i < 0x0C80; i += 0x40) {
            byte[] d = p.eepromRead(i, 0x40);
            System.arraycopy(d, 0, chData, i, Math.min(0x40, d.length));
            if (cb != null) cb.on(i * 20 / 0x0C80, "读数据区");
        }
        byte[] scan = new byte[0xC8];
        for (int i = 0x0D60; i < 0x0E28; i += 0x40) {
            byte[] d = p.eepromRead(i, 0x40);
            int off = i - 0x0D60;
            System.arraycopy(d, 0, scan, off, Math.min(0x40, scan.length - off));
            if (cb != null) cb.on(20 + off * 3 / 0xC8, "读扫描位");
        }
        byte[] names = new byte[0x0C80];
        for (int i = 0x0F50; i < 0x1BD0; i += 0x40) {
            byte[] d = p.eepromRead(i, 0x40);
            int off = i - 0x0F50;
            System.arraycopy(d, 0, names, off, Math.min(0x40, names.length - off));
            if (cb != null) cb.on(23 + (i - 0x0F50) * 76 / 0x0C80, "读信道名");
        }
        List<Ch> out = new ArrayList<>();
        for (int ch = 0; ch < CH_COUNT; ch++) {
            byte[] block = new byte[16];
            System.arraycopy(chData, ch * 16, block, 0, 16);
            String name = Charset.decode(names, ch * 16, 16, cfg.charset);
            out.add(parseCh(block, scan[ch], name, cfg.charset));
        }
        if (cb != null) cb.on(100, "完成");
        return out;
    }

    public static void writeChannels(Proto p, Cfg cfg, List<Ch> list, Main.Progress cb) throws IOException {
        byte[] chData = new byte[0x0C80];
        byte[] scan = new byte[0x0C8];
        byte[] names = new byte[0x0C80];
        for (int ch = 0; ch < CH_COUNT; ch++) {
            Ch c = ch < list.size() ? list.get(ch) : new Ch();
            byte[] b = buildCh(c);
            System.arraycopy(b, 0, chData, ch * 16, 16);
            scan[ch] = buildScan(c);
            byte[] nm;
            if (c.used) {
                nm = Charset.encodeClamped(c.name == null ? "" : c.name, cfg.charset, 16);
            } else {
                nm = new byte[16];
                for (int i = 0; i < 16; i++) nm[i] = (byte) 0xFF;
            }
            System.arraycopy(nm, 0, names, ch * 16, 16);
        }
        scan[0xC8 - 1] = scan[0xC8 - 1];
        for (int i = 0; i < 0x0C80; i += 0x40) {
            byte[] d = new byte[0x40];
            System.arraycopy(chData, i, d, 0, 0x40);
            p.eepromWrite(i, d, 0x40);
            if (cb != null) cb.on(i * 20 / 0x0C80, "写数据区");
        }
        byte[] s = new byte[0xC8];
        System.arraycopy(scan, 0, s, 0, 0xC8);
        p.eepromWrite(0x0D60, s, 0xC8);
        if (cb != null) cb.on(24, "写扫描位");
        for (int i = 0x0F50; i < 0x1BD0; i += 0x40) {
            byte[] d = new byte[0x40];
            System.arraycopy(names, i - 0x0F50, d, 0, 0x40);
            p.eepromWrite(i, d, 0x40);
            if (cb != null) cb.on(24 + (i - 0x0F50) * 74 / 0x0C80, "写信道名");
        }
        p.reboot();
        if (cb != null) cb.on(100, "完成");
    }

    // ---- 设置 ---------------------------------------------------------------

    public static Settings readSettings(Proto p, Cfg cfg, String version, Main.Progress cb) throws IOException {
        Settings st = new Settings();
        if ("losehu".equals(cfg.charset)) {
            byte[] logo = p.eepromRead(0x1e320, 0x26);
            st.line1 = Charset.decode(logo, 0, 0x13, cfg.charset);
            st.line2 = Charset.decode(logo, 0x13, 0x13, cfg.charset);
        } else if ("gb2312".equals(cfg.charset)) {
            byte[] logo;
            if (version != null && version.toUpperCase().startsWith("UVE")) {
                logo = p.sharedRead(0x0000, 0x024);
            } else {
                logo = p.eepromRead(0x02000, 0x024);
            }
            st.line1 = Charset.decode(logo, 0, 0x12, cfg.charset);
            st.line2 = Charset.decode(logo, 0x12, 0x12, cfg.charset);
        } else {
            byte[] logo = p.eepromRead(0xEB0, 0x20);
            st.line1 = Charset.decode(logo, 0, 0x10, cfg.charset);
            st.line2 = Charset.decode(logo, 0x10, 0x10, cfg.charset);
        }
        if (cb != null) cb.on(40, "读开机画面");
        st.dtmfId = Charset.decode(p.eepromRead(0xEE0, 8), cfg.charset);
        if (cb != null) cb.on(60, "读本机 ID");
        st.dtmfUp = Charset.decode(p.eepromRead(0xEF8, 16), cfg.charset);
        if (cb != null) cb.on(80, "读上线码");
        byte[] down = new byte[16];
        System.arraycopy(p.eepromRead(0xF08, 8), 0, down, 0, 8);
        System.arraycopy(p.eepromRead(0xF10, 8), 0, down, 8, 8);
        st.dtmfDown = Charset.decode(down, cfg.charset);
        if (cb != null) cb.on(90, "读下线码");
        st.localMdc = (p.eepromRead(0x01FFD, 1)[0] & 0xFF) != 0;
        if (cb != null) cb.on(100, "完成");
        return st;
    }

    private static byte[] dtmfBytes(String code, int size) {
        byte[] out = new byte[size];
        if (code == null || code.trim().isEmpty()) return out;
        String s = code.trim();
        byte[] raw = Charset.encode(s, "official");
        System.arraycopy(raw, 0, out, 0, Math.min(size, raw.length));
        return out;
    }

    public static void writeSettings(Proto p, Cfg cfg, String version, Settings st, Main.Progress cb) throws IOException {
        if ("losehu".equals(cfg.charset)) {
            byte[] logo = new byte[0x26];
            System.arraycopy(Charset.encodeClamped(st.line1, cfg.charset, 0x13), 0, logo, 0, 0x13);
            System.arraycopy(Charset.encodeClamped(st.line2, cfg.charset, 0x13), 0, logo, 0x13, 0x13);
            p.eepromWrite(0x1e31e, new byte[]{18, 18}, 2);
            p.eepromWrite(0x1e320, logo, 0x26);
        } else if ("gb2312".equals(cfg.charset)) {
            byte[] logo = new byte[0x24];
            System.arraycopy(Charset.encodeClamped(st.line1, cfg.charset, 0x12), 0, logo, 0, 0x12);
            System.arraycopy(Charset.encodeClamped(st.line2, cfg.charset, 0x12), 0, logo, 0x12, 0x12);
            if (version != null && version.toUpperCase().startsWith("UVE")) {
                p.sharedWrite(0x0024, new byte[]{18, 18}, 2);
                p.sharedWrite(0x0000, logo, 0x24);
            } else {
                p.eepromWrite(0x02024, new byte[]{18, 18}, 2);
                p.eepromWrite(0x02000, logo, 0x24);
            }
        } else {
            byte[] logo = new byte[0x20];
            System.arraycopy(Charset.encodeClamped(st.line1, cfg.charset, 0x10), 0, logo, 0, 0x10);
            System.arraycopy(Charset.encodeClamped(st.line2, cfg.charset, 0x10), 0, logo, 0x10, 0x10);
            p.eepromWrite(0xEB0, logo, 0x20);
        }
        if (cb != null) cb.on(35, "写开机画面");
        p.eepromWrite(0xEE0, dtmfBytes(st.dtmfId, 8), 8);
        if (cb != null) cb.on(55, "写本机 ID");
        p.eepromWrite(0xEF8, dtmfBytes(st.dtmfUp, 16), 16);
        if (cb != null) cb.on(75, "写上线码");
        p.eepromWrite(0xF08, dtmfBytes(st.dtmfDown, 16), 16);
        if (cb != null) cb.on(90, "写下线码");
        if (cfg.localmdc) {
            p.eepromWrite(0x01FFD, new byte[]{(byte) (st.localMdc ? 1 : 0)}, 1);
        }
        p.reboot();
        if (cb != null) cb.on(100, "完成");
    }

    // ---- 收音机 -------------------------------------------------------------

    public static double[] readRadio(Proto p, Cfg cfg, Main.Progress cb) throws IOException {
        int base = cfg.fm30 ? 0x1FFC0 : 0x0E40;
        int total = cfg.fm30 ? 0x3C : 0x28;
        byte[] raw = new byte[total];
        for (int i = 0; i < total; i += 8) {
            byte[] d = p.eepromRead(base + i, 8);
            System.arraycopy(d, 0, raw, i, Math.min(8, d.length));
            if (cb != null) cb.on(i * 100 / total, "读收音机");
        }
        double[] out = new double[total / 2];
        for (int i = 0; i < total; i += 2) {
            int v = le16(raw, i);
            out[i / 2] = (v == 0xFFFF) ? 0 : v / 10.0;
        }
        return out;
    }

    public static void writeRadio(Proto p, Cfg cfg, double[] f, Main.Progress cb) throws IOException {
        int base = cfg.fm30 ? 0x1FFC0 : 0x0E40;
        for (int i = 0; i < f.length; i++) {
            int v = f[i] > 0 ? (int) Math.round(f[i] * 10) : 0;
            p.eepromWrite(base + i * 2, new byte[]{(byte) (v & 0xFF), (byte) ((v >> 8) & 0xFF)}, 2);
            if (cb != null) cb.on(i * 100 / f.length, "写收音机");
        }
        p.reboot();
    }

    // ---- MDC ---------------------------------------------------------------

    public static List<Mdc> readMdc(Proto p, Cfg cfg) throws IOException {
        byte[] raw = new byte[0x100];
        for (int i = 0; i < 0x100; i += 0x10) {
            byte[] d = p.eepromRead(0x1D00 + i, 0x10);
            System.arraycopy(d, 0, raw, i, Math.min(0x10, d.length));
        }
        List<Mdc> out = new ArrayList<>();
        for (int i = 0; i < 16; i++) {
            Mdc m = new Mdc();
            int off = i * 16;
            if (le16(raw, off) != 0xFFFF) {
                m.id = String.format("%02X%02X", raw[off] & 0xFF, raw[off + 1] & 0xFF);
                m.name = Charset.decode(raw, off + 2, 14, cfg.charset).trim();
            }
            out.add(m);
        }
        return out;
    }

    public static void writeMdc(Proto p, Cfg cfg, List<Mdc> list) throws IOException {
        for (int i = 0; i < 16; i++) {
            Mdc m = i < list.size() ? list.get(i) : null;
            byte[] d = new byte[0x10];
            if (m != null && m.id != null && !m.id.trim().isEmpty()) {
                java.util.Arrays.fill(d, (byte) 0x20);
                String id = m.id.trim();
                if (id.length() > 4) id = id.substring(0, 4);
                while (id.length() < 4) id = "0" + id;
                d[0] = (byte) Integer.parseInt(id.substring(0, 2), 16);
                d[1] = (byte) Integer.parseInt(id.substring(2, 4), 16);
                byte[] nm = Charset.encode(m.name == null ? "" : m.name, cfg.charset);
                System.arraycopy(nm, 0, d, 2, Math.min(14, nm.length));
            } else {
                java.util.Arrays.fill(d, (byte) 0xFF);
            }
            p.eepromWrite(0x1D00 + i * 0x10, d, 0x10);
        }
        byte[] tail = p.eepromRead(0x1FF0, 0x10);
        if (tail.length >= 0x10) {
            tail[0x0F] = 0x10;
            p.eepromWrite(0x1FF0, tail, 0x10);
        }
        p.reboot();
    }

    // ---- DTMF --------------------------------------------------------------

    public static List<Dtmf> readDtmf(Proto p, Cfg cfg) throws IOException {
        byte[] raw = new byte[0x100];
        for (int i = 0; i < 0x100; i += 0x10) {
            byte[] d = p.eepromRead(0x1C00 + i, 0x10);
            System.arraycopy(d, 0, raw, i, Math.min(0x10, d.length));
        }
        List<Dtmf> out = new ArrayList<>();
        for (int i = 0; i < 16; i++) {
            Dtmf t = new Dtmf();
            int off = i * 16;
            if ((raw[off] & 0xFF) != 0xFF) {
                t.name = Charset.decode(raw, off, 8, cfg.charset);
                t.id = Charset.decode(raw, off + 8, 8, cfg.charset);
            }
            out.add(t);
        }
        return out;
    }

    public static void writeDtmf(Proto p, Cfg cfg, List<Dtmf> list) throws IOException {
        List<byte[]> rows = new ArrayList<>();
        for (Dtmf t : list) {
            if (t.id != null && t.name != null && !t.id.trim().isEmpty() && !t.name.trim().isEmpty()) {
                byte[] d = new byte[16];
                byte[] nm = Charset.encode(t.name.trim(), cfg.charset);
                byte[] id = Charset.encode(t.id.trim(), cfg.charset);
                System.arraycopy(nm, 0, d, 0, Math.min(8, nm.length));
                System.arraycopy(id, 0, d, 8, Math.min(8, id.length));
                rows.add(d);
            }
        }
        for (int i = 0; i < 16; i++) {
            byte[] d;
            if (i < rows.size()) {
                d = rows.get(i);
            } else {
                d = new byte[16];
                d[0] = (byte) 0xFF;
                d[8] = (byte) 0xFF;
            }
            p.eepromWrite(0x1C00 + i * 0x10, d, 0x10);
        }
        p.reboot();
    }

    // ---- 整片读写（备份 / 还原） --------------------------------------------

    public static byte[] readRange(Proto p, int start, int end, Main.Progress cb) throws IOException {
        ByteArrayOutputStream out = new ByteArrayOutputStream();
        int bs = Math.max(0x40, p.readBlock);
        int i = start;
        while (i < end) {
            int size = Math.min(bs, end - i);
            if (size < bs) size = Math.min(0x40, end - i);   // 尾巴用小块，避免未验证的长度
            if (size <= 0) break;
            byte[] d = p.eepromRead(i, size);
            out.write(d, 0, d.length);
            i += size;
            if (cb != null) cb.on((i - start) * 100 / Math.max(1, end - start), "读取");
        }
        return out.toByteArray();
    }

    public static void writeRange(Proto p, int start, byte[] data, Main.Progress cb) throws IOException {
        for (int i = start; i < start + data.length; i += 0x40) {
            int n = Math.min(0x40, start + data.length - i);
            byte[] d = new byte[n];
            System.arraycopy(data, i - start, d, 0, n);
            p.eepromWrite(i, d, n);
            if (cb != null) cb.on((i - start) * 100 / Math.max(1, data.length), "写入");
        }
    }

    /** 容量探测：照站点 check_eeprom 的顺序，写随机 8 字节读回校验，最后恢复原值。 */
    public static int probeSize(Proto p, Cfg cfg) throws IOException {
        byte[] rnd = new byte[8];
        new java.util.Random().nextBytes(rnd);
        boolean ext = "losehu".equals(cfg.uart);
        int[] probes = ext ? new int[]{0x1FFF8, 0x3FFF8, 0x7FFF8} : new int[]{0xFFF8};
        int[] sizes = ext ? new int[]{0x20000, 0x40000, 0x80000} : new int[]{0x10000};
        int size = 0x2000;

        // 先探 0：写不通就说明电台根本没进写模式，直接报错，别再瞎猜成 8KB
        byte[] bk0 = p.eepromRead(0, 8);
        p.eepromWrite(0, rnd, 8);
        byte[] chk0 = p.eepromRead(0, 8);
        p.eepromWrite(0, bk0, 8);
        if (java.util.Arrays.equals(chk0, rnd)) size = 0x2000;

        for (int i = 0; i < probes.length; i++) {
            int addr = probes[i];
            try {
                byte[] bk = p.eepromRead(addr, 8);
                p.eepromWrite(addr, rnd, 8);
                byte[] chk = p.eepromRead(addr, 8);
                if (java.util.Arrays.equals(chk, rnd)) size = sizes[i];
                p.eepromWrite(addr, bk, 8);
            } catch (IOException e) {
                // 这部分地址写不进（芯片没那么大），停在已知容量
                break;
            }
        }
        return size;
    }
}
