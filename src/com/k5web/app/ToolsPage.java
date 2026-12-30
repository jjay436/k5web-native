package com.k5web.app;

import android.view.View;
import android.widget.LinearLayout;

/** 工具汇总页：所有非核心页从这里进。 */
public class ToolsPage extends Page {
    public ToolsPage(Main app) {
        super(app);
    }

    @Override
    public String title() {
        return "工具";
    }

    @Override
    protected View build() {
        LinearLayout body = Ui.pageBody(app);

        LinearLayout gw = Ui.cardBare(app);
        gw.addView(row("在线工坊", "别人分享的信道包 / 开机图 / 固件，下载即用", new Runnable() {
            @Override
            public void run() { app.push(new WorkshopPage(app)); }
        }));
        Rows.addDivider(app, gw);
        gw.addView(row("写作指南", "刷机顺序、117P6 扩容、各家固件差异", new Runnable() {
            @Override
            public void run() { app.push(new GuidePage(app)); }
        }));
        Rows.addDivider(app, gw);
        gw.addView(row("台站坐标", "取 GPS 坐标，传给网页版卫星页", new Runnable() {
            @Override
            public void run() { app.push(new LocPage(app)); }
        }));
        body.addView(gw, Ui.cardLp(app, 0));

        LinearLayout g0 = Ui.cardBare(app);
        g0.addView(row("卫星过境", "算过境时间与多普勒，写进卫星频道", new Runnable() {
            @Override
            public void run() { app.push(new SatellitePage(app)); }
        }));
        Rows.addDivider(app, g0);
        g0.addView(row("双星对比", "两颗星一起算，看哪颗先到、仰角多少", new Runnable() {
            @Override
            public void run() { app.push(new Sat2Page(app)); }
        }));
        Rows.addDivider(app, g0);
        g0.addView(row("文本消息", "试验功能，要专门的测试固件", new Runnable() {
            @Override
            public void run() { app.push(new ChatPage(app)); }
        }));
        body.addView(g0, Ui.cardLp(app, 12));

        LinearLayout g1 = Ui.cardBare(app);
        g1.addView(row("收音机预设", "K5/K6 的 FM 收音频道表", new Runnable() {
            @Override
            public void run() { app.push(new RadioPage(app)); }
        }));
        Rows.addDivider(app, g1);
        g1.addView(row("MDC 联系人", "16 条 PTT-ID 联系人", new Runnable() {
            @Override
            public void run() { app.push(new MdcPage(app)); }
        }));
        Rows.addDivider(app, g1);
        g1.addView(row("DTMF 码本", "16 条自建信令码", new Runnable() {
            @Override
            public void run() { app.push(new DtmfPage(app)); }
        }));
        body.addView(g1, Ui.cardLp(app, 12));

        LinearLayout g2 = Ui.cardBare(app);
        g2.addView(row("备份还原", "整片 / 配置区备份与写回", new Runnable() {
            @Override
            public void run() { app.push(new BackupPage(app)); }
        }));
        Rows.addDivider(app, g2);
        g2.addView(row("固件升级", "写入已解密的固件 bin", new Runnable() {
            @Override
            public void run() { app.push(new FlashPage(app)); }
        }));
        Rows.addDivider(app, g2);
        g2.addView(row("开机画面", "128×64 单色图，选图或自己涂", new Runnable() {
            @Override
            public void run() { app.push(new ImagePage(app)); }
        }));
        Rows.addDivider(app, g2);
        g2.addView(row("字库刷写", "中/繁中文字库、拼音字库、SSB 补丁", new Runnable() {
            @Override
            public void run() { app.push(new FontPage(app)); }
        }));
        Rows.addDivider(app, g2);
        g2.addView(row("多固件引导", "4Mbit 以上可装多个固件并开机选择", new Runnable() {
            @Override
            public void run() { app.push(new BootPage(app)); }
        }));
        body.addView(g2, Ui.cardLp(app, 12));


        return Ui.scroll(app, body);
    }

    private View row(String title, String sub, final Runnable run) {
        return Rows.nav(app, title, sub, new View.OnClickListener() {
            @Override
            public void onClick(View v) { run.run(); }
        });
    }
}
