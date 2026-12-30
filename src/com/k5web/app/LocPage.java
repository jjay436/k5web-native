package com.k5web.app;

import android.content.ClipData;
import android.content.ClipboardManager;
import android.content.Context;
import android.location.Location;
import android.location.LocationManager;
import android.view.View;
import android.widget.EditText;
import android.widget.LinearLayout;
import android.widget.TextView;

/**
 * 台站坐标：读手机 GPS，把经纬度/海拔传给 k5web 的卫星页（网页版扫码 satloc 那条路），
 * 也可以直接复制坐标粘到别处。
 */
public class LocPage extends Page {
    private TextView lngText, latText, altText, stateText;
    private EditText uuidInput;

    public LocPage(Main app) {
        super(app);
    }

    @Override
    public String title() {
        return "台站坐标";
    }

    @Override
    protected View build() {
        LinearLayout body = Ui.pageBody(app);

        LinearLayout c0 = Ui.card(app);
        c0.addView(Ui.text(app, "当前坐标", 15, Theme.TEXT, true));
        TextView d = Ui.text(app, "用手机 GPS 取一次位置，算卫星过境和多普勒时用得上。", 12.5f, Theme.SUB, false);
        d.setPadding(0, Theme.dp(app, 4), 0, Theme.dp(app, 8));
        c0.addView(d);

        lngText = Ui.text(app, "经度：—", 14, Theme.TEXT, false);
        latText = Ui.text(app, "纬度：—", 14, Theme.TEXT, false);
        altText = Ui.text(app, "海拔：—", 14, Theme.TEXT, false);
        c0.addView(lngText);
        c0.addView(latText);
        c0.addView(altText);

        LinearLayout ops = Ui.row(app);
        LinearLayout.LayoutParams olp = new LinearLayout.LayoutParams(-1, -2);
        olp.topMargin = Theme.dp(app, 12);
        ops.setLayoutParams(olp);
        TextView get = Ui.primaryChip(app, "取 GPS 定位");
        TextView copy = Ui.chip(app, "复制坐标", Theme.TEXT, Theme.INPUT);
        LinearLayout.LayoutParams a = new LinearLayout.LayoutParams(0, Theme.dp(app, 38), 1f);
        a.rightMargin = Theme.dp(app, 6);
        get.setLayoutParams(a);
        LinearLayout.LayoutParams b = new LinearLayout.LayoutParams(0, Theme.dp(app, 38), 1f);
        b.leftMargin = Theme.dp(app, 6);
        copy.setLayoutParams(b);
        get.setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) { grab(); }
        });
        copy.setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) { copyIt(); }
        });
        ops.addView(get);
        ops.addView(copy);
        c0.addView(ops);
        body.addView(c0, Ui.cardLp(app, 0));

        LinearLayout c1 = Ui.card(app);
        c1.addView(Ui.text(app, "传给网页版卫星页", 15, Theme.TEXT, true));
        TextView t = Ui.text(app, "电脑上打开卫星页点「扫码定位」会得到一个会话号，填进下面再上传，网页那边就能收到这台手机的坐标。",
                12.5f, Theme.SUB, false);
        t.setPadding(0, Theme.dp(app, 4), 0, 0);
        c1.addView(t);

        uuidInput = Ui.input(app, "会话号（网页上那串 uuid）");
        c1.addView(Ui.field(app, "会话号", uuidInput));

        TextView up = Ui.button(app, "上传坐标到网页", true);
        LinearLayout.LayoutParams ulp = new LinearLayout.LayoutParams(-1, Theme.dp(app, 46));
        ulp.topMargin = Theme.dp(app, 12);
        up.setLayoutParams(ulp);
        up.setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) { upload(); }
        });
        c1.addView(up);

        stateText = Ui.text(app, "", 12.5f, Theme.SUB, false);
        stateText.setPadding(0, Theme.dp(app, 8), 0, 0);
        c1.addView(stateText);
        body.addView(c1, Ui.cardLp(app, 12));

        return Ui.scroll(app, body);
    }

    @Override
    public void onShow() {
        if (Data.satLat != 0 || Data.satLng != 0) refresh();
    }

    private void refresh() {
        lngText.setText(String.format(java.util.Locale.US, "经度：%.6f", Data.satLng));
        latText.setText(String.format(java.util.Locale.US, "纬度：%.6f", Data.satLat));
        altText.setText(String.format(java.util.Locale.US, "海拔：%.0f m", Data.satAlt));
    }

    private void grab() {
        stateText.setText("正在取位置…");
        try {
            final LocationManager lm = (LocationManager) app.getSystemService(Context.LOCATION_SERVICE);
            Location last = null;
            for (String p : lm.getProviders(true)) {
                Location l = lm.getLastKnownLocation(p);
                if (l != null && (last == null || l.getTime() > last.getTime())) last = l;
            }
            if (last != null) {
                Data.satLng = last.getLongitude();
                Data.satLat = last.getLatitude();
                Data.satAlt = last.hasAltitude() ? last.getAltitude() : 0;
                refresh();
                stateText.setText("已取到最近一次定位。");
                return;
            }
            lm.requestSingleUpdate(LocationManager.NETWORK_PROVIDER, new android.location.LocationListener() {
                @Override public void onLocationChanged(Location l) {
                    Data.satLng = l.getLongitude();
                    Data.satLat = l.getLatitude();
                    Data.satAlt = l.hasAltitude() ? l.getAltitude() : 0;
                    app.runOnUiThread(new Runnable() {
                        @Override public void run() {
                            refresh();
                            stateText.setText("定位成功。");
                        }
                    });
                }
                @Override public void onStatusChanged(String p, int s, android.os.Bundle b) { }
                @Override public void onProviderEnabled(String p) { }
                @Override public void onProviderDisabled(String p) { }
            }, app.getMainLooper());
        } catch (SecurityException e) {
            stateText.setText("没有定位权限，去系统设置里给「K5 写频」开位置权限。");
        } catch (Exception e) {
            stateText.setText("取位置失败：" + e.getMessage());
        }
    }

    private void copyIt() {
        try {
            ClipboardManager cm = (ClipboardManager) app.getSystemService(Context.CLIPBOARD_SERVICE);
            String s = String.format(java.util.Locale.US, "%.6f,%.6f,%.0f", Data.satLng, Data.satLat, Data.satAlt);
            cm.setPrimaryClip(ClipData.newPlainText("坐标", s));
            Ui.toast(app, "已复制：" + s);
        } catch (Exception e) {
            Ui.toast(app, "复制失败");
        }
    }

    private void upload() {
        final String uuid = uuidInput.getText() == null ? "" : uuidInput.getText().toString().trim();
        if (uuid.isEmpty()) {
            Ui.alert(app, "还差会话号", "先在电脑网页上点「扫码定位」拿到会话号，再填进来。");
            return;
        }
        if (Data.satLat == 0 && Data.satLng == 0) {
            Ui.alert(app, "还没有坐标", "先点「取 GPS 定位」。");
            return;
        }
        app.runTask("上传坐标", new Main.Task() {
            @Override public void run(Main.Progress p) throws Exception {
                p.on(30, "发给服务器");
                String body = "{\"func\":0,\"uuid\":\"" + uuid + "\",\"cache\":"
                        + "\"[" + String.format(java.util.Locale.US, "%f,%f,%f", Data.satLng, Data.satLat, Data.satAlt) + "]\"}";
                Net.postJson("https://k5.vicicode.cn/api/lol", body);
                p.on(100, "完成");
                app.runOnUiThread(new Runnable() {
                    @Override public void run() { stateText.setText("已上传，回电脑网页点「已扫码上传」就能拿到坐标。"); }
                });
            }
        }, null, new Main.TaskFail() {
            @Override public void run(String msg) { stateText.setText("上传失败：" + msg); }
        });
    }
}
