package com.k5web.app;

import java.io.IOException;
import java.util.Arrays;

/**
 * K5/K6 写频协议（照 K5Web 的 utils/serial.js 逐条搬过来）：
 * 包 = AB CD | len(2,LE) | xor(data+crc16) | DC BA，data 首字节是命令码。
 */
public class Proto {
    public static final int SHARED_PARTITION_SIZE = 0x80000;

    private static final byte[] XOR_KEY = new byte[]{
            0x16, 0x6c, 0x14, (byte) 0xe6, 0x2e, (byte) 0x91, 0x0d, 0x40,
            0x21, 0x35, (byte) 0xd5, 0x40, 0x13, 0x03, (byte) 0xe9, (byte) 0x80
    };

    private final Serial s;
    public String protocol = "official";
    private byte[] buf = new byte[0];

    public Proto(Serial serial) {
        this.s = serial;
    }

    // ---- 帧格式 ---------------------------------------------------------------

    public static byte[] xor(byte[] in) {
        byte[] out = new byte[in.length];
        for (int i = 0; i < in.length; i++) out[i] = (byte) (in[i] ^ XOR_KEY[i % XOR_KEY.length]);
        return out;
    }

    public static int crc16xmodem(byte[] d, int off, int len, int crc) {
        for (int i = off; i < off + len; i++) {
            crc ^= (d[i] & 0xFF) << 8;
            for (int j = 0; j < 8; j++) {
                if ((crc & 0x8000) != 0) crc = (crc << 1) ^ 0x1021;
                else crc <<= 1;
            }
            crc &= 0xFFFF;
        }
        return crc;
    }

    public static byte[] packetize(byte[] data) {
        int crc = crc16xmodem(data, 0, data.length, 0);
        byte[] raw = new byte[data.length + 2];
        System.arraycopy(data, 0, raw, 0, data.length);
        raw[data.length] = (byte) (crc & 0xFF);
        raw[data.length + 1] = (byte) ((crc >> 8) & 0xFF);
        byte[] enc = xor(raw);
        byte[] p = new byte[enc.length + 6];
        p[0] = (byte) 0xAB;
        p[1] = (byte) 0xCD;
        p[2] = (byte) (data.length & 0xFF);
        p[3] = (byte) ((data.length >> 8) & 0xFF);
        System.arraycopy(enc, 0, p, 4, enc.length);
        p[p.length - 2] = (byte) 0xDC;
        p[p.length - 1] = (byte) 0xBA;
        return p;
    }

    private void append(byte[] b, int n) {
        byte[] nb = new byte[buf.length + n];
        System.arraycopy(buf, 0, nb, 0, buf.length);
        System.arraycopy(b, 0, nb, buf.length, n);
        buf = nb;
    }

    /** 从缓冲里取一个完整帧；没有就返回 null。expected<0 表示不校验命令码。 */
    private byte[] takeFrame(int expected) {
        while (true) {
            int start = -1;
            for (int i = 0; i + 4 <= buf.length; i++) {
                if ((buf[i] & 0xFF) == 0xAB && (buf[i + 1] & 0xFF) == 0xCD) { start = i; break; }
            }
            if (start < 0) {
                // 丢到只剩最后一个字节，防止 AB 被切掉
                if (buf.length > 1) buf = new byte[]{buf[buf.length - 1]};
                return null;
            }
            if (start > 0) buf = Arrays.copyOfRange(buf, start, buf.length);
            if (buf.length < 4) return null;
            int len = (buf[2] & 0xFF) | ((buf[3] & 0xFF) << 8);
            int total = len + 8;
            if (buf.length < total) return null;
            if ((buf[len + 6] & 0xFF) == 0xDC && (buf[len + 7] & 0xFF) == 0xBA) {
                byte[] payload = new byte[len + 2];
                System.arraycopy(buf, 4, payload, 0, len + 2);
                byte[] deob = xor(payload);
                buf = Arrays.copyOfRange(buf, total, buf.length);
                if (expected < 0 || (deob[0] & 0xFF) == expected) return deob;
                continue;
            }
            buf = Arrays.copyOfRange(buf, 1, buf.length);
        }
    }

