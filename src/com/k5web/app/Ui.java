package com.k5web.app;

import android.app.Activity;
import android.app.AlertDialog;
import android.content.Context;
import android.content.DialogInterface;
import android.graphics.Typeface;
import android.text.InputType;
import android.util.TypedValue;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.widget.EditText;
import android.widget.FrameLayout;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;
import android.widget.Toast;

/** 手写 View 的小料库：卡片、按钮、字段、分组，全部返回可继续 addView 的容器。 */
public final class Ui {
    private Ui() { }

    public static TextView text(Context c, String s, float sp, int color, boolean bold) {
        TextView t = new TextView(c);
        t.setText(s == null ? "" : s);
        t.setTextSize(TypedValue.COMPLEX_UNIT_SP, sp);
        t.setTextColor(color);
        if (bold) t.setTypeface(Typeface.DEFAULT_BOLD);
        t.setLineSpacing(Theme.dp(c, 3), 1f);
        return t;
    }

    public static TextView title(Context c, String s) {
        return text(c, s, 17, Theme.TEXT, true);
    }

    public static TextView sub(Context c, String s) {
        return text(c, s, 13, Theme.SUB, false);
    }

    public static LinearLayout column(Context c) {
        LinearLayout l = new LinearLayout(c);
        l.setOrientation(LinearLayout.VERTICAL);
        return l;
    }

    public static LinearLayout row(Context c) {
        LinearLayout l = new LinearLayout(c);
        l.setOrientation(LinearLayout.HORIZONTAL);
        l.setGravity(Gravity.CENTER_VERTICAL);
        return l;
    }

    public static LinearLayout.LayoutParams lp(int w, int h) {
        return new LinearLayout.LayoutParams(w, h);
    }

    public static LinearLayout.LayoutParams lp(int w, int h, float weight) {
        return new LinearLayout.LayoutParams(w, h, weight);
    }

    /** 白卡片：圆角 14，内含竖向内边距。 */
    public static LinearLayout card(Context c) {
        LinearLayout l = column(c);
        l.setBackground(Theme.round(c, Theme.CARD, 14));
        int p = Theme.dp(c, 14);
        l.setPadding(p, p, p, p);
        return l;
    }

    /** 卡片外壳（不带内边距，用于整行列表）。 */
    public static LinearLayout cardBare(Context c) {
        LinearLayout l = column(c);
        l.setBackground(Theme.round(c, Theme.CARD, 14));
        return l;
    }

    public static LinearLayout.LayoutParams cardLp(Context c, float topMarginDp) {
        LinearLayout.LayoutParams p = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        p.topMargin = Theme.dp(c, topMarginDp);
        return p;
    }

    public static View space(Context c, float hDp) {
        View v = new View(c);
        v.setLayoutParams(new LinearLayout.LayoutParams(1, Theme.dp(c, hDp)));
        return v;
    }

