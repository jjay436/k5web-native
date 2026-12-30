package com.k5web.app;

import android.view.View;
import android.widget.LinearLayout;
import android.widget.TextView;

import java.util.List;

/** 更多：机型信息、串口信息、说明、关于。 */
public class MorePage extends Page {
    private LinearLayout infoBox, portBox;

    public MorePage(Main app) {
        super(app);
    }

    @Override
    public String title() {
        return "更多";
    }

    @Override
    protected View build() {
        LinearLayout body = Ui.pageBody(app);

        LinearLayout info = Ui.card(app);
        info.addView(Ui.text(app, "当前电台", 15, Theme.TEXT, true));
        infoBox = Ui.column(app);
        infoBox.setPadding(0, Theme.dp(app, 4), 0, 0);
        info.addView(infoBox);
        body.addView(info, Ui.cardLp(app, 0));

        LinearLayout port = Ui.card(app);
        port.addView(Ui.text(app, "写频线", 15, Theme.TEXT, true));
        portBox = Ui.column(app);
        portBox.setPadding(0, Theme.dp(app, 4), 0, 0);
        port.addView(portBox);
        TextView refresh = Ui.chip(app, "重新检测", Theme.PRIMARY, Theme.SOFT);
        LinearLayout.LayoutParams rlp = new LinearLayout.LayoutParams(-2, Theme.dp(app, 34));
        rlp.topMargin = Theme.dp(app, 10);
        refresh.setLayoutParams(rlp);
        refresh.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) { refreshPorts(); }
        });
        port.addView(refresh);
        body.addView(port, Ui.cardLp(app, 12));

        LinearLayout about = Ui.card(app);
        about.addView(Ui.text(app, "关于", 15, Theme.TEXT, true));
        String[] lines = {
                "K5 写频 · 原生版",
                "按 K5Web（MIT，silenty4ng/k5web）的串口协议与码表结构重写，纯原生界面，不再套网页。",
                "支持机型：K5 / K6 系列，含 LoseHu 官方与各扩容版固件。",
                "只有分享码、在线工坊、星历会联网（分享码只把信道数据发到 k5web 的分享服务换一串数字），不收集任何个人信息。",
                "致谢：k5web 作者 silenty4ng 及工坊里分享信道包/开机图/固件的各位；117P6 扩容改造资料来自 BH3RVG 火星人。",
        };
        for (int i = 0; i < lines.length; i++) {
            TextView t = Ui.text(app, lines[i], i == 0 ? 13.5f : 12.5f, i == 0 ? Theme.TEXT : Theme.SUB, i == 0);
            t.setPadding(0, Theme.dp(app, 7), 0, 0);
            about.addView(t);
        }
        body.addView(about, Ui.cardLp(app, 12));

        refreshInfo();
        refreshPorts();
        return Ui.scroll(app, body);
    }

    private void refreshInfo() {
        if (infoBox == null) return;
        infoBox.removeAllViews();
        if (app.connected) {
            infoBox.addView(Rows.info(app, "状态", "已连接"));
            infoBox.addView(Rows.info(app, "固件版本", app.version));
            infoBox.addView(Rows.info(app, "机型配置", app.cfg.name));
            infoBox.addView(Rows.info(app, "串口协议", "official".equals(app.cfg.uart) ? "标准" : "LoseHu 扩展"));
            infoBox.addView(Rows.info(app, "名字编码", "official".equals(app.cfg.charset) ? "英文"
                    : ("gb2312".equals(app.cfg.charset) ? "国标中文" : "LoseHu 中文")));
        } else {
            infoBox.addView(Rows.info(app, "状态", "未连接"));
            TextView t = Ui.text(app, "插上写频线，回首页点「连接手台」。", 12.5f, Theme.SUB, false);
            t.setPadding(0, Theme.dp(app, 6), 0, 0);
            infoBox.addView(t);
        }
    }

    private void refreshPorts() {
        if (portBox == null) return;
        portBox.removeAllViews();
        List<android.hardware.usb.UsbDevice> devs = app.serial.devices();
        if (devs.isEmpty()) {
            TextView t = Ui.text(app, "没检测到 USB 串口。检查线是不是 CH340/CP210x/FTDI/PL2303 芯，以及有没有插好。", 12.5f, Theme.SUB, false);
            t.setPadding(0, Theme.dp(app, 6), 0, 0);
            portBox.addView(t);
            return;
        }
        for (android.hardware.usb.UsbDevice d : devs) {
            portBox.addView(Rows.info(app, "设备", Serial.label(d)));
        }
    }

    @Override
    public void onShow() {
        refreshInfo();
        refreshPorts();
    }
}
