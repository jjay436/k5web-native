package com.k5web.app;

import android.content.Intent;
import android.graphics.Bitmap;
import android.graphics.BitmapFactory;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.Paint;
import android.net.Uri;
import android.view.View;
import android.widget.LinearLayout;
import android.widget.SeekBar;
import android.widget.TextView;

import java.io.InputStream;

/** 开机画面：128×64 单色图，自己涂、选图、调阈值，然后写进电台。 */
public class ImagePage extends Page {
    private static final int REQ_PICK = 2711;

    private boolean[][] matrix;      // true = 黑
    private int[] cache;             // 原图 128x64 ARGB
    private int threshold = 128;

    private PreviewView preview;
    private TextView tip;
    private TextView thrLabel;

    public ImagePage(Main app) {
        super(app);
    }

    @Override
    public String title() {
        return "开机画面";
    }

    @Override
    protected View build() {
        LinearLayout body = Ui.pageBody(app);

        LinearLayout c1 = Ui.card(app);
        c1.addView(Ui.text(app, "预览", 15, Theme.TEXT, true));
        TextView d = Ui.text(app, "1 像素 = 电台 1 个点，点一下预览可以翻转该点。", 12.5f, Theme.SUB, false);
        d.setPadding(0, Theme.dp(app, 4), 0, 0);
        c1.addView(d);

        preview = new PreviewView();
        LinearLayout.LayoutParams plp = new LinearLayout.LayoutParams(-1, -2);
        plp.topMargin = Theme.dp(app, 12);
        c1.addView(preview, plp);

        LinearLayout tools = Ui.row(app);
        LinearLayout.LayoutParams tlp = new LinearLayout.LayoutParams(-1, -2);
        tlp.topMargin = Theme.dp(app, 12);
        tools.setLayoutParams(tlp);
        TextView pick = Ui.chip(app, "选图", Theme.PRIMARY, Theme.SOFT);
        TextView neg = Ui.chip(app, "反色", Theme.TEXT, Theme.INPUT);
        TextView blank = Ui.chip(app, "清空", Theme.TEXT, Theme.INPUT);
        pick.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) { pickImage(); }
        });
        neg.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                if (matrix == null) return;
                for (int y = 0; y < 64; y++) for (int x = 0; x < 128; x++) matrix[y][x] = !matrix[y][x];
                preview.invalidate();
            }
        });
        blank.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                matrix = new boolean[64][128];
                preview.invalidate();
            }
        });
        tools.addView(pick, new LinearLayout.LayoutParams(0, Theme.dp(app, 36), 1f));
        LinearLayout.LayoutParams glp = new LinearLayout.LayoutParams(0, Theme.dp(app, 36), 1f);
        glp.leftMargin = Theme.dp(app, 8);
        tools.addView(neg, glp);
        LinearLayout.LayoutParams glp2 = new LinearLayout.LayoutParams(0, Theme.dp(app, 36), 1f);
        glp2.leftMargin = Theme.dp(app, 8);
        tools.addView(blank, glp2);
        c1.addView(tools);

        LinearLayout readRow = Ui.row(app);
        LinearLayout.LayoutParams rrlp = new LinearLayout.LayoutParams(-1, -2);
        rrlp.topMargin = Theme.dp(app, 8);
        readRow.setLayoutParams(rrlp);
        TextView rd = Ui.chip(app, "从电台读取现有开机图", Theme.PRIMARY, Theme.SOFT);
        rd.setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) { readFromRadio(); }
        });
        readRow.addView(rd, new LinearLayout.LayoutParams(-1, Theme.dp(app, 36)));
        c1.addView(readRow);

        LinearLayout share = Ui.row(app);
        LinearLayout.LayoutParams shlp = new LinearLayout.LayoutParams(-1, -2);
        shlp.topMargin = Theme.dp(app, 8);
        share.setLayoutParams(shlp);
        TextView mk = Ui.chip(app, "生成分享码", Theme.PRIMARY, Theme.SOFT);
        TextView im = Ui.chip(app, "导入分享码", Theme.TEXT, Theme.INPUT);
        LinearLayout.LayoutParams shA = new LinearLayout.LayoutParams(0, Theme.dp(app, 36), 1f);
        shA.rightMargin = Theme.dp(app, 4);
        mk.setLayoutParams(shA);
        LinearLayout.LayoutParams shB = new LinearLayout.LayoutParams(0, Theme.dp(app, 36), 1f);
        shB.leftMargin = Theme.dp(app, 4);
        im.setLayoutParams(shB);
        mk.setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) { makeCode(); }
        });
        im.setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) { askCode(); }
        });
        share.addView(mk);
        share.addView(im);
        c1.addView(share);
        body.addView(c1, Ui.cardLp(app, 0));

        LinearLayout c2 = Ui.card(app);
        c2.addView(Ui.text(app, "黑白阈值", 15, Theme.TEXT, true));
        thrLabel = Ui.text(app, "当前 128", 12.5f, Theme.SUB, false);
        thrLabel.setPadding(0, Theme.dp(app, 4), 0, 0);
        c2.addView(thrLabel);
        SeekBar bar = new SeekBar(app);
        bar.setMax(255);
        bar.setProgress(threshold);
        LinearLayout.LayoutParams blp = new LinearLayout.LayoutParams(-1, -2);
        blp.topMargin = Theme.dp(app, 8);
        c2.addView(bar, blp);
        if (android.os.Build.VERSION.SDK_INT >= 21) {
            bar.setProgressTintList(android.content.res.ColorStateList.valueOf(Theme.PRIMARY));
            bar.setThumbTintList(android.content.res.ColorStateList.valueOf(Theme.PRIMARY));
            bar.setProgressBackgroundTintList(android.content.res.ColorStateList.valueOf(Theme.LINE));
        }
        bar.setOnSeekBarChangeListener(new SeekBar.OnSeekBarChangeListener() {
            @Override
            public void onProgressChanged(SeekBar sb, int v, boolean fromUser) {
                threshold = Math.max(1, v);
                thrLabel.setText("当前 " + threshold);
                if (cache != null) rebuildFromCache();
            }
            @Override public void onStartTrackingTouch(SeekBar sb) { }
            @Override public void onStopTrackingTouch(SeekBar sb) { }
        });
        body.addView(c2, Ui.cardLp(app, 12));

        LinearLayout c3 = Ui.card(app);
        TextView w = Ui.button(app, "写入开机画面", true);
        c3.addView(w, new LinearLayout.LayoutParams(-1, Theme.dp(app, 44)));
        tip = Ui.text(app, positionTip(), 12, Theme.SUB, false);
        tip.setPadding(0, Theme.dp(app, 8), 0, 0);
        c3.addView(tip);
        w.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) { doWrite(); }
        });
        body.addView(c3, Ui.cardLp(app, 12));

        matrix = new boolean[64][128];
        return Ui.scroll(app, body);
    }

    @Override
    public void onShow() {
        if (tip != null) tip.setText(positionTip());
    }

    private String positionTip() {
        if (!app.connected || app.cfg == null) return "还没连电台。";
        if (app.cfg.uart.equals("official")) {
            return app.cfg.charset.equals("gb2312") ? "原厂中文版：写 0x3000。" : "原厂英文版不支持写开机图。";
        }
        if (!app.cfg.charset.equals("losehu") && !app.cfg.charset.equals("gb2312")) return "这个版本不支持写开机图。";
        if (app.cfg.charset.equals("gb2312")) {
            boolean uve = app.version != null && app.version.toUpperCase().startsWith("UVE");
            return uve ? "GBK 版：写共享区 0x0080。" : "GBK 版：写 0x2080。";
        }
        return "LoseHu 版：写 0x1E350。";
    }

    private void pickImage() {
        Intent i = new Intent(Intent.ACTION_GET_CONTENT);
        i.setType("image/*");
        app.startActivityForResult(i, REQ_PICK);
    }

    /** 工坊「使用」进来的：直接把 128x64 位图塞进预览。 */
    public void loadBitmap(Bitmap src) {
        if (src == null) return;
        Bitmap small = Bitmap.createScaledBitmap(src, 128, 64, true);
        cache = new int[128 * 64];
        small.getPixels(cache, 0, 128, 0, 0, 128, 64);
        rebuildFromCache();
    }

    /** 由 Main.onActivityResult 回调。 */
    public void onPickedFile(Uri uri) {
        try {
            InputStream in = app.getContentResolver().openInputStream(uri);
            Bitmap src = BitmapFactory.decodeStream(in);
            if (in != null) in.close();
            if (src == null) {
                Ui.alert(app, "读不出这张图", "换一张 JPG/PNG 再试。");
                return;
            }
            Bitmap small = Bitmap.createScaledBitmap(src, 128, 64, true);
            cache = new int[128 * 64];
            small.getPixels(cache, 0, 128, 0, 0, 128, 64);
            rebuildFromCache();
        } catch (Exception e) {
            Ui.alert(app, "读图失败", String.valueOf(e.getMessage()));
        }
    }

    private void rebuildFromCache() {
        matrix = new boolean[64][128];
        for (int y = 0; y < 64; y++) {
            for (int x = 0; x < 128; x++) {
                int p = cache[y * 128 + x];
                int sum = Color.red(p) + Color.green(p) + Color.blue(p);
                matrix[y][x] = sum <= threshold * 3;
            }
        }
        preview.invalidate();
    }

    /** 读出电台里现有那张 1024B 开机图，解码成 128×64 显示在预览里。 */
    private void readFromRadio() {
        if (!app.connected || app.cfg == null) {
            Ui.alert(app, "先连电台", "点首页的连接，读到手台版本再回来。");
            return;
        }
        final boolean official = app.cfg.uart.equals("official");
        final boolean gb = app.cfg.charset.equals("gb2312");
        if (official && !gb) {
            Ui.alert(app, "这个版本没有", "原厂英文固件没有开机图区。");
            return;
        }
        if (!official && !gb && !app.cfg.charset.equals("losehu")) {
            Ui.alert(app, "这个版本不支持", "当前固件没有开机图区。");
            return;
        }
        app.connect(new Runnable() {
            @Override public void run() {
                app.runTask("读开机画面", new Main.Task() {
                    @Override public void run(Main.Progress p) throws Exception {
                        final boolean uveGb = gb && app.version != null && app.version.toUpperCase().startsWith("UVE");
                        final boolean shared = uveGb;
                        final int pos = official ? 0x3008 : (gb ? (uveGb ? 0x0080 : 0x2080) : 0x1E350);
                        p.on(5, "初始化");
                        app.proto.eepromInit();
                        app.proto.protocol = app.cfg.uart;
                        byte[] raw = new byte[1024];
                        for (int i = 0; i < 1024; i += 0x40) {
                            byte[] d = shared ? app.proto.sharedRead(pos + i, 0x40) : app.proto.eepromRead(pos + i, 0x40);
                            System.arraycopy(d, 0, raw, i, Math.min(0x40, d.length));
                            p.on(8 + i * 90 / 1024, "读 0x" + Integer.toHexString(pos + i).toUpperCase());
                        }
                        boolean anyInk = false;
                        for (int i = 0; i < 1024 && !anyInk; i++) if (raw[i] != 0 && raw[i] != (byte) 0xFF) anyInk = true;
                        cache = Share.unpackImage(raw);
                        final boolean blank = !anyInk;
                        final int where = pos;
                        app.runOnUiThread(new Runnable() {
                            @Override public void run() {
                                rebuildFromCache();
                                if (tip != null) tip.setText("已从电台读出开机图（0x" + Integer.toHexString(where).toUpperCase() + "）。改完再点写入才会覆盖。");
                                Ui.toast(app, blank ? "读到了，但这一区像空白图" : "已读出电台开机图");
                            }
                        });
                        p.on(100, "完成");
                    }
                }, null, new Main.TaskFail() {
                    @Override public void run(String msg) { Ui.alert(app, "读取失败", msg); }
                });
            }
        });
    }

    private void doWrite() {
        if (!app.connected || app.cfg == null) {
            Ui.alert(app, "先连电台", "点首页的连接，读到手台版本再回来写开机图。");
            return;
        }
        final boolean official = app.cfg.uart.equals("official");
        final boolean gb = app.cfg.charset.equals("gb2312");
        if (official && !gb) {
            Ui.alert(app, "这个版本不支持", "原厂英文固件没有开机图区。");
            return;
        }
        if (!official && !gb && !app.cfg.charset.equals("losehu")) {
            Ui.alert(app, "这个版本不支持", "当前固件不支持写开机图。");
            return;
        }
        final boolean uveGb = gb && app.version != null && app.version.toUpperCase().startsWith("UVE");
        final int pos = official ? 0x3000 : (gb ? (uveGb ? 0x0080 : 0x2080) : 0x1E350);
        Ui.confirm(app, "写入开机画面",
                "会覆盖电台里的开机图（" + (official ? "0x3000" : (uveGb ? "共享区 0x0080" : "0x" + Integer.toHexString(pos).toUpperCase())) + "），刷完电台自己重启。",
                "开始写入", new Ui.OnConfirm() {
                    @Override
                    public void run() {
                        app.connect(new Runnable() {
                            @Override
                            public void run() {
                                app.runTask("写开机画面", new Main.Task() {
                                    @Override
                                    public void run(Main.Progress p) throws Exception {
                                        byte[] raw = pack();
                                        app.proto.eepromInit();
                                        app.proto.protocol = app.cfg.uart;
                                        if (official) {
                                            byte[] withHeader = new byte[raw.length + 8];
                                            byte[] h = {(byte) 0x5A, (byte) 0x5A, (byte) 0xBC, (byte) 0x9A, 0x00, 0x04, (byte) 0xFF, (byte) 0xFF};
                                            System.arraycopy(h, 0, withHeader, 0, 8);
                                            System.arraycopy(raw, 0, withHeader, 8, raw.length);
                                            writeBlock(0x3000, withHeader, false, p);
                                            p.on(99, "重启电台");
                                            app.proto.reboot();
                                            app.disconnect();
                                        } else {
                                            writeBlock(pos, raw, uveGb, p);
                                            p.on(99, "重启电台");
                                            app.proto.reboot();
                                        }
                                    }
                                }, new Runnable() {
                                    @Override
                                    public void run() {
                                        Ui.alert(app, "写入完成", "开机画面已写入，电台会自己重启。" + (official ? "原厂版重启后需要重新连接。" : ""));
                                    }
                                });
                            }
                        });
                    }
                });
    }

    private void writeBlock(int pos, byte[] data, boolean shared, Main.Progress p) throws java.io.IOException {
        for (int i = pos; i < pos + data.length; i += 0x40) {
            int n = Math.min(0x40, pos + data.length - i);
            byte[] d = new byte[n];
            System.arraycopy(data, i - pos, d, 0, n);
            if (shared) app.proto.sharedWrite(i, d, n);
            else app.proto.eepromWrite(i, d, n);
            p.on((i - pos) * 100 / data.length, "写入 0x" + Integer.toHexString(i).toUpperCase());
        }
    }

    /** 128×64 位图 → 1024 字节，每字节是竖直 8 个点。 */
    private byte[] pack() {
        byte[] out = new byte[1024];
        int k = 0;
        for (int y = 0; y < 64; y += 8) {
            for (int x = 0; x < 128; x++) {
                int b = 0;
                for (int i = 0; i < 8; i++) {
                    if (matrix[y + i][x]) b |= 1 << i;
                }
                out[k++] = (byte) b;
            }
        }
        return out;
    }

    /** 预览：128×64 放大绘制，可点翻转。 */
    private class PreviewView extends View {
        private final Paint ink = new Paint();
        private final Paint grid = new Paint();
        private final Paint border = new Paint();
        private final Paint bg = new Paint();

        PreviewView() {
            super(app);
            bg.setColor(0xFFFFFFFF);
            ink.setColor(0xFF1D2129);
            grid.setColor(0xFFF2F3F5);
            border.setColor(Theme.LINE);
            border.setStyle(Paint.Style.STROKE);
            border.setStrokeWidth(Theme.dp(app, 1));
        }

        @Override
        protected void onMeasure(int wSpec, int hSpec) {
            int w = MeasureSpec.getSize(wSpec);
            if (w == 0) w = Theme.dp(app, 300);
            setMeasuredDimension(w, Math.round(w * 64f / 128f));
        }

        @Override
        protected void onDraw(Canvas canvas) {
            int w = getWidth(), h = getHeight();
            float cw = w / 128f, ch = h / 64f;
            canvas.drawRect(0, 0, w, h, bg);
            for (int gx = 0; gx < 128; gx += 8) canvas.drawRect(gx * cw, 0, gx * cw + cw, h, grid);
            for (int gy = 0; gy < 64; gy += 8) canvas.drawRect(0, gy * ch, w, gy * ch + ch, grid);
            if (matrix == null) {
                canvas.drawRoundRect(new android.graphics.RectF(0, 0, w, h), Theme.dp(app, 8), Theme.dp(app, 8), border);
                return;
            }
            for (int y = 0; y < 64; y++) {
                for (int x = 0; x < 128; x++) {
                    if (matrix[y][x]) canvas.drawRect(x * cw, y * ch, (x + 1) * cw, (y + 1) * ch, ink);
                }
            }
        }

        @Override
        public boolean onTouchEvent(android.view.MotionEvent e) {
            if (e.getAction() == android.view.MotionEvent.ACTION_DOWN && matrix != null) {
                int x = (int) (e.getX() / (getWidth() / 128f));
                int y = (int) (e.getY() / (getHeight() / 64f));
                if (x >= 0 && x < 128 && y >= 0 && y < 64) {
                    matrix[y][x] = !matrix[y][x];
                    invalidate();
                }
                return true;
            }
            return true;
        }
    }

    // ---------- 开机图分享码（和 k5web 网站互通） ----------

    private void makeCode() {
        if (cache == null) {
            Ui.alert(app, "还没有图", "先「选图」或自己涂一张 128×64 的图。");
            return;
        }
        final byte[] bits = Share.packImage(cache, 128, 64);
        final String[] code = new String[1];
        app.runTask("生成分享码", new Main.Task() {
            @Override public void run(Main.Progress p) throws Exception {
                p.on(30, "打包");
                String payload = Share.encodeImage(bits);
                p.on(60, "发给服务器");
                code[0] = Share.publish(payload);
                p.on(100, "完成");
            }
        }, new Runnable() {
            @Override public void run() { showCode(code[0]); }
        }, new Main.TaskFail() {
            @Override public void run(String msg) { Ui.alert(app, "生成失败", msg); }
        });
    }

    private void showCode(final String code) {
        LinearLayout box = Ui.column(app);
        int pad = Theme.dp(app, 20);
        box.setPadding(pad, Theme.dp(app, 10), pad, 0);
        TextView big = Ui.text(app, code, 26, Theme.PRIMARY, true);
        big.setGravity(android.view.Gravity.CENTER);
        box.addView(big, new LinearLayout.LayoutParams(-1, -2));
        TextView tip = Ui.text(app, "在 k5web 网站的开机画面页输入这串数字就能拿到这张图。", 12.5f, Theme.SUB, false);
        tip.setGravity(android.view.Gravity.CENTER);
        tip.setPadding(0, Theme.dp(app, 10), 0, 0);
        box.addView(tip);
        new android.app.AlertDialog.Builder(app)
                .setTitle("开机图分享码")
                .setView(box)
                .setPositiveButton("复制", new android.content.DialogInterface.OnClickListener() {
                    @Override public void onClick(android.content.DialogInterface d, int w) {
                        try {
                            android.content.ClipboardManager cm = (android.content.ClipboardManager)
                                    app.getSystemService(android.content.Context.CLIPBOARD_SERVICE);
                            cm.setPrimaryClip(android.content.ClipData.newPlainText("分享码", code));
                            Ui.toast(app, "已复制");
                        } catch (Exception e) { }
                    }
                })
                .setNegativeButton("关闭", null)
                .show();
    }

    private void askCode() {
        final android.widget.EditText in = Ui.number(app, "6-20 位数字分享码");
        LinearLayout box = Ui.column(app);
        int pad = Theme.dp(app, 16);
        box.setPadding(pad, Theme.dp(app, 8), pad, 0);
        box.addView(in, new LinearLayout.LayoutParams(-1, -2));
        TextView tip = Ui.text(app, "导入会把这张图铺到当前画布，点「写入开机画面」才进电台。", 12.5f, Theme.SUB, false);
        tip.setPadding(0, Theme.dp(app, 8), 0, 0);
        box.addView(tip);
        new android.app.AlertDialog.Builder(app)
                .setTitle("导入开机图")
                .setView(box)
                .setNegativeButton("取消", null)
                .setPositiveButton("导入", new android.content.DialogInterface.OnClickListener() {
                    @Override public void onClick(android.content.DialogInterface d, int w) {
                        String s = in.getText().toString().replaceAll("[^0-9]", "");
                        if (s.length() < 6) { Ui.toast(app, "分享码是 6-20 位数字"); return; }
                        pull(s);
                    }
                }).show();
    }

    private void pull(final String code) {
        final byte[][] box = new byte[1][];
        app.runTask("导入开机图", new Main.Task() {
            @Override public void run(Main.Progress p) throws Exception {
                p.on(30, "取回数据");
                String payload = Share.fetch(Long.parseLong(code));
                p.on(70, "还原图片");
                box[0] = Share.decodeImage(payload);
                p.on(100, "完成");
            }
        }, new Runnable() {
            @Override public void run() {
                cache = Share.unpackImage(box[0]);
                rebuildFromCache();
                Ui.toast(app, "已导入，确认后点「写入开机画面」");
            }
        }, new Main.TaskFail() {
            @Override public void run(String msg) { Ui.alert(app, "导入失败", msg); }
        });
    }
}
