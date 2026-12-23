# 冻结系统自动更新（无需 root）

```bash
# 1) AOSP/兼容开关
adb shell settings put global ota_disable_automatic_update 1
adb shell settings put global ota_disable_auto_update 1

# 2) 冻结系统更新包（重启仍生效，桌面入口消失）
adb shell pm suspend --user 0 com.android.updater

# 3) 禁后台
adb shell cmd appops set com.android.updater RUN_IN_BACKGROUND ignore
adb shell am force-stop com.android.updater

# 验证
adb shell dumpsys package com.android.updater | grep -m1 suspended=
# suspended=true
```

注意：`pm disable-user com.android.updater` 会被 MIUI 拒绝（`Cannot disable system packages`），只能用 `pm suspend`。

恢复：

```bash
adb shell pm unsuspend --user 0 com.android.updater
adb shell settings put global ota_disable_automatic_update 0
adb shell cmd appops set com.android.updater RUN_IN_BACKGROUND default
```