    public static View divider(Context c) {
        View v = new View(c);
        v.setBackgroundColor(Theme.LINE);
        LinearLayout.LayoutParams p = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, Math.max(1, Theme.dp(c, 0.6f)));
        v.setLayoutParams(p);
        return v;
    }

    /** 主按钮（蓝底白字，圆角 12，高 46）。 */
    public static TextView button(Context c, String label, boolean primary) {
        TextView t = text(c, label, 15.5f, primary ? 0xFFFFFFFF : Theme.TEXT, true);
        t.setGravity(Gravity.CENTER);
        int h = Theme.dp(c, 46);
        t.setLayoutParams(new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, h));
        t.setBackground(primary
                ? Theme.pressable(c, Theme.PRIMARY, Theme.PRIMARY_PRESS, 0xFFC9D6F5, 12)
                : Theme.pressable(c, Theme.CARD, 0xFFEDEFF2, 0xFFF4F5F7, 12));
        if (!primary) t.setBackground(Theme.pressable(c, 0xFFF2F3F5, 0xFFE5E6EB, 0xFFF4F5F7, 12));
        t.setClickable(true);
        t.setFocusable(true);
        return t;
    }

    /** 小胶囊按钮（次要操作）。 */
    public static TextView chip(Context c, String label, int textColor, int bg) {
        TextView t = text(c, label, 13, textColor, false);
        t.setGravity(Gravity.CENTER);
        int ph = Theme.dp(c, 12), pv = Theme.dp(c, 7);
        t.setPadding(ph, pv, ph, pv);
        t.setBackground(Theme.pressable(c, bg, Theme.alpha(bg, 0.75f), Theme.alpha(bg, 0.5f), 9));
        t.setClickable(true);
        return t;
    }

    public static TextView primaryChip(Context c, String label) {
        return chip(c, label, 0xFFFFFFFF, Theme.PRIMARY);
    }

    /** 输入框（白底描边）。 */
    public static EditText input(Context c, String hint) {
        EditText e = new EditText(c);
        e.setHint(hint == null ? "" : hint);
        e.setHintTextColor(0xFFB8BEC9);
        e.setTextSize(TypedValue.COMPLEX_UNIT_SP, 15);
        e.setTextColor(Theme.TEXT);
        e.setSingleLine(true);
        e.setBackground(Theme.round(c, Theme.INPUT, 10));
        int ph = Theme.dp(c, 12), pv = Theme.dp(c, 10);
        e.setPadding(ph, pv, ph, pv);
        e.setInputType(InputType.TYPE_CLASS_TEXT);
        return e;
    }

    public static EditText number(Context c, String hint) {
        EditText e = input(c, hint);
        e.setInputType(InputType.TYPE_CLASS_NUMBER | InputType.TYPE_NUMBER_FLAG_DECIMAL);
        return e;
    }

    /** 一行字段：上标签 + 下控件。 */
    public static LinearLayout field(Context c, String label, View control) {
        LinearLayout box = column(c);
        LinearLayout.LayoutParams p = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        p.topMargin = Theme.dp(c, 12);
        box.setLayoutParams(p);
        TextView l = text(c, label, 13, Theme.SUB, false);
        l.setPadding(Theme.dp(c, 2), 0, 0, Theme.dp(c, 6));
        box.addView(l);
        control.setLayoutParams(new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));
        box.addView(control);
        return box;
    }

    /** 两列按钮。 */
    public static LinearLayout twoCols(Context c, View left, View right) {
        LinearLayout r = row(c);
        LinearLayout.LayoutParams a = new LinearLayout.LayoutParams(0, Theme.dp(c, 46), 1f);
        a.rightMargin = Theme.dp(c, 6);
        left.setLayoutParams(a);
        LinearLayout.LayoutParams b = new LinearLayout.LayoutParams(0, Theme.dp(c, 46), 1f);
        b.leftMargin = Theme.dp(c, 6);
        right.setLayoutParams(b);
        r.addView(left);
        r.addView(right);
        return r;
    }

    public static ScrollView scroll(Context c, View content) {
        ScrollView s = new ScrollView(c);
        s.setFillViewport(true);
        s.setVerticalScrollBarEnabled(false);
        s.addView(content, new FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));
        return s;
    }

    /** 页面根：浅灰底 + 内容上下留白。 */
    public static LinearLayout pageBody(Context c) {
        LinearLayout l = column(c);
        l.setBackgroundColor(Theme.BG);
        int p = Theme.dp(c, 12);
        l.setPadding(p, p, p, Theme.dp(c, 24));
        return l;
    }

    public static void toast(Context c, String msg) {
        Toast.makeText(c, msg, Toast.LENGTH_SHORT).show();
    }

    public static void alert(Context c, String title, String msg) {
        new AlertDialog.Builder(c).setTitle(title).setMessage(msg)
                .setPositiveButton("知道了", null).show();
    }

    public interface OnConfirm {
        void run();
    }

    public static void confirm(Activity a, String title, String msg, String okText, final OnConfirm ok) {
        new AlertDialog.Builder(a)
                .setTitle(title)
                .setMessage(msg)
                .setNegativeButton("取消", null)
                .setPositiveButton(okText, new DialogInterface.OnClickListener() {
                    @Override
                    public void onClick(DialogInterface d, int w) { ok.run(); }
                })
                .show();
    }
}
