package com.k5web.app;

import java.io.IOException;
import java.io.InputStream;

/** 固件包处理：这块是 K5Web flash 页那一套（xor 解包、去掉 16 字节版本区、按 0x100 块下发）。 */
public final class FileFw {
    private FileFw() { }

    private static final int[] XOR_ARRAY = {
            0x47, 0x22, 0xc0, 0x52, 0x5d, 0x57, 0x48, 0x94, 0xb1, 0x60, 0x60, 0xdb, 0x6f, 0xe3, 0x4c, 0x7c,
            0xd8, 0x4a, 0xd6, 0x8b, 0x30, 0xec, 0x25, 0xe0, 0x4c, 0xd9, 0x00, 0x7f, 0xbf, 0xe3, 0x54, 0x05,
            0xe9, 0x3a, 0x97, 0x6b, 0xb0, 0x6e, 0x0c, 0xfb, 0xb1, 0x1a, 0xe2, 0xc9, 0xc1, 0x56, 0x47, 0xe9,
            0xba, 0xf1, 0x42, 0xb6, 0x67, 0x5f, 0x0f, 0x96, 0xf7, 0xc9, 0x3c, 0x84, 0x1b, 0x26, 0xe1, 0x4e,
            0x3b, 0x6f, 0x66, 0xe6, 0xa0, 0x6a, 0xb0, 0xbf, 0xc6, 0xa5, 0x70, 0x3a, 0xba, 0x18, 0x9e, 0x27,
            0x1a, 0x53, 0x5b, 0x71, 0xb1, 0x94, 0x1e, 0x18, 0xf2, 0xd6, 0x81, 0x02, 0x22, 0xfd, 0x5a, 0x28,
            0x91, 0xdb, 0xba, 0x5d, 0x64, 0xc6, 0xfe, 0x86, 0x83, 0x9c, 0x50, 0x1c, 0x73, 0x03, 0x11, 0xd6,
            (byte) 0xaf, 0x30, (byte) 0xf4, 0x2c, 0x77, (byte) 0xb2, 0x7d, (byte) 0xbb, 0x3f, 0x29, 0x28, 0x57, 0x22, (byte) 0xd6, (byte) 0x92, (byte) 0x8b
    };

    /** 与站点一致的 crc16-ccitt 表，这里只用于提示固件包是否完整。 */
    public static int crc16(byte[] d, int len) {
        int crc = 0;
        for (int i = 0; i < len; i++) {
            crc ^= (d[i] & 0xFF) << 8;
            for (int j = 0; j < 8; j++) {
                crc = ((crc & 0x8000) != 0) ? ((crc << 1) ^ 0x1021) : (crc << 1);
            }
            crc &= 0xFFFF;
        }
        return crc;
    }

    public static class Fw {
        public byte[] payload;     // 去掉版本区后的固件体
        public String version;     // 固件里那 16 字节版本串
        public boolean crcOk;
        public int rawLength;
    }

    public static Fw unpack(byte[] encoded) throws IOException {
        if (encoded.length < 0x2100) throw new IOException("文件太小，不像是 K5/K6 固件");
        int bodyLen = encoded.length - 2;
        int crcStored = (encoded[bodyLen] & 0xFF) | ((encoded[bodyLen + 1] & 0xFF) << 8);
        int crcCalc = crc16(encoded, bodyLen);
        byte[] decoded = new byte[bodyLen];
        for (int i = 0; i < bodyLen; i++) {
            decoded[i] = (byte) (encoded[i] ^ XOR_ARRAY[i % XOR_ARRAY.length]);
        }
        Fw fw = new Fw();
        fw.crcOk = crcStored == crcCalc;
        fw.rawLength = encoded.length;
        int versionOffset = 0x2000;
        int versionLen = 16;
        byte[] ver = new byte[versionLen];
        System.arraycopy(decoded, versionOffset, ver, 0, versionLen);
        StringBuilder sb = new StringBuilder();
        for (byte b : ver) {
            int v = b & 0xFF;
            if (v == 0 || v == 0xFF) break;
            sb.append((char) v);
        }
        fw.version = sb.toString();
        byte[] out = new byte[decoded.length - versionLen];
        System.arraycopy(decoded, 0, out, 0, versionOffset);
        System.arraycopy(decoded, versionOffset + versionLen, out, versionOffset, decoded.length - versionOffset - versionLen);
        fw.payload = out;
        return fw;
    }

    public static byte[] readAll(InputStream in) throws IOException {
        java.io.ByteArrayOutputStream out = new java.io.ByteArrayOutputStream();
        byte[] buf = new byte[8192];
        int n;
        while ((n = in.read(buf)) > 0) out.write(buf, 0, n);
        return out.toByteArray();
    }

    /** 0x19 命令：地址 + 总长度 + 0x100 数据。 */
    public static byte[] flashCommand(byte[] data, int address, int totalSize) {
        byte[] block = new byte[0x100];
        System.arraycopy(data, 0, block, 0, Math.min(0x100, data.length));
        int finalAddr = (totalSize + 0xFF) & ~0xFF;
        byte[] head = new byte[]{
                0x19, 0x05, 0x0C, 0x01,
                (byte) 0x8a, (byte) 0x8d, (byte) 0x9f, 0x1d,
                (byte) ((address >> 8) & 0xFF), (byte) (address & 0xFF),
                (byte) ((finalAddr >> 8) & 0xFF), 0x00,
                0x01, 0x00, 0x00, 0x00
        };
        byte[] out = new byte[head.length + block.length];
        System.arraycopy(head, 0, out, 0, head.length);
        System.arraycopy(block, 0, out, head.length, block.length);
        return out;
    }
}
