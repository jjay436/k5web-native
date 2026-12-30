package com.k5web.app;

import android.view.View;
import android.widget.EditText;
import android.widget.LinearLayout;
import android.widget.TextView;

import java.util.ArrayList;
import java.util.List;

/** MDC 联系人（16 条：两位 ID + 名字）。 */
public class MdcPage extends Page {
    private LinearLayout list;
    private final List<EditText> ids = new ArrayList<>();
    private final List<EditText> names = new ArrayList<>();

    public MdcPage(Main app) {
        super(app);
    }

    @Override
    public String title() {
        return "MDC 联系人";
    }

    @Override
    protected View build() {
        LinearLayout body = Ui.pageBody(app);
        LinearLayout head = Ui.card(app);
        head.addView(Ui.text(app, "MDC 联系人", 15, Theme.TEXT, true));
        TextView tip = Ui.text(app, "ID 填 4 位十六进制（如 0123），名字最多 14 字节。", 12.5f, Theme.SUB, false);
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
        ids.clear();
        names.clear();
        for (int i = 0; i < 16; i++) {
            Codeplug.Mdc m = i < Data.mdc.size() ? Data.mdc.get(i) : null;
            LinearLayout row = Ui.row(app);
            row.setPadding(0, Theme.dp(app, 6), 0, Theme.dp(app, 6));
            TextView idx = Ui.text(app, String.format("%02d", i + 1), 12, Theme.SUB, true);
            idx.setWidth(Theme.dp(app, 28));
            row.addView(idx);
            EditText id = Ui.input(app, "ID");
            id.setTextSize(14);
            if (m != null) id.setText(m.id);
            row.addView(id, new LinearLayout.LayoutParams(Theme.dp(app, 78), Theme.dp(app, 38)));
            EditText nm = Ui.input(app, "名字");
            nm.setTextSize(14);
            if (m != null) nm.setText(m.name);
            LinearLayout.LayoutParams nlp = new LinearLayout.LayoutParams(0, Theme.dp(app, 38), 1f);
            nlp.leftMargin = Theme.dp(app, 8);
            row.addView(nm, nlp);
            ids.add(id);
            names.add(nm);
            list.addView(row);
        }
    }

    private void doRead() {
        app.connect(new Runnable() {
            @Override
            public void run() {
                app.runTask("读取 MDC", new Main.Task() {
                    @Override
                    public void run(Main.Progress p) throws Exception {
                        app.proto.eepromInit();
                        app.proto.protocol = app.cfg.uart;
                        Data.mdc = Codeplug.readMdc(app.proto, app.cfg);
                        Data.mdcLoaded = true;
                    }
                }, new Runnable() {
                    @Override
                    public void run() {
                        render();
                        Ui.toast(app, "MDC 联系人已读取");
                    }
                });
            }
        });
    }

    private void doWrite() {
        List<Codeplug.Mdc> listData = new ArrayList<>();
        for (int i = 0; i < ids.size(); i++) {
            Codeplug.Mdc m = new Codeplug.Mdc();
            m.id = ids.get(i).getText().toString().trim().toUpperCase();
            m.name = names.get(i).getText().toString().trim();
            listData.add(m);
        }
        Data.mdc = listData;
        Ui.confirm(app, "写入 MDC", "会覆盖电台里的 16 个 MDC 联系人，写完电台会重启。", "开始写入", new Ui.OnConfirm() {
            @Override
            public void run() {
                app.connect(new Runnable() {
                    @Override
                    public void run() {
                        app.runTask("写入 MDC", new Main.Task() {
                            @Override
                            public void run(Main.Progress p) throws Exception {
                                app.proto.eepromInit();
                                app.proto.protocol = app.cfg.uart;
                                Codeplug.writeMdc(app.proto, app.cfg, Data.mdc);
                                p.on(100, "完成");
                            }
                        }, new Runnable() {
                            @Override
                            public void run() {
                                Ui.alert(app, "写入完成", "MDC 联系人已写入，电台会自己重启。");
                            }
                        });
                    }
                });
            }
        });
    }
}
