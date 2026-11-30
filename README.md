# 账然

> 个人本地优先、隐私优先的 Android 自动记账应用。

版本：v0.1 ｜ 分支：`dev` ｜ 基线：`738525b3a712609ec689ccdae3cd884a0dacbd53`（TF-1 PR #9 合并提交）

## 项目目标

账然用于在 Android 手机上自动捕获微信、支付宝等支付产生的账务信息，经识别、规范化、置信度判断、去重和领域决策后，自动形成记账记录。

核心原则：

1. 本地优先：核心账务数据默认只保存在设备本地。
2. 隐私优先：不要求云端保存原始账务信息。
3. 宁可 Pending，也不要猜错：不确定的数据进入待确认，不强行自动入账。
4. UI 与识别引擎解耦：账然 UI 是独立产品层，识别与采集能力通过 Adapter 接入。
5. 用户修改优先：用户手工修改过的字段不得被自动识别流程覆盖。
6. 可恢复：账务数据、规则和备份格式必须可验证、可恢复。
7. Agent 友好：产品行为、领域规则、架构、UI、自动记账集成分别由独立文档定义。

## 当前进度

手工记账闭环已交付。待确认、确认入账和去重已交付。微信与支付宝无障碍捕获、可导出的拒绝日志、FX-1 的窗口规则与微信成功页规则已交付。首页「最近交易」可区分待确认与已确认（UX-1）。DOC-1 已合并。TF-1 已合并：设备测试连续 2 次 270/0，JVM 636/0。高置信自动入账不做。解析规则页仍是占位。

> 进度细节与已知缺口只写在 `AGENTS.md` §0.2（**唯一入口**）。本节不得与 §0.2 矛盾。
>
> 接手先读 `AGENTS.md` §0 与 §12。没有 Owner 批准的 dated cut 不得扩范围；merge、花钱、对外发送必须 Owner 本人批准。完整约定在 `AGENTS.md` §0.4。

## 采集与识别能力来源

微信与支付宝无障碍捕获在 `app/src/main/java/com/zhangran/app/capture/accessibility/AccessibilityCaptureService.kt`。结果进入候选链，只进待确认。AutoAccounting **尚未**作为 Gradle 模块接入：`app/settings.gradle.kts` 没有子项目，`app/build.gradle.kts` 的依赖里也没有该模块。上游代码不入库、不参与构建。

采集规则、权限与许可证见 `docs/07_自动记账与AutoAccounting集成.md`。上游仓库的调研记录见 `docs/10_AutoAccounting接入结论.md`，不是当前构建。

## 使用边界（自用，不分发）

- 本项目当前定位：**个人本地自用，不上架任何应用商店、不对外分发**。
- 当前 APK 未含上游代码，不构成 GPL 衍生。说明见 `docs/07_自动记账与AutoAccounting集成.md` §20。
- 若未来要公开分发、闭源分发或商业化，必须先重新做许可证合规评估。

## 快速开始

前置：Android Studio 的 JDK 21（构建期 JVM 必须是 JDK 21+）、一台 API 31+ 设备或模拟器。

```powershell
cd app
$env:JAVA_HOME='C:\Program Files\Android\Android Studio\jbr'

.\gradlew.bat assembleDebug             # 构建
.\gradlew.bat installDebug              # 安装到设备
.\gradlew.bat testDebugUnitTest         # JVM 测试
.\gradlew.bat connectedDebugAndroidTest # 设备测试（需要设备/模拟器）
```

Linux / macOS（Gradle 根目录同样是 `app/`，脚本是 `app/gradlew`）：

```bash
cd app
./gradlew assembleDebug
./gradlew installDebug
./gradlew testDebugUnitTest
./gradlew connectedDebugAndroidTest
```

仓库里的 `app/gradlew` 权限是 `100644`，换行是 CRLF。全新检出后要先转成 LF 并加上可执行位，才能运行上面的 wrapper。在 `app/` 下：

```bash
perl -pi -e 's/\r$//' gradlew && chmod +x gradlew
```

Linux 的 GNU sed 与 macOS 的 BSD sed 写法不同，都只改本地的 `app/gradlew`，不要提交。

打开应用：

```powershell
$adb = "$env:LOCALAPPDATA\Android\Sdk\platform-tools\adb.exe"
& $adb shell am start -n com.zhangran.app/.MainActivity
```

> 测试策略是**增量**的（只跑受影响用例），命令写法与注意事项见 `AGENTS.md` §9.2 / §9.3。
> ⚠️ `connectedDebugAndroidTest` 结束会**自动卸载** app；若还要看界面，需重新 `installDebug`。

## 技术基线

