package com.k5web.app;

import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.io.InputStream;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.zip.ZipEntry;
import java.util.zip.ZipInputStream;
import java.util.zip.ZipOutputStream;

/**
 * 极简 xlsx：只认第一个工作表，单元格按 "B2" 这样的引用取字符串。
 * k5web 在线工坊的信道包就是 xlsx，表头在第 1 行，数据在第 2..201 行。
 */
public final class Xlsx {
    private Xlsx() { }

    /** 读整张表：引用 → 文本。读不出来返回空表。 */
    public static Map<String, String> read(byte[] data) {
        Map<String, String> out = new HashMap<String, String>();
        Map<String, byte[]> parts = unzip(data);
        String shared = "";
        for (Map.Entry<String, byte[]> e : parts.entrySet()) {
            String n = e.getKey().toLowerCase();
            if (n.endsWith("sharedstrings.xml")) shared = new String(e.getValue(), java.nio.charset.Charset.forName("UTF-8"));
        }
        String[] str = sharedStrings(shared);
        String sheet = null;
        // 优先 xl/worksheets/sheet1.xml，找不到就第一个 worksheet
        for (Map.Entry<String, byte[]> e : parts.entrySet()) {
            String n = e.getKey().toLowerCase();
            if (n.endsWith("xl/worksheets/sheet1.xml")) sheet = new String(e.getValue(), java.nio.charset.Charset.forName("UTF-8"));
        }
        if (sheet == null) {
            for (Map.Entry<String, byte[]> e : parts.entrySet()) {
                String n = e.getKey().toLowerCase();
                if (n.contains("worksheets/") && n.endsWith(".xml")) {
                    sheet = new String(e.getValue(), java.nio.charset.Charset.forName("UTF-8"));
                    break;
                }
            }
        }
        if (sheet == null) return out;
        parseSheet(sheet, str, out);
        return out;
    }

    /** 只取某一列的 200 行数据（第 2 行起），用于信道包。 */
    public static String[] column(Map<String, String> cells, String col, int rows) {
        String[] out = new String[rows];
        for (int i = 0; i < rows; i++) out[i] = cells.get(col + (i + 2));
        return out;
    }

    private static Map<String, byte[]> unzip(byte[] data) {
        Map<String, byte[]> parts = new LinkedHashMap<String, byte[]>();
        try {
            ZipInputStream z = new ZipInputStream(new ByteArrayInputStream(data));
            ZipEntry e;
            byte[] buf = new byte[8192];
            while ((e = z.getNextEntry()) != null) {
                if (e.isDirectory()) continue;
                ByteArrayOutputStream bo = new ByteArrayOutputStream();
                int n;
                while ((n = z.read(buf)) > 0) bo.write(buf, 0, n);
                parts.put(e.getName(), bo.toByteArray());
            }
            z.close();
        } catch (Exception ignored) { }
        return parts;
    }

    private static String[] sharedStrings(String xml) {
        java.util.List<String> out = new java.util.ArrayList<String>();
        int p = 0;
        while (true) {
            int si = xml.indexOf("<si", p);
            if (si < 0) break;
            int end = xml.indexOf("</si>", si);
            if (end < 0) break;
            String block = xml.substring(si, end);
            StringBuilder sb = new StringBuilder();
            int q = 0;
            while (true) {
                int t = block.indexOf("<t", q);
                if (t < 0) break;
                int gt = block.indexOf('>', t);
                int te = block.indexOf("</t>", gt);
                if (gt < 0 || te < 0) break;
                sb.append(unescape(block.substring(gt + 1, te)));
                q = te + 4;
            }
            out.add(sb.toString());
            p = end + 5;
        }
        return out.toArray(new String[0]);
    }

    private static void parseSheet(String xml, String[] shared, Map<String, String> out) {
        int p = 0;
        while (true) {
            int c = xml.indexOf("<c ", p);
            if (c < 0) break;
            int tagEnd = xml.indexOf('>', c);
            if (tagEnd < 0) break;
            String head = xml.substring(c, tagEnd);
            String ref = attr(head, "r");
            String type = attr(head, "t");
            if (head.endsWith("/")) { // 空单元格
                p = tagEnd + 1;
                continue;
            }
            int close = xml.indexOf("</c>", tagEnd);
            if (close < 0) break;
            String body = xml.substring(tagEnd + 1, close);
            String val = cellText(body, type, shared);
            if (ref.length() > 0 && val != null && val.length() > 0) out.put(ref, val);
            p = close + 4;
        }
    }

    private static String cellText(String body, String type, String[] shared) {
        if (body.indexOf("<is>") >= 0 || "inlineStr".equals(type)) {
            StringBuilder sb = new StringBuilder();
            int q = 0;
            while (true) {
                int t = body.indexOf("<t", q);
                if (t < 0) break;
                int gt = body.indexOf('>', t);
                int te = body.indexOf("</t>", gt);
                if (gt < 0 || te < 0) break;
                sb.append(unescape(body.substring(gt + 1, te)));
                q = te + 4;
            }
            return sb.toString();
        }
        int v = body.indexOf("<v>");
        if (v < 0) return "";
        int ve = body.indexOf("</v>", v);
        if (ve < 0) return "";
        String raw = unescape(body.substring(v + 3, ve));
        if ("s".equals(type)) {
            try {
                int idx = (int) Double.parseDouble(raw);
                return idx >= 0 && idx < shared.length ? shared[idx] : "";
            } catch (Exception e) {
                return "";
            }
        }
        return raw;
    }

