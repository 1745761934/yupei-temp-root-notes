# 设备事实

```
型号            25097RP43C / yupei（Xiaomi Pad 8 / Pad 9）
系统            HyperOS 4.0.12.0.XPZCNXM
Android         17 (SDK 37), security patch 2026-09-01
内核            6.6.118-android15-8-g0908354dac1b-ab16143355-4k
                （GKI android15-6.6，4K 页，SM8735P）
Bootloader      ro.boot.flash.locked=1, verifiedbootstate=green
uhid            10:239（shell 组含 uhid）
CPU             8 核：0-1 小核 2.0GHz，2-4 3.0GHz，5-6 2.8GHz，7 3.2GHz
```

关键探测命令：

```bash
adb shell getprop ro.build.fingerprint
adb shell getprop ro.build.version.incremental
adb shell uname -a
adb shell getprop ro.boot.hardware
adb shell cat /sys/class/misc/uhid/dev        # 可能被 SELinux 拒，改看 /dev/uhid
```

## 从官方固件提取内核 Image（不需要整包 10GB）

官方 full OTA zip 里的 `payload.bin` 是 stored（未压缩），可用 HTTP Range 只取需要的分区：

1. 读 zip 尾部 EOCD / zip64 定位 `payload.bin` 的本地头
2. Range 取 `payload.bin` 头（`CrAU` + manifest 大小 + 签名）
3. 解析 manifest 得到目标分区（boot/init_boot/abl…）的 `InstallOperation` 列表
4. 只 Range 下载这些 op 的 data 区段（boot 约 10.8MB，init_boot 约 2MB）
5. 按 REPLACE_XZ / REPLACE_BZ 解压并按 dst_extents 还原，校验 `new_partition_info.hash`

产物（本机实测）：

| 分区 | 大小 | sha256 前缀 |
|---|---|---|
| boot | 100663296 | d60a6e66c88f04fb… |
| init_boot | 8388608 | b19e3f7bd46c5e77… |
| abl | 335872 | — |

kernel Image 从 boot.img 偏移 0x1000 取出，大小 0x2318a00，版本串与设备 `uname` 逐字一致。