    public byte[] readPacket(int expected, int timeoutMs) throws IOException {
        long deadline = System.currentTimeMillis() + timeoutMs;
        while (true) {
            byte[] f = takeFrame(expected);
            if (f != null) return f;
            long remain = deadline - System.currentTimeMillis();
            if (remain <= 0) throw new IOException("等待电台回包超时");
            byte[] tmp = new byte[512];
            int n = s.read(tmp, (int) Math.min(200, remain));
            if (n < 0) throw new IOException("串口已断开");
            if (n == 0) continue;
            append(tmp, n);
        }
    }

    /** 只要看到帧头就算到位（老固件不回标准包时用）。 */
    public boolean readPacketNoVerify(int timeoutMs) throws IOException {
        long deadline = System.currentTimeMillis() + timeoutMs;
        while (true) {
            boolean ab = false, cd = false;
            for (byte b : buf) {
                if ((b & 0xFF) == 0xAB) ab = true;
                if ((b & 0xFF) == 0xCD) cd = true;
            }
            if (ab && cd) return true;
            long remain = deadline - System.currentTimeMillis();
            if (remain <= 0) return false;
            byte[] tmp = new byte[512];
            int n = s.read(tmp, (int) Math.min(200, remain));
            if (n < 0) throw new IOException("串口已断开");
            if (n == 0) continue;
            append(tmp, n);
        }
    }

    public void sendPacket(byte[] data) throws IOException {
        byte[] p = packetize(data);
        int off = 0;
        while (off < p.length) {
            int len = Math.min(64, p.length - off);
            byte[] chunk = new byte[len];
            System.arraycopy(p, off, chunk, 0, len);
            if (s.write(chunk) < 0) throw new IOException("串口写入失败");
            off += len;
            try { Thread.sleep(1); } catch (InterruptedException ignored) { }
        }
    }

    // ---- 会话 ---------------------------------------------------------------

    public void resetBuffer() {
        buf = new byte[0];
    }

    /** 握手 + 读版本串。 */
    public String eepromInit() throws IOException {
        resetBuffer();
        sendPacket(new byte[]{0x14, 0x05, 0x04, 0x00, (byte) 0xff, (byte) 0xff, (byte) 0xff, (byte) 0xff});
        byte[] r = readPacket(0x15, 1500);
        int end = 4;
        int max = Math.min(r.length, 4 + 16);
        StringBuilder sb = new StringBuilder();
        for (int i = 4; i < max; i++) {
            if ((r[i] & 0xFF) == 0x00 || (r[i] & 0xFF) == 0xFF) break;
            if ((r[i] & 0xFF) < 0x20 || (r[i] & 0xFF) > 0x7E) break;
            sb.append((char) (r[i] & 0xFF));
            end = i + 1;
        }
        return sb.toString();
    }

    public int rtcSync() {
        try {
            java.util.Calendar c = java.util.Calendar.getInstance(java.util.TimeZone.getTimeZone("Asia/Shanghai"));
            int year = c.get(java.util.Calendar.YEAR);
            byte[] p = new byte[]{
                    0x10, 0x06, 0x08, 0x00,
                    (byte) (year & 0xFF), (byte) ((year >> 8) & 0xFF),
                    (byte) (c.get(java.util.Calendar.MONTH) + 1),
                    (byte) c.get(java.util.Calendar.DAY_OF_MONTH),
                    (byte) c.get(java.util.Calendar.HOUR_OF_DAY),
                    (byte) c.get(java.util.Calendar.MINUTE),
                    (byte) c.get(java.util.Calendar.SECOND),
                    0x01
            };
            sendPacket(p);
            byte[] r = readPacket(0x11, 800);
            return r.length >= 5 ? (r[4] & 0xFF) : 0xFF;
        } catch (Exception e) {
            return -1;
        }
    }

