package com.k5web.app;

import android.content.Context;
import android.content.res.AssetManager;

import java.io.BufferedReader;
import java.io.ByteArrayOutputStream;
import java.io.InputStreamReader;
import java.util.HashMap;

/**
 * 名字编码：官方固件只用 ASCII；GB2312 用国标；LoseHu 是自定义双字节字库，
 * 映射表由站点源码 FONT_MAPPING_117 导出成 assets/losehu_map.txt。
 */
public final class Charset {
    private static HashMap<Integer, Character> dec;   // (b1<<8|b2) -> char
    private static HashMap<Character, Integer> enc;   // char -> (b1<<8|b2)
    private static boolean loaded;

    private Charset() { }

    public static synchronized void load(Context c) {
        if (loaded) return;
        loaded = true;
        dec = new HashMap<>();
        enc = new HashMap<>();
        try {
            AssetManager am = c.getAssets();
            BufferedReader r = new BufferedReader(new InputStreamReader(am.open("losehu_map.txt"), "UTF-8"));
            String line;
            while ((line = r.readLine()) != null) {
                String[] p = line.trim().split(" ");
                if (p.length < 3) continue;
                int b1 = Integer.parseInt(p[0]);
                int b2 = Integer.parseInt(p[1]);
                char ch = (char) Integer.parseInt(p[2], 16);
                dec.put((b1 << 8) | b2, ch);
                if (!enc.containsKey(ch)) enc.put(ch, (b1 << 8) | b2);
            }
            r.close();
        } catch (Exception ignored) { }
    }

    public static String decode(byte[] b, int off, int len, String mode) {
        int end = off + len;
        StringBuilder sb = new StringBuilder();
        if ("losehu".equals(mode)) {
            int last = 0;
            for (int i = off; i < end; i++) {
                int v = b[i] & 0xFF;
                if (last == 0 && (v == 0xFF || v == 0x00)) break;
                if (v >= 0x80 && last == 0) { last = v; continue; }
                if (last != 0) {
                    Character ch = dec == null ? null : dec.get((last << 8) | v);
                    if (ch != null) sb.append(ch.charValue());
                    last = 0;
                    continue;
                }
                sb.append((char) v);
            }
            return sb.toString();
        }
        if ("gb2312".equals(mode)) {
            int last = 0;
            for (int i = off; i < end; i++) {
                int v = b[i] & 0xFF;
                if (last == 0 && (v == 0xFF || v == 0x00)) break;
                if (v >= 0x80 && last == 0) { last = v; continue; }
                if (last != 0) {
                    try {
                        sb.append(new String(new byte[]{(byte) last, (byte) v}, java.nio.charset.Charset.forName("GBK")));
                    } catch (Exception ignored) { }
                    last = 0;
                    continue;
                }
                sb.append((char) v);
            }
            return sb.toString();
        }
        for (int i = off; i < end; i++) {
            int v = b[i] & 0xFF;
            if (v == 0xFF || v == 0x00 || v >= 0x80) break;
            sb.append((char) v);
        }
        return sb.toString();
    }

    public static String decode(byte[] b, String mode) {
        return decode(b, 0, b.length, mode);
    }

    public static byte[] encode(String s, String mode) {
        ByteArrayOutputStream out = new ByteArrayOutputStream();
        if (s == null) return out.toByteArray();
        if ("losehu".equals(mode)) {
            for (int i = 0; i < s.length(); i++) {
                char ch = s.charAt(i);
                Integer code = enc == null ? null : enc.get(ch);
                if (code != null) {
                    out.write((code >> 8) & 0xFF);
                    out.write(code & 0xFF);
                } else {
                    out.write(ch & 0xFF);
                }
            }
            return out.toByteArray();
        }
        if ("gb2312".equals(mode)) {
            for (int i = 0; i < s.length(); i++) {
                char ch = s.charAt(i);
                if (ch < 0x80) {
                    out.write(ch);
                } else {
                    try {
                        byte[] g = String.valueOf(ch).getBytes(java.nio.charset.Charset.forName("GBK"));
                        out.write(g, 0, g.length);
                    } catch (Exception e) {
                        out.write(ch & 0xFF);
                    }
                }
            }
            return out.toByteArray();
        }
        for (int i = 0; i < s.length(); i++) out.write(s.charAt(i) & 0xFF);
        return out.toByteArray();
    }

    /** 按字节长度截断（避免把双字节字切一半）。 */
    public static byte[] encodeClamped(String s, String mode, int maxBytes) {
        byte[] all = encode(s, mode);
        if (all.length <= maxBytes) {
            byte[] r = new byte[maxBytes];
            System.arraycopy(all, 0, r, 0, all.length);
            return r;
        }
        int cut = maxBytes;
        if ("losehu".equals(mode) || "gb2312".equals(mode)) {
            // 若切点落在双字节字符中间，退回一个字节
            int i = 0;
            while (i < all.length) {
                int v = all[i] & 0xFF;
                int w = (v >= 0x80) ? 2 : 1;
                if (i + w > maxBytes) { cut = i; break; }
                i += w;
            }
        }
        byte[] r = new byte[maxBytes];
        System.arraycopy(all, 0, r, 0, Math.min(cut, maxBytes));
        return r;
    }
}
