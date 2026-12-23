# Xiaomi Pad 8 (yupei) 免解锁 Bootloader 临时 Root 实战记录

> 设备：Xiaomi Pad 8 / 25097RP43C（代号 `yupei`）
> 系统：HyperOS 4.0.12.0.XPZCNXM / Android 17 (SDK 37)
> 内核：`6.6.118-android15-8-g0908354dac1b-ab16143355-4k`（GKI，4K 页）
> 状态：Bootloader 保持 **locked**，Verified Boot **green**，不写任何分区
> 结果：`su -c id` → `uid=0(root) ... context=u:r:ksu:s0`，KernelSU v3.3.2 已 late-load

本仓库只记录**在自有设备上做本地安全研究**的过程与工具，不含任何厂商固件、密钥或设备唯一信息。

## 结论先行

| 路线 | 结果 |
|---|---|
| CVE-2026-64560（POSIX CPU timer，10ns 竞态窗口） | 35 个冷启动、7 次 stage0 命中、0 次 bridge 通过 → **放弃** |
| **CVE-2026-98260（exec + POSIX timer，窗口由父进程 wait4 控制）** | **一次命中**，uid=0，KernelSU late-load 成功 |
| 官方解 BL | 未走（需社区 5 级账号） |
| mqsas 服务提权（免解 BL 刷 abl） | HyperOS 4.0.12.0 已封（`Not a data message`） |
| Qualcomm GBL 漏洞 | 本机 ABL 已 PATCHED |
| 自动更新 | 已冻结（见 `docs/update-off.md`） |

## 目录

```
docs/
  device.md          设备事实与探测命令
  cve-64560.md       64560 移植过程与失败统计
  cve-98260.md       98260 成功路径（重点）
  unlock-research.md 免解 BL / 刷 abl 解锁路线调研与封锁情况
  update-off.md      冻结系统自动更新
  repro.md           一次性复现步骤
  fake-chain.log     KernelSU late-load 成功日志
scripts/
  reroot.sh          重启后一键恢复临时 root
  campaign.py        64560 自动多冷启动测试脚本
bin/
  timer98260         已适配 yupei 的 CVE-2026-98260 利用程序
  profiles.h         含 yupei profile 的 kprofiles 表
```

## 快速复现（每次重启后）

```bash
adb push bin/timer98260 /data/local/tmp/timer98260
adb shell chmod 755 /data/local/tmp/timer98260
adb shell /data/local/tmp/timer98260          # 真实 cred → uid=0, ROOT_SHELL_OK
adb shell /data/local/tmp/timer98260 fake     # fake cred + KernelSU late-load → KSU_LOADED
adb shell /system/bin/su -c id                # uid=0 ... u:r:ksu:s0
```

## 关键坑（详细见 docs/cve-98260.md）

1. `task_alloc_bytes` 不能取 `sizeof(struct task_struct)`（0x12c0），要用 slabinfo 里的对象大小 **0x14c0**，否则 fake 链的 task 泄漏永远 `hello=0`。
2. `run_plant` 在 `burst missed` 时不会置 `retry`，导致 `stage selinux` 首次抖动就整体失败 → 需改成重试。
3. `selinux_state - 7` 的零写实际落在 `initialized` 字段（BTF：`enforcing@0x0`, `initialized@0x1`）；不影响 fake cred 链（full caps 已足够），但要知道。
4. 64560 的桥接阶段（misc bridge）几乎必崩，统计见 docs/cve-64560.md，不建议作为主线。

## 免责声明

仅限自有设备研究。临时 root 只改内核内存、不写分区，重启即失效；解锁 BL 那条路涉及刷 abl/GPT，有变砖风险。
