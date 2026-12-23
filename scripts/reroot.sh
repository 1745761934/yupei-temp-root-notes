#!/bin/bash
# 小米平板8 (yupei) 临时 root 一键脚本：重启后执行一次即可
set -u
ADB="$HOME/Library/Android/sdk/platform-tools/adb"
BIN="final/timer98260"
cd "$(dirname "$0")" || exit 1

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
