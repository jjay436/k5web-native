package com.k5web.app;

import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;
import java.net.HttpURLConnection;
import java.net.URL;
import java.util.zip.GZIPInputStream;

/** 最简 HTTP：GET 文本 / GET 字节 / POST 表单。给在线工坊、坐标上传用。 */
public final class Net {
    private Net() { }

    public static final String AGENT = "K5Web-Android/2.0";

    public static String get(String url) throws IOException {
        return new String(getBytes(url), "UTF-8");
    }

    public static byte[] getBytes(String url) throws IOException {
        HttpURLConnection c = open(url, "GET");
        try {
            int code = c.getResponseCode();
            if (code < 200 || code >= 300) {
                readAll(c.getErrorStream());
                throw new IOException("HTTP " + code);
            }
            return readAll(raw(c));
        } finally {
            c.disconnect();
        }
    }

    /** 只问服务器文件多大（工坊判断固件能不能装进这台机器用）。拿不到就返回 -1。 */
    public static long headLength(String url) {
        HttpURLConnection c = null;
        try {
            c = open(url, "HEAD");
            int code = c.getResponseCode();
            if (code < 200 || code >= 300) return -1;
            String h = c.getHeaderField("Content-Length");
            if (h == null || h.trim().isEmpty()) return -1;
            return Long.parseLong(h.trim());
        } catch (Exception e) {
            return -1;
        } finally {
            if (c != null) c.disconnect();
        }
    }

    public static String postForm(String url, String body) throws IOException {
        HttpURLConnection c = open(url, "POST");
        try {
            c.setDoOutput(true);
            c.setRequestProperty("Content-Type", "application/x-www-form-urlencoded");
            OutputStream out = c.getOutputStream();
            out.write(String.valueOf(body).getBytes("UTF-8"));
            out.close();
            int code = c.getResponseCode();
            String text = new String(readAll(code >= 400 ? c.getErrorStream() : raw(c)), "UTF-8");
            if (code < 200 || code >= 300) throw new IOException("HTTP " + code + " " + trim(text));
            return text;
        } finally {
            c.disconnect();
        }
    }

    public static String postJson(String url, String json) throws IOException {
        HttpURLConnection c = open(url, "POST");
        try {
            c.setDoOutput(true);
            c.setRequestProperty("Content-Type", "application/json");
            OutputStream out = c.getOutputStream();
            out.write(String.valueOf(json).getBytes("UTF-8"));
            out.close();
            int code = c.getResponseCode();
            String text = new String(readAll(code >= 400 ? c.getErrorStream() : raw(c)), "UTF-8");
            if (code < 200 || code >= 300) throw new IOException("HTTP " + code + " " + trim(text));
            return text;
        } finally {
            c.disconnect();
        }
    }

    private static HttpURLConnection open(String url, String method) throws IOException {
        HttpURLConnection c = (HttpURLConnection) new URL(url).openConnection();
        c.setConnectTimeout(9000);
        c.setReadTimeout(20000);
        c.setInstanceFollowRedirects(true);
        c.setRequestMethod(method);
        c.setRequestProperty("User-Agent", AGENT);
        c.setRequestProperty("Accept", "*/*");
        c.setRequestProperty("Accept-Encoding", "gzip");
        return c;
    }

    private static InputStream raw(HttpURLConnection c) throws IOException {
        InputStream in = c.getInputStream();
        String enc = c.getContentEncoding();
        if (enc != null && enc.toLowerCase().contains("gzip")) return new GZIPInputStream(in);
        return in;
    }

    private static String trim(String s) {
        if (s == null) return "";
        s = s.replace('\n', ' ');
        return s.length() > 80 ? s.substring(0, 80) : s;
    }

    static byte[] readAll(InputStream in) throws IOException {
        if (in == null) return new byte[0];
        ByteArrayOutputStream bo = new ByteArrayOutputStream();
        byte[] buf = new byte[8192];
        int n;
        while ((n = in.read(buf)) > 0) bo.write(buf, 0, n);
        in.close();
        return bo.toByteArray();
    }
}
