#!/bin/bash
# Xiaomi Pad 8 (yupei) 临时 root 一键脚本：重启后执行一次即可
# 用法：把本仓库 clone 下来，插上 USB，执行 ./scripts/reroot.sh
set -u
cd "$(dirname "$0")/.." || exit 1
BIN="bin/timer98260"
[[ -f "$BIN" ]] || { echo "找不到 $BIN，请在仓库根目录运行"; exit 1; }

ADB="${ADB:-adb}"
command -v "$ADB" >/dev/null 2>&1 || ADB="$HOME/Library/Android/sdk/platform-tools/adb"
[[ -x "$ADB" ]] || { echo "找不到 adb，请装 Android platform-tools 或设置 ADB=/path/to/adb"; exit 1; }

echo "[*] 等待设备…"
"$ADB" wait-for-device
for i in $(seq 1 30); do
  [ "$("$ADB" shell getprop sys.boot_completed 2>/dev/null | tr -d '\r')" = "1" ] && break
  sleep 4
done

echo "[*] 推包"
"$ADB" push "$BIN" /data/local/tmp/timer98260 >/dev/null || exit 1
"$ADB" shell chmod 755 /data/local/tmp/timer98260

echo "[*] 第一步：真实 cred 提权"
"$ADB" shell /data/local/tmp/timer98260 | tail -3
echo "[*] 第二步：fake cred + KernelSU late-load（约 1-2 分钟）"
"$ADB" shell /data/local/tmp/timer98260 fake | grep -E "KSU_LOADED|late-load|selinux|held|fail" | tail -6
echo "[*] 验证"
"$ADB" shell /system/bin/su -c id
