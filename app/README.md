# app —— 账然 Android 工程根目录

本目录是 Gradle 工程根。工作区根目录不放代码。`app/settings.gradle.kts` 没有子项目。

## 构建前置

构建期 JVM 必须是 JDK 21 或更高。Hilt 生成的 Java 编译任务不跟随 Gradle toolchain，JDK 17 编不过。

版本唯一来源是 `app/gradle/libs.versions.toml`。构建基线的具体版本写在仓库根 `README.md` 的「技术基线」。不要在构建脚本里写字面版本号。

在本目录执行 wrapper：`assembleDebug`、`installDebug`、`testDebugUnitTest`。`app/gradlew` 在仓库里是 CRLF，本地运行前要转成 LF 并加上可执行位，不要把这个本地改动提交。

## 目录

包的完整清单在 `AGENTS.md` §12.3。这里只标工程布局：

```text
app/
├── settings.gradle.kts
├── build.gradle.kts
├── gradle/libs.versions.toml
├── schemas/com.zhangran.app.data.local.ZhangRanDatabase/   # 1.json、2.json、3.json
└── src/main/
    ├── AndroidManifest.xml
    ├── java/com/zhangran/app/    # 见 AGENTS.md §12.3
    └── res/
```

Room 当前 `version` 为 3，9 个实体。主清单没有 `<uses-permission>`。无障碍服务是 `AccessibilityCaptureService`。

代码地图、当前进度与采集事实以 `AGENTS.md` §0.2 和 §12 为准。
