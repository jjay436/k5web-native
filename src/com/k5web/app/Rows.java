package com.k5web.app;

import android.content.Context;
import android.view.Gravity;
import android.view.View;
import android.widget.LinearLayout;
import android.widget.TextView;

/** 列表行/导航行/信息行，几个页面共用。 */
public final class Rows {
    private Rows() { }

    /** 可点的导航行：左标题+副标题，右箭头。 */
    public static LinearLayout nav(Context c, String title, String sub, View.OnClickListener click) {
        LinearLayout row = Ui.row(c);
        row.setBackground(Theme.pressable(c, Theme.CARD, 0xFFF7F8FA, Theme.CARD, 12));
        int p = Theme.dp(c, 14);
        row.setPadding(p, p, p, p);
        LinearLayout col = Ui.column(c);
        TextView t = Ui.text(c, title, 15, Theme.TEXT, true);
        col.addView(t);
        if (sub != null && !sub.isEmpty()) {
            TextView s = Ui.text(c, sub, 12, Theme.SUB, false);
            s.setPadding(0, Theme.dp(c, 3), 0, 0);
            col.addView(s);
        }
        row.addView(col, new LinearLayout.LayoutParams(0, -2, 1f));
        TextView arrow = Ui.text(c, "›", 20, 0xFFC9CDD4, false);
        arrow.setGravity(Gravity.CENTER);
        row.addView(arrow);
        if (click != null) {
            row.setClickable(true);
            row.setOnClickListener(click);
        }
        return row;
    }

    /** 信息行：左标签右值。 */
    public static LinearLayout info(Context c, String label, String value) {
        LinearLayout row = Ui.row(c);
        int pv = Theme.dp(c, 9);
        row.setPadding(0, pv, 0, pv);
        TextView l = Ui.text(c, label, 13.5f, Theme.SUB, false);
        row.addView(l, new LinearLayout.LayoutParams(0, -2, 1f));
        TextView v = Ui.text(c, value, 13.5f, Theme.TEXT, false);
        v.setGravity(Gravity.END);
        row.addView(v);
        return row;
    }

    /** 带分隔线的列表容器。 */
    public static void addDivider(Context c, LinearLayout box) {
        View d = new View(c);
        d.setBackgroundColor(Theme.LINE);
        box.addView(d, new LinearLayout.LayoutParams(-1, Math.max(1, Theme.dp(c, 0.6f))));
    }
}
