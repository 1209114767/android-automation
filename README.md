# 定时执行

一个无第三方运行时依赖的原生 Android 定时自动化应用，面向本机侧载使用。

## 功能

- 按指定时间执行；可选择每周重复日期或仅执行一次。
- 支持 `launch`、`click`、`tap`、`swipe`、`text`、`back`、`home`、`recents`、`wait`、`root`。
- Root 授权后可执行 `root <shell 命令>`；Root 必须由手机上的 Magisk/KernelSU 等管理器实际放行。
- 使用 `AlarmManager` 排期，重启或应用升级后自动恢复。
- 通过 Android `AccessibilityService` 执行手势和节点操作。
- 通过受 shell UID 保护的广播接口，允许 Codex 经 ADB 新建、删除或立即运行任务。
- 任务仅保存在本机 `SharedPreferences`，不联网。

## 构建

需要 Windows、Git Bash、JDK 17 或更高版本、Android SDK Platform 35 和 Build Tools 35.0.0。
先通过 Android SDK 管理器安装上述组件，并配置 SDK 位置。

```bash
export ANDROID_SDK_ROOT="$(cygpath -m "$LOCALAPPDATA")/Android/Sdk"
# 如果 SDK 安装在其他目录，请改为该目录。JAVA_HOME 可指定 JDK。
./build.sh
```

输出：`build/ScheduledActions.apk`。默认使用本机 Android 调试证书，仅供开发侧载。
项目不包含密钥、SDK、APK 或运行记录。首次构建会在 `$HOME/.android/debug.keystore`
创建调试密钥；`DEBUG_KEYSTORE` 可指定另一个文件。不要用调试证书正式发布。

仅生成未签名 APK（不会读取或创建任何密钥）：

```bash
SIGN_MODE=unsigned ./build.sh
```

输出：`build/ScheduledActions-unsigned.apk`。`BUILD_ROOT` 可以将所有构建产物放到
项目之外；`ANDROID_BUILD_TOOLS_VERSION`、`ANDROID_PLATFORM_VERSION` 可覆写 SDK
组件版本（默认 35.0.0 / 35）。构建保留独立中间目录便于排错。

注意：该脚本使用 Git Bash 的 `cygpath` 和 Windows SDK/JDK 工具，未声称支持
Linux/macOS。应用最低 API 26；Android 14（API 34）起补充检查广播发送方 UID，
更早系统由清单中的 `android.permission.DUMP` 权限保护管理接口。

## 安装

```bash
adb install -r build/ScheduledActions.apk
```

打开应用后按需完成以下系统授权：

1. 开启“定时执行自动化”无障碍服务。
2. 允许“闹钟和提醒”准时执行。
3. 如需系统级操作，在首页点击“获取 Root”，并在 Root 管理器中确认。

HyperOS 可能还需要允许自启动并关闭省电限制。应用右上角设置按钮会打开电池优化页面。

## 步骤语法

每行一个步骤，`#` 开头的行会被忽略。

```text
launch com.android.settings
wait 1000
click 网络
tap 540 1200
swipe 540 1700 540 700 350
text hello
root settings get global adb_enabled
back
home
recents
```

`click` 会按可见文字或内容描述查找节点，并在必要时点击其可点击父节点。

`root` 后面的内容会作为完整 shell 命令通过 `su -c` 执行。该能力权限极高，只应在你信任的本机任务中使用。

## ADB 管理接口

接收器要求 `android.permission.DUMP`，ADB shell 默认持有该权限，普通第三方应用默认没有；运行时还会拒绝明确来自其他 UID 的发送者。

立即运行：

```bash
adb shell am broadcast \
  -n com.codex.localscheduler/.ManageTaskReceiver \
  -a com.codex.localscheduler.action.RUN_TASK \
  --es task_id TASK_ID
```

删除：

```bash
adb shell am broadcast \
  -n com.codex.localscheduler/.ManageTaskReceiver \
  -a com.codex.localscheduler.action.DELETE_TASK \
  --es task_id TASK_ID
```

新建或更新任务时，动作脚本用 Base64 传入，避免 ADB shell 改写换行和引号：

```bash
adb shell am broadcast \
  -n com.codex.localscheduler/.ManageTaskReceiver \
  -a com.codex.localscheduler.action.UPSERT_TASK \
  --es name "Open settings" \
  --es time "08:30" \
  --ei day_mask 127 \
  --ez enabled true \
  --es actions_b64 BASE64_TEXT
```

中文任务名同样建议用 `--es name_b64 NAME_BASE64` 传入，避免终端或 ADB shell 改变字符。

`day_mask` 从周一到周日依次使用 bit 0 到 bit 6；`0` 表示仅执行一次，`127` 表示每天。

## 限制

- 安全锁屏不会也不能被绕过；锁屏状态下涉及屏幕交互的任务可能失败。
- 厂商后台管理可能延迟或阻止任务。需要允许自启动并放宽电池限制。
- 无障碍节点信息取决于目标应用。Canvas、游戏或自定义 WebView 可能只支持坐标操作。
- 应用没有云端同步或远程控制能力。

## 验证范围

发布整理验证包括 Java/资源构建、APK 签名与签名读回；没有连接手机、安装应用、
启用无障碍或执行 Root 命令。定时触发、后台保活与目标应用交互仍需在实际设备验证。

## 授权

本快照未附加新的开源许可证；公开可见不等于授予额外使用授权。
