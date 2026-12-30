package com.k5web.app;

import android.content.Intent;
import android.graphics.Color;
import android.net.Uri;
import android.view.View;
import android.widget.LinearLayout;
import android.widget.TextView;

import java.io.InputStream;
import java.util.Arrays;

/** 固件升级：选 bin → 校验 → 电台进引导模式 → 按 0x100 块刷写。 */
public class FlashPage extends Page {
    private static final int REQ_PICK = 0x52;

    private TextView versionText, crcText, flashBtn;
    private byte[] raw;
    private FileFw.Fw fw;

    public FlashPage(Main app) {
        super(app);
    }

    @Override
    public String title() {
        return "固件升级";
    }

    @Override
    protected View build() {
        LinearLayout body = Ui.pageBody(app);

        LinearLayout warn = Ui.card(app);
        warn.setBackground(Theme.round(app, 0xFFFFF4E8, 14));
        warn.addView(Ui.text(app, "刷固件有风险", 15, Theme.WARN, true));
        String[] tips = {
                "1. 先在「备份还原」里做一次整片备份，刷失败可以救回来。",
                "2. 刷写过程中不能拔线、不能退出 App、不能断电。",
                "3. 电台要先进入引导模式（关机后按住 PTT 侧键开机，或按固件说明操作）。",
        };
        for (String s : tips) {
            TextView t = Ui.text(app, s, 12.5f, 0xFF8A5A1E, false);
            t.setPadding(0, Theme.dp(app, 7), 0, 0);
            warn.addView(t);
        }
        body.addView(warn, Ui.cardLp(app, 0));

        LinearLayout pick = Ui.card(app);
        pick.addView(Ui.text(app, "固件文件", 15, Theme.TEXT, true));
        versionText = Ui.text(app, "还没选文件", 12.5f, Theme.SUB, false);
        versionText.setPadding(0, Theme.dp(app, 5), 0, Theme.dp(app, 4));
        pick.addView(versionText);
        crcText = Ui.text(app, "", 12.5f, Theme.SUB, false);
        pick.addView(crcText);
        TextView choose = Ui.button(app, "选择固件 bin", false);
        LinearLayout.LayoutParams clp = new LinearLayout.LayoutParams(-1, Theme.dp(app, 44));
        clp.topMargin = Theme.dp(app, 10);
        choose.setLayoutParams(clp);
        choose.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) { pickFile(); }
        });
        pick.addView(choose);
        body.addView(pick, Ui.cardLp(app, 12));

        LinearLayout go = Ui.card(app);
        go.addView(Ui.text(app, "开始刷写", 15, Theme.TEXT, true));
        TextView gtip = Ui.text(app, "确认电台已经在引导模式（屏幕上无正常待机界面），再点下面按钮。", 12.5f, Theme.SUB, false);
        gtip.setPadding(0, Theme.dp(app, 5), 0, Theme.dp(app, 10));
        go.addView(gtip);
        flashBtn = Ui.button(app, "开始刷写", true);
        go.addView(flashBtn, new LinearLayout.LayoutParams(-1, Theme.dp(app, 48)));
        flashBtn.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) { confirmFlash(); }
        });
        body.addView(go, Ui.cardLp(app, 12));

        refreshFileInfo();   // 工坊「装载」是在页面 build 之前就把文件塞进来的，进页面时补一次显示
        return Ui.scroll(app, body);
    }

    /** 把 raw/fw 的状态刷到界面上（loadBytes 早于 build 时也能显示出来）。 */
    private void refreshFileInfo() {
        if (versionText == null) return;
        if (raw == null || fw == null) {
            versionText.setText("还没选文件");
            if (crcText != null) crcText.setText("");
            return;
        }
        versionText.setText("固件版本：" + (fw.version.isEmpty() ? "（未标注）" : fw.version)
                + "｜" + (raw.length / 1024) + " KB");
        crcText.setText(fw.crcOk ? "CRC 校验通过" : "CRC 校验不通过，这个文件可能不完整，别刷");
        crcText.setTextColor(fw.crcOk ? Theme.OK : Theme.DANGER);
    }

    private void pickFile() {
        Intent i = new Intent(Intent.ACTION_OPEN_DOCUMENT);
        i.addCategory(Intent.CATEGORY_OPENABLE);
        i.setType("*/*");
        app.startActivityForResult(i, REQ_PICK);
    }

    /** 工坊「装载」进来的：直接吃字节，返回一句警告（没有就 null）。 */
    public String loadBytes(byte[] data) {
        if (data == null || data.length == 0) return "文件是空的。";
        raw = data;
        try {
            fw = FileFw.unpack(raw);
        } catch (Exception e) {
            return "这个文件解不开：" + e.getMessage();
        }
        if (versionText != null) {
            versionText.setText("固件版本：" + (fw.version.isEmpty() ? "（未标注）" : fw.version)
                    + "｜" + (raw.length / 1024) + " KB");
        }
        if (crcText != null) {
            crcText.setText(fw.crcOk ? "CRC 校验通过" : "CRC 校验不通过，这个文件可能不完整，别刷");
            crcText.setTextColor(fw.crcOk ? Theme.OK : Theme.DANGER);
        }
        return fw.crcOk ? null : "CRC 校验没通过，建议别刷。";    }

    /** Main 收到结果后转进来。 */
    public void onPickedFile(Uri uri) {
        try {
            InputStream in = app.getContentResolver().openInputStream(uri);
            raw = FileFw.readAll(in);
            if (in != null) in.close();
            fw = FileFw.unpack(raw);
            versionText.setText("固件版本：" + (fw.version.isEmpty() ? "（未标注）" : fw.version)
                    + "｜" + (raw.length / 1024) + " KB");
            crcText.setText(fw.crcOk ? "CRC 校验通过" : "CRC 校验不通过，这个文件可能不完整，别刷");
            crcText.setTextColor(fw.crcOk ? Theme.OK : Theme.DANGER);
        } catch (Exception e) {
            fw = null;
            versionText.setText("这个文件读不出来：" + e.getMessage());
            crcText.setText("");
        }
    }

    private void confirmFlash() {
        if (fw == null) {
            Ui.alert(app, "还没选文件", "先选一个已经解密的 K5/K6 固件 bin。");
            return;
        }
        if (!fw.crcOk) {
            Ui.alert(app, "校验没过", "CRC 不通过，刷进去很可能变砖。换一个文件。");
            return;
        }
        Ui.confirm(app, "刷写固件",
                "版本 " + fw.version + "，共 " + (fw.payload.length / 1024) + " KB。刷写期间千万别断电。",
                "开始刷写", new Ui.OnConfirm() {
                    @Override
                    public void run() { doFlash(); }
                });
    }

    private void doFlash() {
        Ui.confirm(app, "再确认一次", "电台已经在引导模式了吗？刷写中途退出会让电台变砖。", "已在引导模式，开始", new Ui.OnConfirm() {
            @Override
            public void run() {
                app.runTask("刷写固件", new Main.Task() {
                    @Override
                    public void run(Main.Progress p) throws Exception {
                        app.disconnect();
                        p.on(1, "打开串口");
                        if (!app.serial.open(38400)) throw new Exception("没找到写频线");
                        app.proto.resetBuffer();
                        p.on(3, "等引导模式");
                        try {
                            app.proto.readPacket(0x18, 1500);
                        } catch (Exception e) {
                            throw new Exception("没等到引导包。确认电台已进引导模式（重新开机进 BOOT）。");
                        }
                        p.on(6, "发送握手");
                        app.proto.sendPacket(new byte[]{0x30, 0x05, 0x10, 0x00,
                                0x2a, 0x4f, 0x45, 0x46, 0x57, 0x2d, 0x4c, 0x4f,
                                0x53, 0x45, 0x48, 0x55, 0x00, 0x00, 0x00, 0x00});
                        app.proto.readPacket(0x18, 3000);

                        byte[] body = fw.payload;
                        int total = body.length;
                        for (int i = 0; i < total; i += 0x100) {
                            byte[] chunk = Arrays.copyOfRange(body, i, Math.min(total, i + 0x100));
                            byte[] cmd = FileFw.flashCommand(chunk, i, total);
                            app.proto.sendPacket(cmd);
                            app.proto.readPacket(0x1a, 4000);
                            p.on(8 + i * 90 / Math.max(1, total), "刷写中");
                        }
                        p.on(100, "完成");
                    }
                }, new Runnable() {
                    @Override
                    public void run() {
                        Ui.alert(app, "刷写完成", "固件已写入。拔线、重新开机，看版本号是否变了。");
                    }
                });
            }
        });
    }
}
