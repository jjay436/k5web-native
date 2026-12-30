package com.k5web.app;

import android.app.AlertDialog;
import android.content.DialogInterface;
import android.view.Gravity;
import android.view.View;
import android.widget.EditText;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;

/** 单条信道编辑：表单分组 + 保存回内存列表（真正写入在信道页点「写入电台」）。 */
public class ChannelEditPage extends Page {
    private final int index;
    private Codeplug.Ch ch;

    private EditText nameIn, rxIn, txIn;
    private LinearLayout txToneBtn, rxToneBtn;
    private TextView txToneVal, rxToneVal;
    private TextView powerBtn, bwBtn, stepBtn, scrambBtn, pttidBtn, dtmfBtn, scanBtn, refreshBtn, busyBtn;

    public ChannelEditPage(Main app, int index) {
        super(app);
        this.index = index;
        this.ch = Data.channels.get(index);
    }

    @Override
    public String title() {
        return "信道 " + (index + 1);
    }

    private interface Pick {
        void on(int index);
    }

    private void pick(String title, String[] items, int sel, final Pick cb) {
        new AlertDialog.Builder(app).setTitle(title)
                .setSingleChoiceItems(items, sel, new DialogInterface.OnClickListener() {
                    @Override
                    public void onClick(DialogInterface d, int which) {
                        cb.on(which);
                        d.dismiss();
                    }
                }).show();
    }

    private LinearLayout pickRow(String label, TextView value, View.OnClickListener click) {
        LinearLayout row = Ui.row(app);
        row.setPadding(0, Theme.dp(app, 12), 0, Theme.dp(app, 12));
        TextView l = Ui.text(app, label, 14, Theme.TEXT, false);
        row.addView(l, new LinearLayout.LayoutParams(0, -2, 1f));
        value.setGravity(Gravity.END);
        row.addView(value);
        TextView arrow = Ui.text(app, "›", 18, 0xFFC9CDD4, false);
        arrow.setPadding(Theme.dp(app, 8), 0, 0, 0);
        row.addView(arrow);
        row.setClickable(true);
        row.setOnClickListener(click);
        return row;
    }

