package com.k5web.app;

import android.graphics.Bitmap;
import android.graphics.BitmapFactory;
import android.widget.ImageView;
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
        long size = -1;   // 固件文件真实字节数，-1 表示还没问到
    }

    /** 老版 K5/K6 是 DP32G030，程序区 64KB：超过这个的固件是 V3/K1 那批新硬件专用，装不进来。 */
    private static final long FW_MIN = 32L * 1024;
    private static final long FW_MAX_OLD = 65536L;
    private static final java.util.HashMap<String, Long> SIZES = new java.util.HashMap<String, Long>();
    private static final java.util.concurrent.ExecutorService SIZE_POOL =
            java.util.concurrent.Executors.newFixedThreadPool(4);

    private static final java.util.concurrent.ExecutorService POOL =
            java.util.concurrent.Executors.newFixedThreadPool(3);
    private static final java.util.HashMap<String, Bitmap> THUMBS = new java.util.HashMap<String, Bitmap>();
    private int thumbGen;

    private int kind = KIND_CHANNEL;
    private int pageNo = 1;
    private String keyword = "";
    private boolean showAllFw;          // 固件榜单：点提示条临时显示全部
    private final List<Item> items = new ArrayList<Item>();

    private LinearLayout listBox;
    private TextView moreBtn;
    private TextView emptyText;
    private TextView filterTip;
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

        filterTip = Ui.text(app, "", 12, Theme.SUB, false);
        filterTip.setVisibility(View.GONE);
        filterTip.setPadding(Theme.dp(app, 2), Theme.dp(app, 10), Theme.dp(app, 2), 0);
        filterTip.setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) {
                showAllFw = !showAllFw;
                renderItems(false);
            }
        });
        body.addView(filterTip, Ui.lp(-1, -2));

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
        showAllFw = false;
        if (filterTip != null) filterTip.setVisibility(View.GONE);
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
                        Long cached = SIZES.get(it.path == null ? "" : it.path);
                        if (cached != null) it.size = cached;
                        got.add(it);
                    }
                } catch (final Exception e) {
                    err = e.getMessage();
                }
                if (err == null && kind == KIND_FW) fillSizes(got);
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
        thumbGen++;
        listBox.removeAllViews();
        int hidden = 0, shown = 0, unusable = 0;
        for (int i = 0; i < items.size(); i++) {
            Item it = items.get(i);
            boolean ok = fwUsable(it);
            if (!ok) unusable++;
            if (!showAllFw && !ok) { hidden++; continue; }
            listBox.addView(itemCard(it), Ui.cardLp(app, shown == 0 ? 12 : 10));
            shown++;
        }
        if (kind == KIND_FW) {
            updateTip(showAllFw ? unusable : hidden, shown);
            if (shown == 0 && !items.isEmpty() && !showAllFw) {
                emptyText.setVisibility(View.VISIBLE);
                emptyText.setText(hidden > 0
                        ? "这一页的 " + hidden + " 个固件都不适用于本机（老版 K5/K6 程序区只有 64KB）。\n上面点「显示全部」可以强行看。"
                        : "这个榜单现在还没有内容。");
            }
            if (shown > 0 && emptyText.getVisibility() == View.VISIBLE) {
                emptyText.setVisibility(View.GONE);
            }
        }
    }

    /** 固件适用性：老版 K5/K6 只能装 ≤64KB 的老版固件，K1 专用和 80KB 以上那批新硬件固件一律藏起来。 */
    private boolean fwUsable(Item it) {
        if (kind != KIND_FW) return true;
        if (it.size > 0) {
            if (it.size < FW_MIN) return false;       // 几 KB 的是「原机配置」之类，不是固件
            if (it.size > FW_MAX_OLD) return false;   // 超出老版程序区
        }
        return !isK1(it.title);
    }

    private static final java.util.regex.Pattern K1_TITLE =
            java.util.regex.Pattern.compile("(?i)(uv[-_ ]?k1)|(^|[^a-z0-9])k1([^0-9]|$)");

    private static boolean isK1(String title) {
        return title != null && K1_TITLE.matcher(title).find();
    }

    private void updateTip(int hidden, int shown) {
        if (filterTip == null) return;
        if (hidden == 0) {
            filterTip.setVisibility(View.GONE);
            return;
        }
        filterTip.setVisibility(View.VISIBLE);
        filterTip.setText(showAllFw
                ? "正在显示全部固件，其中 " + hidden + " 个不适用于本机 · 点这里只看能用的"
                : "已隐藏 " + hidden + " 个不适用于本机的固件（K1 专用 / 超出老版 64KB）· 点这里显示全部");
    }

    /** 固件榜单不认识文件大小就没法判断能不能装，进来先并发送 HEAD 问一遍（最多等 6 秒，问不到就不藏）。 */
    private void fillSizes(final List<Item> got) {
        final java.util.concurrent.CountDownLatch done = new java.util.concurrent.CountDownLatch(got.size());
        for (final Item it : got) {
            final String key = it.path == null ? "" : it.path;
            Long cached = SIZES.get(key);
            if (cached != null) {
                it.size = cached;
                done.countDown();
                continue;
            }
            SIZE_POOL.execute(new Runnable() {
                @Override public void run() {
                    try {
                        long n = Net.headLength(fileUrl(key));
                        if (n > 0) {
                            it.size = n;
                            synchronized (SIZES) {
                                if (SIZES.size() > 400) SIZES.clear();
                                SIZES.put(key, n);
                            }
                        }
                    } catch (Throwable t) {
                        // 问不到就保持 -1，按「不确定」处理，不隐藏
                    } finally {
                        done.countDown();
                    }
                }
            });
        }
        try {
            done.await(6, java.util.concurrent.TimeUnit.SECONDS);
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
        }
    }

    private View itemCard(final Item it) {
        LinearLayout c = Ui.card(app);
        TextView t = Ui.text(app, it.title, 15, Theme.TEXT, true);
        c.addView(t);
        if (kind == KIND_IMAGE) {
            // 开机图是 128×64，固定 2:1 的框最像真机屏幕，点一下能放大看细节
            ImageView iv = new ImageView(app);
            iv.setScaleType(ImageView.ScaleType.FIT_CENTER);
            iv.setBackgroundColor(0xFF000000);
            LinearLayout.LayoutParams ilp = new LinearLayout.LayoutParams(Theme.dp(app, 176), Theme.dp(app, 88));
            ilp.topMargin = Theme.dp(app, 8);
            ilp.gravity = android.view.Gravity.CENTER_HORIZONTAL;
            c.addView(iv, ilp);
            iv.setOnClickListener(new View.OnClickListener() {
                @Override public void onClick(View v) {
                    Bitmap bm = THUMBS.get(it.path == null ? "" : it.path);
                    if (bm == null) { Ui.toast(app, "缩略图还没下完，稍等一下"); return; }
                    showPreview(bm, it.title);
                }
            });
            loadThumb(it, iv);
        }
        TextView meta = Ui.text(app, (it.author.isEmpty() ? "匿名" : it.author) + " · "
                + it.date + " · 👍 " + it.star, 12, Theme.SUB, false);
        meta.setPadding(0, Theme.dp(app, 4), 0, 0);
        c.addView(meta);
        if (!it.desc.isEmpty()) {
            final TextView d = Ui.text(app, it.desc, 12.5f, Theme.SUB, false);
            final int folded = kind == KIND_FW ? 5 : 3;
            d.setMaxLines(folded);
            d.setEllipsize(android.text.TextUtils.TruncateAt.END);
            d.setPadding(0, Theme.dp(app, 6), 0, 0);
            c.addView(d);
            // 固件介绍常常比 3 行还长，给一个展开/收起，别让后半段永远看不见
            if (it.desc.length() > 46) {
                final TextView tg = Ui.text(app, "展开全文 ▾", 12, Theme.PRIMARY, false);
                tg.setPadding(0, Theme.dp(app, 4), 0, 0);
                tg.setOnClickListener(new View.OnClickListener() {
                    @Override public void onClick(View v) {
                        boolean open = d.getMaxLines() != folded;
                        d.setMaxLines(open ? folded : 200);
                        d.setEllipsize(open ? android.text.TextUtils.TruncateAt.END : null);
                        tg.setText(open ? "展开全文 ▾" : "收起 ▴");
                    }
                });
                c.addView(tg);
            }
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

    /** 开机图榜单：把缩略图从服务器拉下来挂到卡片上（3 线程排队，解码到 384 宽就够）。 */
    private void loadThumb(final Item it, final ImageView iv) {
        final String key = it.path == null ? "" : it.path;
        if (key.isEmpty()) return;
        Bitmap cached = THUMBS.get(key);
        if (cached != null) {
            iv.setImageBitmap(cached);
            return;
        }
        final int gen = thumbGen;
        POOL.execute(new Runnable() {
            @Override public void run() {
                try {
                    byte[] data = Net.getBytes(fileUrl(key));
                    Bitmap bm = decodeSampled(data, 384);
                    if (bm == null) return;
                    synchronized (THUMBS) {
                        if (THUMBS.size() > 80) THUMBS.clear();
                        THUMBS.put(key, bm);
                    }
                    final Bitmap fb = bm;
                    app.runOnUiThread(new Runnable() {
                        @Override public void run() {
                            if (gen == thumbGen) iv.setImageBitmap(fb);
                        }
                    });
                } catch (Exception e) {
                    // 缩略图拉不到就留空底，不影响标题和按钮
                }
            }
        });
    }

    /** 点缩略图放大看：黑底、等比铺满，点一下关掉。 */
    private void showPreview(Bitmap bm, String title) {
        final android.app.Dialog dg = new android.app.Dialog(app);
        LinearLayout box = new LinearLayout(app);
        box.setOrientation(LinearLayout.VERTICAL);
        box.setBackgroundColor(0xFF000000);
        box.setPadding(Theme.dp(app, 12), Theme.dp(app, 12), Theme.dp(app, 12), Theme.dp(app, 12));
        TextView t = Ui.text(app, title == null || title.isEmpty() ? "开机图" : title, 14, 0xFFFFFFFF, true);
        t.setGravity(android.view.Gravity.CENTER);
        box.addView(t, new LinearLayout.LayoutParams(-1, -2));
        ImageView big = new ImageView(app);
        big.setScaleType(ImageView.ScaleType.FIT_CENTER);
        big.setImageBitmap(bm);
        LinearLayout.LayoutParams blp = new LinearLayout.LayoutParams(-1, 0, 1f);
        blp.topMargin = Theme.dp(app, 10);
        box.addView(big, blp);
        TextView hint = Ui.text(app, "点任意处关闭", 12, 0xFFB0B0B0, false);
        hint.setGravity(android.view.Gravity.CENTER);
        hint.setPadding(0, Theme.dp(app, 8), 0, 0);
        box.addView(hint, new LinearLayout.LayoutParams(-1, -2));
        box.setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) { dg.dismiss(); }
        });
        dg.requestWindowFeature(android.view.Window.FEATURE_NO_TITLE);
        dg.setContentView(box);
        android.view.Window w = dg.getWindow();
        if (w != null) {
            w.setBackgroundDrawableResource(android.R.color.black);
            int wW = (int) (app.getResources().getDisplayMetrics().widthPixels * 0.92f);
            // 图是 2:1，框就按 2:1 给，只留标题和提示的高度，不留大片黑边
            w.setLayout(wW, wW / 2 + Theme.dp(app, 96));
        }
        dg.show();
    }

    /** 服务器上很多文件名带中文，必须做 UTF-8 百分号编码再请求。 */
    private static String fileUrl(String path) {
        if (path == null) return HOST;
        StringBuilder sb = new StringBuilder(HOST);
        for (byte raw : path.getBytes(java.nio.charset.Charset.forName("UTF-8"))) {
            int c = raw & 0xFF;
            if ((c >= 'a' && c <= 'z') || (c >= 'A' && c <= 'Z') || (c >= '0' && c <= '9')
                    || c == '/' || c == '-' || c == '_' || c == '.' || c == '~' || c == '?' || c == '=' || c == '&') {
                sb.append((char) c);
            } else {
                sb.append('%').append(Character.toUpperCase(Character.forDigit((c >> 4) & 0xF, 16)))
                        .append(Character.toUpperCase(Character.forDigit(c & 0xF, 16)));
            }
        }
        return sb.toString();
    }

    private static Bitmap decodeSampled(byte[] data, int reqW) {
        try {
            BitmapFactory.Options o = new BitmapFactory.Options();
            o.inJustDecodeBounds = true;
            BitmapFactory.decodeByteArray(data, 0, data.length, o);
            if (o.outWidth <= 0) return null;
            int s = 1;
            while (o.outWidth / (s * 2) >= reqW) s *= 2;
            BitmapFactory.Options o2 = new BitmapFactory.Options();
            o2.inSampleSize = s;
            return BitmapFactory.decodeByteArray(data, 0, data.length, o2);
        } catch (Throwable t) {
            return null;
        }
    }

    private String fileNameFor(Item it) {
        String ext = kind == KIND_CHANNEL ? ".xlsx" : (kind == KIND_IMAGE ? ".jpg" : ".bin");
        String base = it.title.replaceAll("[\\\\/:*?\"<>|\\s]+", "_");
        if (base.length() > 40) base = base.substring(0, 40);
        if (base.isEmpty()) base = "k5工坊";
        return base + ext;
    }

    private void download(final Item it) {
        final String url = fileUrl(it.path);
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
        final String url = fileUrl(it.path);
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
            Bitmap have = THUMBS.get(it.path);
            if (have != null) {
                // 缩略图刚才已经拉过，直接拿现成的，不再走一次网络
                final Bitmap f = have;
                app.runOnUiThread(new Runnable() {
                    @Override public void run() {
                        ImagePage page = new ImagePage(app);
                        page.loadBitmap(f);
                        app.push(page);
                    }
                });
                return;
            }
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
