package com.k5web.app;

import android.view.Gravity;
import android.view.View;
import android.widget.FrameLayout;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;

/** 首页：连接状态 + 大按钮 + 四格快捷 + 使用须知。 */
public class HomePage extends Page {
    private TextView statusTitle, statusSub;
    private TextView connectBtn;
    private View dot;

    public HomePage(Main app) {
        super(app);
    }

    @Override
    public String title() {
        return "K5 写频";
    }

    @Override
    protected View build() {
        LinearLayout body = Ui.pageBody(app);

        LinearLayout hero = Ui.card(app);
        LinearLayout st = Ui.row(app);
        LinearLayout dotWrap = new LinearLayout(app);
        dotWrap.setGravity(Gravity.CENTER);
        dot = new View(app);
        LinearLayout.LayoutParams dlp = new LinearLayout.LayoutParams(Theme.dp(app, 8), Theme.dp(app, 8));
        dot.setLayoutParams(dlp);
        dotWrap.addView(dot);
        dotWrap.setPadding(0, 0, Theme.dp(app, 8), 0);
        st.addView(dotWrap);

        LinearLayout textCol = Ui.column(app);
        statusTitle = Ui.text(app, "未连接手台", 16, Theme.TEXT, true);
        textCol.addView(statusTitle);
        statusSub = Ui.text(app, "插上写频线，点下面按钮连接", 12.5f, Theme.SUB, false);
        statusSub.setPadding(0, Theme.dp(app, 3), 0, 0);
        textCol.addView(statusSub);
        st.addView(textCol, new LinearLayout.LayoutParams(0, -2, 1f));
        hero.addView(st);

        connectBtn = Ui.button(app, "连接手台", true);
        LinearLayout.LayoutParams blp = new LinearLayout.LayoutParams(-1, Theme.dp(app, 48));
        blp.topMargin = Theme.dp(app, 14);
        connectBtn.setLayoutParams(blp);
        connectBtn.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                if (app.connected) {
                    Ui.confirm(app, "断开连接", "断开后需要重新连接才能读写电台。", "断开", new Ui.OnConfirm() {
                        @Override
                        public void run() {
                            app.disconnect();
                            sync();
                        }
                    });
                } else {
                    app.connect(new Runnable() {
                        @Override
                        public void run() {
                            sync();
                            Ui.toast(app, "已连接：" + app.version);
                        }
                    });
                }
            }
        });
        hero.addView(connectBtn);
        body.addView(hero, Ui.cardLp(app, 0));

        // 四格快捷
        LinearLayout grid = Ui.row(app);
        grid.setLayoutParams(Ui.cardLp(app, 12));
        grid.addView(quick("信道管理", "读、改、写信道", new int[]{0, 1}, new Runnable() {
            @Override
            public void run() { app.selectTab(1); }
        }), new LinearLayout.LayoutParams(0, Theme.dp(app, 96), 1f));
        LinearLayout gap1 = new LinearLayout(app);
        gap1.setLayoutParams(new LinearLayout.LayoutParams(Theme.dp(app, 10), 1));
        grid.addView(gap1);
        grid.addView(quick("设置管理", "开机画面、DTMF", new int[]{2, 2}, new Runnable() {
            @Override
            public void run() { app.selectTab(2); }
        }), new LinearLayout.LayoutParams(0, Theme.dp(app, 96), 1f));
        body.addView(grid);

        LinearLayout grid2 = Ui.row(app);
        grid2.setLayoutParams(Ui.cardLp(app, 10));
        grid2.addView(quick("备份还原", "整片与分区备份", new int[]{3, 0}, new Runnable() {
            @Override
            public void run() { app.push(new BackupPage(app)); }
        }), new LinearLayout.LayoutParams(0, Theme.dp(app, 96), 1f));
        LinearLayout gap2 = new LinearLayout(app);
        gap2.setLayoutParams(new LinearLayout.LayoutParams(Theme.dp(app, 10), 1));
        grid2.addView(gap2);
        grid2.addView(quick("固件升级", "写入固件 bin", new int[]{3, 3}, new Runnable() {
            @Override
            public void run() { app.push(new FlashPage(app)); }
        }), new LinearLayout.LayoutParams(0, Theme.dp(app, 96), 1f));
        body.addView(grid2);

        // 使用须知
        LinearLayout help = Ui.card(app);
        help.setLayoutParams(Ui.cardLp(app, 14));
        help.addView(Ui.text(app, "使用须知", 15, Theme.TEXT, true));
        String[] tips = {
                "1. 先连手台再读写：写频线插在电台 K 口，电台开机。",
                "2. 读取不会改动电台；写入前请先做一次整片备份。",
                "3. 写码表时不要拔线、不要退出 App，写完电台会自己重启。",
        };
        for (String s : tips) {
            TextView t = Ui.text(app, s, 12.5f, Theme.SUB, false);
            t.setPadding(0, Theme.dp(app, 8), 0, 0);
            help.addView(t);
        }
        body.addView(help);

        ScrollView sv = Ui.scroll(app, body);
        return sv;
    }

    private LinearLayout quick(String title, String sub, int[] icon, final Runnable run) {
        LinearLayout box = Ui.card(app);
        box.setBackground(Theme.pressable(app, Theme.CARD, 0xFFF2F5FF, Theme.CARD, 14));
        box.setGravity(Gravity.CENTER);
        TextView t = Ui.text(app, title, 14.5f, Theme.TEXT, true);
        t.setGravity(Gravity.CENTER);
        box.addView(t);
        TextView s = Ui.text(app, sub, 11.5f, Theme.SUB, false);
        s.setGravity(Gravity.CENTER);
        s.setPadding(0, Theme.dp(app, 4), 0, 0);
        box.addView(s);
        box.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) { run.run(); }
        });
        return box;
    }

    private void sync() {
        boolean on = app.connected;
        statusTitle.setText(on ? "已连接手台" : "未连接手台");
        statusSub.setText(on
                ? app.version + "｜" + app.cfg.name
                : "插上写频线，点下面按钮连接");
        dot.setBackground(Theme.round(app, on ? Theme.OK : 0xFFC9CDD4, 4));
        connectBtn.setText(on ? "断开连接" : "连接手台");
        connectBtn.setBackground(on
                ? Theme.pressable(app, 0xFFF2F3F5, 0xFFE5E6EB, 0xFFF2F3F5, 12)
                : Theme.pressable(app, Theme.PRIMARY, Theme.PRIMARY_PRESS, 0xFFC9D6F5, 12));
        connectBtn.setTextColor(on ? Theme.DANGER : 0xFFFFFFFF);
    }

    @Override
    public void onShow() {
        if (app.connected) {
            statusTitle.setText("已连接手台");
            statusSub.setText(app.version + "｜" + app.cfg.name);
        }
        sync();
    }
}
