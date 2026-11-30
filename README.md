# UClone Restore 0.4.2 / 分身登录态恢复器

UClone Restore 是一个面向 Android Root / HyperOS 多用户环境的本地数据恢复工具。它的核心目标是：在主系统 `user0` 中运行，通过 root 读取或写入分身系统 `user10` 的 App 数据，让同一台设备上的主系统和分身系统可以按需切换、恢复、推送 App 状态。

English documentation: [README.en.md](README.en.md)

## 当前版本

- 主 App：`0.4.2`（`versionCode 31`）
- 桌面长按模块：`0.4.0`（`versionCode 11`）
- CrossUser Probe：`0.4.0`（`versionCode 2`）
- 主要测试环境：小米 / HyperOS，多用户为 `user0` + `user10`，Root 为 KernelSU / KernelSU Next 一类方案

0.4.2 把交互草案落实到原生 Compose：工作台可直达最近任务与备份分类，应用搜索和筛选常显，数据页先展示备份，历史可按结果筛选。确认恢复前会显示哪份备份写入哪个用户。保留原生折射底栏、可拖动选中透镜、浅深主题与降低透明度，也保留 Root 执行、快捷协议、工作区格式及最低 Android 版本；详见 [设计说明](DESIGN.md)。这版为 `CODE_READY_DEVICE_UNVERIFIED`，CI 构建不等于 HyperOS 真机验收。Release 继续启用 R8。

0.4 仍包含默认关闭的 CrossUser Runtime 预览：user0 Host-owned 公共 VirtualDisplay + 窄化 RootService Bridge，只允许显示和操作测试包 `com.gkeyes.uclone.crossuserprobe`。真实 App、桌面模块协议、旧备份/恢复语义、system_server Hook 和编码镜像均未接入。设备能力不满足时会显示稳定错误码并停止，不会改用数据复制或切换当前用户冒充成功。

## 0.4.2 界面截图

以下为 Android 模拟器上的原生 Compose 界面，使用测试样例数据；不代表已在 HyperOS 真机运行恢复任务。点击图片可看原图。

| 工作台 | 应用 | 数据 |
| :---: | :---: | :---: |
| <a href="docs/screenshots/0.4.2/01-home.png"><img src="docs/screenshots/0.4.2/01-home.png" width="230" alt="工作台：主系统与分身状态、收藏应用"></a> | <a href="docs/screenshots/0.4.2/02-apps.png"><img src="docs/screenshots/0.4.2/02-apps.png" width="230" alt="应用列表：搜索、安装状态和筛选"></a> | <a href="docs/screenshots/0.4.2/05-data-list.png"><img src="docs/screenshots/0.4.2/05-data-list.png" width="230" alt="数据页：按用途分类的备份列表"></a> |
| **恢复确认** | **历史** | **降低透明度** |
| <a href="docs/screenshots/0.4.2/07-restore-review.png"><img src="docs/screenshots/0.4.2/07-restore-review.png" width="230" alt="恢复前报告来源备份与将覆盖的用户"></a> | <a href="docs/screenshots/0.4.2/08-history.png"><img src="docs/screenshots/0.4.2/08-history.png" width="230" alt="历史：按结果筛选并区分警告与成功"></a> | <a href="docs/screenshots/0.4.2/11-dark-solid.png"><img src="docs/screenshots/0.4.2/11-dark-solid.png" width="230" alt="深色数据页和实色底栏"></a> |

[其它截图与采集说明](docs/screenshots/0.4.2/README.md)

## 它能做什么

当前版本支持这些方向：

- 从分身系统 `user10` 读取 App 数据，恢复到主系统 `user0`。
- 从主系统 `user0` 推送 App 数据到分身系统 `user10`。
- 建立分身侧主动快照，后续可从快照恢复到主系统。
- 在切换、恢复、推送前自动生成被动备份，用于回滚。
- 恢复分身侧回滚备份，用于撤销一次推送。
- 尝试迁移运行时权限和 AppOps。Android 不允许 shell 稳定恢复的权限会记录为 warning。
- 通过 LSPosed 桌面长按模块，在桌面 App 图标长按菜单中增加 UClone 快捷入口。

