# Terminal Calendar · 终端日历

原生 Android 终端风格离线日历与日程管理应用，当前版本 **v0.1.2**。

## 功能

- 六个可排序的主页模块：快捷指令、时间进度、今日状态、月历、日程列表和活跃热力图。
- 中文自然语言添加日程，以及 `/today`、`/next`、`/go`、`/help` 指令。
- 离线农历、二十四节气和节日倒计时；调休规则目前仅预留接口。
- 日程分类、完成状态、编辑、删除和本地通知提醒。
- 深色、浅色及跟随系统主题，像素字体、动画、按键音效和桌面图标切换。
- 数据保存在本地 Room 数据库，未声明 INTERNET 权限。

## 开发与构建

Android 8.0+（minSdk 26），compileSdk / targetSdk 35；Kotlin 2.1.0、JDK 17、AGP 8.8.0、Gradle 8.10.2。

安装 Android SDK 35 与 Build Tools 35.0.0，并通过本地 `local.properties` 配置 `sdk.dir`，然后在 Windows 运行：

```powershell
.\gradlew.bat testDebugUnitTest
.\gradlew.bat assembleDebug
```

当前 Release 构建配置使用本机 debug 签名；正式分发前请配置自己的签名密钥。密钥和 `local.properties` 不应提交。

历史 APK 位于 `artifacts/`，完整技术说明见 [PROJECT_TECH_DOC.txt](PROJECT_TECH_DOC.txt)。

## 许可证

项目原创源码采用 [MIT License](LICENSE)。

内嵌的 Fusion Pixel 字体保留其 **SIL Open Font License 1.1**，详见 [字体许可证](app/src/main/assets/FUSION_PIXEL_LICENSE.txt)。第三方依赖遵循各自许可证。
