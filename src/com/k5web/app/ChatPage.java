package com.k5web.app;

import android.content.Intent;
import android.net.Uri;
import android.view.View;
import android.widget.EditText;
import android.widget.LinearLayout;
import android.widget.TextView;

/**
 * 文本消息（试验）：对应网站 list/chat 那一页。
 * 网站自己标了「开发中/无法正常使用」，底层要专门的短信测试固件，
 * 这里如实说明，不假装能收发。
 */
public class ChatPage extends Page {
    public ChatPage(Main app) {
        super(app);
    }

    @Override
    public String title() {
        return "文本消息（试验）";
    }

    @Override
    protected View build() {
        LinearLayout body = Ui.pageBody(app);

        LinearLayout c0 = Ui.card(app);
        c0.addView(Ui.text(app, "这一页是半成品", 15, Theme.TEXT, true));
        TextView w = Ui.text(app, "原网站自己也标了「开发中、无法正常使用」。它靠电台固件里的短信通道传文本，"
                + "得先刷专门的测试固件（sms_test.bin），普通固件里没有这个指令，收了会超时。", 12.5f, Theme.DANGER, false);
        w.setPadding(0, Theme.dp(app, 6), 0, 0);
        c0.addView(w);
        body.addView(c0, Ui.cardLp(app, 0));

        LinearLayout c1 = Ui.card(app);
        c1.addView(Ui.text(app, "参数", 15, Theme.TEXT, true));
        TextView tip = Ui.text(app, "呼号格式：1-2 位字母 + 1-2 位数字 + 1-3 位字母，比如 BD7MSL。设备号 0-15。",
                12.5f, Theme.SUB, false);
        tip.setPadding(0, Theme.dp(app, 4), 0, 0);
        c1.addView(tip);

        final EditText call = Ui.input(app, "你的呼号");
        call.setText(Data.callsign);
        c1.addView(Ui.field(app, "呼号", call));
        final EditText dev = Ui.number(app, "0-15");
        dev.setText("0");
        c1.addView(Ui.field(app, "设备号", dev));

        TextView go = Ui.button(app, "检查能不能用", true);
        LinearLayout.LayoutParams glp = new LinearLayout.LayoutParams(-1, Theme.dp(app, 46));
        glp.topMargin = Theme.dp(app, 12);
        go.setLayoutParams(glp);
        go.setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) {
                String c = call.getText().toString().trim().toUpperCase();
                if (!c.matches("^[A-Z]{1,2}\\d{1,2}[A-Z]{1,3}$")) {
                    Ui.alert(app, "呼号格式不对", "按 1-2 位字母 + 1-2 位数字 + 1-3 位字母写，比如 BD7MSL。");
                    return;
                }
                String d = dev.getText().toString().trim();
                int dn;
                try { dn = Integer.parseInt(d); } catch (Exception e) { dn = 0; }
                if (dn < 0 || dn > 15) {
                    Ui.alert(app, "设备号超范围", "设备号只能是 0 到 15。");
                    return;
                }
                Data.callsign = c;
                Ui.alert(app, "这个功能现在还用不了",
                        "呼号 " + c + " / 设备号 " + dn + " 记下了，但短信通道要电台里有测试固件。"
                                + "在本机能读写到的普通固件里发指令会直接超时，所以这里先不放开，免得白等。\n\n"
                                + "想试的话：刷 sms_test.bin 之后回网站在「文本消息」页操作。");
            }
        });
        c1.addView(go);

        TextView open = Ui.chip(app, "去网站这一页看看", Theme.PRIMARY, Theme.SOFT);
        LinearLayout.LayoutParams olp = new LinearLayout.LayoutParams(-2, Theme.dp(app, 36));
        olp.topMargin = Theme.dp(app, 10);
        open.setLayoutParams(olp);
        open.setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) {
                try {
                    app.startActivity(new Intent(Intent.ACTION_VIEW, Uri.parse("https://k5.vicicode.com/#/chirp/chat")));
                } catch (Exception e) {
                    Ui.toast(app, "没有可用的浏览器");
                }
            }
        });
        c1.addView(open);
        body.addView(c1, Ui.cardLp(app, 12));

        return Ui.scroll(app, body);
    }
}
