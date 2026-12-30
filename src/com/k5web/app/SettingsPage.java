package com.k5web.app;

import android.view.View;
import android.widget.EditText;
import android.widget.LinearLayout;
import android.widget.TextView;

/** 设置管理：开机画面两行、DTMF 本机 ID 与上线/下线码、本地 MDC 音频。 */
public class SettingsPage extends Page {
    private EditText line1, line2, idIn, upIn, downIn;
    private TextView mdcBtn;
    private Codeplug.Settings st = Data.settings;

    public SettingsPage(Main app) {
        super(app);
    }

    @Override
    public String title() {
        return "设置管理";
    }

    @Override
    protected View build() {
        LinearLayout body = Ui.pageBody(app);

        LinearLayout head = Ui.card(app);
        TextView tip = Ui.text(app, "开机画面显示两行文字；DTMF 用于本机识别与信令。改完点「写入设置」。", 12.5f, Theme.SUB, false);
        tip.setPadding(0, Theme.dp(app, 5), 0, Theme.dp(app, 10));
        head.addView(tip);
        TextView read = Ui.button(app, "读取电台设置", false);
        head.addView(read, new LinearLayout.LayoutParams(-1, Theme.dp(app, 44)));
        read.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) { doRead(); }
        });
        body.addView(head, Ui.cardLp(app, 0));

        LinearLayout g1 = Ui.card(app);
        g1.addView(Ui.text(app, "开机画面", 14, Theme.TEXT, true));
        line1 = Ui.input(app, "第一行");
        line2 = Ui.input(app, "第二行");
        g1.addView(Ui.field(app, "第一行文字", line1));
        g1.addView(Ui.field(app, "第二行文字", line2));
        body.addView(g1, Ui.cardLp(app, 12));

        LinearLayout g2 = Ui.card(app);
        g2.addView(Ui.text(app, "DTMF", 14, Theme.TEXT, true));
        idIn = Ui.input(app, "本机 ID（最多 8 位）");
        upIn = Ui.input(app, "上线码（最多 16 位）");
        downIn = Ui.input(app, "下线码（最多 16 位）");
        g2.addView(Ui.field(app, "本机 ID", idIn));
        g2.addView(Ui.field(app, "上线码", upIn));
        g2.addView(Ui.field(app, "下线码", downIn));
        body.addView(g2, Ui.cardLp(app, 12));

        LinearLayout g3 = Ui.card(app);
        LinearLayout mdcRow = Ui.row(app);
        LinearLayout.LayoutParams mrp = new LinearLayout.LayoutParams(-1, Theme.dp(app, 44));
        mdcRow.setLayoutParams(mrp);
        TextView l = Ui.text(app, "本地 MDC 音频", 14, Theme.TEXT, false);
        mdcRow.addView(l, new LinearLayout.LayoutParams(0, -1, 1f));
        mdcBtn = Ui.chip(app, "开", Theme.PRIMARY, Theme.SOFT);
        mdcRow.addView(mdcBtn);
        mdcRow.setClickable(true);
        mdcRow.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                st.localMdc = !st.localMdc;
                paint();
            }
        });
        g3.addView(mdcRow);
        TextView mdcTip = Ui.text(app, "仅 LTS 系列固件有这一项；其它固件写入时不会碰这个字节。", 11.5f, Theme.SUB, false);
        g3.addView(mdcTip);
        body.addView(g3, Ui.cardLp(app, 12));

        TextView write = Ui.button(app, "写入设置", true);
        LinearLayout.LayoutParams wlp = new LinearLayout.LayoutParams(-1, Theme.dp(app, 48));
        wlp.topMargin = Theme.dp(app, 16);
        write.setLayoutParams(wlp);
        write.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) { doWrite(); }
        });
        body.addView(write);

        fill();
        paint();
        return Ui.scroll(app, body);
    }

    private void fill() {
        line1.setText(st.line1);
        line2.setText(st.line2);
        idIn.setText(st.dtmfId);
        upIn.setText(st.dtmfUp);
        downIn.setText(st.dtmfDown);
    }

    private void paint() {
        if (mdcBtn == null) return;
        mdcBtn.setText(st.localMdc ? "开" : "关");
        mdcBtn.setTextColor(st.localMdc ? Theme.PRIMARY : Theme.SUB);
        mdcBtn.setBackground(Theme.round(app, st.localMdc ? Theme.SOFT : 0xFFF2F3F5, 9));
    }

    private void collect() {
        st.line1 = line1.getText().toString();
        st.line2 = line2.getText().toString();
        st.dtmfId = idIn.getText().toString();
        st.dtmfUp = upIn.getText().toString();
        st.dtmfDown = downIn.getText().toString();
    }

    private void doRead() {
        app.connect(new Runnable() {
            @Override
            public void run() {
                app.runTask("读取设置", new Main.Task() {
                    @Override
                    public void run(Main.Progress p) throws Exception {
                        app.proto.eepromInit();
                        app.proto.protocol = app.cfg.uart;
                        Codeplug.Settings s = Codeplug.readSettings(app.proto, app.cfg, app.version, p);
                        Data.settings = s;
                        st = s;
                        Data.settingsLoaded = true;
                    }
                }, new Runnable() {
                    @Override
                    public void run() {
                        fill();
                        paint();
                        Ui.toast(app, "设置已读取");
                    }
                });
            }
        });
    }

    private void doWrite() {
        collect();
        Ui.confirm(app, "写入设置", "会覆盖电台里的开机画面与 DTMF 配置，写完电台会重启。", "开始写入", new Ui.OnConfirm() {
            @Override
            public void run() {
                app.connect(new Runnable() {
                    @Override
                    public void run() {
                        app.runTask("写入设置", new Main.Task() {
                            @Override
                            public void run(Main.Progress p) throws Exception {
                                app.proto.eepromInit();
                                app.proto.protocol = app.cfg.uart;
                                Codeplug.writeSettings(app.proto, app.cfg, app.version, st, p);
                            }
                        }, new Runnable() {
                            @Override
                            public void run() {
                                Ui.alert(app, "写入完成", "设置已写入，电台会自己重启。");
                            }
                        });
                    }
                });
            }
        });
    }

    @Override
    public void onShow() {
        if (Data.settingsLoaded && st != Data.settings) {
            st = Data.settings;
            fill();
            paint();
        }
    }
}
