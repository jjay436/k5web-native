package com.k5web.app;

import android.graphics.Bitmap;
import android.graphics.BitmapFactory;
import android.view.View;
import android.widget.LinearLayout;
import android.widget.TextView;

import java.io.File;
import java.io.FileOutputStream;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;

/**
 * 在线工坊：信道包 / 开机图 / 固件，三张公开榜单（和 k5web 网站同一套接口，不用登录只看公开内容）。
 * 「下载」存到 Download/K5工坊；「使用」直接把内容装进对应的页面，不用来回选文件。
 */
public class WorkshopPage extends Page {
    private static final String HOST = "https://k5ws.vicicode.cn";
    private static final int KIND_CHANNEL = 0, KIND_IMAGE = 1, KIND_FW = 2;

    private static class Item {
        String title = "", desc = "", author = "", date = "", path = "";
        int star;
    }

    private int kind = KIND_CHANNEL;
    private int pageNo = 1;
    private String keyword = "";
    private final List<Item> items = new ArrayList<Item>();

    private LinearLayout listBox;
    private TextView moreBtn;
    private TextView emptyText;
    private TextView tabCh, tabImg, tabFw;
    private android.widget.EditText search;

    public WorkshopPage(Main app) {
        super(app);
    }

    @Override
    public String title() {
        return "在线工坊";
    }