它不是云同步工具，也不是双端实时同步工具。所有数据都保存在本机 root 目录下，默认路径是：

```text
/data/adb/uclone
```

## 重要概念

### 主系统和分身系统

- 主系统：Android `user0`，UClone Restore 默认安装并运行在这里。
- 分身系统：通常是 Android `user10`，用于保存另一套 App 数据和登录态。

### CE / DE 数据

- CE 数据：`/data/user/<userId>/<pkg>`，只有该用户解锁后才可靠可读。
- DE 数据：`/data/user_de/<userId>/<pkg>`，Direct Boot 阶段也可用。

如果需要读取分身登录态，分身系统必须是 `RUNNING_UNLOCKED`。当前版本可以配置分身 PIN / 密码，在需要读取分身 CE 数据时自动尝试无感启动和解锁。

### 主动备份和被动备份

- 主动备份：用户手动建立的快照，主要来自分身系统，用于后续恢复。
- 被动备份：恢复、切换、推送前自动生成的备份，用于撤销这次操作。
- 切换回滚点：点击“切换”前自动保存的主系统原始状态。切换成功后，同一个按钮会变成“还原”。
- 分身回滚：推送主系统数据到分身前，自动保存的分身原始状态。

## 安装

[Android CI](https://github.com/gkeyes/uclone-restore/actions/workflows/android-ci.yml) 提供与提交对应的固定签名 APK：

- `uclone-restore-0.4.2-<commit>-release.apk`：主 App 界面预览。
- `uclone-launcher-module-0.4.0-<commit>-release.apk`：桌面长按 LSPosed 模块。
- `uclone-crossuser-probe-0.4.0-<commit>-release.apk`：隔离测试 App。

安装命令示例：

```bash
adb install -r uclone-restore-0.4.2-<commit>-release.apk
adb install -r uclone-launcher-module-0.4.0-<commit>-release.apk
```

覆盖安装前必须比较手机已装包与 Actions APK 的证书摘要。签名不一致时停止安装；不要通过卸载或清数据绕过，以免丢失现有配置。

### CrossUser Runtime 预览

进入“设置 → 实验功能”，保存开启“跨用户真实运行预览”后才能进入 Host。每次进入仍会重新核对：

- 当前前台必须是 user0；
- Root Bridge 必须实际以 uid 0 运行；
- SELinux 必须保持 Enforcing；
- ROM 必须明确报告支持 visible background users；
- Probe 必须已安装到 user10；
- 同一时刻不得运行备份、恢复、推送等数据任务。

截至 2026-08-17，对目标 `popsicle / Android 17 / OS4.0.0.20.XPBCNXM` 的只读 L0 采集显示 visible background users 为 `false`，因此 R1 会按设计拒绝进入 L3/L4。这是目标 ROM 的实测阻塞，不代表功能已在该机型实现。

## 第一次使用

### 1. 打开主 App

UClone Restore 应安装在主系统 `user0`。打开后先进入首页，点击“检测”，确认：

- Root 正常。
- 当前用户是 `0`。
- 分身用户 `user10` 存在。
- `/data/adb/uclone` 可写。

### 2. 设置用户和路径

进入“设置”页：

- 主系统 ID：默认 `0`。
- 分身系统 ID：默认 `10`。
- Root 数据目录：默认 `/data/adb/uclone`。

除非你的设备 userId 不同，否则不要改这些值。

### 3. 设置分身自动解锁

如果你希望 UClone 在分身未启动或未解锁时自动处理：

1. 打开“分身自动解锁”。
2. 填入分身系统的 PIN / 密码。
3. 保存设置。

密码使用 Android Keystore 的 AES-GCM 密钥加密保存在 user0，并通过标准输入传给 root shell，不会写入 `su -c` 命令参数：

```text
cmd lock_settings verify --old <PIN> --user 10
```

日志只记录是否配置和长度，不记录明文。

### 4. 设置数据任务完成后是否关闭分身

“数据任务后关闭临时分身”只对需要读取或写入 user10 的备份、切换、推送和分身回滚任务生效，并且只关闭本次任务自动启动的分身。

- 如果分身原本没有启动，UClone 为了任务启动并解锁它，任务完成后可以自动关闭。
- 如果分身本来已经启动，UClone 不应该因为一次切换或恢复把它关闭。
- 诊断页的“无感启动分身”用于保持 user10 解锁运行，不受自动关闭设置影响。

### 5. 选择数据范围

默认建议：

- 开启 CE 数据。
- 开启 DE 数据。
- 开启 external Android/data。
- 按需开启 Android/media 和 OBB。
- 权限 / AppOps 可开启，但属于 best-effort。
- 保持排除 `cache` 和 `code_cache`。

UClone 永远不会复制 `/data/misc/keystore`。依赖 Android Keystore 的 App 即使文件恢复成功，也可能仍需要重新登录。

## 常用操作

### A. 把分身登录态恢复到主系统

适合场景：你在分身系统登录了某个 App，希望主系统也变成分身的状态。

操作：

1. 确保主系统和分身系统都安装了同一个 App。
2. 在 UClone 的 App 页找到目标 App。
3. 进入详情页，确认数据范围。
4. 点击“从分身最新恢复”或在首页收藏 App 后点击“切换”。

执行过程：

1. 检查分身是否解锁。
2. 从 `user10` 读取目标 App 数据。
3. 自动备份当前 `user0` 数据。
4. 将分身数据恢复到 `user0`。
5. 修正 UID / GID 和 SELinux context。
6. 记录切换回滚点。

切换成功后，首页收藏列表中的按钮会从“切换”变为“还原”。

### B. 还原主系统原始状态

适合场景：你刚刚把主系统切换成分身状态，现在想恢复切换前的主系统数据。

操作：

1. 在首页收藏 App 中点击“还原”。
2. 或在 App 详情页点击“还原主系统态”。

它会使用切换前自动生成的被动备份恢复主系统数据。还原成功后，切换标记会被清除，按钮重新变成“切换”。

### C. 建立主动备份

适合场景：你想保存当前分身系统中某个 App 的黄金状态，之后随时恢复到主系统。

操作：

1. 进入 App 页。
2. 选择目标 App。
3. 点击“建立主动备份”。

备份会保存到：

```text
/data/adb/uclone/snapshots/<包名>/active
```

历史快照会保存在：

```text
/data/adb/uclone/snapshots/<包名>/history/<时间>
```

### D. 推送主系统数据到分身

适合场景：你希望分身系统使用主系统当前状态。

操作：

1. 在首页收藏 App 中点击“推送”。
2. 或进入 App 详情页执行推送到分身。

执行过程：

1. 检查或自动解锁分身系统。
2. 备份当前分身系统数据，形成分身回滚。
3. 将主系统数据恢复到分身系统。
4. 修正分身侧 UID / GID 和 SELinux context。

如果推送后想撤销，可以在数据页或详情页恢复分身回滚。

### E. 使用桌面长按快捷入口

安装模块 APK 后：

1. 打开 LSPosed。
2. 给 UClone Module 设置作用域，只勾选 `com.miui.home`。
3. 重启桌面或重启手机。
4. 打开 UClone Module 设置页。
5. 在 App 页勾选允许显示 UClone 菜单的目标 App。
6. 在 UClone Restore 主 App 设置中打开“允许模块控制”。
7. 首次打开 UClone Restore 时允许通知权限，用于显示快捷任务的进度和结果。

之后在桌面长按目标 App 图标，会出现 UClone 入口。

模块只负责显示入口和转发请求。真正的 root 操作、备份、恢复、日志、通知都由 UClone Restore 主 App 执行。

## 页面说明

### 首页

首页用于快速操作：

- 查看 Root、当前用户、分身状态。
- 显示最新任务。
- 显示收藏 App。
- 对收藏 App 执行“切换 / 还原”和“推送”。

### App 页

App 页用于选择目标应用：

- 搜索 App 名称或包名。
- 筛选全部、双系统 App、用户 App、系统 App。
- 收藏 App。
- 进入详情页执行备份、恢复、推送、删除快照等操作。

“双系统 App”表示主系统和分身系统都安装的 App。

### 数据页

数据页用于集中管理备份：

- 主动备份：用户手动建立的 active 快照。
- 被动备份：切换、恢复、推送前自动生成的回滚备份。
- 分身回滚：推送主系统数据到分身前保存的分身原始数据。

数据详情页只提供恢复和删除，不提供 App 详情页里的数据范围设置。

### 历史页

历史页显示任务记录，包括成功、失败、运行中任务。失败任务可以查看日志路径和错误摘要。

### 设置页

设置页包含：

- 用户 ID。
- Root 数据目录。
- 分身自动解锁。
- 数据任务后关闭本次临时启动的分身。
- 默认数据范围。
- 模块控制开关。
- 重置 UClone 数据。

重置会删除备份、记录、日志、临时文件等所有 UClone 数据，需要二次确认。

### 诊断页

诊断页用于设备调试：

- 探测分身 CE 状态。
- 尝试无感启动和解锁分身。
- 分身系统调试。
- 生成恢复一致性审计。
- 清理日志。

## 存储结构

默认根目录：

```text
/data/adb/uclone
```

主要目录：

```text
/data/adb/uclone/snapshots/<pkg>/active
/data/adb/uclone/snapshots/<pkg>/history/<timestamp>
/data/adb/uclone/rollback/<pkg>/<timestamp>
/data/adb/uclone/clone_rollback/<pkg>/latest
/data/adb/uclone/switches/<pkg>/active
/data/adb/uclone/logs
/data/adb/uclone/tmp
/data/adb/uclone/audit
```

不建议把快照默认放到 `/sdcard/Documents`，因为里面可能包含 App 私有数据和登录态。

## 日志和排错

每个 root 任务都会记录：

- TASK。
- PACKAGE。
- START。
- ROOT 身份。
- STDOUT。
- STDERR。
- EXIT。

日志默认在：

```text
/data/adb/uclone/logs
```

常见判断：

- `RUNNING_UNLOCKED`：分身 CE 数据可读取。
- `RUNNING_LOCKED`：分身已启动但 CE 不可用，需要解锁。
- `User is not started`：分身未启动。
- `ERR_CLONE_PIN_VERIFY_FAILED`：分身 PIN / 密码不匹配。
- `WARN_GRANT_FAILED` / `WARN_APPOPS_FAILED`：权限或 AppOps 部分恢复失败，文件数据可能仍已恢复成功。

## 发布和构建

GitHub Actions 在 `main`、`0.3`、`0.4` 推送或相应 PR 时构建。独立重构分支可手动运行 `Android CI`；构建包含主 App、桌面模块和 CrossUser Probe。

Release 签名使用仓库 secrets：

- `RELEASE_KEYSTORE_BASE64`
- `RELEASE_STORE_PASSWORD`
- `RELEASE_KEY_ALIAS`
- `RELEASE_KEY_PASSWORD`

本地使用 JDK 21、Gradle `9.9.2`、Android SDK `platforms;android-37.1` 与 `build-tools;37.0.0`；运行时仍是 `minSdk 29` / `targetSdk 36`。调试构建示例：

```bash
gradle --no-daemon :app:assembleDebug
gradle --no-daemon :launcher-module:assembleDebug
```

## 安全边界

- 所有核心命令通过 `su -c` 执行。
- 恢复前必须备份目标用户当前数据。
- 恢复后必须修正 UID / GID 和 SELinux context。
- 不复制 `/data/misc/keystore`。
- 不默认允许模块控制系统 App 或 UClone 自身。
- 删除和重置属于高风险操作，执行前需要确认。

## 已知限制

- HyperOS 和 Android 多用户行为会随 ROM 版本变化。
- 权限 / AppOps 迁移是 best-effort，不保证所有特殊权限都能自动恢复。
- 无障碍、通知读取、VPN、设备管理员、默认应用、部分小米后台策略可能需要用户手动在系统设置里重新开启。
- 使用 Android Keystore 的 App 可能无法完整迁移密钥。
- 桌面长按模块依赖 MIUI / HyperOS Launcher 内部类名，桌面更新后可能需要适配。

## Figma 草案

https://www.figma.com/design/bVBjSk3xsciEOkTSXbHHNV
