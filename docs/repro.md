# 小米平板 8 (yupei) 免解 BL 临时 root 复现步骤

设备：Xiaomi Pad 8 / 25097RP43C / HyperOS 4.0.12.0.XPZCNXM / kernel 6.6.118-android15-8-g0908354dac1b-ab16143355-4k
方法：CVE-2026-98260（POSIX CPU timer UAF，窗口由父进程 wait4 控制）

## 1. 推文件
adb push final/timer98260 /data/local/tmp/timer98260
adb shell chmod 755 /data/local/tmp/timer98260

## 2. 拿 uid=0（真实 cred 链）
adb shell /data/local/tmp/timer98260
# 期望最后三行：
#   uid=0(root) ... context=u:r:shell:s0
#   u:r:shell:s0 ROOT_SHELL_OK
#   [+] done

## 3. 加载 KernelSU（fake cred + 安装版 libksud）
adb shell /data/local/tmp/timer98260 fake
# 期望：
#   [ksu] late-load rc=0
#   KSU_LOADED
#   [!] fake cred page held; reboot to clean

## 4. 验证
adb shell /system/bin/su -c id
# uid=0(root) gid=0(root) groups=0(root) context=u:r:ksu:s0
adb shell cat /proc/modules | grep kernelsu

## 5. 清理
adb reboot     # 临时 root 消失；fake cred 页只在内存中，不写分区

## 一键 App（平板端点按钮）
APK: `shizuku-apk/yupei-reroot.apk`（已装到设备，包名 `com.yupei.reroot`）

1. 重启后先用电脑启动一次 Shizuku：
   adb shell sh /storage/emulated/0/Android/data/moe.shizuku.privileged.api/start.sh
   （或在平板「开发者选项→无线调试」里用 Shizuku App 自带配对启动，之后不再需要电脑）
2. 打开「yupei 一键Root」→ 允许 Shizuku 授权 → 点「一键恢复临时 Root (+KernelSU)」
3. 日志出现 `u:r:ksu:s0` 即成功；管理器 APK 会自动装（MIUI 拦截 adb 安装时由 Shizuku 以 shell 身份 pm install）

注意：MIUI 的「应用安装拦截」会拦 adb install，装 APK 需要走 su：
  adb shell '/system/bin/su -c "pm install -r /data/local/tmp/xxx.apk"'