    public byte[] eepromRead(int address, int size) throws IOException {
        if ("official".equals(protocol)) {
            byte[] p = new byte[]{0x1b, 0x05, 0x08, 0x00,
                    (byte) (address & 0xFF), (byte) ((address >> 8) & 0xFF), (byte) size, 0x00,
                    (byte) 0xff, (byte) 0xff, (byte) 0xff, (byte) 0xff};
            sendPacket(p);
            byte[] r = readPacket(0x1c, 3000);
            if ((r[6] & 0xFF) != (size & 0xFF)) throw new IOException("读回长度不符");
            return copyOfRange(r, 8, 8 + size);
        }
        byte[] p = new byte[]{0x2b, 0x05, 0x08, 0x00,
                (byte) ((address >> 16) & 0xFF), (byte) ((address >> 24) & 0xFF), (byte) size, 0x00,
                (byte) 0xff, (byte) 0xff, (byte) 0xff, (byte) 0xff,
                (byte) (address & 0xFF), (byte) ((address >> 8) & 0xFF)};
        sendPacket(p);
        byte[] r = readPacket(0x1c, 3000);
        return copyOfRange(r, 8, 8 + Math.min(size, Math.max(0, r.length - 8)));
    }

    public void eepromWrite(int address, byte[] data, int size) throws IOException {
        byte[] body = new byte[Math.min(size, data.length)];
        System.arraycopy(data, 0, body, 0, body.length);
        byte[] head;
        if ("official".equals(protocol)) {
            head = new byte[]{0x1d, 0x05, (byte) ((size + 8) & 0xFF), (byte) (((size + 8) >> 8) & 0xFF),
                    (byte) (address & 0xFF), (byte) ((address >> 8) & 0xFF), (byte) size, 0x01,
                    (byte) 0xff, (byte) 0xff, (byte) 0xff, (byte) 0xff};
        } else {
            head = new byte[]{0x38, 0x05, 0x1c, 0x00,
                    (byte) ((address >> 16) & 0xFF), (byte) ((address >> 24) & 0xFF), (byte) ((size + 2) & 0xFF), 0x00,
                    (byte) 0xff, (byte) 0xff, (byte) 0xff, (byte) 0xff,
                    (byte) (address & 0xFF), (byte) ((address >> 8) & 0xFF)};
        }
        byte[] p = new byte[head.length + body.length];
        System.arraycopy(head, 0, p, 0, head.length);
        System.arraycopy(body, 0, p, head.length, body.length);
        sendPacket(p);
        readPacket(0x1e, 3000);
    }

    public byte[] sharedRead(int address, int size) throws IOException {
        checkShared(address, size);
        byte[] p = new byte[]{0x2b, 0x14, 0x08, 0x00,
                (byte) ((address >> 16) & 0xFF), (byte) ((address >> 24) & 0xFF), (byte) size, 0x00,
                (byte) 0xff, (byte) 0xff, (byte) 0xff, (byte) 0xff,
                (byte) (address & 0xFF), (byte) ((address >> 8) & 0xFF)};
        sendPacket(p);
        byte[] r = readPacket(0x1c, 3000);
        return copyOfRange(r, 8, 8 + Math.min(size, Math.max(0, r.length - 8)));
    }

    public void sharedWrite(int address, byte[] data, int size) throws IOException {
        checkShared(address, size);
        byte[] body = new byte[Math.min(size, data.length)];
        System.arraycopy(data, 0, body, 0, body.length);
        byte[] head = new byte[]{0x38, 0x14, 0x1c, 0x00,
                (byte) ((address >> 16) & 0xFF), (byte) ((address >> 24) & 0xFF), (byte) ((size + 2) & 0xFF), 0x00,
                (byte) 0xff, (byte) 0xff, (byte) 0xff, (byte) 0xff,
                (byte) (address & 0xFF), (byte) ((address >> 8) & 0xFF)};
        byte[] p = new byte[head.length + body.length];
        System.arraycopy(head, 0, p, 0, head.length);
        System.arraycopy(body, 0, p, head.length, body.length);
        sendPacket(p);
        readPacket(0x1e, 3000);
    }

    private static void checkShared(int address, int size) throws IOException {
        if (address < 0 || size < 0 || address + size > SHARED_PARTITION_SIZE) {
            throw new IOException("共享分区越界");
        }
    }

    public void reboot() throws IOException {
        sendPacket(new byte[]{(byte) 0xdd, 0x05});
    }

    private static byte[] copyOfRange(byte[] src, int from, int to) {
        to = Math.min(to, src.length);
        if (from >= to) return new byte[0];
        byte[] r = new byte[to - from];
        System.arraycopy(src, from, r, 0, r.length);
        return r;
    }
}
