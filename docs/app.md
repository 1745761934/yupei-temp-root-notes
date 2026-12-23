# 一键 App（可选，实验性）

目标：重启后不用电脑敲命令，平板上点一下按钮恢复临时 root。

实现：`com.yupei.reroot`，通过 Shizuku（shell 身份）执行 `timer98260`，逻辑：

1. 检查 `Shizuku.pingBinder()`
2. 未授权则 `Shizuku.requestPermission()`
3. 用 `Shizuku.newProcess`（API 13 为 private，需反射调用）把 assets 里的 payload 写到 `/data/local/tmp` 并 chmod
4. 依次跑 `timer98260`、`timer98260 fake`
5. 读输出的同时打到 TextView

打 APK 时踩的坑：

- **必须一起打进 Shizuku 的 AIDL 类**（`dev.rikka.shizuku:aidl`，含 `moe.shizuku.server.IShizukuApplication$Stub` 等），只放 `api` 的 classes.jar 会在 `Shizuku` 类初始化时抛 `NoClassDefFoundError`。
- 依赖：`api` + `provider` + `aidl` + `shared` 四个 artefacts。
- `Shizuku.newProcess` 是 private，反射调用。
- 手写 APK 时 classes.dex 必须在 zip 根目录，否则 `INSTALL_FAILED_INVALID_APK: code is missing`。

## 但请注意（重要）

**这个 App 不能解决“重启后没 root”的死循环**：

- 重启后 root 没了 → Shizuku 的“针对已 root 设备启动”也用不了
- Shizuku 必须靠 **ADB 或无线调试** 重新拉起一次
- Shizuku 起来后，App 才能借它的 shell 身份跑提权

也就是说：想完全不用电脑，需要每次重启后在平板上用 Shizuku 自带的「无线调试启动」配对一次；想彻底自动化，只能走永久解锁 BL + KernelSU。