    @Override
    protected View build() {
        LinearLayout body = Ui.pageBody(app);

        LinearLayout intro = Ui.card(app);
        intro.addView(Ui.text(app, "别人分享的信道包、开机图、固件", 15, Theme.TEXT, true));
        TextView d = Ui.text(app, "内容来自 k5web 公开榜单，点「使用」直接装进 App，点「下载」存到 Download/K5工坊。", 12.5f, Theme.SUB, false);
        d.setPadding(0, Theme.dp(app, 6), 0, 0);
        intro.addView(d);
        body.addView(intro, Ui.cardLp(app, 0));

        LinearLayout tabs = Ui.row(app);
        tabs.setPadding(0, Theme.dp(app, 12), 0, 0);
        tabCh = Ui.chip(app, "信道包", 0xFFFFFFFF, Theme.PRIMARY);
        tabImg = Ui.chip(app, "开机图", Theme.TEXT, Theme.INPUT);
        tabFw = Ui.chip(app, "固件", Theme.TEXT, Theme.INPUT);
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(0, -2, 1f);
        lp.rightMargin = Theme.dp(app, 6);
        tabCh.setLayoutParams(lp);
        LinearLayout.LayoutParams lp2 = new LinearLayout.LayoutParams(0, -2, 1f);
        lp2.leftMargin = Theme.dp(app, 3);
        lp2.rightMargin = Theme.dp(app, 3);
        tabImg.setLayoutParams(lp2);
        LinearLayout.LayoutParams lp3 = new LinearLayout.LayoutParams(0, -2, 1f);
        lp3.leftMargin = Theme.dp(app, 6);
        tabFw.setLayoutParams(lp3);
        tabCh.setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) { switchKind(KIND_CHANNEL); }
        });
        tabImg.setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) { switchKind(KIND_IMAGE); }
        });
        tabFw.setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) { switchKind(KIND_FW); }
        });
        tabs.addView(tabCh);
        tabs.addView(tabImg);
        tabs.addView(tabFw);
        body.addView(tabs);

        LinearLayout sr = Ui.row(app);
        sr.setPadding(0, Theme.dp(app, 10), 0, 0);
        search = Ui.input(app, "搜标题关键词");
        LinearLayout.LayoutParams slp = new LinearLayout.LayoutParams(0, -2, 1f);
        slp.rightMargin = Theme.dp(app, 8);
        search.setLayoutParams(slp);
        TextView go = Ui.chip(app, "搜索", 0xFFFFFFFF, Theme.PRIMARY);
        go.setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) {
                keyword = search.getText() == null ? "" : search.getText().toString().trim();
                reload();
            }
        });
        sr.addView(search);
        sr.addView(go);
        body.addView(sr);

        emptyText = Ui.text(app, "正在拉列表…", 13, Theme.SUB, false);
        LinearLayout holder = Ui.cardBare(app);
        holder.addView(emptyText, Ui.lp(-1, -2));

        listBox = Ui.column(app);
        body.addView(holder, Ui.cardLp(app, 12));
        body.addView(listBox);

        moreBtn = Ui.button(app, "加载更多", false);
        LinearLayout.LayoutParams mlp = new LinearLayout.LayoutParams(-1, Theme.dp(app, 44));
        mlp.topMargin = Theme.dp(app, 12);
        moreBtn.setLayoutParams(mlp);
        moreBtn.setVisibility(View.GONE);
        moreBtn.setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) { loadPage(pageNo + 1, true); }
        });
        body.addView(moreBtn);

        return Ui.scroll(app, body);
    }

    @Override
    public void onShow() {
        if (items.isEmpty()) reload();
    }

    private void switchKind(int k) {
        if (kind == k) return;
        kind = k;
        tabCh.setBackground(Theme.pressable(app, k == KIND_CHANNEL ? Theme.PRIMARY : Theme.INPUT,
                Theme.alpha(k == KIND_CHANNEL ? Theme.PRIMARY : Theme.INPUT, 0.75f),
                Theme.alpha(k == KIND_CHANNEL ? Theme.PRIMARY : Theme.INPUT, 0.5f), 9));
        tabCh.setTextColor(k == KIND_CHANNEL ? 0xFFFFFFFF : Theme.TEXT);
        tabImg.setBackground(Theme.pressable(app, k == KIND_IMAGE ? Theme.PRIMARY : Theme.INPUT,
                Theme.alpha(k == KIND_IMAGE ? Theme.PRIMARY : Theme.INPUT, 0.75f),
                Theme.alpha(k == KIND_IMAGE ? Theme.PRIMARY : Theme.INPUT, 0.5f), 9));
        tabImg.setTextColor(k == KIND_IMAGE ? 0xFFFFFFFF : Theme.TEXT);
        tabFw.setBackground(Theme.pressable(app, k == KIND_FW ? Theme.PRIMARY : Theme.INPUT,
                Theme.alpha(k == KIND_FW ? Theme.PRIMARY : Theme.INPUT, 0.75f),
                Theme.alpha(k == KIND_FW ? Theme.PRIMARY : Theme.INPUT, 0.5f), 9));
        tabFw.setTextColor(k == KIND_FW ? 0xFFFFFFFF : Theme.TEXT);
        reload();
    }

    private void reload() {
        items.clear();
        listBox.removeAllViews();
        moreBtn.setVisibility(View.GONE);
        emptyText.setVisibility(View.VISIBLE);
        emptyText.setText("正在拉列表…");
        loadPage(1, false);
    }

    private String apiPath() {
        if (kind == KIND_CHANNEL) return "/api/channel/index";
        if (kind == KIND_IMAGE) return "/api/image/index";
        return "/api/firmware/index";
    }

    private int pageSize() {
        return kind == KIND_IMAGE ? 24 : 12;
    }

    private void loadPage(final int page, final boolean append) {
        final String url = HOST + apiPath() + "?server=1&limit=" + pageSize() + "&page=" + page
                + "&title=" + java.net.URLEncoder.encode(keyword == null ? "" : keyword) + "&t=" + System.currentTimeMillis();
        new Thread(new Runnable() {
            @Override
            public void run() {
                String err = null;
                final List<Item> got = new ArrayList<Item>();
                try {
                    Map<String, Object> root = Json.object(Net.get(url));
                    Map<String, Object> data = Json.obj(root.get("data"));
                    List<Object> list = Json.list(data.get("list"));
                    for (Object o : list) {
                        Map<String, Object> m = Json.obj(o);
                        Item it = new Item();
                        it.title = Json.str(m.get("title"));
                        it.desc = Json.str(m.get("desc")).replace("\r", "");
                        it.author = Json.str(Json.obj(m.get("user")).get("nickname"));
                        it.date = Json.str(m.get("create_time_text"));
                        it.star = (int) num(Json.str(m.get("star")));
                        it.path = kind == KIND_IMAGE ? Json.str(m.get("image")) : Json.str(m.get("file"));
                        got.add(it);
                    }
                } catch (final Exception e) {
                    err = e.getMessage();
                }
                final String ferr = err;
                app.runOnUiThread(new Runnable() {
                    @Override
                    public void run() {
                        if (ferr != null) {
                            emptyText.setVisibility(View.VISIBLE);
                            emptyText.setText("列表没拉到：" + ferr + "\n检查网络再点「搜索」重试。");
                            return;
                        }
                        pageNo = page;
                        if (!append) items.clear();
                        items.addAll(got);
                        emptyText.setVisibility(items.isEmpty() ? View.VISIBLE : View.GONE);
                        if (items.isEmpty()) emptyText.setText("这个榜单现在还没有内容。");
                        renderItems(append && got.size() > 0);
                        moreBtn.setVisibility(got.size() >= pageSize() ? View.VISIBLE : View.GONE);
                    }
                });
            }
        }).start();
    }

    private void renderItems(boolean append) {
        if (!append) listBox.removeAllViews();
        int from = append ? Math.max(0, items.size() - 1) : 0;
        // 从头重画更稳：条目数不多，直接全量重建
        listBox.removeAllViews();
        for (int i = 0; i < items.size(); i++) {
            listBox.addView(itemCard(items.get(i)), Ui.cardLp(app, i == 0 ? 12 : 10));
        }
    }

    private View itemCard(final Item it) {
        LinearLayout c = Ui.card(app);
        TextView t = Ui.text(app, it.title, 15, Theme.TEXT, true);
        c.addView(t);
        TextView meta = Ui.text(app, (it.author.isEmpty() ? "匿名" : it.author) + " · "
                + it.date + " · 👍 " + it.star, 12, Theme.SUB, false);
        meta.setPadding(0, Theme.dp(app, 4), 0, 0);
        c.addView(meta);
        if (!it.desc.isEmpty()) {
            TextView d = Ui.text(app, it.desc, 12.5f, Theme.SUB, false);
            d.setMaxLines(3);
            d.setEllipsize(android.text.TextUtils.TruncateAt.END);
            d.setPadding(0, Theme.dp(app, 6), 0, 0);
            c.addView(d);
        }
        LinearLayout ops = Ui.row(app);
        ops.setPadding(0, Theme.dp(app, 10), 0, 0);
        TextView use = Ui.chip(app, kind == KIND_FW ? "装载" : "使用", 0xFFFFFFFF, Theme.PRIMARY);
        TextView dl = Ui.chip(app, "下载", Theme.TEXT, Theme.INPUT);
        LinearLayout.LayoutParams a = new LinearLayout.LayoutParams(0, -2, 1f);
        a.rightMargin = Theme.dp(app, 6);
        use.setLayoutParams(a);
        LinearLayout.LayoutParams b = new LinearLayout.LayoutParams(0, -2, 1f);
        b.leftMargin = Theme.dp(app, 6);
        dl.setLayoutParams(b);
        use.setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) { useIt(it); }
        });
        dl.setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) { download(it); }
        });
        ops.addView(use);
        ops.addView(dl);
        c.addView(ops);
        return c;
    }

    private String fileNameFor(Item it) {
        String ext = kind == KIND_CHANNEL ? ".xlsx" : (kind == KIND_IMAGE ? ".jpg" : ".bin");
        String base = it.title.replaceAll("[\\\\/:*?\"<>|\\s]+", "_");
        if (base.length() > 40) base = base.substring(0, 40);
        if (base.isEmpty()) base = "k5工坊";
        return base + ext;
    }

    private void download(final Item it) {
        final String url = HOST + it.path;
        final String name = fileNameFor(it);
        app.runTask("下载", new Main.Task() {
            @Override public void run(Main.Progress p) throws Exception {
                p.on(10, "连接服务器");
                byte[] data = Net.getBytes(url);
                p.on(70, "写文件");
                File dir = new File("/sdcard/Download/K5工坊");
                if (!dir.exists()) dir.mkdirs();
                File f = new File(dir, name);
                FileOutputStream out = new FileOutputStream(f);
                out.write(data);
                out.close();
                p.on(100, "完成");
                final String path = f.getAbsolutePath();
                final int kb = data.length / 1024;
                app.runOnUiThread(new Runnable() {
                    @Override
                    public void run() {
                        Ui.alert(app, "已下载", "存到 " + path + "\n共 " + kb + " KB。");
                    }
                });
            }
        });
    }

    private void useIt(final Item it) {
        final String url = HOST + it.path;
        if (kind == KIND_CHANNEL) {
            app.runTask("取信道包", new Main.Task() {
                @Override public void run(Main.Progress p) throws Exception {
                    p.on(15, "下载表格");
                    byte[] data = Net.getBytes(url);
                    p.on(65, "解析信道");
                    final int n = ChSheet.importXlsx(data);
                    p.on(100, "完成");
                    app.runOnUiThread(new Runnable() {
                        @Override
                        public void run() {
                            Ui.alert(app, "已导入 " + n + " 条", "「" + it.title + "」已覆盖本地信道列表，"
                                    + "核对无误后点「写入电台」才会刷进电台。");
                            app.push(new ChannelPage(app));
                        }
                    });
                }
            }, null, new Main.TaskFail() {
                @Override public void run(String msg) {
                    Ui.alert(app, "这个信道包读不了", msg);
                }
            });
        } else if (kind == KIND_IMAGE) {
            app.runTask("取开机图", new Main.Task() {
                @Override public void run(Main.Progress p) throws Exception {
                    p.on(20, "下载图片");
                    byte[] data = Net.getBytes(url);
                    p.on(70, "转黑白");
                    Bitmap src = BitmapFactory.decodeByteArray(data, 0, data.length);
                    if (src == null) throw new Exception("这张图解码失败，可能不是 JPG/PNG。");
                    final Bitmap small = Bitmap.createScaledBitmap(src, 128, 64, true);
                    p.on(100, "完成");
                    app.runOnUiThread(new Runnable() {
                        @Override
                        public void run() {
                            ImagePage page = new ImagePage(app);
                            page.loadBitmap(small);
                            app.push(page);
                        }
                    });
                }
            }, null, new Main.TaskFail() {
                @Override public void run(String msg) {
                    Ui.alert(app, "这张图用不了", msg);
                }
            });
        } else {
            app.runTask("取固件", new Main.Task() {
                @Override public void run(Main.Progress p) throws Exception {
                    p.on(20, "下载固件");
                    byte[] data = Net.getBytes(url);
                    p.on(80, "校验");
                    final FlashPage page = new FlashPage(app);
                    final String err = page.loadBytes(data);
                    p.on(100, "完成");
                    app.runOnUiThread(new Runnable() {
                        @Override
                        public void run() {
                            app.push(page);
                            if (err != null) Ui.alert(app, "固件已装载，但有警告", err);
                        }
                    });
                }
            }, null, new Main.TaskFail() {
                @Override public void run(String msg) {
                    Ui.alert(app, "这个固件拿不到", msg);
                }
            });
        }
    }

    private static double num(String s) {
        try {
            return Double.parseDouble(s);
        } catch (Exception e) {
            return 0;
        }
    }
}
