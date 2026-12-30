package com.k5web.app;

import android.view.View;

/** 一个页面 = 一个 View + 标题 + 浮现/返回钩子。 */
public abstract class Page {
    protected final Main app;
    private View view;

    protected Page(Main app) {
        this.app = app;
    }

    public abstract String title();

    protected abstract View build();

    public final View view() {
        if (view == null) view = build();
        return view;
    }

    public void onShow() { }

    public void onHide() { }

    /** 返回 true 表示这一页自己消化了返回键。 */
    public boolean onBack() {
        return false;
    }

    protected void setTitle(String s) {
        app.setTitleText(s);
    }
}
