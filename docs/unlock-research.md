# 免解 BL / 解锁路线调研（截至 2026-12）

目标设备：yupei，HyperOS 4.0.12.0，骁龙 8s Gen 4（SM8735P）。

## 已核实不可用

| 方案 | 来源 | 结论 |
|---|---|---|
| `miui.mqsas.IMQSNative` 服务 root 执行 | `xunchahaha/mi_nobl_root` | 服务存在，但 `service call ... 21 i32 1 s16 "dd" ...` 返回 `Parcel(Error: 0xffffffb6 "Not a data message")`，HyperOS 4 已封 |
| Qualcomm GBL 漏洞 | `chkndrp/qualcomm-gbl-exploit-checker` | 从 OTA 提取 `abl`（335872B）跑检查器：**STATUS: PATCHED** |
| 联发科 LK 绕过 | `Jz8Root/xiaomi-hyperos-bootloader-unlock` | 仅 MTK，本机高通，不适用 |
| 社区等级门槛绕过 | `MlgmXyysd/Xiaomi-HyperOS-BootLoader-Bypass` | 2025-11 后未更新，HyperOS 4 大概率已修；且仍需账号+SIM |
| 官方 MiUnlock 复刻 | `MiForge/MiUnlockTool`、`termux-miunlock`、`BootloaderS` | 只是协议实现，**不解资格**，仍要社区 5 级 |

## 仍可走：刷降级 abl + 改 GPT 解锁（需 root）

来源：`mi-unlock.flyyoung.org/start/`（岚天呀，支持小米平板 8 / 红米 Turbo 4 Pro / Civi 5 Pro，8sGen4）。

流程：

1. 降级包里的 `abl.elf` 推到 `/data/local/tmp`
2. **用 root 身份 dd 覆写** `/dev/block/by-name/abl_a` 和 `abl_b`
3. `reboot bootloader` → 旧 abl 让锁定的 fastboot 可刷分区
4. 刷工程包（改过的 `flash_all.sh` 走 fastbootd）
5. `fastboot flash partition:4 gpt_both4.bin` + `fastboot boot boot.img` → 触发解锁
6. `fastboot getvar unlocked` 应返回 `yes`
7. 线刷官方包恢复官方 abl 与 GPT（`fastboot flash abl_ab ./images/abl.elf`，`partition:0..5` 刷 `gpt_both0..5.bin`）

前置：需要网盘里的 `3_downgrade`（降级 abl）与 `4_unlock`（`gpt_both4.bin` + 特制 `boot.img`），站点被 Cloudflare 拦，脚本抓不到，需人工下载。

风险：改引导链与分区表，刷错/断电可能变砖；HyperOS 有反回滚。

## 解锁后的持久 root

```bash
fastboot flash init_boot kernelsu_patched_<ts>.img   # 用 ksud boot-patch 生成
fastboot reboot
```

生成方式（宿主机，用官方 payload 抽出的 init_boot）：

```bash
ksud boot-patch -b stock_init_boot.img \
  -m lkm-aarch64-android15-6.6_kernelsu.ko \
  --kmi android15-6.6 -o .
```
