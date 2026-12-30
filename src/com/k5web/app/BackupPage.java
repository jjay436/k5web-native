package com.k5web.app;

import android.content.Intent;
import android.net.Uri;
import android.view.View;
import android.widget.LinearLayout;
import android.widget.TextView;

import java.io.File;
import java.io.FileOutputStream;
import java.io.InputStream;
import java.text.SimpleDateFormat;
import java.util.Arrays;
import java.util.Date;
import java.util.Locale;

/** 备份还原：整片 / 配置区 / 校准区，文件放在 App 私有目录里，也能从文件选回来还原。 */
public class BackupPage extends Page {
    private static final int REQ_PICK = 0x51;

    private LinearLayout fileBox;
    private TextView sizeText;
    private File dir;

    public BackupPage(Main app) {
        super(app);
    }

    @Override
    public String title() {
        return "备份还原";
    }

    @Override
    protected View build() {
        dir = new File(app.getExternalFilesDir(null), "backup");
        if (!dir.exists()) dir.mkdirs();

        LinearLayout body = Ui.pageBody(app);

        LinearLayout head = Ui.card(app);
        head.addView(Ui.text(app, "备份电台", 15, Theme.TEXT, true));
        sizeText = Ui.text(app, "还没读容量。备份前先点「读容量」。", 12.5f, Theme.SUB, false);
        sizeText.setPadding(0, Theme.dp(app, 5), 0, Theme.dp(app, 10));
        head.addView(sizeText);

        TextView probe = Ui.button(app, "读容量", false);
        head.addView(probe, new LinearLayout.LayoutParams(-1, Theme.dp(app, 44)));
        probe.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) { doProbe(); }
        });

        TextView full = Ui.button(app, "整片备份到文件", true);
        LinearLayout.LayoutParams flp = new LinearLayout.LayoutParams(-1, Theme.dp(app, 46));
        flp.topMargin = Theme.dp(app, 10);
        full.setLayoutParams(flp);
        head.addView(full);
        full.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) { doBackupAll(); }
        });

        TextView part = Ui.button(app, "只备份配置区（0–0x1E00）", false);
        LinearLayout.LayoutParams plp = new LinearLayout.LayoutParams(-1, Theme.dp(app, 44));
        plp.topMargin = Theme.dp(app, 10);
        part.setLayoutParams(plp);
        head.addView(part);
        part.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) { doBackupPart(); }
        });
        body.addView(head, Ui.cardLp(app, 0));

        LinearLayout restore = Ui.card(app);
        restore.addView(Ui.text(app, "从文件还原", 15, Theme.TEXT, true));
        TextView rtip = Ui.text(app, "选一个 .bin 备份文件，从地址 0 开始写回电台。整片还原会把信道、设置一起覆盖。", 12.5f, Theme.SUB, false);
        rtip.setPadding(0, Theme.dp(app, 5), 0, Theme.dp(app, 10));
        restore.addView(rtip);
        TextView pick = Ui.button(app, "选择备份文件", false);
        restore.addView(pick, new LinearLayout.LayoutParams(-1, Theme.dp(app, 44)));
        pick.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) { pickFile(); }
        });
        body.addView(restore, Ui.cardLp(app, 12));

        LinearLayout files = Ui.card(app);
        files.addView(Ui.text(app, "本机备份", 15, Theme.TEXT, true));
        fileBox = Ui.column(app);
        fileBox.setPadding(0, Theme.dp(app, 6), 0, 0);
        files.addView(fileBox);
        body.addView(files, Ui.cardLp(app, 12));
        renderFiles();

        return Ui.scroll(app, body);
    }

    private void doProbe() {
        app.connect(new Runnable() {
            @Override
            public void run() {
                app.runTask("读容量", new Main.Task() {
                    @Override
                    public void run(Main.Progress p) throws Exception {
                        app.proto.eepromInit();
                        app.proto.protocol = app.cfg.uart;
                        p.on(20, "探测可写范围");
                        Data.eepromSize = probeSize();
                    }
                }, new Runnable() {
                    @Override
                    public void run() {
                        sizeText.setText(String.format(Locale.US, "容量：0x%X（%d KB）", Data.eepromSize, Data.eepromSize / 1024));
                    }
                });
            }
        });
    }

    /** 与站点一样：往尾部写测试值再读回，读完把原值写回去。 */
    private int probeSize() throws Exception {
        return Codeplug.probeSize(app.proto, app.cfg);
    }

    private void doBackupAll() {
        if (Data.eepromSize <= 0) {
            Ui.alert(app, "先读容量", "点一下「读容量」，确认电台可写范围再备份。");
            return;
        }
        app.connect(new Runnable() {
            @Override
            public void run() {
                app.runTask("整片备份", new Main.Task() {
                    @Override
                    public void run(Main.Progress p) throws Exception {
                        app.proto.eepromInit();
                        app.proto.protocol = app.cfg.uart;
                        byte[] data = Codeplug.readRange(app.proto, 0, Data.eepromSize, p);
                        String name = "k5-" + new SimpleDateFormat("yyyyMMdd-HHmm", Locale.US).format(new Date()) + ".bin";
                        File f = new File(dir, name);
                        FileOutputStream out = new FileOutputStream(f);
                        out.write(data);
                        out.close();
                        p.on(100, "已保存 " + name);
                    }
                }, new Runnable() {
                    @Override
                    public void run() {
                        renderFiles();
                        Ui.toast(app, "备份已保存");
                    }
                });
            }
        });
    }

    private void doBackupPart() {
        app.connect(new Runnable() {
            @Override
            public void run() {
                app.runTask("备份配置区", new Main.Task() {
                    @Override
                    public void run(Main.Progress p) throws Exception {
                        app.proto.eepromInit();
                        app.proto.protocol = app.cfg.uart;
                        byte[] data = Codeplug.readRange(app.proto, 0, 0x1E00, p);
                        String name = "k5-config-" + new SimpleDateFormat("yyyyMMdd-HHmm", Locale.US).format(new Date()) + ".bin";
                        FileOutputStream out = new FileOutputStream(new File(dir, name));
                        out.write(data);
                        out.close();
                        p.on(100, "已保存 " + name);
                    }
                }, new Runnable() {
                    @Override
                    public void run() {
                        renderFiles();
                        Ui.toast(app, "配置区已备份");
                    }
                });
            }
        });
    }

    private void renderFiles() {
        if (fileBox == null) return;
        fileBox.removeAllViews();
        File[] files = dir.listFiles();
        if (files == null || files.length == 0) {
            TextView t = Ui.text(app, "还没有备份文件", 12.5f, Theme.SUB, false);
            t.setPadding(0, Theme.dp(app, 6), 0, Theme.dp(app, 6));
            fileBox.addView(t);
            return;
        }
        Arrays.sort(files, new java.util.Comparator<File>() {
            @Override
            public int compare(File a, File b) { return Long.compare(b.lastModified(), a.lastModified()); }
        });
        for (final File f : files) {
            LinearLayout row = Rows.nav(app, f.getName(), (f.length() / 1024) + " KB｜点一下还原到电台", new View.OnClickListener() {
                @Override
                public void onClick(View v) { confirmRestore(f); }
            });
            LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(-1, -2);
            lp.topMargin = Theme.dp(app, 6);
            fileBox.addView(row, lp);
        }
    }

    private void confirmRestore(final File f) {
        Ui.confirm(app, "还原 " + f.getName(),
                "会从地址 0 开始把文件内容写回电台。写一半断电会把电台写坏，确认电量和线都没问题再继续。",
                "开始还原", new Ui.OnConfirm() {
                    @Override
                    public void run() {
                        try {
                            java.io.FileInputStream in = new java.io.FileInputStream(f);
                            final byte[] data = FileFw.readAll(in);
                            in.close();
                            app.connect(new Runnable() {
                                @Override
                                public void run() {
                                    app.runTask("还原备份", new Main.Task() {
                                        @Override
                                        public void run(Main.Progress p) throws Exception {
                                            app.proto.eepromInit();
                                            app.proto.protocol = app.cfg.uart;
                                            Codeplug.writeRange(app.proto, 0, data, p);
                                            app.proto.reboot();
                                            p.on(100, "完成");
                                        }
                                    }, new Runnable() {
                                        @Override
                                        public void run() {
                                            Ui.alert(app, "还原完成", "备份已写回，电台会自己重启。");
                                        }
                                    });
                                }
                            });
                        } catch (Exception e) {
                            Ui.alert(app, "读文件失败", String.valueOf(e.getMessage()));
                        }
                    }
                });
    }

    private void pickFile() {
        Intent i = new Intent(Intent.ACTION_OPEN_DOCUMENT);
        i.addCategory(Intent.CATEGORY_OPENABLE);
        i.setType("*/*");
        app.startActivityForResult(i, REQ_PICK);
    }

    /** 由 Main 在 onActivityResult 里回调。 */
    public void onPickedFile(final Uri uri) {
        try {
            InputStream in = app.getContentResolver().openInputStream(uri);
            final byte[] data = FileFw.readAll(in);
            if (in != null) in.close();
            Ui.confirm(app, "还原所选文件", "文件 " + (data.length / 1024) + " KB。会从地址 0 开始写回电台。", "开始还原", new Ui.OnConfirm() {
                @Override
                public void run() {
                    app.connect(new Runnable() {
                        @Override
                        public void run() {
                            app.runTask("还原备份", new Main.Task() {
                                @Override
                                public void run(Main.Progress p) throws Exception {
                                    app.proto.eepromInit();
                                    app.proto.protocol = app.cfg.uart;
                                    Codeplug.writeRange(app.proto, 0, data, p);
                                    app.proto.reboot();
                                    p.on(100, "完成");
                                }
                            }, new Runnable() {
                                @Override
                                public void run() {
                                    Ui.alert(app, "还原完成", "文件已写回，电台会自己重启。");
                                }
                            });
                        }
                    });
                }
            });
        } catch (Exception e) {
            Ui.alert(app, "读文件失败", String.valueOf(e.getMessage()));
        }
    }
}
