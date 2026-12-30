package com.k5web.app;

import android.content.Context;
import android.graphics.Color;
import android.graphics.drawable.GradientDrawable;
import android.graphics.drawable.StateListDrawable;

/** 全站唯一取色入口：所有颜色只从这里拿，页面里不写死 hex。 */
public final class Theme {
    public static int BG = 0xFFF2F3F5;
    public static int CARD = 0xFFFFFFFF;
    public static int TEXT = 0xFF1D2129;
    public static int SUB = 0xFF86909C;
    public static int LINE = 0xFFE5E6EB;
    public static int PRIMARY = 0xFF165DFF;
    public static int PRIMARY_PRESS = 0xFF0E42D2;
    public static int SOFT = 0xFFEBF1FF;
    public static int OK = 0xFF00B42A;
    public static int WARN = 0xFFFF7D00;
    public static int DANGER = 0xFFF53F3F;
    public static int INPUT = 0xFFF7F8FA;

    private Theme() { }

    public static int dp(Context c, float v) {
        return Math.round(v * c.getResources().getDisplayMetrics().density);
    }

    /** 圆角实心块。 */
    public static GradientDrawable round(Context c, int color, float radiusDp) {
        GradientDrawable d = new GradientDrawable();
        d.setShape(GradientDrawable.RECTANGLE);
        d.setColor(color);
        d.setCornerRadius(dp(c, radiusDp));
        return d;
    }

    /** 圆角实心块 + 描边。 */
    public static GradientDrawable round(Context c, int color, float radiusDp, int strokeColor, float strokeDp) {
        GradientDrawable d = round(c, color, radiusDp);
        d.setStroke(Math.max(1, dp(c, strokeDp)), strokeColor);
        return d;
    }

    /** 可点击块：常态 / 按下 / 禁用三态。 */
    public static StateListDrawable pressable(Context c, int color, int pressColor, int disabledColor, float radiusDp) {
        StateListDrawable s = new StateListDrawable();
        s.addState(new int[]{-android.R.attr.state_enabled}, round(c, disabledColor, radiusDp));
        s.addState(new int[]{android.R.attr.state_pressed}, round(c, pressColor, radiusDp));
        s.addState(new int[0], round(c, color, radiusDp));
        return s;
    }

    public static int alpha(int color, float a) {
        int al = Math.round(Color.alpha(color) * a);
        return (color & 0x00FFFFFF) | (al << 24);
    }
}
