package com.k5web.app;

import android.app.Activity;
import android.app.AlertDialog;
import android.os.Build;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.util.TypedValue;
import android.view.Gravity;
import android.view.KeyEvent;
import android.view.View;
import android.view.ViewGroup;
import android.view.Window;
import android.view.WindowManager;
import android.widget.FrameLayout;
import android.widget.LinearLayout;
import android.widget.TextView;

import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.List;

/** 单 Activity + 页面栈 + 底部五标签，全部手写 View，没有 WebView。 */
public class Main extends Activity {

    public Serial serial;
    public Proto proto;
    public Cfg cfg = new Cfg();
    public String version = "";
    public volatile boolean connected = false;

    public interface Progress {
        void on(int percent, String note);
    }

    public interface Task {
        void run(Progress p) throws Exception;
    }

    private final Handler ui = new Handler(Looper.getMainLooper());
    private final ArrayDeque<Page> stack = new ArrayDeque<>();
    private final Page[] roots = new Page[5];
    private final List<View> tabViews = new ArrayList<>();

    private LinearLayout rootView;
    private TextView titleView;
    private View backBtn;
    private FrameLayout content;
    private int tabIndex = 0;
    private AlertDialog busyDialog;
    private TextView busyText;
    private android.widget.ProgressBar busyBar;

    @Override
    protected void onCreate(Bundle b) {
        super.onCreate(b);
        Charset.load(this);
        serial = new Serial(this);
        proto = new Proto(serial);

        Window w = getWindow();
        w.setBackgroundDrawableResource(android.R.color.white);
        if (Build.VERSION.SDK_INT >= 23) {
            w.getDecorView().setSystemUiVisibility(View.SYSTEM_UI_FLAG_LIGHT_STATUS_BAR);
        }
        if (Build.VERSION.SDK_INT >= 21) {
            w.setStatusBarColor(0xFFFFFFFF);
            w.setNavigationBarColor(0xFFFFFFFF);
        }

        roots[0] = new HomePage(this);
        roots[1] = new ChannelPage(this);
        roots[2] = new SettingsPage(this);
        roots[3] = new ToolsPage(this);
        roots[4] = new MorePage(this);

        rootView = Ui.column(this);
        rootView.setBackgroundColor(Theme.CARD);
        setContentView(rootView);

        buildTopBar();
        buildContent();
        buildTabBar();

        selectTab(0);
    }

    // ---- 骨架 ---------------------------------------------------------------

    private void buildTopBar() {
        LinearLayout bar = Ui.row(this);
        bar.setBackgroundColor(0xFFFFFFFF);
        int h = Theme.dp(this, 52);
        int statusH = statusBarHeight();
        bar.setPadding(Theme.dp(this, 6), statusH, Theme.dp(this, 12), 0);
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, h + statusH);
        bar.setLayoutParams(lp);

