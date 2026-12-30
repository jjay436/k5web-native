package com.k5web.app;

import android.view.View;
import android.widget.LinearLayout;
import android.widget.TextView;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

/** 卫星过境：在线星历 → 算过境 → 写进电台的卫星频道。 */
public class SatellitePage extends Page {
    private final List<Sat> sats = new ArrayList<Sat>();
    private Sat selected;
    private List<Sat.Pass> passes = new ArrayList<Sat.Pass>();
    private Sat.Pass chosen;

    private TextView satRow, passRow, status;
    private android.widget.EditText lngIn, latIn, altIn, txIn, rxIn, txToneIn, rxToneIn;

    public SatellitePage(Main app) {
        super(app);
    }

    @Override
    public String title() {
        return "卫星过境";
    }

    @Override
    protected View build() {
        LinearLayout body = Ui.pageBody(app);

        // 位置
        LinearLayout c0 = Ui.card(app);
        c0.addView(Ui.text(app, "我的位置", 15, Theme.TEXT, true));
        TextView d0 = Ui.text(app, "过境计算要用精确经纬度。填好后会记住。", 12.5f, Theme.SUB, false);
        d0.setPadding(0, Theme.dp(app, 4), 0, 0);
        c0.addView(d0);
        lngIn = numField(c0, "经度（东经为正）", String.format(Locale.US, "%.5f", Data.satLng));
        latIn = numField(c0, "纬度（北纬为正）", String.format(Locale.US, "%.5f", Data.satLat));
        altIn = numField(c0, "海拔（米）", String.valueOf(Math.round(Data.satAlt)));
        TextView loc = Ui.chip(app, "填我当前位置", Theme.PRIMARY, Theme.SOFT);
        LinearLayout.LayoutParams llp = new LinearLayout.LayoutParams(-2, Theme.dp(app, 34));
        llp.topMargin = Theme.dp(app, 8);
        c0.addView(loc, llp);
        loc.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) { fillLocation(); }
        });
        body.addView(c0, Ui.cardLp(app, 0));

        // 卫星
        LinearLayout c1 = Ui.card(app);
        c1.addView(Ui.text(app, "卫星", 15, Theme.TEXT, true));
        satRow = Ui.text(app, sats.isEmpty() ? "还没拉取星历" : "点这里选卫星（" + sats.size() + " 颗）", 13, Theme.SUB, false);
        satRow.setPadding(0, Theme.dp(app, 8), 0, Theme.dp(app, 8));
        satRow.setBackground(Theme.pressable(app, Theme.INPUT, 0xFFEDEEF0, Theme.INPUT, 10));
        satRow.setGravity(android.view.Gravity.CENTER_VERTICAL);
        satRow.setPadding(Theme.dp(app, 12), Theme.dp(app, 12), Theme.dp(app, 12), Theme.dp(app, 12));
        c1.addView(satRow);
        satRow.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) { chooseSat(); }
        });
        TextView load = Ui.chip(app, "拉取在线星历", Theme.PRIMARY, Theme.SOFT);
        LinearLayout.LayoutParams l2 = new LinearLayout.LayoutParams(-2, Theme.dp(app, 34));
        l2.topMargin = Theme.dp(app, 8);
        c1.addView(load, l2);
        load.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) { loadTle(); }
        });
        body.addView(c1, Ui.cardLp(app, 12));

        // 过境
        LinearLayout c2 = Ui.card(app);
        c2.addView(Ui.text(app, "过境", 15, Theme.TEXT, true));
        passRow = Ui.text(app, "先算一次过境", 13, Theme.SUB, false);
        passRow.setBackground(Theme.pressable(app, Theme.INPUT, 0xFFEDEEF0, Theme.INPUT, 10));
        passRow.setGravity(android.view.Gravity.CENTER_VERTICAL);
        passRow.setPadding(Theme.dp(app, 12), Theme.dp(app, 12), Theme.dp(app, 12), Theme.dp(app, 12));
        LinearLayout.LayoutParams p2 = new LinearLayout.LayoutParams(-1, -2);
        p2.topMargin = Theme.dp(app, 8);
        c2.addView(passRow, p2);
        passRow.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) { choosePass(); }
        });
        TextView calc = Ui.chip(app, "算未来 24 小时过境", Theme.PRIMARY, Theme.SOFT);
        LinearLayout.LayoutParams l3 = new LinearLayout.LayoutParams(-2, Theme.dp(app, 34));
        l3.topMargin = Theme.dp(app, 8);
        c2.addView(calc, l3);
        calc.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) { compute(); }
        });
        body.addView(c2, Ui.cardLp(app, 12));

        // 频率
        LinearLayout c3 = Ui.card(app);
        c3.addView(Ui.text(app, "频率与亚音", 15, Theme.TEXT, true));
        txIn = numField(c3, "上行频率（MHz，手台发射）", "145.850");
        rxIn = numField(c3, "下行频率（MHz，手台接收）", "435.800");
        txToneIn = numField(c3, "上行亚音（Hz，0 = 关）", "0");
        rxToneIn = numField(c3, "下行亚音（Hz，0 = 关）", "0");
        body.addView(c3, Ui.cardLp(app, 12));

        LinearLayout c4 = Ui.card(app);
        TextView go = Ui.button(app, "写入电台卫星频道", true);
        c4.addView(go, new LinearLayout.LayoutParams(-1, Theme.dp(app, 44)));
        TextView tip = Ui.text(app, "会把卫星名、过境起止、时长、亚音与整段多普勒表写进电台，手台按时间自动追频。写完电台自己重启。", 12, Theme.SUB, false);
        tip.setPadding(0, Theme.dp(app, 8), 0, 0);
        c4.addView(tip);
        go.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) { doWrite(); }
        });
        body.addView(c4, Ui.cardLp(app, 12));

        status = Ui.text(app, "", 12, Theme.SUB, false);
        status.setVisibility(View.GONE);
        body.addView(status, Ui.cardLp(app, 12));

        return Ui.scroll(app, body);
    }

    private android.widget.EditText numField(LinearLayout parent, String label, String value) {
        android.widget.EditText e = Ui.number(app, "");
        e.setText(value);
        parent.addView(Ui.field(app, label, e));
        return e;
    }

    private void fillLocation() {
        try {
            double[] p = app.lastLocation();
            if (p == null) {
                Ui.alert(app, "拿不到定位", "手机没给定位权限，或者没开 GPS。请在系统设置里允许本 App 定位，或手动填经纬度。");
                return;
            }
            lngIn.setText(String.format(Locale.US, "%.5f", p[1]));
            latIn.setText(String.format(Locale.US, "%.5f", p[0]));
            Ui.toast(app, "已填入当前位置");
        } catch (Exception e) {
            Ui.alert(app, "拿不到定位", String.valueOf(e.getMessage()));
        }
    }

    private double num(android.widget.EditText e, double def) {
        try {
            String s = e.getText().toString().trim();
            if (s.isEmpty()) return def;
            return Double.parseDouble(s);
        } catch (Exception ex) {
            return def;
        }
    }

    private void log(String s) {
        status.setVisibility(View.VISIBLE);
        status.setText(s);
    }

    private void loadTle() {
        app.runTask("拉取在线星历", new Main.Task() {
            @Override
            public void run(Main.Progress p) throws Exception {
                p.on(5, "请求 CelesTrak");
                String json = http("https://celestrak.org/NORAD/elements/gp.php?GROUP=amateur&FORMAT=tle");
                final List<Sat> got = parseTle(json);
                if (got.isEmpty()) throw new Exception("星历没拉到（可能被限流）。稍等一会儿再点一次。");
                p.on(90, "解析 " + got.size() + " 颗");
                sats.clear();
                sats.addAll(got);
                p.on(100, "完成");
            }
        }, new Runnable() {
            @Override
            public void run() {
                satRow.setText("点这里选卫星（" + sats.size() + " 颗）");
                Ui.toast(app, "拉到 " + sats.size() + " 颗卫星");
            }
        });
    }

    private List<Sat> parseTle(String text) {
        List<Sat> out = new ArrayList<Sat>();
        String[] lines = text.replace("\r", "").split("\n");
        for (int i = 0; i + 2 < lines.length; i++) {
            String nm = lines[i].trim();
            String l1 = lines[i + 1];
            String l2 = lines[i + 2];
            if (l1.startsWith("1 ") && l2.startsWith("2 ")) {
                Sat s = Sat.fromTle(nm, l1, l2);
                if (s != null) out.add(s);
                i += 2;
            }
        }
        return out;
    }

    private void chooseSat() {
        if (sats.isEmpty()) {
            Ui.alert(app, "先拉星历", "点「拉取在线星历」，拉完再选卫星。");
            return;
        }
        final String[] names = new String[sats.size()];
        for (int i = 0; i < sats.size(); i++) names[i] = sats.get(i).name;
        new android.app.AlertDialog.Builder(app)
                .setTitle("选择卫星")
                .setItems(names, new android.content.DialogInterface.OnClickListener() {
                    @Override
                    public void onClick(android.content.DialogInterface d, int which) {
                        selected = sats.get(which);
                        satRow.setText(selected.name + "（NORAD " + selected.norad + "）");
                        passes.clear();
                        chosen = null;
                        passRow.setText("算一次过境");
                    }
                }).show();
    }

    private void compute() {
        if (selected == null) {
            Ui.alert(app, "先选卫星", "在上面的卫星列表里选一颗。");
            return;
        }
        final double lng = num(lngIn, 0), lat = num(latIn, 0), alt = num(altIn, 0);
        app.runTask("算过境", new Main.Task() {
            @Override
            public void run(Main.Progress p) throws Exception {
                p.on(10, "推算轨道");
                List<Sat.Pass> r = selected.passes(System.currentTimeMillis(), 24, lat, lng, alt / 1000.0, 10);
                p.on(95, r.size() + " 次过境");
                passes.clear();
                passes.addAll(r);
            }
        }, new Runnable() {
            @Override
            public void run() {
                if (passes.isEmpty()) {
                    passRow.setText("24 小时内没有 10° 以上的过境");
                    return;
                }
                chosen = passes.get(0);
                passRow.setText(passes.size() + " 次过境，已选最近一次：" + chosen.toString());
                Ui.toast(app, "算到 " + passes.size() + " 次过境");
            }
        });
    }

    private void choosePass() {
        if (passes.isEmpty()) return;
        final String[] items = new String[passes.size()];
        for (int i = 0; i < passes.size(); i++) items[i] = passes.get(i).toString();
        new android.app.AlertDialog.Builder(app)
                .setTitle("选择过境")
                .setItems(items, new android.content.DialogInterface.OnClickListener() {
                    @Override
                    public void onClick(android.content.DialogInterface d, int which) {
                        chosen = passes.get(which);
                        passRow.setText(chosen.toString());
                    }
                }).show();
    }

    private void doWrite() {
        if (selected == null) {
            Ui.alert(app, "先选卫星", "选好卫星、算好过境再写。");
            return;
        }
        if (chosen == null) {
            Ui.alert(app, "先选过境", "点过境框选一次过境时间。");
            return;
        }
        if (!app.connected || app.cfg == null) {
            Ui.alert(app, "先连电台", "点首页的连接，读到手台版本再写卫星。");
            return;
        }
        if (!app.cfg.sat) {
            Ui.alert(app, "这个版本没有卫星功能", "当前固件不带卫星频道表，写进去也用不了。");
            return;
        }
        final double lng = num(lngIn, 0), lat = num(latIn, 0), alt = num(altIn, 0);
        final double tx = num(txIn, 0), rx = num(rxIn, 0);
        final double txTone = num(txToneIn, 0), rxTone = num(rxToneIn, 0);
        Ui.confirm(app, "写入卫星频道",
                "卫星：" + selected.name + "\n过境：" + chosen.toString() + "\n会写 0x2BA0 一段和 0x1E200 的多普勒表，写完电台自己重启。",
                "开始写入", new Ui.OnConfirm() {
                    @Override
                    public void run() {
                        app.connect(new Runnable() {
                            @Override
                            public void run() {
                                app.runTask("写卫星频道", new Main.Task() {
                                    @Override
                                    public void run(Main.Progress p) throws Exception {
                                        p.on(2, "准备");
                                        app.proto.eepromInit();
                                        app.proto.protocol = app.cfg.uart;

                                        // 卫星名（10 字节）
                                        byte[] name = new byte[10];
                                        byte[] nb = selected.name.getBytes("US-ASCII");
                                        System.arraycopy(nb, 0, name, 0, Math.min(9, nb.length));
                                        app.proto.eepromWrite(0x2BA0, name, 10);
                                        p.on(10, "写名字");

                                        // 过境起止
                                        int[] aos = parts(chosen.aos);
                                        int[] los = parts(chosen.los);
                                        writeOne(0x2BAA, aos[0]);
                                        writeOne(0x2BAB, aos[1]);
                                        writeOne(0x2BAC, aos[2]);
                                        writeOne(0x2BAD, aos[3]);
                                        writeOne(0x2BAE, aos[4]);
                                        writeOne(0x2BAF, aos[5]);
                                        writeOne(0x2BB0, los[0]);
                                        writeOne(0x2BB1, los[1]);
                                        writeOne(0x2BB2, los[2]);
                                        writeOne(0x2BB3, los[3]);
                                        writeOne(0x2BB4, los[4]);
                                        writeOne(0x2BB5, los[5]);
                                        p.on(20, "写过境时间");

                                        // 时长（秒）
                                        int dur = (int) ((chosen.los - chosen.aos) / 1000);
                                        app.proto.eepromWrite(0x2BB6, le(dur, 2), 2);
                                        // 亚音
                                        app.proto.eepromWrite(0x2BB8, le((int) Math.round(txTone * 10), 2), 2);
                                        app.proto.eepromWrite(0x2BBA, le((int) Math.round(rxTone * 10), 2), 2);
                                        // 起始时间（相对 2000-01-01）
                                        long base = 0;
                                        java.util.Calendar c = java.util.Calendar.getInstance();
                                        c.set(2000, 0, 1, 0, 0, 0);
                                        c.set(java.util.Calendar.MILLISECOND, 0);
                                        base = c.getTimeInMillis();
                                        int rel = (int) ((chosen.aos - base) / 1000);
                                        app.proto.eepromWrite(0x2BBC, le(rel, 4), 4);
                                        p.on(28, "写时间基准");

                                        // 多普勒表
                                        List<double[]> dop = selected.doppler(chosen.aos, chosen.los, lat, lng, alt / 1000.0);
                                        byte[] table = new byte[0x1E00];
                                        int o = 0;
                                        for (int i = 0; i < dop.size() * 2 && o + 8 <= table.length; i++) {
                                            double[] d = dop.get(i / 2);
                                            double k = d[0];
                                            double f = (i % 2 == 0) ? tx : rx;
                                            long v = Math.round((f * 1e6 + k * f * 1e6) / 10);
                                            byte[] b = le((int) v, 4);
                                            System.arraycopy(b, 0, table, o, 4);
                                            o += 4;
                                        }
                                        for (int i = 0x1E200; i < 0x1E200 + table.length; i += 0x40) {
                                            int n = Math.min(0x40, 0x1E200 + table.length - i);
                                            byte[] d = new byte[n];
                                            System.arraycopy(table, i - 0x1E200, d, 0, n);
                                            app.proto.eepromWrite(i, d, n);
                                            p.on(30 + (i - 0x1E200) * 65 / table.length, "写多普勒表");
                                        }
                                        p.on(97, "同步时间");
                                        app.proto.rtcSync();
                                        p.on(99, "重启电台");
                                        app.proto.reboot();
                                    }
                                }, new Runnable() {
                                    @Override
                                    public void run() {
                                        log("写入完成：" + selected.name + " " + Tools.stampFull(chosen.aos));
                                        Ui.alert(app, "写入完成", "卫星频道已写入，电台会自己重启。重启后进卫星频道就能按时间自动追频。");
                                    }
                                });
                            }
                        });
                    }
                });
    }

    private void writeOne(int addr, int v) throws java.io.IOException {
        app.proto.eepromWrite(addr, new byte[]{(byte) (v & 0xFF)}, 1);
    }

    private byte[] le(int v, int n) {
        byte[] b = new byte[n];
        long x = v & 0xFFFFFFFFL;
        for (int i = 0; i < n; i++) b[i] = (byte) ((x >> (8 * i)) & 0xFF);
        return b;
    }

    /** 把毫秒时间拆成 年(2位)/月/日/时/分/秒。 */
    private int[] parts(long ms) {
        java.util.Calendar c = java.util.Calendar.getInstance();
        c.setTimeInMillis(ms);
        return new int[]{c.get(java.util.Calendar.YEAR) % 100, c.get(java.util.Calendar.MONTH) + 1,
                c.get(java.util.Calendar.DAY_OF_MONTH), c.get(java.util.Calendar.HOUR_OF_DAY),
                c.get(java.util.Calendar.MINUTE), c.get(java.util.Calendar.SECOND)};
    }

    private String http(String url) throws java.io.IOException {
        java.net.HttpURLConnection c = (java.net.HttpURLConnection) new java.net.URL(url).openConnection();
        c.setConnectTimeout(10000);
        c.setReadTimeout(15000);
        c.setRequestProperty("User-Agent", "Mozilla/5.0 k5app");
        int code = c.getResponseCode();
        if (code != 200) throw new java.io.IOException("服务器返回 " + code);
        java.io.InputStream in = c.getInputStream();
        byte[] b = FileFw.readAll(in);
        in.close();
        return new String(b, "UTF-8");
    }
}
