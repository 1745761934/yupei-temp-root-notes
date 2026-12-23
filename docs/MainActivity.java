package com.yupei.reroot;

import android.app.Activity;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.view.Gravity;
import android.view.View;
import android.widget.Button;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;

import java.io.FileOutputStream;
import java.io.InputStream;
import java.io.OutputStream;
import java.text.SimpleDateFormat;
import java.util.Date;
import java.util.Locale;

import rikka.shizuku.Shizuku;
import java.lang.reflect.Method;

public class MainActivity extends Activity {
    private TextView logView;
    private Button button;
    private final Handler ui = new Handler(Looper.getMainLooper());
    private final SimpleDateFormat fmt = new SimpleDateFormat("HH:mm:ss", Locale.US);

    private static final int REQ = 1001;

    private final Shizuku.OnRequestPermissionResultListener permListener =
            (requestCode, grantResult) -> {
                if (grantResult == 0) log("[*] Shizuku 权限已授予，开始执行");
                else log("[!] Shizuku 权限被拒绝");
            };

    @Override
    protected void onCreate(Bundle b) {
        super.onCreate(b);
        Shizuku.addRequestPermissionResultListener(permListener);

        LinearLayout root = new LinearLayout(this);
        root.setOrientation(LinearLayout.VERTICAL);
        int pad = (int) (16 * getResources().getDisplayMetrics().density);
        root.setPadding(pad, pad, pad, pad);

        button = new Button(this);
        button.setText("一键恢复临时 Root (+KernelSU)");
        button.setOnClickListener(v -> runWork());
        root.addView(button);

        logView = new TextView(this);
        logView.setTextSize(11);
        logView.setGravity(Gravity.START);
        ScrollView sc = new ScrollView(this);
        sc.addView(logView, new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT));
        root.addView(sc, new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT, 0, 1f));

        setContentView(root);
        log("设备重启后点按钮即可恢复 root。");
        log("前置条件：已安装并启动 Shizuku（首次需用电脑 adb 启动一次）。");
    }

    @Override
    protected void onDestroy() {
        Shizuku.removeRequestPermissionResultListener(permListener);
        super.onDestroy();
    }

    private void log(String s) {
        ui.post(() -> logView.append("[" + fmt.format(new Date()) + "] " + s + "\n"));
    }


    private static Process exec(String[] cmd, String dir) throws Exception {
        Method m = Shizuku.class.getDeclaredMethod("newProcess", String[].class, String[].class, String.class);
        m.setAccessible(true);
        return (Process) m.invoke(null, cmd, null, dir);
    }

    private boolean ensureShizuku() {
        if (!Shizuku.pingBinder()) { log("[!] Shizuku 未运行：请先安装 Shizuku 并用 adb 启动服务"); return false; }
        if (Shizuku.isPreV11() || Shizuku.checkSelfPermission() == android.content.pm.PackageManager.PERMISSION_GRANTED) return true;
        log("[*] 请求 Shizuku 授权…");
        Shizuku.requestPermission(REQ);
        return false;
    }

    private void runWork() {
        button.setEnabled(false);
        new Thread(() -> {
            try {
                if (!ensureShizuku()) { ui.post(() -> button.setEnabled(true)); return; }

                log("[*] 写入 payload 到 /data/local/tmp");
                Process cp = exec(new String[]{"sh", "-c",
                        "cat > /data/local/tmp/timer98260 && chmod 755 /data/local/tmp/timer98260"}, null);
                try (InputStream in = getAssets().open("timer98260");
                     OutputStream out = cp.getOutputStream()) {
                    byte[] buf = new byte[8192]; int n;
                    while ((n = in.read(buf)) > 0) out.write(buf, 0, n);
                }
                cp.waitFor();
                log("[*] payload 写入完成");

                if (!isKsuInstalled()) installKsu();
                else log("[*] KernelSU 管理器已安装，跳过安装");

                log("[*] 第一步：真实 cred 提权");
                runAndLog(new String[]{"/data/local/tmp/timer98260"}, "/data/local/tmp", 120000);

                log("[*] 第二步：fake cred + KernelSU late-load");
                runAndLog(new String[]{"/data/local/tmp/timer98260", "fake"}, "/data/local/tmp", 240000);

                log("[*] 验证 su：");
                runAndLog(new String[]{"/system/bin/su", "-c", "id"}, "/", 20000);
                log("[*] 完成。若上面出现 u:r:ksu:s0 即成功。");
            } catch (Throwable t) {
                log("[!] 出错: " + t);
            } finally {
                ui.post(() -> button.setEnabled(true));
            }
        }).start();
    }

    private boolean isKsuInstalled() {
        try {
            Process p = exec(new String[]{"sh", "-c",
                    "pm list packages | grep -q me.weishu.kernelsu"}, null);
            return p.waitFor() == 0;
        } catch (Throwable t) { return false; }
    }

    private void installKsu() {
        try {
            log("[*] 安装 KernelSU 管理器…");
            Process cp = exec(new String[]{"sh", "-c",
                    "cat > /data/local/tmp/ksu.apk"}, null);
            try (InputStream in = getAssets().open("ksu.apk");
                 OutputStream out = cp.getOutputStream()) {
                byte[] buf = new byte[8192]; int n;
                while ((n = in.read(buf)) > 0) out.write(buf, 0, n);
            }
            cp.waitFor();
            runAndLog(new String[]{"sh", "-c",
                    "pm install -r /data/local/tmp/ksu.apk"}, "/", 120000);
        } catch (Throwable t) { log("[!] 安装 KernelSU 失败: " + t); }
    }

    private void runAndLog(String[] cmd, String dir, long maxMs) throws Exception {
        Process p = exec(cmd, dir);
        long end = System.currentTimeMillis() + maxMs;
        StringBuilder line = new StringBuilder();
        try (InputStream in = p.getInputStream()) {
            byte[] buf = new byte[4096];
            int n;
            java.io.ByteArrayOutputStream cur = new java.io.ByteArrayOutputStream();
            while (System.currentTimeMillis() < end) {
                n = in.read(buf);
                if (n < 0) break;
                cur.write(buf, 0, n);
                String s = cur.toString("UTF-8");
                int idx;
                while ((idx = s.indexOf('\n')) >= 0) {
                    log("  " + s.substring(0, idx));
                    s = s.substring(idx + 1);
                }
                cur.reset(); cur.write(s.getBytes("UTF-8"));
            }
        } catch (Throwable ignore) { }
    }
}