        IconView arrow = new IconView(this).kind(IconView.BACK);
        arrow.tint(Theme.TEXT);
        FrameLayout backWrap = new FrameLayout(this);
        int bs = Theme.dp(this, 42);
        backWrap.setLayoutParams(new LinearLayout.LayoutParams(bs, bs));
        backWrap.addView(arrow, new FrameLayout.LayoutParams(-2, -2, Gravity.CENTER));
        backWrap.setBackground(Theme.pressable(this, 0x00FFFFFF, 0xFFF2F3F5, 0x00FFFFFF, 21));
        backWrap.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) { goBack(); }
        });
        backBtn = backWrap;
        backBtn.setVisibility(View.INVISIBLE);
        bar.addView(backWrap);

        titleView = Ui.text(this, "", 17, Theme.TEXT, true);
        titleView.setGravity(Gravity.CENTER);
        bar.addView(titleView, new LinearLayout.LayoutParams(0, -1, 1f));

        View pad = new View(this);
        pad.setLayoutParams(new LinearLayout.LayoutParams(bs, bs));
        bar.addView(pad);

        rootView.addView(bar);
        View line = new View(this);
        line.setBackgroundColor(Theme.LINE);
        rootView.addView(line, new LinearLayout.LayoutParams(-1, Math.max(1, Theme.dp(this, 0.6f))));
    }

    private void buildContent() {
        content = new FrameLayout(this);
        content.setBackgroundColor(Theme.BG);
        rootView.addView(content, new LinearLayout.LayoutParams(-1, 0, 1f));
    }

    private void buildTabBar() {
        LinearLayout bar = Ui.row(this);
        bar.setBackgroundColor(0xFFFFFFFF);
        int navH = navBarHeight();
        bar.setPadding(0, 0, 0, navH);
        rootView.addView(bar, new LinearLayout.LayoutParams(-1, Theme.dp(this, 58) + navH));

        String[] labels = {"首页", "信道", "设置", "工具", "更多"};
        int[] kinds = {IconView.HOME, IconView.LIST, IconView.GEAR, IconView.GRID, IconView.MORE};
        for (int i = 0; i < labels.length; i++) {
            final int idx = i;
            LinearLayout item = Ui.column(this);
            item.setGravity(Gravity.CENTER);
            item.setPadding(0, Theme.dp(this, 8), 0, Theme.dp(this, 6));
            IconView icon = new IconView(this).kind(kinds[i]);
            item.addView(icon, new LinearLayout.LayoutParams(-2, -2));
            TextView lab = Ui.text(this, labels[i], 10.5f, Theme.SUB, false);
            lab.setPadding(0, Theme.dp(this, 3), 0, 0);
            item.addView(lab, new LinearLayout.LayoutParams(-2, -2));
            item.setOnClickListener(new View.OnClickListener() {
                @Override
                public void onClick(View v) {
                    selectTab(idx);
                }
            });
            bar.addView(item, new LinearLayout.LayoutParams(0, -1, 1f));
            tabViews.add(item);
        }
    }

    private void paintTabs() {
        for (int i = 0; i < tabViews.size(); i++) {
            LinearLayout item = (LinearLayout) tabViews.get(i);
            IconView icon = (IconView) item.getChildAt(0);
            TextView lab = (TextView) item.getChildAt(1);
            boolean on = i == tabIndex && stack.size() == 1;
            icon.tint(on ? Theme.PRIMARY : Theme.SUB);
            lab.setTextColor(on ? Theme.PRIMARY : Theme.SUB);
            if (on) lab.setTypeface(android.graphics.Typeface.DEFAULT_BOLD);
            else lab.setTypeface(android.graphics.Typeface.DEFAULT);
        }
    }

    public void selectTab(int idx) {
        tabIndex = idx;
        while (stack.size() > 0) {
            Page p = stack.pop();
            content.removeView(p.view());
            p.onHide();
        }
        push(roots[idx]);
        paintTabs();
    }

    public void push(Page p) {
        if (stack.size() > 0) {
            stack.peek().onHide();
            stack.peek().view().setVisibility(View.GONE);
        }
        stack.push(p);
        View v = p.view();
        if (v.getParent() == null) {
            content.addView(v, new FrameLayout.LayoutParams(-1, -1));
        }
        v.setVisibility(View.VISIBLE);
        setTitleText(p.title());
        updateBack();
        p.onShow();
    }

    public void pop() {
        if (stack.size() <= 1) return;
        Page p = stack.pop();
        content.removeView(p.view());
        p.onHide();
        Page top = stack.peek();
        top.view().setVisibility(View.VISIBLE);
        setTitleText(top.title());
        updateBack();
        top.onShow();
    }

    public void goBack() {
        if (stack.size() > 1) {
            Page top = stack.peek();
            if (top.onBack()) return;
            pop();
        }
    }

    private void updateBack() {
        if (backBtn != null) backBtn.setVisibility(stack.size() > 1 ? View.VISIBLE : View.INVISIBLE);
    }

    public void setTitleText(String s) {
        if (titleView != null) titleView.setText(s == null ? "" : s);
    }

    public void repaintTabs() {
        paintTabs();
    }

    @Override
    public boolean onKeyDown(int keyCode, KeyEvent event) {
        if (keyCode == KeyEvent.KEYCODE_BACK) {
            if (stack.size() > 1) {
                goBack();
                return true;
            }
            if (tabIndex != 0) {
                selectTab(0);
                return true;
            }
        }
        return super.onKeyDown(keyCode, event);
    }

    // ---- 连接 ---------------------------------------------------------------

    public void disconnect() {
        try { serial.close(); } catch (Exception ignored) { }
        connected = false;
        version = "";
        cfg = new Cfg();
        proto.resetBuffer();
        ui.post(new Runnable() {
            @Override
            public void run() { refreshAll(); }
        });
    }

    private void refreshAll() {
        for (Page p : roots) if (p != null) p.onShow();
    }

    public void connect(final Runnable after) {
        if (connected) {
            if (after != null) after.run();
            return;
        }
        runTask("连接电台", new Task() {
            @Override
            public void run(Progress p) throws Exception {
                p.on(5, "打开 USB 串口");
                if (!serial.open(cfg.baudRate())) {
                    throw new Exception("没找到写频线。插好线、换条好线再试。");
                }
                p.on(35, "握手");
                proto.protocol = cfg.uart;
                String v = proto.eepromInit();
                if (v == null || v.isEmpty()) throw new Exception("电台没回应握手。确认电台开机、写频线插在 K 口。");
                version = v;
                cfg = Cfg.detect(v);
                proto.protocol = cfg.uart;
                connected = true;
                p.on(70, "同步时间");
                if (v.toUpperCase().startsWith("UVE")) proto.rtcSync();
                p.on(100, "已连接 " + v);
            }
        }, after);
    }

    /** 取最近一次已知位置：优先 GPS，其次网络定位。返回 {lat, lng, alt}，取不到返回 null。 */
    public double[] lastLocation() {
        try {
            android.location.LocationManager lm =
                    (android.location.LocationManager) getSystemService(android.content.Context.LOCATION_SERVICE);
            if (lm == null) return null;
            android.location.Location best = null;
            for (String prov : new String[]{android.location.LocationManager.GPS_PROVIDER,
                    android.location.LocationManager.NETWORK_PROVIDER,
                    android.location.LocationManager.PASSIVE_PROVIDER}) {
                try {
                    android.location.Location l = lm.getLastKnownLocation(prov);
                    if (l == null) continue;
                    if (best == null || l.getTime() > best.getTime()) best = l;
                } catch (SecurityException se) {
                    // 没给权限，往下走
                } catch (Exception ignored) { }
            }
            if (best == null) return null;
            Data.satLat = best.getLatitude();
            Data.satLng = best.getLongitude();
            if (best.hasAltitude()) Data.satAlt = best.getAltitude();
            return new double[]{best.getLatitude(), best.getLongitude(), Data.satAlt};
        } catch (Exception e) {
            return null;
        }
    }

    /** 探测 EEPROM 容量（已连上电台时用）。 */
    public int probeSize(Progress p) throws java.io.IOException {
        p.on(5, "探测容量");
        return Codeplug.probeSize(proto, cfg);
    }

    // ---- 任务对话框 ----------------------------------------------------------

    public void runTask(String title, final Task task) {
        runTask(title, task, null);
    }

    public void runTask(String title, final Task task, final Runnable after) {
        runTask(title, task, after, null);
    }

    /** 带自定义失败提示的版本（联网这类会失败的操作自己解释原因）。 */
    public interface TaskFail {
        void run(String msg);
    }

    public void runTask(String title, final Task task, final Runnable after, final TaskFail fail) {
        final AlertDialog[] holder = new AlertDialog[1];
        LinearLayout box = Ui.column(this);
        int pad = Theme.dp(this, 20);
        box.setPadding(pad, pad, pad, pad);
        TextView t = Ui.text(this, title, 15, Theme.TEXT, true);
        box.addView(t);
        busyText = Ui.text(this, "准备中…", 13, Theme.SUB, false);
        busyText.setPadding(0, Theme.dp(this, 8), 0, 0);
        box.addView(busyText);
        busyBar = new android.widget.ProgressBar(this, null, android.R.attr.progressBarStyleHorizontal);
        busyBar.setMax(100);
        busyBar.setProgress(0);
        LinearLayout.LayoutParams blp = new LinearLayout.LayoutParams(-1, Theme.dp(this, 8));
        blp.topMargin = Theme.dp(this, 12);
        busyBar.setLayoutParams(blp);
        box.addView(busyBar);
        AlertDialog d = new AlertDialog.Builder(this).setView(box).setCancelable(false).create();
        holder[0] = d;
        busyDialog = d;
        d.show();

        new Thread(new Runnable() {
            @Override
            public void run() {
                final String[] err = new String[1];
                try {
                    task.run(new Progress() {
                        @Override
                        public void on(final int percent, final String note) {
                            ui.post(new Runnable() {
                                @Override
                                public void run() {
                                    if (busyText != null) {
                                        busyText.setText(note + (percent > 0 && percent < 100 ? "  " + percent + "%" : ""));
                                    }
                                    if (busyBar != null) busyBar.setProgress(Math.max(0, Math.min(100, percent)));
                                }
                            });
                        }
                    });
                } catch (final Exception e) {
                    err[0] = e.getMessage() == null ? e.toString() : e.getMessage();
                }
                ui.post(new Runnable() {
                    @Override
                    public void run() {
                        try { if (busyDialog != null) busyDialog.dismiss(); } catch (Exception ignored) { }
                        busyDialog = null;
                        if (err[0] != null) {
                            if (fail != null) fail.run(err[0]);
                            else Ui.alert(Main.this, "没成功", err[0]);
                        } else if (after != null) {
                            after.run();
                        }
                    }
                });
            }
        }, "k5task").start();
    }

    @Override
    protected void onActivityResult(int req, int res, android.content.Intent data) {
        super.onActivityResult(req, res, data);
        if (res != RESULT_OK || data == null) return;
        android.net.Uri uri = data.getData();
        if (uri == null && data.getClipData() != null && data.getClipData().getItemCount() > 0) {
            uri = data.getClipData().getItemAt(0).getUri();
        }
        if (uri == null) return;
        Page top = stack.peek();
        if (top instanceof ChannelPage) ((ChannelPage) top).onPickedFile(req, uri);
        else if (top instanceof BackupPage) ((BackupPage) top).onPickedFile(uri);
        else if (top instanceof FlashPage) ((FlashPage) top).onPickedFile(uri);
        else if (top instanceof ImagePage) ((ImagePage) top).onPickedFile(uri);
        else if (top instanceof BootPage) ((BootPage) top).onPickedFile(uri);
    }

    private int statusBarHeight() {
        int id = getResources().getIdentifier("status_bar_height", "dimen", "android");
        return id > 0 ? getResources().getDimensionPixelSize(id) : Theme.dp(this, 24);
    }

    private int navBarHeight() {
        int id = getResources().getIdentifier("navigation_bar_height", "dimen", "android");
        return id > 0 ? getResources().getDimensionPixelSize(id) : 0;
    }
}
