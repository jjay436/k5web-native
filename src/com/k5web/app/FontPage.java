package com.k5web.app;

import android.view.View;
import android.widget.LinearLayout;
import android.widget.TextView;

/** 字库刷写：中文字库（简/繁）、拼音字库、SSB 补丁。 */
public class FontPage extends Page {
    private TextView info;
    private TextView status;
    private String lang = "gb";

    public FontPage(Main app) {
        super(app);
    }

    @Override
    public String title() {
        return "字库刷写";
    }

    @Override
    protected View build() {
        LinearLayout body = Ui.pageBody(app);

        LinearLayout cur = Ui.card(app);
        cur.addView(Ui.text(app, "当前电台字库", 14, Theme.TEXT, true));
        info = Ui.text(app, describe(), 12.5f, Theme.SUB, false);
        info.setPadding(0, Theme.dp(app, 6), 0, 0);
        cur.addView(info);
        body.addView(cur, Ui.cardLp(app, 0));

        LinearLayout c1 = Ui.card(app);
        c1.addView(Ui.text(app, "中文字库", 15, Theme.TEXT, true));
        TextView d1 = Ui.text(app, "简中与繁中用同一块区域，按当前固件的字库格式自动选包。", 12.5f, Theme.SUB, false);
        d1.setPadding(0, Theme.dp(app, 4), 0, 0);
        c1.addView(d1);

        LinearLayout chips = Ui.row(app);
        LinearLayout.LayoutParams clp = new LinearLayout.LayoutParams(-1, -2);
        clp.topMargin = Theme.dp(app, 10);
        final TextView gb = Ui.primaryChip(app, "简体中文");
        final TextView big = Ui.chip(app, "繁体中文", Theme.TEXT, Theme.INPUT);
        gb.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                lang = "gb";
                gb.setBackground(Theme.round(app, Theme.PRIMARY, 18));
                gb.setTextColor(0xFFFFFFFF);
                big.setBackground(Theme.round(app, Theme.INPUT, 18));
                big.setTextColor(Theme.TEXT);
            }
        });
        big.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                lang = "big";
                big.setBackground(Theme.round(app, Theme.PRIMARY, 18));
                big.setTextColor(0xFFFFFFFF);
                gb.setBackground(Theme.round(app, Theme.INPUT, 18));
                gb.setTextColor(Theme.TEXT);
            }
        });
        chips.addView(gb, new LinearLayout.LayoutParams(0, Theme.dp(app, 34), 1f));
        LinearLayout.LayoutParams blp = new LinearLayout.LayoutParams(0, Theme.dp(app, 34), 1f);
        blp.leftMargin = Theme.dp(app, 8);
        chips.addView(big, blp);
        c1.addView(chips);

        TextView w1 = Ui.button(app, "写入中文字库", true);
        LinearLayout.LayoutParams w1lp = new LinearLayout.LayoutParams(-1, Theme.dp(app, 44));
        w1lp.topMargin = Theme.dp(app, 12);
        c1.addView(w1, w1lp);
        w1.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) { doWrite("zh"); }
        });
        body.addView(c1, Ui.cardLp(app, 12));

        LinearLayout c2 = Ui.card(app);
        c2.addView(Ui.text(app, "拼音字库", 15, Theme.TEXT, true));
        c2.addView(withTop(Ui.text(app, "写 0x20000 区。带「新拼音」的固件自动用加大版字库。", 12.5f, Theme.SUB, false), 4));
        TextView w2 = Ui.button(app, "写入拼音字库", false);
        LinearLayout.LayoutParams w2lp = new LinearLayout.LayoutParams(-1, Theme.dp(app, 44));
        w2lp.topMargin = Theme.dp(app, 12);
        c2.addView(w2, w2lp);
        w2.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) { doWrite("pinyin"); }
        });
        body.addView(c2, Ui.cardLp(app, 12));

        LinearLayout c3 = Ui.card(app);
        c3.addView(Ui.text(app, "SSB 补丁", 15, Theme.TEXT, true));
        c3.addView(withTop(Ui.text(app, "写 0x3C228 区，只支持 4Mbit / 8Mbit 的机器。", 12.5f, Theme.SUB, false), 4));
        TextView w3 = Ui.button(app, "写入 SSB 补丁", false);
        LinearLayout.LayoutParams w3lp = new LinearLayout.LayoutParams(-1, Theme.dp(app, 44));
        w3lp.topMargin = Theme.dp(app, 12);
        c3.addView(w3, w3lp);
        w3.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) { doWrite("ssb"); }
        });
        body.addView(c3, Ui.cardLp(app, 12));

        status = Ui.text(app, "", 12, Theme.SUB, false);
        status.setVisibility(View.GONE);
        body.addView(status, Ui.cardLp(app, 12));

        return Ui.scroll(app, body);
    }

    private View withTop(View v, int top) {
        v.setPadding(0, Theme.dp(app, top), 0, 0);
        return v;
    }

    private String describe() {
        if (!app.connected || app.cfg == null) return "还没连电台，连上后可写。";
        String s = app.cfg.charset.equals("gb2312") ? "GBK 中文" : (app.cfg.charset.equals("losehu") ? "LoseHu 自定义字库" : "英文原版");
        return app.version + " · " + s + (app.cfg.newpinyin ? " · 新拼音" : "");
    }

    @Override
    public void onShow() {
        if (info != null) info.setText(describe());
    }

    private void log(String s) {
        status.setVisibility(View.VISIBLE);
        status.setText(s);
    }

    private void doWrite(final String kind) {
        if (!app.connected || app.cfg == null) {
            Ui.alert(app, "先连电台", "点首页的连接，读到手台版本再回来刷字库。");
            return;
        }
        if (app.cfg.uart.equals("official")) {
            Ui.alert(app, "这个版本不支持", "原厂固件没有留出字库写入区，刷不了中文字库。");
            return;
        }
        String asset;
        final int address;
        final boolean shared;
        if (kind.equals("ssb")) {
            asset = "ssb.bin";
            address = 0x3C228;
            shared = false;
        } else if (kind.equals("pinyin")) {
            asset = app.cfg.newpinyin ? "pinyin_plus.bin" : "pinyin.bin";
            address = 0x20000;
            shared = false;
        } else {
            if (app.cfg.charset.equals("losehu")) {
                asset = "old_font.bin";
                address = 0x02000;
            } else if (app.cfg.charset.equals("gb2312")) {
                asset = lang.equals("gb") ? "new_font_k.bin" : "new_font_k_f.bin";
                address = 0x02480;
            } else {
                Ui.alert(app, "这个版本不支持", "当前固件既不是 GBK 也不是 LoseHu 字库，刷不了中文字库。");
                return;
            }
            shared = false;
        }
        final String fAsset = asset;
        final String tip = kind.equals("ssb") ? "SSB 补丁要占 0x3C228 起步的一段空间，只适合 4Mbit 以上的机器。"
                : "刷字库会覆盖当前字库区，刷完电台会自己重启。";
        Ui.confirm(app, "写入字库", tip + "\n\n包：" + fAsset + " → 0x" + Integer.toHexString(address).toUpperCase(), "开始写入", new Ui.OnConfirm() {
            @Override
            public void run() {
                app.connect(new Runnable() {
                    @Override
                    public void run() {
                        app.runTask("写入字库", new Main.Task() {
                            @Override
                            public void run(Main.Progress p) throws Exception {
                                final byte[] data = readAsset(fAsset);
                                if (data == null || data.length == 0) throw new Exception("字库文件读不出来：请重新安装 App。");
                                p.on(2, "准备");
                                app.proto.eepromInit();
                                app.proto.protocol = app.cfg.uart;
                                if (kind.equals("ssb")) {
                                    if (Data.eepromSize == 0) Data.eepromSize = app.probeSize(p);
                                    if (Data.eepromSize < 0x40000) throw new Exception("只支持 2Mbit 以上的 EEPROM 写入。");
                                }
                                if (shared) {
                                    for (int i = address; i < address + data.length; i += 0x40) {
                                        int n = Math.min(0x40, address + data.length - i);
                                        byte[] d = new byte[n];
                                        System.arraycopy(data, i - address, d, 0, n);
                                        app.proto.sharedWrite(i, d, n);
                                        p.on((i - address) * 100 / data.length, "写入 0x" + Integer.toHexString(i).toUpperCase());
                                    }
                                } else {
                                    for (int i = address; i < address + data.length; i += 0x40) {
                                        int n = Math.min(0x40, address + data.length - i);
                                        byte[] d = new byte[n];
                                        System.arraycopy(data, i - address, d, 0, n);
                                        app.proto.eepromWrite(i, d, n);
                                        p.on((i - address) * 100 / data.length, "写入 0x" + Integer.toHexString(i).toUpperCase());
                                    }
                                }
                                p.on(99, "重启电台");
                                app.proto.reboot();
                                app.disconnect();
                            }
                        }, new Runnable() {
                            @Override
                            public void run() {
                                log("写入完成，电台会自己重启，重启后回首页重新连接。");
                                Ui.alert(app, "写入完成", "字库已写入，电台会自己重启。重启完记得回首页重新连接。");
                            }
                        });
                    }
                });
            }
        });
    }

    private byte[] readAsset(String name) {
        try {
            java.io.InputStream in = app.getAssets().open(name);
            byte[] b = FileFw.readAll(in);
            in.close();
            return b;
        } catch (Exception e) {
            return null;
        }
    }
}