    @Override
    protected View build() {
        LinearLayout body = Ui.pageBody(app);

        // 基本
        LinearLayout g1 = Ui.card(app);
        g1.addView(Ui.text(app, "基本", 14, Theme.TEXT, true));

        nameIn = Ui.input(app, "信道名称");
        nameIn.setText(ch.name);
        g1.addView(Ui.field(app, "名称", nameIn));

        rxIn = Ui.number(app, "例如 438.500");
        rxIn.setText(ch.used && ch.rx > 0 ? String.format("%.5f", ch.rx) : "");
        g1.addView(Ui.field(app, "接收频率 (MHz)", rxIn));

        txIn = Ui.number(app, "留空或与接收相同");
        if (ch.used && Math.abs(ch.tx - ch.rx) > 0.000001) txIn.setText(String.format("%.5f", ch.tx));
        g1.addView(Ui.field(app, "发射频率 (MHz)", txIn));
        body.addView(g1, Ui.cardLp(app, 0));

        // 亚音
        LinearLayout g2 = Ui.card(app);
        g2.addView(Ui.text(app, "亚音与编码", 14, Theme.TEXT, true));

        txToneVal = Ui.text(app, "", 14, Theme.SUB, false);
        txToneBtn = pickRow("发射亚音", txToneVal, new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                pick("发射亚音类型", Codeplug.TONE, ch.txTone, new Pick() {
                    @Override
                    public void on(int i) {
                        ch.txTone = i;
                        if (i == 1) pickToneFreq(true);
                        else if (i == 2 || i == 3) pickDcs(true);
                        else { ch.txToneIdx = 0; paint(); }
                        paint();
                    }
                });
            }
        });
        g2.addView(txToneBtn);

        rxToneVal = Ui.text(app, "", 14, Theme.SUB, false);
        rxToneBtn = pickRow("接收亚音", rxToneVal, new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                pick("接收亚音类型", Codeplug.TONE, ch.rxTone, new Pick() {
                    @Override
                    public void on(int i) {
                        ch.rxTone = i;
                        if (i == 1) pickToneFreq(false);
                        else if (i == 2 || i == 3) pickDcs(false);
                        else { ch.rxToneIdx = 0; paint(); }
                        paint();
                    }
                });
            }
        });
        g2.addView(rxToneBtn);

        TextView dtmfSwitch = Ui.text(app, "", 14, Theme.SUB, false);
        dtmfBtn = dtmfSwitch;
        g2.addView(pickRow("DTMF 信令", dtmfSwitch, new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                ch.dtmf = !ch.dtmf;
                paint();
            }
        }));
        body.addView(g2, Ui.cardLp(app, 12));

        // 发射
        LinearLayout g3 = Ui.card(app);
        g3.addView(Ui.text(app, "发射与接收", 14, Theme.TEXT, true));

        powerBtn = Ui.text(app, "", 14, Theme.SUB, false);
        g3.addView(pickRow("功率", powerBtn, new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                pick("功率", Codeplug.POWER, ch.power, new Pick() {
                    @Override
                    public void on(int i) { ch.power = i; paint(); }
                });
            }
        }));

        bwBtn = Ui.text(app, "", 14, Theme.SUB, false);
        g3.addView(pickRow("带宽", bwBtn, new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                pick("带宽", Codeplug.BW, ch.bandwidth, new Pick() {
                    @Override
                    public void on(int i) { ch.bandwidth = i; paint(); }
                });
            }
        }));

        stepBtn = Ui.text(app, "", 14, Theme.SUB, false);
        g3.addView(pickRow("步进", stepBtn, new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                String[] items = new String[Codeplug.STEP.length];
                for (int i = 0; i < items.length; i++) items[i] = Codeplug.STEP[i] + " kHz";
                pick("步进", items, ch.step, new Pick() {
                    @Override
                    public void on(int i) { ch.step = i; paint(); }
                });
            }
        }));

        scrambBtn = Ui.text(app, "", 14, Theme.SUB, false);
        g3.addView(pickRow("语音扰频", scrambBtn, new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                String[] items = new String[11];
                items[0] = "关闭";
                for (int i = 1; i <= 10; i++) items[i] = "档位 " + i;
                pick("语音扰频", items, Math.min(ch.scramb, 10), new Pick() {
                    @Override
                    public void on(int i) { ch.scramb = i; paint(); }
                });
            }
        }));

        pttidBtn = Ui.text(app, "", 14, Theme.SUB, false);
        g3.addView(pickRow("PTT-ID", pttidBtn, new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                pick("PTT-ID", Codeplug.PTTID, Math.max(0, ch.pttid), new Pick() {
                    @Override
                    public void on(int i) { ch.pttid = i; paint(); }
                });
            }
        }));

        refreshBtn = Ui.text(app, "", 14, Theme.SUB, false);
        g3.addView(pickRow("收发异频(B) ", refreshBtn, new View.OnClickListener() {
            @Override
            public void onClick(View v) { ch.reverse = !ch.reverse; paint(); }
        }));

        busyBtn = Ui.text(app, "", 14, Theme.SUB, false);
        g3.addView(pickRow("忙线禁发", busyBtn, new View.OnClickListener() {
            @Override
            public void onClick(View v) { ch.busy = !ch.busy; paint(); }
        }));

        scanBtn = Ui.text(app, "", 14, Theme.SUB, false);
        g3.addView(pickRow("扫描组", scanBtn, new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                String[] items = {"不进扫描组", "扫描组 I", "扫描组 II", "I + II"};
                int sel = ch.scanI && ch.scanII ? 3 : (ch.scanI ? 1 : (ch.scanII ? 2 : 0));
                pick("扫描组", items, sel, new Pick() {
                    @Override
                    public void on(int i) {
                        ch.scanI = (i == 1 || i == 3);
                        ch.scanII = (i == 2 || i == 3);
                        paint();
                    }
                });
            }
        }));
        body.addView(g3, Ui.cardLp(app, 12));

        // 操作
        TextView save = Ui.button(app, "保存修改", true);
        LinearLayout.LayoutParams slp = new LinearLayout.LayoutParams(-1, Theme.dp(app, 48));
        slp.topMargin = Theme.dp(app, 16);
        save.setLayoutParams(slp);
        save.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) { saveAndBack(); }
        });
        body.addView(save);

        TextView clear = Ui.button(app, "清空这个信道", false);
        LinearLayout.LayoutParams clp = new LinearLayout.LayoutParams(-1, Theme.dp(app, 44));
        clp.topMargin = Theme.dp(app, 10);
        clear.setLayoutParams(clp);
        clear.setTextColor(Theme.DANGER);
        clear.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                Ui.confirm(app, "清空信道 " + (index + 1), "这个槽位会被标成空信道，写入电台后生效。", "清空", new Ui.OnConfirm() {
                    @Override
                    public void run() {
                        ch.used = false;
                        ch.name = "";
                        ch.rx = 0;
                        ch.tx = 0;
                        app.pop();
                    }
                });
            }
        });
        body.addView(clear);

        paint();
        return Ui.scroll(app, body);
    }

    private void pickToneFreq(final boolean tx) {
        String[] items = new String[Codeplug.CTCSS.length];
        for (int i = 0; i < items.length; i++) items[i] = Codeplug.CTCSS[i] + " Hz";
        int sel = tx ? ch.txToneIdx : ch.rxToneIdx;
        pick(tx ? "发射亚音频率" : "接收亚音频率", items, Math.max(0, Math.min(sel, items.length - 1)), new Pick() {
            @Override
            public void on(int i) {
                if (tx) ch.txToneIdx = i;
                else ch.rxToneIdx = i;
                paint();
            }
        });
    }

    private void pickDcs(final boolean tx) {
        String[] items = new String[Codeplug.DCS.length];
        for (int i = 0; i < items.length; i++) items[i] = "D" + String.format("%03d", Codeplug.DCS[i]) + "N";
        int sel = tx ? ch.txToneIdx : ch.rxToneIdx;
        pick(tx ? "发射数字亚音" : "接收数字亚音", items, Math.max(0, Math.min(sel, items.length - 1)), new Pick() {
            @Override
            public void on(int i) {
                if (tx) ch.txToneIdx = i;
                else ch.rxToneIdx = i;
                paint();
            }
        });
    }

    private void paint() {
        txToneVal.setText(toneText(ch.txTone, ch.txToneIdx, true));
        rxToneVal.setText(toneText(ch.rxTone, ch.rxToneIdx, false));
        dtmfBtn.setText(ch.dtmf ? "开" : "关");
        dtmfBtn.setTextColor(ch.dtmf ? Theme.PRIMARY : Theme.SUB);
        powerBtn.setText(Codeplug.POWER[Math.max(0, Math.min(ch.power, 3))]);
        bwBtn.setText(Codeplug.BW[ch.bandwidth == 1 ? 1 : 0]);
        stepBtn.setText((ch.step >= 0 && ch.step < Codeplug.STEP.length ? Codeplug.STEP[ch.step] : "—") + " kHz");
        scrambBtn.setText(ch.scramb <= 0 ? "关闭" : ("档位 " + ch.scramb));
        pttidBtn.setText(ch.pttid >= 0 && ch.pttid < Codeplug.PTTID.length ? Codeplug.PTTID[ch.pttid] : "未设");
        refreshBtn.setText(ch.reverse ? "开" : "关");
        refreshBtn.setTextColor(ch.reverse ? Theme.PRIMARY : Theme.SUB);
        busyBtn.setText(ch.busy ? "开" : "关");
        busyBtn.setTextColor(ch.busy ? Theme.PRIMARY : Theme.SUB);
        scanBtn.setText(ch.scanI && ch.scanII ? "I + II" : (ch.scanI ? "扫描组 I" : (ch.scanII ? "扫描组 II" : "不进扫描组")));
    }

    private String toneText(int type, int idx, boolean tx) {
        if (type == 0) return "无";
        if (type == 1) {
            double v = (idx >= 0 && idx < Codeplug.CTCSS.length) ? Codeplug.CTCSS[idx] : 0;
            return v + " Hz 亚音";
        }
        int d = (idx >= 0 && idx < Codeplug.DCS.length) ? Codeplug.DCS[idx] : 0;
        return "D" + String.format("%03d", d) + (type == 3 ? "I" : "N");
    }

    private void saveAndBack() {
        String nm = nameIn.getText().toString().trim();
        String rxs = rxIn.getText().toString().trim();
        String txs = txIn.getText().toString().trim();
        if (rxs.isEmpty()) {
            Ui.alert(app, "少了接收频率", "接收频率必须填，例如 438.500。");
            return;
        }
        double rx;
        try {
            rx = Double.parseDouble(rxs);
        } catch (Exception e) {
            Ui.alert(app, "频率格式不对", "写成 438.500 这样的小数。");
            return;
        }
        double tx = rx;
        if (!txs.isEmpty()) {
            try {
                tx = Double.parseDouble(txs);
            } catch (Exception e) {
                Ui.alert(app, "发射频率格式不对", "写成 438.500，或者留空。");
                return;
            }
        }
        if (rx < 1 || rx > 1000) {
            Ui.alert(app, "频率超出范围", "这个固件支持 50–470MHz 段。");
            return;
        }
        ch.used = true;
        ch.name = nm;
        ch.rx = rx;
        ch.tx = tx;
        app.pop();
    }
}
