package com.k5web.app;

import android.view.View;
import android.widget.EditText;
import android.widget.LinearLayout;
import android.widget.TextView;

import java.util.ArrayList;
import java.util.List;

/** DTMF 码本（16 条：8 字节名字 + 8 字节码）。 */
public class DtmfPage extends Page {
    private LinearLayout list;
    private final List<EditText> names = new ArrayList<>();
    private final List<EditText> codes = new ArrayList<>();

    public DtmfPage(Main app) {
        super(app);
    }

    @Override
    public String title() {
        return "DTMF 码本";
    }

    @Override
    protected View build() {
        LinearLayout body = Ui.pageBody(app);
        LinearLayout head = Ui.card(app);
        head.addView(Ui.text(app, "DTMF 码本", 15, Theme.TEXT, true));
        TextView tip = Ui.text(app, "名字与码各 8 字节；码只能用 0-9、A-D、*、#。", 12.5f, Theme.SUB, false);
        tip.setPadding(0, Theme.dp(app, 5), 0, Theme.dp(app, 10));
        head.addView(tip);
        TextView read = Ui.button(app, "读取", false);
        TextView write = Ui.button(app, "写入", true);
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
        names.clear();
        codes.clear();
        for (int i = 0; i < 16; i++) {
            Codeplug.Dtmf t = i < Data.dtmf.size() ? Data.dtmf.get(i) : null;
            LinearLayout row = Ui.row(app);
            row.setPadding(0, Theme.dp(app, 6), 0, Theme.dp(app, 6));
            TextView idx = Ui.text(app, String.format("%02d", i + 1), 12, Theme.SUB, true);
            idx.setWidth(Theme.dp(app, 28));
            row.addView(idx);
            EditText nm = Ui.input(app, "名字");
            nm.setTextSize(14);
            if (t != null) nm.setText(t.name);
            row.addView(nm, new LinearLayout.LayoutParams(0, Theme.dp(app, 38), 1f));
            EditText cd = Ui.input(app, "码");
            cd.setTextSize(14);
            if (t != null) cd.setText(t.id);
            LinearLayout.LayoutParams clp = new LinearLayout.LayoutParams(0, Theme.dp(app, 38), 1f);
            clp.leftMargin = Theme.dp(app, 8);
            row.addView(cd, clp);
            names.add(nm);
            codes.add(cd);
            list.addView(row);
        }
    }

    private void doRead() {
        app.connect(new Runnable() {
            @Override
            public void run() {
                app.runTask("读取 DTMF", new Main.Task() {
                    @Override
                    public void run(Main.Progress p) throws Exception {
                        app.proto.eepromInit();
                        app.proto.protocol = app.cfg.uart;
                        Data.dtmf = Codeplug.readDtmf(app.proto, app.cfg);
                        Data.dtmfLoaded = true;
                    }
                }, new Runnable() {
                    @Override
                    public void run() {
                        render();
                        Ui.toast(app, "DTMF 码本已读取");
                    }
                });
            }
        });
    }

    private void doWrite() {
        List<Codeplug.Dtmf> data = new ArrayList<>();
        for (int i = 0; i < names.size(); i++) {
            Codeplug.Dtmf t = new Codeplug.Dtmf();
            t.name = names.get(i).getText().toString().trim();
            t.id = codes.get(i).getText().toString().trim().toUpperCase();
            data.add(t);
        }
        Data.dtmf = data;
        Ui.confirm(app, "写入 DTMF", "会覆盖电台里的 16 条 DTMF 码，写完电台会重启。", "开始写入", new Ui.OnConfirm() {
            @Override
            public void run() {
                app.connect(new Runnable() {
                    @Override
                    public void run() {
                        app.runTask("写入 DTMF", new Main.Task() {
                            @Override
                            public void run(Main.Progress p) throws Exception {
                                app.proto.eepromInit();
                                app.proto.protocol = app.cfg.uart;
                                Codeplug.writeDtmf(app.proto, app.cfg, Data.dtmf);
                                p.on(100, "完成");
                            }
                        }, new Runnable() {
                            @Override
                            public void run() {
                                Ui.alert(app, "写入完成", "DTMF 码本已写入，电台会自己重启。");
                            }
                        });
                    }
                });
            }
        });
    }
}
