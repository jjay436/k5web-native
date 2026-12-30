package com.k5web.app;

import android.content.Context;
import android.view.Gravity;
import android.view.View;
import android.widget.LinearLayout;
import android.widget.TextView;

/** 信道卡片视图：两列大方块，一眼看清名字和收发频率，点开就改。 */
public class CardPage extends Page {
    private LinearLayout grid;
    private String filter = "";

    public CardPage(Main app) {
        super(app);
    }

    @Override
    public String title() {
        return "信道卡片";
    }

    @Override
    protected View build() {
        LinearLayout body = Ui.pageBody(app);

        LinearLayout head = Ui.card(app);
        head.addView(Ui.text(app, "卡片视图", 15, Theme.TEXT, true));
        TextView sub = Ui.text(app, "一屏看 8 个信道，点卡片进编辑页。", 12.5f, Theme.SUB, false);
        sub.setPadding(0, Theme.dp(app, 4), 0, 0);
        head.addView(sub);

        android.widget.EditText search = Ui.input(app, "搜名字或频率");
        LinearLayout.LayoutParams slp = new LinearLayout.LayoutParams(-1, Theme.dp(app, 42));
        slp.topMargin = Theme.dp(app, 10);
        search.setLayoutParams(slp);
        search.addTextChangedListener(new android.text.TextWatcher() {
            @Override public void beforeTextChanged(CharSequence s, int a, int b, int c) { }
            @Override public void onTextChanged(CharSequence s, int a, int b, int c) { }
            @Override public void afterTextChanged(android.text.Editable s) {
                filter = s.toString().trim().toLowerCase();
                render();
            }
        });
        head.addView(search);
        body.addView(head, Ui.cardLp(app, 0));

        grid = Ui.column(app);
        body.addView(grid, Ui.cardLp(app, 12));
        render();
        return Ui.scroll(app, body);
    }

    private void render() {
        grid.removeAllViews();
        if (Data.channels.isEmpty()) {
            LinearLayout empty = Ui.card(app);
            empty.addView(Ui.text(app, "还没有信道数据", 14, Theme.TEXT, true));
            empty.addView(Ui.text(app, "回信道页点「读取电台」或导入一份信道包。", 12.5f, Theme.SUB, false));
            grid.addView(empty);
            return;
        }
        LinearLayout rowBox = null;
        int col = 0;
        for (int i = 0; i < Data.channels.size(); i++) {
            final Codeplug.Ch c = Data.channels.get(i);
            if (c == null || !c.used) continue;
            if (!filter.isEmpty()) {
                String hay = (c.name + " " + fmt(c.rx) + " " + fmt(c.tx)).toLowerCase();
                if (!hay.contains(filter)) continue;
            }
            if (col == 0) {
                rowBox = Ui.row(app);
                rowBox.setPadding(0, 0, 0, 0);
                grid.addView(rowBox, Ui.cardLp(app, grid.getChildCount() == 0 ? 0 : 8));
            }
            View card = card(i, c);
            LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(0, Theme.dp(app, 92), 1f);
            if (col == 0) lp.rightMargin = Theme.dp(app, 5);
            else lp.leftMargin = Theme.dp(app, 5);
            rowBox.addView(card, lp);
            col++;
            if (col == 2) col = 0;
        }
        if (rowBox != null && col == 1) {
            View pad = new View(app);
            LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(0, Theme.dp(app, 92), 1f);
            lp.leftMargin = Theme.dp(app, 5);
            rowBox.addView(pad, lp);
        }
    }

    private View card(final int index, Codeplug.Ch c) {
        LinearLayout box = Ui.column(app);
        box.setBackground(Theme.pressable(app, Theme.CARD, 0xFFF3F5F9, Theme.CARD, 14));
        int p = Theme.dp(app, 10);
        box.setPadding(p, p, p, p);

        TextView no = Ui.text(app, String.format(java.util.Locale.US, "%02d", index + 1), 11, Theme.SUB, true);
        box.addView(no);

        TextView name = Ui.text(app, c.name == null || c.name.isEmpty() ? "未命名" : c.name, 13, Theme.TEXT, true);
        name.setMaxLines(1);
        name.setEllipsize(android.text.TextUtils.TruncateAt.END);
        name.setPadding(0, Theme.dp(app, 2), 0, 0);
        box.addView(name);

        TextView f = Ui.text(app, fmt(c.rx), 15.5f, Theme.PRIMARY, true);
        f.setPadding(0, Theme.dp(app, 4), 0, 0);
        box.addView(f);

        TextView t = Ui.text(app, fmt(c.tx) + (c.mode == 0 ? " FM" : " AM"), 11.5f, Theme.SUB, false);
        box.addView(t);

        box.setClickable(true);
        box.setFocusable(true);
        box.setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) { app.push(new ChannelEditPage(app, index)); }
        });
        return box;
    }

    @Override
    public void onShow() {
        if (grid != null) render();
    }

    private static String fmt(double v) {
        return String.format(java.util.Locale.US, "%.5f", v);
    }
}
