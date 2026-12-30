package com.k5web.app;

import android.text.Editable;
import android.text.TextWatcher;
import android.view.Gravity;
import android.view.View;
import android.widget.EditText;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;

import java.util.ArrayList;
import java.util.List;

/** 信道管理：卡片列表（信道号、名字、收发频率、模式、功率），点进去改。 */
public class ChannelPage extends Page {
    static final int REQ_PICK = 0x60, REQ_SAVE = 0x61;
    static final int REQ_PICK_X = 0x62, REQ_SAVE_X = 0x63;

    private LinearLayout body;
    private LinearLayout list;
    private String csvInfo = "";
    private TextView countView;
    private EditText search;
    private String filter = "";
    private List<Codeplug.Ch> filtered = new ArrayList<>();
    private int rendered;

    public ChannelPage(Main app) {
        super(app);
    }

    @Override
    public String title() {
        return "信道管理";
    }

    @Override
    protected View build() {
        body = Ui.pageBody(app);

        LinearLayout head = Ui.card(app);
        countView = Ui.text(app, "共 200 个信道槽位｜已填 0 条", 13, Theme.SUB, false);
        head.addView(countView);
        LinearLayout btns = Ui.row(app);
        LinearLayout.LayoutParams blp = new LinearLayout.LayoutParams(-1, Theme.dp(app, 44));
        blp.topMargin = Theme.dp(app, 10);
        btns.setLayoutParams(blp);

        TextView read = Ui.button(app, "读取电台", false);
        TextView write = Ui.button(app, "写入电台", true);
        head.addView(Ui.twoCols(app, read, write));

        read.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) { doRead(); }
        });
        write.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) { doWrite(); }
        });

        search = Ui.input(app, "搜索信道名或频率");
        LinearLayout.LayoutParams slp = new LinearLayout.LayoutParams(-1, Theme.dp(app, 42));
        slp.topMargin = Theme.dp(app, 10);
        search.setLayoutParams(slp);
        search.addTextChangedListener(new TextWatcher() {
            @Override public void beforeTextChanged(CharSequence s, int a, int b, int c) { }
            @Override public void onTextChanged(CharSequence s, int a, int b, int c) { }
            @Override public void afterTextChanged(Editable s) {
                filter = s.toString().trim().toLowerCase();
                renderList();
            }
        });
        head.addView(search);

        LinearLayout quick = Ui.row(app);
        LinearLayout.LayoutParams qlp = new LinearLayout.LayoutParams(-1, -2);
        qlp.topMargin = Theme.dp(app, 8);
        quick.setLayoutParams(qlp);
        TextView add = Ui.chip(app, "+ 新建信道", Theme.PRIMARY, Theme.SOFT);
        add.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) { addChannel(); }
        });
        quick.addView(add, new LinearLayout.LayoutParams(-2, Theme.dp(app, 36)));
        TextView cards = Ui.chip(app, "卡片视图", Theme.TEXT, Theme.INPUT);
        cards.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) { app.push(new CardPage(app)); }
        });
        LinearLayout.LayoutParams clp = new LinearLayout.LayoutParams(-2, Theme.dp(app, 36));
        clp.leftMargin = Theme.dp(app, 8);
        cards.setLayoutParams(clp);
        quick.addView(cards);
        head.addView(quick);

        LinearLayout pack1 = Ui.row(app);
        LinearLayout.LayoutParams p1lp = new LinearLayout.LayoutParams(-1, -2);
        p1lp.topMargin = Theme.dp(app, 8);
        pack1.setLayoutParams(p1lp);
        addPackChip(pack1, "生成分享码", new Runnable() {
            @Override public void run() { makeShareCode(); }
        });
        addPackChip(pack1, "导入分享码", new Runnable() {
            @Override public void run() { askShareCode(); }
        });
        head.addView(pack1);

        LinearLayout pack2 = Ui.row(app);
        LinearLayout.LayoutParams p2lp = new LinearLayout.LayoutParams(-1, -2);
        p2lp.topMargin = Theme.dp(app, 8);
        pack2.setLayoutParams(p2lp);
        addPackChip(pack2, "导出 CSV", new Runnable() {
            @Override public void run() { exportCsv(); }
        });
        addPackChip(pack2, "导入 CSV", new Runnable() {
            @Override public void run() { importCsv(); }
        });
        head.addView(pack2);

        LinearLayout pack3 = Ui.row(app);
        LinearLayout.LayoutParams p3lp = new LinearLayout.LayoutParams(-1, -2);
        p3lp.topMargin = Theme.dp(app, 8);
        pack3.setLayoutParams(p3lp);
        addPackChip(pack3, "导出 Excel", new Runnable() {
            @Override public void run() { exportXlsx(); }
        });
        addPackChip(pack3, "导入 Excel", new Runnable() {
            @Override public void run() { importXlsx(); }
        });
        head.addView(pack3);

        body.addView(head, Ui.cardLp(app, 0));

        list = Ui.column(app);
        body.addView(list, Ui.cardLp(app, 12));

        ScrollView sv = Ui.scroll(app, body);
        renderList();
        return sv;
    }

    private void doRead() {
        app.connect(new Runnable() {
            @Override
            public void run() {
                app.runTask("读取信道", new Main.Task() {
                    @Override
                    public void run(Main.Progress p) throws Exception {
                        p.on(2, "握手");
                        app.proto.eepromInit();
                        app.proto.protocol = app.cfg.uart;
                        Data.channels = Codeplug.readChannels(app.proto, app.cfg, p);
                        Data.channelsLoaded = true;
                    }
                }, new Runnable() {
                    @Override
                    public void run() {
                        renderList();
                        Ui.toast(app, "读到 " + Data.usedCount() + " 条信道");
                    }
                });
            }
        });
    }

    private void doWrite() {
        if (!Data.channelsLoaded) {
            Ui.alert(app, "还没读", "先点「读取电台」把码表读上来，改完再写回去。");
            return;
        }
        Ui.confirm(app, "写入电台", "会用当前列表覆盖电台里 200 个信道槽位（含名字与扫描位）。写之前建议先做整片备份。", "开始写入", new Ui.OnConfirm() {
            @Override
            public void run() {
                app.connect(new Runnable() {
                    @Override
                    public void run() {
                        app.runTask("写入信道", new Main.Task() {
                            @Override
                            public void run(Main.Progress p) throws Exception {
                                app.proto.eepromInit();
                                app.proto.protocol = app.cfg.uart;
                                Codeplug.writeChannels(app.proto, app.cfg, Data.channels, p);
                            }
                        }, new Runnable() {
                            @Override
                            public void run() {
                                Ui.alert(app, "写入完成", "码表已写入，电台会自己重启。");
                            }
                        });
                    }
                });
            }
        });
    }

    private void renderList() {
        if (list == null) return;
        list.removeAllViews();
        filtered = new ArrayList<>();
        int used = 0;
        for (int i = 0; i < Data.channels.size(); i++) {
            Codeplug.Ch c = Data.channels.get(i);
            if (!c.used) continue;
            used++;
            String hay = (c.name + " " + String.format("%.5f", c.rx) + " " + String.format("%.5f", c.tx)).toLowerCase();
            if (!filter.isEmpty() && !hay.contains(filter)) continue;
            filtered.add(c);
        }
        countView.setText("共 200 个信道槽位｜已填 " + used + " 条");

        if (Data.channels.isEmpty()) {
            TextView empty = Ui.text(app, "还没有读到信道数据。\n连上手台后点上面「读取电台」。", 13, Theme.SUB, false);
            empty.setPadding(Theme.dp(app, 6), Theme.dp(app, 16), Theme.dp(app, 6), Theme.dp(app, 16));
            empty.setGravity(Gravity.CENTER);
            list.addView(empty);
            return;
        }
        rendered = 0;
        appendChunk();
    }

    /** 分页上屏：一次 40 条，避免 200 条信道的长列表一口气全建出来。 */
    private void appendChunk() {
        int end = Math.min(rendered + 40, filtered.size());
        for (int k = rendered; k < end; k++) {
            final int index = Data.channels.indexOf(filtered.get(k));
            View row = chRow(index + 1, filtered.get(k));
            row.setOnClickListener(new View.OnClickListener() {
                @Override
                public void onClick(View v) {
                    app.push(new ChannelEditPage(app, index));
                }
            });
            list.addView(row);
            View line = new View(app);
            line.setBackgroundColor(Theme.LINE);
            list.addView(line, new LinearLayout.LayoutParams(-1, Math.max(1, Theme.dp(app, 0.6f))));
        }
        rendered = end;
        if (filtered.isEmpty()) {
            TextView empty = Ui.text(app, "没有匹配的信道", 13, Theme.SUB, false);
            empty.setGravity(Gravity.CENTER);
            empty.setPadding(0, Theme.dp(app, 16), 0, Theme.dp(app, 16));
            list.addView(empty);
            return;
        }
        if (rendered < filtered.size()) {
            TextView more = Ui.chip(app, "再看 40 条（还剩 " + (filtered.size() - rendered) + " 条）", Theme.PRIMARY, Theme.SOFT);
            more.setGravity(Gravity.CENTER);
            LinearLayout.LayoutParams mlp = new LinearLayout.LayoutParams(-1, Theme.dp(app, 42));
            mlp.topMargin = Theme.dp(app, 10);
            more.setLayoutParams(mlp);
            more.setOnClickListener(new View.OnClickListener() {
                @Override
                public void onClick(View v) {
                    list.removeView(v);
                    list.removeViewAt(list.getChildCount() - 1);
                    appendChunk();
                }
            });
            list.addView(more);
        }
    }

    /** 新建信道：找第一个空槽位，进去填名字和频率。 */
    private void addChannel() {
        if (!Data.channelsLoaded) {
            Ui.alert(app, "还没读", "先点「读取电台」，App 才知道哪些槽位是空的。");
            return;
        }
        for (int i = 0; i < Data.channels.size(); i++) {
            if (!Data.channels.get(i).used) {
                app.push(new ChannelEditPage(app, i));
                return;
            }
        }
        Ui.alert(app, "没有空槽位", "200 个槽位都写满了。先清空一个不用的信道再新建。");
    }

    private View addHint() {
        LinearLayout hint = Ui.row(app);
        hint.setPadding(Theme.dp(app, 12), Theme.dp(app, 12), Theme.dp(app, 12), Theme.dp(app, 12));
        hint.setBackground(Theme.pressable(app, Theme.CARD, 0xFFF7F8FA, Theme.CARD, 12));
        TextView t = Ui.text(app, "信道表只显示已填写的信道。想加新信道请先在电脑版或电台里录入，再回来读。", 12, Theme.SUB, false);
        hint.addView(t);
        return hint;
    }

    private View chRow(int no, Codeplug.Ch c) {
        LinearLayout row = Ui.row(app);
        row.setPadding(Theme.dp(app, 12), Theme.dp(app, 12), Theme.dp(app, 12), Theme.dp(app, 12));
        row.setBackground(Theme.pressable(app, Theme.CARD, 0xFFF2F5FF, Theme.CARD, 0));

        TextView idx = Ui.text(app, String.format("%02d", no), 12, Theme.PRIMARY, true);
        idx.setGravity(Gravity.CENTER);
        idx.setBackground(Theme.round(app, Theme.SOFT, 8));
        idx.setWidth(Theme.dp(app, 34));
        LinearLayout.LayoutParams ilp = new LinearLayout.LayoutParams(Theme.dp(app, 34), Theme.dp(app, 34));
        ilp.rightMargin = Theme.dp(app, 12);
        idx.setLayoutParams(ilp);
        row.addView(idx);

        LinearLayout col = Ui.column(app);
        TextView name = Ui.text(app, c.name.isEmpty() ? "未命名信道" : c.name, 15, Theme.TEXT, true);
        col.addView(name);
        String mode = c.mode == 0 ? "模拟" : ("模式 " + c.mode);
        TextView info = Ui.text(app, String.format("%.5f / %.5f MHz｜%s｜%s", c.rx, c.tx, mode, Codeplug.POWER[c.power]), 11.5f, Theme.SUB, false);
        info.setPadding(0, Theme.dp(app, 3), 0, 0);
        col.addView(info);
        row.addView(col, new LinearLayout.LayoutParams(0, -2, 1f));

        TextView arrow = Ui.text(app, "›", 20, 0xFFC9CDD4, false);
        row.addView(arrow);
        return row;
    }

    @Override
    public void onShow() {
        if (Data.channelsLoaded) renderList();
    }

    // ---------- 信道包：分享码 / CSV ----------

    private void addPackChip(LinearLayout row, String label, final Runnable run) {
        TextView t = Ui.chip(app, label, Theme.PRIMARY, Theme.SOFT);
        t.setTextSize(android.util.TypedValue.COMPLEX_UNIT_SP, 13.5f);
        t.setSingleLine(true);
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(0, Theme.dp(app, 36), 1f);
        lp.rightMargin = Theme.dp(app, 6);
        t.setLayoutParams(lp);
        t.setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) { run.run(); }
        });
        row.addView(t);
    }

    private void needLoaded() {
        Ui.alert(app, "还没读", "先点「读取电台」把码表读上来，再分享或导出。");
    }

    /** 生成分享码：把已填的信道打成字符串传服务器，换回一串数字。 */
    private void makeShareCode() {
        if (!Data.channelsLoaded) { needLoaded(); return; }
        if (Data.usedCount() == 0) {
            Ui.alert(app, "没有信道", "现在一条信道都没读到，没东西可分享。");
            return;
        }
        final String[] out = new String[1];
        app.runTask("生成分享码", new Main.Task() {
            private String code;
            @Override
            public void run(Main.Progress p) throws Exception {
                p.on(20, "打包信道");
                String payload = Share.encodeChannels(Data.channels);
                p.on(55, "上传");
                code = Share.publish(payload);
                out[0] = code;
                p.on(100, "完成");
            }
        }, new Runnable() {
            @Override
            public void run() { showCode(out[0]); }
        }, new Main.TaskFail() {
            @Override
            public void run(String msg) {
                Ui.alert(app, "生成失败", msg + "\n\n联网正常的话稍后再试；也可以改用「导出 CSV」。");
            }
        });
    }

    private void showCode(final String code) {
        android.app.AlertDialog.Builder b = new android.app.AlertDialog.Builder(app);
        b.setTitle("分享码 " + code);
        b.setMessage("共 " + Data.usedCount() + " 条信道。\n把上面这串数字发给对方，他在「导入分享码」里输入就能恢复同样的信道。");
        b.setPositiveButton("复制", new android.content.DialogInterface.OnClickListener() {
            @Override
            public void onClick(android.content.DialogInterface d, int w) {
                android.content.ClipboardManager cm =
                        (android.content.ClipboardManager) app.getSystemService(android.content.Context.CLIPBOARD_SERVICE);
                cm.setPrimaryClip(android.content.ClipData.newPlainText("分享码", code));
                Ui.toast(app, "已复制分享码");
            }
        });
        b.setNegativeButton("好", null);
        b.show();
    }

    /** 输入分享码 → 取回信道并合并进当前列表。 */
    private void askShareCode() {
        final EditText in = Ui.number(app, "6-20 位数字分享码");
        LinearLayout box = Ui.column(app);
        int pad = Theme.dp(app, 16);
        box.setPadding(pad, Theme.dp(app, 8), pad, 0);
        box.addView(in, new LinearLayout.LayoutParams(-1, -2));
        TextView tip = Ui.text(app, "导入会按原来的槽位号覆盖本地同号信道，其余不动。导入完记得点「写入电台」。", 12.5f, Theme.SUB, false);
        tip.setPadding(0, Theme.dp(app, 8), 0, 0);
        box.addView(tip);
        new android.app.AlertDialog.Builder(app)
                .setTitle("导入分享码")
                .setView(box)
                .setNegativeButton("取消", null)
                .setPositiveButton("导入", new android.content.DialogInterface.OnClickListener() {
                    @Override
                    public void onClick(android.content.DialogInterface d, int w) {
                        String s = in.getText().toString().replaceAll("[^0-9]", "");
                        if (s.length() < 6) { Ui.toast(app, "分享码是 6-20 位数字"); return; }
                        pullCode(s);
                    }
                }).show();
    }

    private void pullCode(final String code) {
        app.runTask("导入分享码", new Main.Task() {
            private List<Share.Item> items;
            @Override
            public void run(Main.Progress p) throws Exception {
                p.on(20, "取回数据");
                String payload = Share.fetch(Long.parseLong(code));
                p.on(60, "解析");
                items = Share.decodeChannels(payload);
                applyShare(items);
                p.on(100, "完成");
            }
        }, new Runnable() {
            @Override
            public void run() {
                renderList();
                Ui.alert(app, "已导入 " + Data.usedCount() + " 条", "信道已合并到本地列表，确认无误再点「写入电台」刷进电台。");
            }
        }, new Main.TaskFail() {
            @Override
            public void run(String msg) { Ui.alert(app, "导入失败", msg); }
        });
    }

    private void applyShare(List<Share.Item> items) {
        int max = 0;
        for (Share.Item it : items) max = Math.max(max, it.index);
        while (Data.channels.size() <= max) Data.channels.add(new Codeplug.Ch());
        for (Share.Item it : items) Data.channels.set(it.index, it.ch);
        Data.channelsLoaded = true;
    }

    // ---------- CSV ----------

    private static final String CSV_HEAD =
            "序号,名字,接收频率,发射频率,模式,带宽,功率,接收亚音,发射亚音,步进,扰频,扫描";

    private void exportCsv() {
        if (!Data.channelsLoaded) { needLoaded(); return; }
        String name = "K5信道_" + new java.text.SimpleDateFormat("MMdd_HHmm", java.util.Locale.US).format(new java.util.Date()) + ".csv";
        try {
            if (saveToDownload(name, "text/csv", csvBytes())) {
                Ui.alert(app, "已导出 " + Data.usedCount() + " 条",
                        "CSV 存到了「下载/K5/" + name + "」，用 Excel / WPS 打开即可（UTF-8 带 BOM，中文不会乱码）。");
                return;
            }
        } catch (Exception e) {
            Ui.alert(app, "导出失败", String.valueOf(e.getMessage()));
            return;
        }
        android.content.Intent i = new android.content.Intent(android.content.Intent.ACTION_CREATE_DOCUMENT);
        i.addCategory(android.content.Intent.CATEGORY_OPENABLE);
        i.setType("text/csv");
        i.putExtra(android.content.Intent.EXTRA_TITLE, "K5信道_" + new java.text.SimpleDateFormat("MMdd_HHmm", java.util.Locale.US).format(new java.util.Date()) + ".csv");
        app.startActivityForResult(i, REQ_SAVE);
    }

    private void importCsv() {
        android.content.Intent i = new android.content.Intent(android.content.Intent.ACTION_GET_CONTENT);
        i.addCategory(android.content.Intent.CATEGORY_OPENABLE);
        i.setType("*/*");
        app.startActivityForResult(i, REQ_PICK);
    }

    /** Main 转进来：导出目的地 / 导入源。 */
    public void onPickedFile(int req, android.net.Uri uri) {
        if (req == REQ_SAVE) {
            writeCsv(uri);
        } else if (req == REQ_PICK) {
            readTable(uri);
        } else if (req == REQ_SAVE_X) {
            writeXlsx(uri);
        } else if (req == REQ_PICK_X) {
            readXlsx(uri);
        }
    }

    // ---------- Excel（xlsx） ----------

    private void exportXlsx() {
        if (Data.channels.isEmpty()) {
            Ui.alert(app, "还没有信道", "先读电台或导入一份信道包再来导出。");
            return;
        }
        String name = "K5信道_" + new java.text.SimpleDateFormat("MMdd_HHmm", java.util.Locale.US).format(new java.util.Date()) + ".xlsx";
        try {
            if (saveToDownload(name, "application/vnd.openxmlformats-officedocument.spreadsheetml.sheet", ChSheet.exportXlsx())) {
                Ui.alert(app, "已导出 " + Data.usedCount() + " 条", "xlsx 存到了「下载/K5/" + name + "」。");
                return;
            }
        } catch (Exception e) {
            Ui.alert(app, "导出失败", String.valueOf(e.getMessage()));
            return;
        }
        android.content.Intent i = new android.content.Intent(android.content.Intent.ACTION_CREATE_DOCUMENT);
        i.addCategory(android.content.Intent.CATEGORY_OPENABLE);
        i.setType("application/vnd.openxmlformats-officedocument.spreadsheetml.sheet");
        i.putExtra(android.content.Intent.EXTRA_TITLE, "K5信道_"
                + new java.text.SimpleDateFormat("MMdd_HHmm", java.util.Locale.US).format(new java.util.Date()) + ".xlsx");
        app.startActivityForResult(i, REQ_SAVE_X);
    }

    private void writeXlsx(final android.net.Uri uri) {
        app.runTask("导出 Excel", new Main.Task() {
            @Override public void run(Main.Progress p) throws Exception {
                p.on(20, "生成表格");
                final byte[] data = ChSheet.exportXlsx();
                p.on(60, "写文件");
                java.io.OutputStream out = app.getContentResolver().openOutputStream(uri);
                out.write(data);
                out.close();
                p.on(100, "完成");
                final int n = Data.usedCount();
                app.runOnUiThread(new Runnable() {
                    @Override public void run() {
                        Ui.alert(app, "已导出 " + n + " 条",
                                "xlsx 已存到你选的位置，列和 k5web 的 K5Channel.xlsx 一样，可以直接传网站或发给别人。");
                    }
                });
            }
        }, null, new Main.TaskFail() {
            @Override public void run(String msg) { Ui.alert(app, "导出失败", msg); }
        });
    }

    private void importXlsx() {
        android.content.Intent i = new android.content.Intent(android.content.Intent.ACTION_GET_CONTENT);
        i.addCategory(android.content.Intent.CATEGORY_OPENABLE);
        i.setType("*/*");
        app.startActivityForResult(i, REQ_PICK_X);
    }

    private void readXlsx(android.net.Uri uri) { readTable(uri);
    }

    /** 生成 CSV（UTF-8 带 BOM）。 */
    private byte[] csvBytes() throws Exception {
        StringBuilder sb = new StringBuilder();
        sb.append('\uFEFF').append(CSV_HEAD).append("\r\n");
        for (int i = 0; i < Data.channels.size(); i++) {
            Codeplug.Ch c = Data.channels.get(i);
            if (!c.used) continue;
            sb.append(i + 1).append(',')
                    .append(q(c.name)).append(',')
                    .append(fmt(c.rx)).append(',')
                    .append(fmt(c.tx)).append(',')
                    .append(c.mode == 0 ? "FM" : "AM").append(',')
                    .append(c.bandwidth == 0 ? "窄带" : "宽带").append(',')
                    .append(Codeplug.POWER[Math.max(0, Math.min(3, c.power))]).append(',')
                    .append(q(toneText(c.rxTone, c.rxToneIdx))).append(',')
                    .append(q(toneText(c.txTone, c.txToneIdx))).append(',')
                    .append(Codeplug.STEP[Math.max(0, Math.min(Codeplug.STEP.length - 1, c.step))]).append(',')
                    .append(c.scramb).append(',')
                    .append(c.scanI ? "I" : (c.scanII ? "II" : ""))
                    .append("\r\n");
        }
        return sb.toString().getBytes("UTF-8");
    }

    private void writeAll(android.net.Uri uri, byte[] data) throws Exception {
        android.os.ParcelFileDescriptor fd = app.getContentResolver().openFileDescriptor(uri, "w");
        if (fd == null) throw new Exception("打不开这个位置");
        java.io.OutputStream out = new java.io.FileOutputStream(fd.getFileDescriptor());
        out.write(data);
        out.close();
        fd.close();
    }

    /** 直接存到「下载/K5」，省掉系统选位置这一步；存不了就返回 false 走系统框。 */
    private boolean saveToDownload(String name, String mime, byte[] data) {
        if (android.os.Build.VERSION.SDK_INT < 29) return false;
        try {
            android.content.ContentValues cv = new android.content.ContentValues();
            cv.put(android.provider.MediaStore.MediaColumns.DISPLAY_NAME, name);
            cv.put(android.provider.MediaStore.MediaColumns.MIME_TYPE, mime);
            cv.put(android.provider.MediaStore.MediaColumns.RELATIVE_PATH, "Download/K5");
            android.net.Uri uri = app.getContentResolver()
                    .insert(android.provider.MediaStore.Downloads.EXTERNAL_CONTENT_URI, cv);
            if (uri == null) return false;
            writeAll(uri, data);
            return true;
        } catch (Exception e) {
            return false;
        }
    }

    private void writeCsv(android.net.Uri uri) {
        try {
            writeAll(uri, csvBytes());
            Ui.alert(app, "已导出 " + Data.usedCount() + " 条", "CSV 已存到你选的位置。用 Excel / WPS 打开即可（UTF-8，带 BOM，中文不会乱码）。");
        } catch (Exception e) {
            Ui.alert(app, "导出失败", String.valueOf(e.getMessage()));
        }
    }

    /** 导入表格：CSV 和 xlsx 都走这里，按文件头自动认。 */
    private void readTable(final android.net.Uri uri) {
        final int[] cnt = new int[1];
        final String[] kind = new String[1];
        app.runTask("导入表格", new Main.Task() {
            @Override public void run(Main.Progress p) throws Exception {
                p.on(20, "读文件");
                byte[] raw = readBytes(uri);
                if (raw.length == 0) throw new Exception("读到的文件是空的。");
                boolean zip = raw.length > 3 && raw[0] == 'P' && raw[1] == 'K';
                if (zip) {
                    kind[0] = "Excel";
                    p.on(60, "解析表格");
                    cnt[0] = ChSheet.importXlsx(raw);
                } else {
                    kind[0] = "CSV";
                    int nul = 0;
                    for (int k = 0; k < raw.length && k < 4096; k++) if (raw[k] == 0) nul++;
                    if (nul > 8) throw new Exception("这个文件既不是 xlsx（Excel）也不是文本 CSV，换一个试试。");
                    String text = new String(raw, "UTF-8");
                    if (text.startsWith("\uFEFF")) text = text.substring(1);
                    p.on(60, "解析表格");
                    cnt[0] = applyCsv(text);
                }
                p.on(100, "完成");
            }
        }, new Runnable() {
            @Override public void run() {
                renderList();
                Ui.alert(app, "导入 " + cnt[0] + " 条", "来源是 " + kind[0]
                        + "，已按「序号」写进对应槽位，确认无误再点「写入电台」。");
            }
        }, new Main.TaskFail() {
            @Override public void run(String msg) { Ui.alert(app, "导入失败", msg); }
        });
    }

    /** 读一个 SAF Uri 的全部字节，取不到就按名字回 Download 目录再读一次。 */
    private byte[] readBytes(android.net.Uri uri) {
        byte[] raw = new byte[0];
        try {
            java.io.InputStream in = app.getContentResolver().openInputStream(uri);
            raw = Net.readAll(in);
        } catch (Exception ignored) { }
        if (raw.length > 0) return raw;
        String name = UriName(uri);
        if (name != null) {
            java.io.File f = new java.io.File("/sdcard/Download", name);
            if (f.exists() && f.length() > 0) {
                try { raw = Net.readAll(new java.io.FileInputStream(f)); } catch (Exception ignored) { }
            }
        }
        return raw;
    }

    private int applyCsv(String text) throws Exception {
        String[] lines = text.split("\r\n|\n|\r");
        int count = 0;
        boolean head = true;
        for (String line : lines) {
            if (line.trim().isEmpty()) continue;
            if (head && !line.matches("^\\d.*")) { head = false; continue; }
            head = false;
            List<String> cell = splitCsv(line);
            if (cell.size() < 3) continue;
            int idx;
            try {
                idx = Integer.parseInt(cell.get(0).trim()) - 1;
            } catch (Exception e) {
                continue;
            }
            if (idx < 0) continue;
            while (Data.channels.size() <= idx) Data.channels.add(new Codeplug.Ch());
            Codeplug.Ch c = new Codeplug.Ch();
            c.used = true;
            c.name = cell.size() > 1 ? cell.get(1).trim() : "";
            c.rx = num(cell.size() > 2 ? cell.get(2) : "", 0);
            c.tx = num(cell.size() > 3 ? cell.get(3) : "", c.rx);
            if (c.tx <= 0) c.tx = c.rx;
            c.mode = cell.size() > 4 && cell.get(4).toUpperCase().contains("AM") ? 1 : 0;
            c.bandwidth = cell.size() > 5 && cell.get(5).contains("窄") ? 0 : 1;
            c.power = 3;
            if (cell.size() > 6) {
                String pw = cell.get(6).trim();
                for (int i = 0; i < Codeplug.POWER.length; i++) if (Codeplug.POWER[i].equals(pw)) c.power = i;
            }
            c.rxTone = 0; c.rxToneIdx = -1;
            c.txTone = 0; c.txToneIdx = -1;
            if (cell.size() > 7) parseTone(c, cell.get(7), true);
            if (cell.size() > 8) parseTone(c, cell.get(8), false);
            c.step = 4;
            if (cell.size() > 9) {
                double khz = num(cell.get(9), 12.5);
                int best = 4;
                double bd = Double.MAX_VALUE;
                for (int i = 0; i < Codeplug.STEP.length; i++) {
                    double d = Math.abs(Codeplug.STEP[i] - khz);
                    if (d < bd) { bd = d; best = i; }
                }
                c.step = best;
            }
            if (cell.size() > 10) c.scramb = (int) num(cell.get(10), 0);
            if (cell.size() > 11) {
                String sc = cell.get(11).trim();
                c.scanI = sc.equalsIgnoreCase("I") || sc.contains("1");
                c.scanII = sc.equalsIgnoreCase("II") || sc.contains("2");
            }
            Data.channels.set(idx, c);
            Data.channelsLoaded = true;
            count++;
        }
        if (count == 0) throw new Exception("没解析到有效行（" + csvInfo + "）。第一行可以是表头，从第二行起每行一条，第 1 列是信道序号。");
        return count;
    }

    /** 从 SAF Uri 里问出文件名（取不到就返回 null）。 */
    private String UriName(android.net.Uri uri) {
        String[] proj = {android.provider.OpenableColumns.DISPLAY_NAME};
        android.database.Cursor cur = null;
        try {
            cur = app.getContentResolver().query(uri, proj, null, null, null);
            if (cur != null && cur.moveToFirst()) return cur.getString(0);
        } catch (Exception e) {
        } finally {
            if (cur != null) cur.close();
        }
        String seg = uri.getLastPathSegment();
        if (seg != null && seg.contains(".")) {
            int p = seg.lastIndexOf(':');
            if (p >= 0) seg = seg.substring(p + 1);
            return seg;
        }
        return null;
    }

    private void parseTone(Codeplug.Ch c, String s, boolean rx) {
        String t = s.trim().toUpperCase();
        if (t.isEmpty() || t.equals("无") || t.equals("NONE")) return;
        int type = 0;
        if (t.startsWith("D")) type = 2;
        else if (t.startsWith("R") || t.startsWith("I")) type = 3;
        if (type == 0) {
            double f = num(t.replaceAll("[^0-9.]", ""), 0);
            if (f <= 0) return;
            int best = -1;
            double bd = Double.MAX_VALUE;
            for (int i = 0; i < Codeplug.CTCSS.length; i++) {
                double d = Math.abs(Codeplug.CTCSS[i] - f);
                if (d < bd) { bd = d; best = i; }
            }
            if (best < 0) return;
            if (rx) { c.rxTone = 1; c.rxToneIdx = best; } else { c.txTone = 1; c.txToneIdx = best; }
            return;
        }
        int val = (int) num(t.replaceAll("[^0-9]", ""), 0);
        for (int i = 0; i < Codeplug.DCS.length; i++) {
            if (Codeplug.DCS[i] == val) {
                if (rx) { c.rxTone = type; c.rxToneIdx = i; } else { c.txTone = type; c.txToneIdx = i; }
                return;
            }
        }
    }

    private static String toneText(int type, int idx) {
        if (idx < 0) return "";
        if (type == 1) return idx < Codeplug.CTCSS.length ? String.valueOf(Codeplug.CTCSS[idx]) : "";
        if (type == 2) return idx < Codeplug.DCS.length ? "D" + String.format(java.util.Locale.US, "%03d", Codeplug.DCS[idx]) : "";
        if (type == 3) return idx < Codeplug.DCS.length ? "R" + String.format(java.util.Locale.US, "%03d", Codeplug.DCS[idx]) : "";
        return "";
    }

    private static double num(String s, double def) {
        try {
            return Double.parseDouble(String.valueOf(s).replaceAll("[^0-9.\\-]", ""));
        } catch (Exception e) {
            return def;
        }
    }

    private static String fmt(double v) {
        return String.format(java.util.Locale.US, "%.5f", v);
    }

    private static String q(String s) {
        String t = s == null ? "" : s;
        if (t.indexOf(',') >= 0 || t.indexOf('"') >= 0 || t.indexOf('\n') >= 0) {
            return "\"" + t.replace("\"", "\"\"") + "\"";
        }
        return t;
    }

    private static List<String> splitCsv(String line) {
        List<String> out = new ArrayList<String>();
        StringBuilder cur = new StringBuilder();
        boolean q = false;
        for (int i = 0; i < line.length(); i++) {
            char ch = line.charAt(i);
            if (q) {
                if (ch == '"') {
                    if (i + 1 < line.length() && line.charAt(i + 1) == '"') { cur.append('"'); i++; }
                    else q = false;
                } else cur.append(ch);
            } else if (ch == '"') {
                q = true;
            } else if (ch == ',') {
                out.add(cur.toString());
                cur.setLength(0);
            } else cur.append(ch);
        }
        out.add(cur.toString());
        return out;
    }
}