版本以 `app/gradle/libs.versions.toml` 为准：AGP 9.4.1、Gradle 9.8.1、Kotlin 2.3.21（AGP 9 内建，不使用 `org.jetbrains.kotlin.android`；Compose 编译器插件同为 2.3.21）、KSP 2.3.12、Hilt 2.60.1、Room 2.8.4、Navigation Compose 2.9.8、Compose BOM 2026.09.00。`compileSdk` / `targetSdk` / `minSdk` 为 37 / 36 / 31。构建期 JVM 为 JDK 21。`compileSdk` 37 是 AndroidX / Compose 2026.09 要求依赖方至少编译到 API 37；`targetSdk` 仍为 36。

**字体**：正文内置**微软雅黑**（`app/src/main/res/font/msyh.ttf`，从本机 TTC 提取为 TTF），
与原型在 Windows 上的实际渲染一致。字体文件使 APK 约 43 MB。
理由与注意事项见 `AGENTS.md` §7.3。

## 文档入口

- `AGENTS.md`：Agent 工作规则 + **当前进度 + 上手手册**（接手先读它；约定见 §0.4）
- `docs/cuts/`：Owner 批准的 dated cut（索引 `docs/cuts/README.md`）。切口只约束该刀范围；冲突时以 `docs/01_产品需求.md`–`docs/03_领域模型与业务规则.md` 与代码事实为准；新工作须有 Owner 批准的新切口
- `docs/01_产品需求.md`：为什么做、做什么、不做什么
- `docs/02_产品规格.md`：产品行为规则
- `docs/03_领域模型与业务规则.md`：数据模型和业务不变量（含领域决策规则）
- `docs/04_技术架构.md`：实现架构和技术边界
- `docs/05_UI设计系统.md`：视觉设计系统
- `docs/06_UI组件与页面规格.md`：组件和页面行为
- `docs/07_自动记账与AutoAccounting集成.md`：自动记账采集（无障碍，采集侧 SSOT）
- `docs/08_测试与验收标准.md`：测试和完成标准
- `docs/09_总结经验教训.md`：已发生的关键问题与对策（只加不改；**动手前先读**）
- `docs/10_AutoAccounting接入结论.md`：AutoAccounting 调研结论（未接入）；版本锚点与上游接口事实留在调研记录里
- `docs/11_真机契约验证记录.md`：真机实测记录（历史说明见文件头；取库读库方法仍适用）
- `prototype/账然_UI原型.html`：UI 视觉参考（**视觉唯一真值**；示例数据不作为行为与数据依据）
- `docs/backup/`：历史审查报告与决策记录归档
- `app/`：**Gradle 工程根目录**（所有代码集中在此；工作区根目录不放代码）
  - 工程内：`settings.gradle.kts`、`build.gradle.kts`、`gradle.properties`、`gradlew(.bat)`、`gradle/libs.versions.toml`（唯一版本来源）
  - 源码：`app/src/main/java/com/zhangran/app/`（包结构与代码地图见 `AGENTS.md` §12.3）
  - 资源：`app/src/main/res/`（含 `app/src/main/res/font/msyh.ttf`、`app/src/main/res/values/themes.xml` 系统栏外观）
  - 构建命令在 `app/` 下执行 wrapper（Windows 用 `gradlew.bat`，Linux / macOS 用 `gradlew`）
  - **构建前置：构建期 JVM 必须是 JDK 21+**（Hilt 生成的 Java 编译任务不跟随 Gradle toolchain）

## 文档优先级

发生冲突时，按以下单一权威链裁决：

```text
01 产品需求
  → 02 产品规格
  → 03 领域模型与业务规则
  → 04 技术架构
  → 05 / 06 UI 规格
  → 实现代码
```

补充规则：

- 采集与识别侧的冲突（枚举取值、来源映射、工作模式、权限）以 `docs/07_自动记账与AutoAccounting集成.md` 为准；`docs/02_产品规格.md` §19 只是产品视角摘要。
- UI 原型只用于确认视觉表现，不作为业务规则来源；原型中的示例数字、示例文件名、示例账户/支付方式不作为数据依据。
- 本链路上不存在独立的产品目标文档，产品目标写在 `docs/01_产品需求.md` §4。
- 经 Owner 批准的 dated cut 只约束该刀；冲突时以 `docs/01_产品需求.md`–`docs/03_领域模型与业务规则.md` 与代码事实为准。过时的 README 进度段不得压过已批准 cut 与代码事实。

## MVP 非目标

MVP 不要求：

- 云端账号体系
- 云端账务同步
- 多设备实时同步
- 社交功能
- 强制 AI
- 强制 OCR
- 永久前台服务维持自动记账
- 对外分发、上架应用商店、商业化（当前定位为个人自用）
