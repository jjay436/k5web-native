package com.k5web.app;

import android.content.Intent;
import android.net.Uri;
import android.view.View;
import android.widget.LinearLayout;
import android.widget.TextView;

import java.io.InputStream;
import java.util.ArrayList;
import java.util.List;

/**
 * 多固件引导：把 0x40000 之后的空间切成 64 字节一块，顺序放入多个固件，
 * 引导程序装在 0x41000，开机即可选固件。只支持 4Mbit 以上。
 */
public class BootPage extends Page {
    private static final int REQ_PICK = 2811;
    private static final int SLOT_START = 256;    // 0x40000 + 256*64
    private static final int SLOT_END = 4096;

    private static class Item {
        String name;
        byte[] payload;
        int start, end;
        String version;
        boolean crcOk;
    }

    private final List<Item> items = new ArrayList<Item>();
    private LinearLayout listBox;
    private TextView status;
    private TextView spaceText;

    public BootPage(Main app) {
        super(app);
    }

    @Override
    public String title() {
        return "多固件引导";
    }

    @Override
    protected View build() {
        LinearLayout body = Ui.pageBody(app);

        LinearLayout warn = Ui.card(app);
        warn.setBackground(Theme.round(app, 0xFFFFF3E8, 14));
        TextView w = Ui.text(app, "动手前先看清楚", 14, 0xFFAD4E00, true);
        warn.addView(w);
        TextView wd = Ui.text(app, "这一步会改写引导区，只支持 4Mbit（0x80000）以上的机器。写到一半断电/拔线会让电台开不了机，救回来要用 ST-Link 或者原厂刷机工具。固件名只能用英文数字。",
                12, 0xFFAD4E00, false);
        wd.setPadding(0, Theme.dp(app, 6), 0, 0);
        warn.addView(wd);
        body.addView(warn, Ui.cardLp(app, 0));

        LinearLayout c = Ui.card(app);
        c.addView(Ui.text(app, "固件列表", 15, Theme.TEXT, true));
        spaceText = Ui.text(app, "", 12.5f, Theme.SUB, false);
        spaceText.setPadding(0, Theme.dp(app, 4), 0, 0);
        c.addView(spaceText);
        listBox = Ui.column(app);
        c.addView(listBox);
        TextView add = Ui.chip(app, "+ 添加固件", Theme.PRIMARY, Theme.SOFT);
        LinearLayout.LayoutParams alp = new LinearLayout.LayoutParams(-2, Theme.dp(app, 36));
        alp.topMargin = Theme.dp(app, 10);
        c.addView(add, alp);
        add.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) { pick(); }
        });
        body.addView(c, Ui.cardLp(app, 12));

        LinearLayout c2 = Ui.card(app);
        TextView go = Ui.button(app, "写入引导与全部固件", true);
        c2.addView(go, new LinearLayout.LayoutParams(-1, Theme.dp(app, 44)));
        TextView tip = Ui.text(app, "顺序填装：第 1 个固件从 0x40100 开始，按 64 字节对齐往后排。", 12, Theme.SUB, false);
        tip.setPadding(0, Theme.dp(app, 8), 0, 0);
        c2.addView(tip);
        go.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) { doWrite(); }
        });
        body.addView(c2, Ui.cardLp(app, 12));

        status = Ui.text(app, "", 12, Theme.SUB, false);
        status.setVisibility(View.GONE);
        body.addView(status, Ui.cardLp(app, 12));

        renderList();
        return Ui.scroll(app, body);
    }

    private void renderList() {
        listBox.removeAllViews();
        if (items.isEmpty()) {
            TextView t = Ui.text(app, "还没有固件。点下面「+ 添加固件」选 bin。", 12.5f, Theme.SUB, false);
            t.setPadding(0, Theme.dp(app, 8), 0, 0);
            listBox.addView(t);
        }
        for (int i = 0; i < items.size(); i++) {
            final int idx = i;
            final Item it = items.get(i);
            LinearLayout row = Ui.row(app);
            row.setPadding(0, Theme.dp(app, 8), 0, Theme.dp(app, 8));
            LinearLayout col = Ui.column(app);
            TextView t1 = Ui.text(app, (i + 1) + ". " + it.name, 14, Theme.TEXT, true);
            col.addView(t1);
            TextView t2 = Ui.text(app, (it.payload.length / 1024) + " KB · " + (it.version == null || it.version.isEmpty() ? "无版本串" : it.version)
                    + (it.crcOk ? "" : " · CRC 不符"), 12, it.crcOk ? Theme.SUB : Theme.WARN, false);
            t2.setPadding(0, Theme.dp(app, 3), 0, 0);
            col.addView(t2);
            row.addView(col, new LinearLayout.LayoutParams(0, -2, 1f));

            TextView up = Ui.chip(app, "上移", Theme.TEXT, Theme.INPUT);
            TextView del = Ui.chip(app, "删除", Theme.DANGER, Theme.INPUT);
            up.setOnClickListener(new View.OnClickListener() {
                @Override
                public void onClick(View v) {
                    if (idx > 0) {
                        items.add(idx - 1, items.remove(idx));
                        renderList();
                    }
                }
            });
            del.setOnClickListener(new View.OnClickListener() {
                @Override
                public void onClick(View v) {
                    items.remove(idx);
                    renderList();
                }
            });
            LinearLayout.LayoutParams cp = new LinearLayout.LayoutParams(-2, Theme.dp(app, 30));
            cp.leftMargin = Theme.dp(app, 6);
            row.addView(up, cp);
            LinearLayout.LayoutParams cp2 = new LinearLayout.LayoutParams(-2, Theme.dp(app, 30));
            cp2.leftMargin = Theme.dp(app, 6);
            row.addView(del, cp2);
            listBox.addView(row);
            if (i < items.size() - 1) Rows.addDivider(app, listBox);
        }
        layout();
        if (spaceText != null) {
            int used = usedSlots();
            spaceText.setText("已用 " + items.size() + " 个固件 · 占 " + used + " / " + (SLOT_END - SLOT_START) + " 块（每块 64 字节）");
        }
    }

    private int usedSlots() {
        int n = 0;
        for (Item it : items) n += (it.payload.length + 0x3F) / 0x40;
        return n;
    }

    private void layout() {
        int slot = SLOT_START;
        for (Item it : items) {
            it.start = 0x40000 + slot * 0x40;
            int slots = (it.payload.length + 0x3F) / 0x40;
            it.end = 0x40000 + (slot + slots) * 0x40 - 1;
            slot += slots;
        }
    }

    private void pick() {
        Intent i = new Intent(Intent.ACTION_OPEN_DOCUMENT);
        i.addCategory(Intent.CATEGORY_OPENABLE);
        i.setType("*/*");
        app.startActivityForResult(i, REQ_PICK);
    }

    /** 由 Main.onActivityResult 回调。 */
    public void onPickedFile(Uri uri) {
        try {
            InputStream in = app.getContentResolver().openInputStream(uri);
            byte[] raw = FileFw.readAll(in);
            if (in != null) in.close();
            FileFw.Fw fw = FileFw.unpack(raw);
            Item it = new Item();
            it.payload = fw.payload;
            it.version = fw.version;
            it.crcOk = fw.crcOk;
            String nm = uri.getLastPathSegment();
            if (nm == null) nm = "fw";
            int cut = nm.lastIndexOf('/');
            if (cut >= 0) nm = nm.substring(cut + 1);
            int dot = nm.lastIndexOf('.');
            if (dot > 0) nm = nm.substring(0, dot);
            it.name = ascii(nm);
            if (it.name.isEmpty()) it.name = "FW" + (items.size() + 1);
            if (it.name.length() > 13) it.name = it.name.substring(0, 13);
            items.add(it);
            renderList();
        } catch (Exception e) {
            Ui.alert(app, "这个文件放不进去", String.valueOf(e.getMessage()));
        }
    }

    private byte[] asciiBytes(String s) {
        return ascii(s).getBytes();
    }

    private String ascii(String s) {
        StringBuilder sb = new StringBuilder();
        for (int i = 0; i < s.length(); i++) {
            char c = s.charAt(i);
            if (c >= 0x20 && c <= 0x7E) sb.append(c);
        }
        return sb.toString();
    }

    private void log(String s) {
        status.setVisibility(View.VISIBLE);
        status.setText(s);
    }

    private void doWrite() {
        if (items.isEmpty()) {
            Ui.alert(app, "还没有固件", "先加至少一个固件再写引导。");
            return;
        }
        if (!app.connected || app.cfg == null) {
            Ui.alert(app, "先连电台", "点首页的连接，读到手台版本再回来。");
            return;
        }
        layout();
        for (int i = 0; i < items.size(); i++) {
            Item it = items.get(i);
            for (int j = 0; j < i; j++) {
                if (it.start <= items.get(j).end && items.get(j).start <= it.end) {
                    Ui.alert(app, "固件重叠", "第 " + (i + 1) + " 个和第 " + (j + 1) + " 个地址打架了，删一个再试。");
                    return;
                }
            }
        }
        if (usedSlots() > SLOT_END - SLOT_START) {
            Ui.alert(app, "空间不够", "固件加起来超过 4Mbit 空间了，删掉一些再试。");
            return;
        }
        Ui.confirm(app, "写入多固件引导",
                "会写引导程序（0x41000 起）与 " + items.size() + " 个固件，写完电台自己重启。中途绝不能拔线断电。",
                "开始写入", new Ui.OnConfirm() {
                    @Override
                    public void run() {
                        app.connect(new Runnable() {
                            @Override
                            public void run() {
                                app.runTask("写多固件引导", new Main.Task() {
                                    @Override
                                    public void run(Main.Progress p) throws Exception {
                                        p.on(1, "探测容量");
                                        app.proto.eepromInit();
                                        app.proto.protocol = app.cfg.uart;
                                        int size = Codeplug.probeSize(app.proto, app.cfg);
                                        Data.eepromSize = size;
                                        if (size < 0x80000) throw new Exception("只支持 4Mbit（0x80000）以上的 EEPROM 写入。");
                                        p.on(3, "取引导程序");
                                        byte[] bl = fetchBl();
                                        if (bl.length < 0x3000) {
                                            byte[] full = new byte[0x3000];
                                            System.arraycopy(bl, 0, full, 0, bl.length);
                                            bl = full;
                                        }
                                        p.on(6, "写引导程序");
                                        writeVerify(0x41000, bl, "引导", p, 6, 60);

                                        // 固件本体
                                        int total = usedSlots();
                                        int done = 0;
                                        for (Item it : items) {
                                            writeVerify(it.start, it.payload, it.name, p, 60, 100);
                                            done += (it.payload.length + 0x3F) / 0x40;
                                        }
                                        p.on(96, "写索引");
                                        writeVerify(0x40000, new byte[]{(byte) items.size()}, "固件数量", p, 96, 97);
                                        byte[] nm = new byte[8];
                                        byte[] blname = asciiBytes(fetchBlName());
                                        System.arraycopy(blname, 0, nm, 0, Math.min(8, blname.length));
                                        writeVerify(0x40008, nm, "引导版本", p, 97, 98);
                                        byte[] meta = new byte[items.size() * 0x20];
                                        for (int i = 0; i < items.size(); i++) {
                                            Item it = items.get(i);
                                            byte[] n16 = new byte[16];
                                            byte[] as = ascii(it.name).getBytes();
                                            System.arraycopy(as, 0, n16, 0, Math.min(16, as.length));
                                            System.arraycopy(n16, 0, meta, i * 0x20, 16);
                                            putLe32(meta, i * 0x20 + 16, it.start);
                                            putLe32(meta, i * 0x20 + 20, it.end);
                                        }
                                        writeVerify(0x40020, meta, "固件元数据", p, 98, 99);
                                        p.on(99, "重启电台");
                                        app.proto.reboot();
                                    }
                                }, new Runnable() {
                                    @Override
                                    public void run() {
                                        log("写入完成，电台正在重启。引导版本可以看首页识别结果。");
                                        Ui.alert(app, "写入完成", "引导和固件都写好了，电台自己重启。");
                                    }
                                });
                            }
                        });
                    }
                });
    }

    private void putLe32(byte[] d, int off, int v) {
        d[off] = (byte) (v & 0xFF);
        d[off + 1] = (byte) ((v >> 8) & 0xFF);
        d[off + 2] = (byte) ((v >> 16) & 0xFF);
        d[off + 3] = (byte) ((v >> 24) & 0xFF);
    }

    /** 写并回读校验，错了就重写这一块（最多 3 次）。 */
    private void writeVerify(int start, byte[] data, String remark, Main.Progress p, int pFrom, int pTo) throws java.io.IOException {
        for (int i = start; i < start + data.length; i += 0x40) {
            int n = Math.min(0x40, start + data.length - i);
            byte[] d = new byte[n];
            System.arraycopy(data, i - start, d, 0, n);
            boolean ok = false;
            for (int t = 0; t < 3 && !ok; t++) {
                app.proto.eepromWrite(i, d, n);
                byte[] chk = app.proto.eepromRead(i, n);
                ok = java.util.Arrays.equals(chk, d);
            }
            if (!ok) throw new java.io.IOException(remark + " 在 0x" + Integer.toHexString(i).toUpperCase() + " 写不进去（回读不一致），先停下来检查写频线。");
            int base = Math.max(0, i - start);
            int pct = pFrom + (pTo - pFrom) * base / Math.max(1, data.length);
            p.on(pct, remark + " 0x" + Integer.toHexString(i).toUpperCase());
        }
    }

    private String onlineBlName;
    private byte[] onlineBl;

    private String fetchBlName() {
        if (onlineBlName != null) return onlineBlName;
        try {
            String json = http("https://k5.vicicode.cn/diyapi/bl.json");
            int i = json.indexOf("\"latest\"");
            if (i < 0) throw new Exception("no latest");
            int a = json.indexOf('"', i + 8);
            int b = json.indexOf('"', a + 1);
            onlineBlName = json.substring(a + 1, b);
        } catch (Exception e) {
            onlineBlName = "L_BL001.bin";
        }
        return onlineBlName;
    }

    private byte[] fetchBl() {
        if (onlineBl != null) return onlineBl;
        try {
            String nm = fetchBlName();
            onlineBl = httpBytes("https://k5.vicicode.cn/diyapi/" + nm);
            if (onlineBl.length < 0x800) throw new Exception("太小");
        } catch (Exception e) {
            try {
                InputStream in = app.getAssets().open("L_BL001.bin");
                onlineBl = FileFw.readAll(in);
                in.close();
            } catch (Exception e2) {
                onlineBl = new byte[0x3000];
            }
        }
        return onlineBl;
    }

    private String http(String url) throws java.io.IOException {
        return new String(httpBytes(url), "UTF-8");
    }

    private byte[] httpBytes(String url) throws java.io.IOException {
        java.net.HttpURLConnection c = (java.net.HttpURLConnection) new java.net.URL(url).openConnection();
        c.setConnectTimeout(8000);
        c.setReadTimeout(12000);
        c.setRequestProperty("User-Agent", "k5app");
        int code = c.getResponseCode();
        if (code != 200) throw new java.io.IOException("服务器 " + code);
        InputStream in = c.getInputStream();
        byte[] b = FileFw.readAll(in);
        in.close();
        return b;
    }
}
