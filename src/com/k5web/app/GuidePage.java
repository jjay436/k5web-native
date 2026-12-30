package com.k5web.app;

import android.content.Intent;
import android.net.Uri;
import android.view.View;
import android.widget.LinearLayout;
import android.widget.TextView;

/** 写作指南：117P6 版（贴 BH3RVG 火星人的教程要点）+ 通用刷机顺序。 */
public class GuidePage extends Page {
    public GuidePage(Main app) {
        super(app);
    }

    @Override
    public String title() {
        return "写作指南";
    }

    @Override
    protected View build() {
        LinearLayout body = Ui.pageBody(app);

        LinearLayout c0 = Ui.card(app);
        c0.addView(Ui.text(app, "刷机总顺序", 15, Theme.TEXT, true));
        String[] steps = {
                "1. 先整片备份（备份还原页），出问题能写回来。",
                "2. 刷固件（固件升级页）：电台进引导模式后写入。",
                "3. 写码表（信道管理页）：读一次，改完再写。",
                "4. 首刷中文固件后，字库刷写页补一次字库，中文信道名才显示。",
                "5. 4Mbit 以上机器可以装多个固件，用多固件引导页开机选。",
        };
        for (String s : steps) {
            TextView t = Ui.text(app, s, 13, Theme.TEXT, false);
            t.setPadding(0, Theme.dp(app, 7), 0, 0);
            c0.addView(t);
        }
        body.addView(c0, Ui.cardLp(app, 0));

        LinearLayout c1 = Ui.card(app);
        c1.addView(Ui.text(app, "用 117P6 版固件", 15, Theme.TEXT, true));
        TextView w = Ui.text(app, "声明：扩容改造属于技术探索，需要专业知识和动手能力，风险自担（可能损坏设备甚至更严重）。这个改造方案由 BH3RVG 火星人整理。",
                12.5f, Theme.DANGER, false);
        w.setPadding(0, Theme.dp(app, 6), 0, 0);
        c1.addView(w);

        c1.addView(sec("一、要不要扩容", "想存中文信道名就要换更大容量的 EEPROM：芯片型号 M24M02-DRMN6 或其它 SOP-8、I²C 总线的 2Mbit EEPROM。不扩容就只用原容量，信道名只能是英文/数字。"));
        c1.addView(sec("二、需要的工具", "写频线（必需）；扩容改造另外要螺丝刀套装、电烙铁、焊锡丝、助焊剂；可选精密电器清洁剂、撬棒、万用表。"));
        c1.addView(sec("三、改完怎么刷", "换好芯片后：备份还原页先备份一次原机内容 → 固件升级页写 117P6 固件 → 电台重启后读一次信道确认容量变大 → 再导入信道表。"));
        c1.addView(sec("四、法规提醒", "自制、改装、拼装的无线电发射设备要符合国家技术标准，并按工信部要求提供相应材料，详见工信部无管局《关于申请设置、使用业余无线电台所用无线电发射设备相关事宜的说明》。"));
        TextView link = Ui.chip(app, "打开工信部说明", Theme.PRIMARY, Theme.SOFT);
        LinearLayout.LayoutParams llp = new LinearLayout.LayoutParams(-2, Theme.dp(app, 36));
        llp.topMargin = Theme.dp(app, 10);
        link.setLayoutParams(llp);
        link.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                try {
                    app.startActivity(new Intent(Intent.ACTION_VIEW, Uri.parse(
                            "http://www.miit.gov.cn/jgsj/wgj/kpzs/art/2022/art_c1ffd3c47e3f455dad38246579092136.html")));
                } catch (Exception e) {
                    Ui.toast(app, "没有可用的浏览器");
                }
            }
        });
        c1.addView(link);
        body.addView(c1, Ui.cardLp(app, 12));

        LinearLayout c2 = Ui.card(app);
        c2.addView(Ui.text(app, "支持的固件家族", 15, Theme.TEXT, true));
        String[] fam = {
                "· OpenDMR / DM32Mayhem / BI1BIF 中文优化版：码表按 OpenGD77 格式，中文要字库。",
                "· RadioFoundry（含 HK6B fork）：信道结构与 OpenDMR 不通用，导入前先确认机型。",
                "· LoseHu 系列：分 P 版（多普勒）/ D 版（双星）/ K 版（中文扩容），地址各不一样。",
                "· UVE5：115200 文本握手刷写，跟 K5/K6 的 0x19 块刷写不是一条路。",
        };
        for (String s : fam) {
            TextView t = Ui.text(app, s, 12.5f, Theme.SUB, false);
            t.setPadding(0, Theme.dp(app, 6), 0, 0);
            c2.addView(t);
        }
        body.addView(c2, Ui.cardLp(app, 12));

        return Ui.scroll(app, body);
    }

    private View sec(String title, String text) {
        LinearLayout box = Ui.column(app);
        box.setPadding(0, Theme.dp(app, 12), 0, 0);
        box.addView(Ui.text(app, title, 13.5f, Theme.TEXT, true));
        TextView t = Ui.text(app, text, 12.5f, Theme.SUB, false);
        t.setPadding(0, Theme.dp(app, 4), 0, 0);
        box.addView(t);
        return box;
    }
}
