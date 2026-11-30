# UClone Restore 0.4.2 · 原生截图 / Native screenshots

真实 Compose 界面，来自 Android 15 / API 35 的 Pixel 6 模拟器。截图为 1080 × 2400 px、420 dpi（约 411 dp 宽），字体比例 1.0；保留系统栏。界面读取隔离的样例状态，没有执行恢复、同步或删除。此处不是 HyperOS 真机验收。

These are the native Compose screens on a Pixel 6 emulator (Android 15 / API 35), using isolated fixtures. Captures retain system bars; no restore, sync or deletion was executed. They do not certify HyperOS device behavior.

| 画面 / Screen | 原图 / Original |
| --- | --- |
| 工作台 / Workbench | [打开 / Open](01-home.png) |
| 应用与筛选 / Apps and filters | [打开 / Open](02-apps.png) |
| 应用详情 / App details | [打开 / Open](03-app-detail.png) |
| 无备份 / Empty backup library | [打开 / Open](04-data-empty.png) |
| 分类备份 / Categorized backups | [打开 / Open](05-data-list.png) |
| 备份详情 / Backup details | [打开 / Open](06-backup-detail.png) |
| 恢复确认（未提交） / Restore review (not submitted) | [打开 / Open](07-restore-review.png) |
| 历史 / History | [打开 / Open](08-history.png) |
| 设置 / Settings | [打开 / Open](09-settings.png) |
| 环境诊断 / Environment diagnostics | [打开 / Open](10-diagnostics.png) |
| 深色、降低透明度 / Dark theme and reduced transparency | [打开 / Open](11-dark-solid.png) |
| 分身未启动 / Clone not started | [打开 / Open](12-home-not-started.png) |
| 滚动时顶栏、底栏采样 / Scrolled top and bottom glass | [打开 / Open](13-apps-scrolled.png) |

Capture: [Android CI #46366195761](https://github.com/gkeyes/uclone-restore/actions/runs/46366195761), commit [`a4df975`](https://github.com/gkeyes/uclone-restore/commit/a4df9755ba4d3c4f052e487a154e071284c8dc67), using [`UiParityPreviewTest`](../../../app/src/androidTest/java/com/uclone/restore/ui/UiParityPreviewTest.kt).