    private static String attr(String head, String name) {
        String key = name + "=\"";
        int i = head.indexOf(key);
        if (i < 0) return "";
        int st = i + key.length();
        int en = head.indexOf('"', st);
        return en < 0 ? "" : head.substring(st, en);
    }

    private static String unescape(String s) {
        return s.replace("&lt;", "<").replace("&gt;", ">").replace("&quot;", "\"")
                .replace("&apos;", "'").replace("&amp;", "&");
    }

    private static String esc(String s) {
        return String.valueOf(s == null ? "" : s).replace("&", "&amp;").replace("<", "&lt;")
                .replace(">", "&gt;").replace("\"", "&quot;");
    }

    // ---------- 写 ----------

    /** 写一个只有一张表的 xlsx：rows 里每个 String[] 是一行，第 0 行当表头。 */
    public static byte[] write(java.util.List<String[]> rows, String sheetName) {
        StringBuilder sheet = new StringBuilder();
        sheet.append("<?xml version=\"1.0\" encoding=\"UTF-8\" standalone=\"yes\"?>");
        sheet.append("<worksheet xmlns=\"http://schemas.openxmlformats.org/spreadsheetml/2006/main\"><sheetData>");
        for (int r = 0; r < rows.size(); r++) {
            String[] row = rows.get(r);
            sheet.append("<row r=\"").append(r + 1).append("\">");
            for (int c = 0; c < row.length; c++) {
                String v = row[c];
                if (v == null || v.length() == 0) continue;
                sheet.append("<c r=\"").append(colName(c)).append(r + 1).append("\" t=\"inlineStr\"><is><t xml:space=\"preserve\">")
                        .append(esc(v)).append("</t></is></c>");
            }
            sheet.append("</row>");
        }
        sheet.append("</sheetData></worksheet>");

        String ct = "<?xml version=\"1.0\" encoding=\"UTF-8\" standalone=\"yes\"?>"
                + "<Types xmlns=\"http://schemas.openxmlformats.org/package/2006/content-types\">"
                + "<Default Extension=\"rels\" ContentType=\"application/vnd.openxmlformats-package.relationships+xml\"/>"
                + "<Default Extension=\"xml\" ContentType=\"application/xml\"/>"
                + "<Override PartName=\"/xl/workbook.xml\" ContentType=\"application/vnd.openxmlformats-officedocument.spreadsheetml.sheet.main+xml\"/>"
                + "<Override PartName=\"/xl/worksheets/sheet1.xml\" ContentType=\"application/vnd.openxmlformats-officedocument.spreadsheetml.worksheet+xml\"/>"
                + "</Types>";
        String rels = "<?xml version=\"1.0\" encoding=\"UTF-8\" standalone=\"yes\"?>"
                + "<Relationships xmlns=\"http://schemas.openxmlformats.org/package/2006/relationships\">"
                + "<Relationship Id=\"rId1\" Type=\"http://schemas.openxmlformats.org/officeDocument/2006/relationships/officeDocument\" Target=\"xl/workbook.xml\"/>"
                + "</Relationships>";
        String wb = "<?xml version=\"1.0\" encoding=\"UTF-8\" standalone=\"yes\"?>"
                + "<workbook xmlns=\"http://schemas.openxmlformats.org/spreadsheetml/2006/main\" "
                + "xmlns:r=\"http://schemas.openxmlformats.org/officeDocument/2006/relationships\">"
                + "<sheets><sheet name=\"" + esc(sheetName == null ? "Sheet1" : sheetName) + "\" sheetId=\"1\" r:id=\"rId1\"/></sheets></workbook>";
        String wbRels = "<?xml version=\"1.0\" encoding=\"UTF-8\" standalone=\"yes\"?>"
                + "<Relationships xmlns=\"http://schemas.openxmlformats.org/package/2006/relationships\">"
                + "<Relationship Id=\"rId1\" Type=\"http://schemas.openxmlformats.org/officeDocument/2006/relationships/worksheet\" Target=\"worksheets/sheet1.xml\"/>"
                + "</Relationships>";

        ByteArrayOutputStream bo = new ByteArrayOutputStream();
        try {
            ZipOutputStream z = new ZipOutputStream(bo);
            put(z, "[Content_Types].xml", ct);
            put(z, "_rels/.rels", rels);
            put(z, "xl/workbook.xml", wb);
            put(z, "xl/_rels/workbook.xml.rels", wbRels);
            put(z, "xl/worksheets/sheet1.xml", sheet.toString());
            z.close();
        } catch (Exception e) {
            return new byte[0];
        }
        return bo.toByteArray();
    }

    private static void put(ZipOutputStream z, String name, String text) throws Exception {
        z.putNextEntry(new ZipEntry(name));
        z.write(text.getBytes("UTF-8"));
        z.closeEntry();
    }

    private static String colName(int idx) {
        StringBuilder b = new StringBuilder();
        int n = idx;
        while (true) {
            b.insert(0, (char) ('A' + (n % 26)));
            n = n / 26 - 1;
            if (n < 0) break;
        }
        return b.toString();
    }

    static byte[] readStream(InputStream in) throws Exception {
        return Net.readAll(in);
    }
}
