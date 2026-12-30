package com.k5web.app;

import android.view.View;
import android.widget.EditText;
import android.widget.LinearLayout;
import android.widget.TextView;

import java.util.List;

/**
 * 双星页：两颗卫星同时算过境，看哪颗先到、仰角多少，
 * 常用在 SO-50 / FO-29 这类需要二选一的时候。
 */
public class Sat2Page extends Page {
    private EditText aTle, bTle, lngIn, latIn, altIn;
    private TextView outA, outB, outCmp;

    public Sat2Page(Main app) {
        super(app);
    }

    @Override
    public String title() {
        return "双星对比";
    }

    @Override
    protected View build() {
        LinearLayout body = Ui.pageBody(app);

        LinearLayout c0 = Ui.card(app);
        c0.addView(Ui.text(app, "自己的位置", 15, Theme.TEXT, true));
        TextView sub = Ui.text(app, "会和「台站坐标」页共用同一份经纬度。", 12.5f, Theme.SUB, false);
        sub.setPadding(0, Theme.dp(app, 4), 0, 0);
        c0.addView(sub);

        lngIn = Ui.number(app, "经度");
        latIn = Ui.number(app, "纬度");
        altIn = Ui.number(app, "海拔（米）");
        lngIn.setText(String.format(java.util.Locale.US, "%.5f", Data.satLng));
        latIn.setText(String.format(java.util.Locale.US, "%.5f", Data.satLat));
        altIn.setText(String.format(java.util.Locale.US, "%.0f", Data.satAlt));
        c0.addView(Ui.field(app, "经度（东经为正）", lngIn));
        c0.addView(Ui.field(app, "纬度（北纬为正）", latIn));
        c0.addView(Ui.field(app, "海拔（米）", altIn));

        TextView grab = Ui.chip(app, "填我当前位置", Theme.PRIMARY, Theme.SOFT);
        LinearLayout.LayoutParams glp = new LinearLayout.LayoutParams(-2, Theme.dp(app, 36));
        glp.topMargin = Theme.dp(app, 10);
        grab.setLayoutParams(glp);
        grab.setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) { app.push(new LocPage(app)); }
        });
        c0.addView(grab);
        body.addView(c0, Ui.cardLp(app, 0));

        LinearLayout c1 = Ui.card(app);
        c1.addView(Ui.text(app, "第一颗星 TLE", 15, Theme.TEXT, true));
        aTle = Ui.input(app, "名字 + 两行 TLE");
        aTle.setMinLines(3);
        aTle.setGravity(android.view.Gravity.TOP | android.view.Gravity.START);
        c1.addView(aTle);

        c1.addView(Ui.text(app, "第二颗星 TLE", 15, Theme.TEXT, true));
        bTle = Ui.input(app, "名字 + 两行 TLE");
        bTle.setMinLines(3);
        bTle.setGravity(android.view.Gravity.TOP | android.view.Gravity.START);
        c1.addView(bTle);

        LinearLayout ops = Ui.row(app);
        LinearLayout.LayoutParams olp = new LinearLayout.LayoutParams(-1, -2);
        olp.topMargin = Theme.dp(app, 12);
        ops.setLayoutParams(olp);
        TextView go = Ui.primaryChip(app, "算未来 24 小时");
        TextView web = Ui.chip(app, "从网上取 TLE", Theme.TEXT, Theme.INPUT);
        LinearLayout.LayoutParams a = new LinearLayout.LayoutParams(0, Theme.dp(app, 38), 1f);
        a.rightMargin = Theme.dp(app, 5);
        go.setLayoutParams(a);
        LinearLayout.LayoutParams b = new LinearLayout.LayoutParams(0, Theme.dp(app, 38), 1f);
        b.leftMargin = Theme.dp(app, 5);
        web.setLayoutParams(b);
        go.setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) { compute(); }
        });
        web.setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) { fetchTle(); }
        });
        ops.addView(go);
        ops.addView(web);
        c1.addView(ops);

        TextView paste = Ui.chip(app, "粘贴剪贴板里的 TLE", Theme.TEXT, Theme.INPUT);
        LinearLayout.LayoutParams plp = new LinearLayout.LayoutParams(-1, Theme.dp(app, 38));
        plp.topMargin = Theme.dp(app, 8);
        paste.setLayoutParams(plp);
        paste.setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) { pasteTle(); }
        });
        c1.addView(paste);
        body.addView(c1, Ui.cardLp(app, 12));

        LinearLayout c2 = Ui.card(app);
        c2.addView(Ui.text(app, "对比结果", 15, Theme.TEXT, true));
        outCmp = Ui.text(app, "还没算。", 12.5f, Theme.SUB, false);
        outCmp.setPadding(0, Theme.dp(app, 6), 0, Theme.dp(app, 8));
        c2.addView(outCmp);
        outA = Ui.text(app, "", 13, Theme.TEXT, false);
        outB = Ui.text(app, "", 13, Theme.TEXT, false);
        c2.addView(outA);
        c2.addView(outB);
        body.addView(c2, Ui.cardLp(app, 12));

        return Ui.scroll(app, body);
    }

    private double num(EditText e, double def) {
        try {
            String s = e.getText().toString().trim();
            return s.isEmpty() ? def : Double.parseDouble(s);
        } catch (Exception ex) {
            return def;
        }
    }

    private final java.util.LinkedHashMap<String, String> tleBook = new java.util.LinkedHashMap<String, String>();

    private void fetchTle() {
        final String[] box = new String[1];
        app.runTask("取 TLE", new Main.Task() {
            @Override public void run(Main.Progress p) throws Exception {
                p.on(30, "连服务器");
                String[] urls = {
                        "https://github.jobcher.com/gh/https://raw.githubusercontent.com/palewire/ham-satellite-database/main/data/active.txt",
                        "https://gh-proxy.com/https://raw.githubusercontent.com/palewire/ham-satellite-database/main/data/active.txt",
                        "https://ghfast.top/https://raw.githubusercontent.com/palewire/ham-satellite-database/main/data/active.txt",
                        "https://raw.githubusercontent.com/palewire/ham-satellite-database/main/data/active.txt",
                };
                Exception last = null;
                for (int i = 0; i < urls.length && box[0] == null; i++) {
                    p.on(20 + i * 15, (i == 0 ? "连镜像 " : "换镜像 ") + (i + 1));
                    try {
                        String t = Net.get(urls[i]);
                        if (t != null && t.length() > 100) box[0] = t;
                    } catch (Exception e) {
                        last = e;
                    }
                }
                if (box[0] == null && last != null) throw last;
                p.on(90, "解析");
            }
        }, new Runnable() {
            @Override public void run() {
                String text = box[0];
                if (text == null || text.length() < 100) {
                    Ui.toast(app, "没取到数据，手动粘 TLE 吧");
                    return;
                }
                tleBook.clear();
                String[] lines = text.split("\n");
                for (int i = 0; i + 2 < lines.length; i++) {
                    String nm = lines[i].trim(), l1 = lines[i + 1].trim(), l2 = lines[i + 2].trim();
                    if (l1.startsWith("1 ") && l2.startsWith("2 ")) {
                        tleBook.put(nm, nm + "\n" + l1 + "\n" + l2);
                        i += 2;
                    }
                }
                if (tleBook.isEmpty()) {
                    Ui.toast(app, "解析不出卫星，手动粘 TLE 吧");
                    return;
                }
                pickOne(true);
            }
        }, new Main.TaskFail() {
            @Override public void run(String msg) { Ui.toast(app, "取 TLE 失败：" + msg); }
        });
    }

    /** 依次挑第一颗、第二颗。 */
    private void pickOne(final boolean first) {
        final String[] names = tleBook.keySet().toArray(new String[0]);
        new android.app.AlertDialog.Builder(app)
                .setTitle(first ? "选第一颗星" : "选第二颗星")
                .setItems(names, new android.content.DialogInterface.OnClickListener() {
                    @Override
                    public void onClick(android.content.DialogInterface d, int which) {
                        String t = tleBook.get(names[which]);
                        (first ? aTle : bTle).setText(t);
                        if (first) pickOne(false);
                    }
                }).show();
    }

    private void compute() {
        final Sat sa = parseOne(aTle.getText().toString());
        final Sat sb = parseOne(bTle.getText().toString());
        if (sa == null || sb == null) {
            Ui.alert(app, "TLE 不完整", "两颗星都要填名字加两行 TLE（照 NORAD 格式粘进来就行）。");
            return;
        }
        final double lng = num(lngIn, 0), lat = num(latIn, 0), alt = num(altIn, 0) / 1000.0;
        final List<Sat.Pass>[] res = new List[]{null, null};
        app.runTask("算双星过境", new Main.Task() {
            @Override public void run(Main.Progress p) throws Exception {
                p.on(20, "第一颗");
                res[0] = sa.passes(System.currentTimeMillis(), 24, lat, lng, alt, 10);
                p.on(70, "第二颗");
                res[1] = sb.passes(System.currentTimeMillis(), 24, lat, lng, alt, 10);
                p.on(100, "完成");
            }
        }, new Runnable() {
            @Override public void run() {
                show(sa, sb, res[0], res[1]);
            }
        }, new Main.TaskFail() {
            @Override public void run(String msg) { Ui.alert(app, "算失败", msg); }
        });
    }

    private void show(Sat sa, Sat sb, List<Sat.Pass> pa, List<Sat.Pass> pb) {
        StringBuilder a = new StringBuilder(sa.name + "：");
        StringBuilder b = new StringBuilder(sb.name + "：");
        if (pa == null || pa.isEmpty()) a.append(" 24h 内没有 10° 以上过境");
        else {
            a.append("\n");
            for (int i = 0; i < Math.min(3, pa.size()); i++) a.append("　").append(pa.get(i).toString()).append(i == 0 ? "\n" : "\n");
        }
        if (pb == null || pb.isEmpty()) b.append(" 24h 内没有 10° 以上过境");
        else {
            b.append("\n");
            for (int i = 0; i < Math.min(3, pb.size()); i++) b.append("　").append(pb.get(i).toString()).append("\n");
        }
        outA.setText(a.toString().trim());
        outB.setText(b.toString().trim());

        if (pa != null && !pa.isEmpty() && pb != null && !pb.isEmpty()) {
            Sat.Pass x = pa.get(0), y = pb.get(0);
            Sat.Pass first = x.aos <= y.aos ? x : y;
            String who = x.aos <= y.aos ? sa.name : sb.name;
            long gap = Math.abs(x.aos - y.aos) / 60000;
            outCmp.setText("先来的是 " + who + "（" + Tools.stamp(first.aos) + "），两颗星第一趟相差 " + gap
                    + " 分钟。仰角高的那趟通信窗口更好。");
        } else {
            outCmp.setText("24 小时内至少一颗星没有够高的过境，换个仰角下限或延长天数再看。");
        }
        outA.setTextColor(Theme.TEXT);
        outB.setTextColor(Theme.TEXT);
    }

    private Sat parseOne(String text) {
        if (text == null) return null;
        String[] lines = text.replace("\r", "").split("\n");
        String name = "", l1 = null, l2 = null;
        for (String raw : lines) {
            String s = raw.trim();
            if (s.isEmpty()) continue;
            if (s.startsWith("1 ") && l1 == null) l1 = s;
            else if (s.startsWith("2 ") && l2 == null) l2 = s;
            else if (name.isEmpty() && l1 == null) name = s;
        }
        if (l1 == null || l2 == null) return null;
        return Sat.fromTle(name, l1, l2);
    }

    /** 剪贴板里没填的那一栏就先填第一栏，再按一次填第二栏。 */
    private void pasteTle() {
        String t;
        try {
            android.content.ClipboardManager cm = (android.content.ClipboardManager)
                    app.getSystemService(android.content.Context.CLIPBOARD_SERVICE);
            if (cm == null || cm.getPrimaryClip() == null || cm.getPrimaryClip().getItemCount() == 0) {
                Ui.toast(app, "剪贴板是空的");
                return;
            }
            t = String.valueOf(cm.getPrimaryClip().getItemAt(0).coerceToText(app));
        } catch (Exception e) {
            Ui.toast(app, "读剪贴板失败：" + e.getMessage());
            return;
        }
        if (t == null || t.trim().isEmpty()) {
            Ui.toast(app, "剪贴板是空的");
            return;
        }
        String name = "";
        String l1 = null, l2 = null;
        for (String raw : t.replace("\r", "").split("\n")) {
            String v = raw.trim();
            if (v.isEmpty()) continue;
            if (v.startsWith("1 ") && l1 == null) l1 = v;
            else if (v.startsWith("2 ") && l2 == null) l2 = v;
            else if (name.isEmpty() && l1 == null) name = v;
        }
        if (l1 == null || l2 == null) {
            Ui.alert(app, "剪贴板里不是 TLE", "要能凑出名字 + 以 1 开头那一行 + 以 2 开头那一行。三行整段复制再粘。");
            return;
        }
        String block = (name.isEmpty() ? "NO NAME" : name) + "\n" + l1 + "\n" + l2;
        if (aTle.getText().toString().trim().isEmpty()) {
            aTle.setText(block);
            Ui.toast(app, "已填第一颗，再粘第二颗");
        } else {
            bTle.setText(block);
            Ui.toast(app, "两颗都填好了");
        }
    }
}
