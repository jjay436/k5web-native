package com.k5web.app;

import android.app.Activity;
import android.app.PendingIntent;
import android.content.BroadcastReceiver;
import android.content.Context;
import android.content.Intent;
import android.content.IntentFilter;
import android.hardware.usb.UsbDevice;
import android.hardware.usb.UsbDeviceConnection;
import android.hardware.usb.UsbManager;
import android.os.Build;
import android.util.Log;

import com.hoho.android.usbserial.driver.SerialTimeoutException;
import com.hoho.android.usbserial.driver.UsbSerialDriver;
import com.hoho.android.usbserial.driver.UsbSerialPort;
import com.hoho.android.usbserial.driver.UsbSerialProber;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.TimeUnit;

/** 写频线这一层：找设备、要权限、开串口、同步收发。上层协议不做阻塞/线程的事。 */
public class Serial {
    private static final String TAG = "k5serial";
    private static final String ACTION_PERM = "com.k5web.app.USB_PERMISSION";

    private final Activity act;
    private final UsbManager usb;
    private UsbSerialPort port;
    private UsbDeviceConnection conn;
    private int baud = 38400;

    public Serial(Activity a) {
        this.act = a;
        this.usb = (UsbManager) a.getSystemService(Context.USB_SERVICE);
    }

    public boolean isOpen() {
        return port != null;
    }

    public List<UsbDevice> devices() {
        List<UsbDevice> out = new ArrayList<>();
        for (Map.Entry<String, UsbDevice> e : usb.getDeviceList().entrySet()) {
            if (UsbSerialProber.getDefaultProber().probeDevice(e.getValue()) != null) out.add(e.getValue());
        }
        return out;
    }

    public static String label(UsbDevice d) {
        String n = null;
        try { n = d.getProductName(); } catch (Exception ignored) { }
        return String.format("%s  %04x:%04x", n == null ? "USB 串口" : n, d.getVendorId(), d.getProductId());
    }

    public boolean open(int baudRate) throws Exception {
        this.baud = baudRate;
        close();
        List<UsbDevice> list = devices();
        if (list.isEmpty()) return false;
        UsbDevice dev = list.get(0);
        if (!ensurePermission(dev)) return false;
        dev = refresh(dev);
        UsbSerialDriver drv = UsbSerialProber.getDefaultProber().probeDevice(dev);
        if (drv == null) return false;
        UsbDeviceConnection c = usb.openDevice(dev);
        if (c == null) return false;
        UsbSerialPort p = drv.getPorts().get(0);
        p.open(c);
        p.setParameters(baudRate, UsbSerialPort.DATABITS_8, UsbSerialPort.STOPBITS_1, UsbSerialPort.PARITY_NONE);
        try { p.setFlowControl(UsbSerialPort.FlowControl.NONE); } catch (Exception ignored) { }
        // 写频线的 RTS 常被接成 PTT：默认拉低，别让电台一插上就发射
        try { p.setDTR(false); p.setRTS(false); } catch (Exception ignored) { }
        conn = c;
        port = p;
        return true;
    }

    public void close() {
        UsbSerialPort p = port;
        port = null;
        if (p != null) {
            try { p.close(); } catch (Exception ignored) { }
        }
        UsbDeviceConnection c = conn;
        conn = null;
        if (c != null) {
            try { c.close(); } catch (Exception ignored) { }
        }
    }

    public int write(byte[] data) {
        UsbSerialPort p = port;
        if (p == null) return -1;
        try {
            p.write(data, 3000);
            return data.length;
        } catch (SerialTimeoutException e) {
            return -1;
        } catch (Exception e) {
            Log.w(TAG, "write: " + e);
            return -1;
        }
    }

    /** 返回读到的字节数，0 表示超时没数据，-1 表示串口没了。 */
    public int read(byte[] buf, int timeoutMs) {
        UsbSerialPort p = port;
        if (p == null) return -1;
        try {
            return p.read(buf, Math.max(1, timeoutMs));
        } catch (SerialTimeoutException e) {
            return 0;
        } catch (Exception e) {
            Log.w(TAG, "read: " + e);
            return -1;
        }
    }

    private UsbDevice refresh(UsbDevice d) {
        UsbDevice again = usb.getDeviceList().get(d.getDeviceName());
        return again != null ? again : d;
    }

    private boolean ensurePermission(UsbDevice d) {
        if (usb.hasPermission(d)) return true;
        final CountDownLatch latch = new CountDownLatch(1);
        final String want = d.getDeviceName();
        BroadcastReceiver recv = new BroadcastReceiver() {
            @Override
            public void onReceive(Context ctx, Intent intent) {
                if (!ACTION_PERM.equals(intent.getAction())) return;
                UsbDevice got = intent.getParcelableExtra(UsbManager.EXTRA_DEVICE);
                if (got == null || want.equals(got.getDeviceName())) latch.countDown();
            }
        };
        IntentFilter f = new IntentFilter(ACTION_PERM);
        if (Build.VERSION.SDK_INT >= 33) {
            act.registerReceiver(recv, f, Context.RECEIVER_NOT_EXPORTED);
        } else {
            act.registerReceiver(recv, f);
        }
        try {
            int flags = PendingIntent.FLAG_UPDATE_CURRENT;
            if (Build.VERSION.SDK_INT >= 31) flags |= PendingIntent.FLAG_MUTABLE;
            PendingIntent pi = PendingIntent.getBroadcast(act, 0,
                    new Intent(ACTION_PERM).setPackage(act.getPackageName()), flags);
            usb.requestPermission(d, pi);
            latch.await(60, TimeUnit.SECONDS);
            UsbDevice again = usb.getDeviceList().get(want);
            return again != null && usb.hasPermission(again);
        } catch (Exception e) {
            Log.w(TAG, "permission failed: " + e);
            return false;
        } finally {
            try { act.unregisterReceiver(recv); } catch (Exception ignored) { }
        }
    }
}
