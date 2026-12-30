package com.k5web.app;

import android.text.InputType;
import android.view.View;
import android.widget.EditText;
import android.widget.LinearLayout;
import android.widget.TextView;

import java.util.ArrayList;
import java.util.List;

/** 收音机频段（K5/K6 的 FM 收音预设）。 */
public class RadioPage extends Page {
    private LinearLayout list;
    private final List<EditText> inputs = new ArrayList<>();

    public RadioPage(Main app) {
        super(app);
    }

    @Override
    public String title() {
        return "收音机";
    }

    @Override
    protected View build() {
        LinearLayout body = Ui.pageBody(app);

        LinearLayout head = Ui.card(app);
        head.addView(Ui.text(app, "收音机预设", 15, Theme.TEXT, true));
        TextView tip = Ui.text(app, "单位 MHz，留空表示这个位置不存台。", 12.5f, Theme.SUB, false);
        tip.setPadding(0, Theme.dp(app, 5), 0, Theme.dp(app, 10));
        head.addView(tip);
        TextView read = Ui.button(app, "读取收音机", false);
        TextView write = Ui.button(app, "写入收音机", true);
        head.addView(Ui.twoCols(app, read, write));
        read.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) { doRead(); }
        });
        write.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) { doWrite(); }
        });
        body.addView(head, Ui.cardLp(app, 0));

        list = Ui.card(app);
        list.setLayoutParams(Ui.cardLp(app, 12));
        body.addView(list);
        render();
        return Ui.scroll(app, body);
    }

    private void render() {
        list.removeAllViews();
        inputs.clear();
        int n = Data.radio.length > 0 ? Data.radio.length : (app.cfg.fm30 ? 30 : 20);
        for (int i = 0; i < n; i += 2) {
            LinearLayout row = Ui.row(app);
            row.setPadding(0, Theme.dp(app, 3), 0, Theme.dp(app, 3));
            row.addView(cell(i), new LinearLayout.LayoutParams(0, -2, 1f));
            LinearLayout spacer = new LinearLayout(app);
            spacer.setLayoutParams(new LinearLayout.LayoutParams(Theme.dp(app, 12), 1));
            row.addView(spacer);
            if (i + 1 < n) {
                row.addView(cell(i + 1), new LinearLayout.LayoutParams(0, -2, 1f));
            } else {
                row.addView(new LinearLayout(app), new LinearLayout.LayoutParams(0, -2, 1f));
            }
            list.addView(row);
        }
    }

    /** 一个格：序号 + 输入框 + MHz。 */
    private LinearLayout cell(int i) {
        LinearLayout cell = Ui.row(app);
        TextView idx = Ui.text(app, String.format("%02d", i + 1), 12, Theme.SUB, true);
        idx.setWidth(Theme.dp(app, 26));
        cell.addView(idx);
        EditText e = Ui.number(app, "—");
        double v = (Data.radio.length > i) ? Data.radio[i] : 0;
        if (v > 0) e.setText(String.valueOf(v));
        e.setTextSize(14);
        cell.addView(e, new LinearLayout.LayoutParams(0, Theme.dp(app, 38), 1f));
        TextView unit = Ui.text(app, "MHz", 11, Theme.SUB, false);
        unit.setPadding(Theme.dp(app, 5), 0, 0, 0);
        cell.addView(unit);
        inputs.add(e);
        return cell;
    }

    private void doRead() {
        app.connect(new Runnable() {
            @Override
            public void run() {
                app.runTask("读取收音机", new Main.Task() {
                    @Override
                    public void run(Main.Progress p) throws Exception {
                        app.proto.eepromInit();
                        app.proto.protocol = app.cfg.uart;
                        Data.radio = Codeplug.readRadio(app.proto, app.cfg, p);
                        Data.radioLoaded = true;
                    }
                }, new Runnable() {
                    @Override
                    public void run() {
                        render();
                        Ui.toast(app, "收音机预设已读取");
                    }
                });
            }
        });
    }

    private void doWrite() {
        Ui.confirm(app, "写入收音机", "会覆盖电台里的 FM 收音预设，写完电台会重启。", "开始写入", new Ui.OnConfirm() {
            @Override
            public void run() {
                double[] vals = new double[inputs.size()];
                for (int i = 0; i < inputs.size(); i++) {
                    try {
                        String s = inputs.get(i).getText().toString().trim();
                        vals[i] = s.isEmpty() ? 0 : Double.parseDouble(s);
                    } catch (Exception ignored) {
                        vals[i] = 0;
                    }
                }
                Data.radio = vals;
                app.connect(new Runnable() {
                    @Override
                    public void run() {
                        app.runTask("写入收音机", new Main.Task() {
                            @Override
                            public void run(Main.Progress p) throws Exception {
                                app.proto.eepromInit();
                                app.proto.protocol = app.cfg.uart;
                                Codeplug.writeRadio(app.proto, app.cfg, Data.radio, p);
                            }
                        }, new Runnable() {
                            @Override
                            public void run() {
                                Ui.alert(app, "写入完成", "收音机预设已写入，电台会自己重启。");
                            }
                        });
                    }
                });
            }
        });
    }
}
