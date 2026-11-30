# 10 AutoAccounting 调研结论（未接入）

版本：v0.1  
定位：本文件是对上游仓库某一次 commit 的**调研记录**。当前账然 APK **未接入** AutoAccounting：`app/settings.gradle.kts` 无子项目，捕获在账然自建的无障碍服务里。采集现状、权限与许可证以 `docs/07_自动记账与AutoAccounting集成.md` 为准。本文件不把调研结论写成已经落地的方案。

规则：

- 本文件只记录该次调研看到的结论与上游事实，不重复账然业务规则（业务见 `docs/02_产品规格.md` / `docs/03_领域模型与业务规则.md`）。
- 上游行号会随上游升级失效；行号只作定位提示。当前构建不包含这些源码。
- 本文件是结论级记录。逐步执行的工程方案不在本仓库内，不得引用仓库外的指导材料（见 `AGENTS.md` §11.1）。

---

## 1. 版本锚点

| 项 | 值 |
|---|---|
| 仓库 | `https://github.com/AutoAccountingOrg/AutoAccounting.git` |
| 分析 commit | `34b38f82ca9ad6d7905c715c66891977f8809c88` |
| 上游版本标识 | `4.0.2-Canary.20260930_1940` |
| 许可证 | GPL-3.0（上游仓库根 `LICENSE`） |
| 上游模块名（该仓库自身） | `:app`、`:dex`、`:server`、`:shell`、`:ocr`、`:test`、`:hook:`、`:tap:` |

这些模块属于上游仓库，不是账然工程的子项目。账然仓库不提交该克隆，构建也不编译它。

当前 APK 未含上述代码，不构成 GPL 衍生。若将来把该代码编进 APK，须重新做许可证评估（见文末专节与 `docs/07_自动记账与AutoAccounting集成.md` §20）。

## 2. 可行性结论（调研当时的双 APK 问题）

下列结论描述的是**该 commit 作为独立应用**时，第三方宿主能否接上。账然没有按这张表去接，也没有改成单 APK 接入。

| 问题 | 对该 commit 的结论 |
|---|---|
| 上游事件能否被第三方宿主接收 | 能。唯一出站通道是隐式 `Intent(ACTION_VIEW, 自定义 scheme)`。调研时看到的四个既有宿主写法一致 |
| 是否存在 AIDL / ContentProvider / 广播回执 | 没有。全仓业务向的 provider 只有 `FileProvider` 与 `ShizukuProvider` |
| 上游自带 HTTP 服务能否跨应用取数 | 不能。服务端仅放行 loopback（`127.0.0.1` / `::1`） |
| 不改上游能否让新宿主收到事件 | 不能。宿主适配器列表是硬编码 `listOf(...)`，无 SPI / 反射 / 配置文件扩展点 |
| 上游是否要求宿主实现接口 | 不要求宿主实现接口。它要求的是在上游侧新增一个实现 `IAppAdapter` 的适配器类 |
| 无 Root 的 OCR 模式 | 能采集，但结果更差：会裁剪标签 / 多币种，并放慢同步节流。缺失字段在账然侧的规则仍是进入 Pending |

当时的约束是：能力在宿主侧，注册权在上游侧。账然没有成为它的宿主，也没有把它编进当前 APK。本机回环是**上游服务**的行为，不是账然 Manifest 已声明 `INTERNET` 的理由。账然主清单未声明 `INTERNET`（`docs/07_自动记账与AutoAccounting集成.md` §9）。

## 3. 曾比较过的接法

这些接法都**没有采用**，不是当前方案：

| 接法 | 做法 | 结果 |
|---|---|---|
| 整包放进同一 APK | 上游 `:app` 降为 library，连同 UI 一起编译 | 未实施 |
| 只抽取采集类 | 剥离 UI / Hook，只留采集与识别 | 未实施 |
| 分步库化 | 先编译 library，再剥离 Xposed，再拆采集模块 | 未实施 |

## 4. 上游接口事实（该 commit）

下列是上游仓库里当时能看到的事实，不是账然正在调用的接口。

| 事实 | 状态 |
|---|---|
| 出站 `Intent(ACTION_VIEW, uri)`，带 `FLAG_ACTIVITY_NEW_TASK` | 上游独立应用的出站方式。账然没有对应接收入口 |
| `startActivityIfResolvable` 失败时静默 | 上游拉起宿主的行为 |
| `IAppAdapter` 成员：`pkg` / `link` / `icon` / `desc` / `name` / `supportSyncAssets()` / `features()` / `syncAssets()` / `syncWaitBills()` / `syncBill()` / `sleep()` | 上游类型上的成员 |
| 注册点是 `AppAdapterManager` 的硬编码列表 | 上游内部列表 |
| `sleep()` 在 OCR 模式可能到 3000ms 级 | 上游节流 |
| 上游对象可能被就地修改（例如把手续费写回 `money`） | 若将来读取这类对象，必须只读投影，禁止复用或回写 |
| Xposed 只 Hook 白名单包名 | 上游 Hook 的作用域。账然当前捕获不是这条路径（`docs/07_自动记账与AutoAccounting集成.md` §8） |

## 5. 上游输出模型关键事实

账然当前源码不包含 `BillInfoModel`。字段如何映射到账然候选，仍以 `docs/03_领域模型与业务规则.md` §18.1 的口径为准。下表是该 commit 上必须单独记住的事实，避免以后把上游字段直接当成账然字段：

| 事实 | 影响 |
|---|---|
| `money` / `fee` 是 `Double` | 必须 `BigDecimal(money.toString())` 转分；禁止 `*100` 或 Double 运算 |
| `fee` 语义随类型变化 | 支出：优惠 `total = money + fee`；还款 / 转账：手续费 `total = money - fee`、优惠 `total = money + fee`。不得无条件把 `fee` 当同类项 |
| `time` 无时区 | 上游按设备默认时区格式化；账然若使用该字符串，必须自行补 `transactionTimeZone` |
| `groupId` 是上游的短时同额合并 id | 不得当作账然的 `DUPLICATE` 结论（`docs/03_领域模型与业务规则.md` §12） |
| `cateName` 是名称 | 上游转换层的父子分隔写法不止一种。分隔符未用账然侧载荷确认过，禁止按文档猜测 |
| `accountNameFrom` / `accountNameTo` 是名称 | 要做 Name→ID 映射；映射不到则 Pending |
| `state`（如 `Wait2Edit` / `Synced`）是上游状态机 | 不得映射为账然 `TransactionState` |
| `extendData` 承载报销 / 销账关联 | v0.1 报销类一律 Pending，不解析其关联 |
| `currency` 含 `rate` | v0.1 仅 CNY，丢弃 `rate`，禁止换算 |
| `auto` / `ruleName` / `tags` / `flag` / `rawAccountName*` | 只作证据，不参与账然领域判断 |

## 6. 上游应用自身的能力

下列能力是该 commit 的上游应用自己声明或使用的，**不是**账然 `app/src/main/AndroidManifest.xml` 里的声明：通知监听、无障碍、短信、前台服务、`INTERNET`、`QUERY_ALL_PACKAGES`、崩溃上报、云更新与许可校验、本地 HTTP 服务、AI 提供方、汇率、WebView 与 JS 规则、悬浮窗、手势注入、DEX 反射。

账然主清单实际声明见 `docs/07_自动记账与AutoAccounting集成.md` §9。领域层不读取上游数据库，也不持有上游类型。

## 7. 与上游相关、账然 v0.1 不做

| 项 | 结论 |
|---|---|
| 接入该上游 | 未做 |
| 回执 / 反向 Hook | 不做 |
| 复用上游 UI、Room、AI、规则引擎或导出 | 不做 |
| 把上游结果直接写成 `CONFIRMED` | 禁止。自动入账只走账然 Decision；无障碍路径还要再过待确认闸门（`docs/07_自动记账与AutoAccounting集成.md` §7） |
| 借贷 / 还款 / 报销类入账 | 一律 Pending（`docs/03_领域模型与业务规则.md` §18.2） |
| 多币种换算 | 不做（非 CNY → Pending） |

## 8. 仍未用载荷确认的问题

下列问题不能靠本文推断。接入没有发生，因此也还没有账然侧的真实载荷可以回写：

1. `cateName` 在出站载荷中的实际父子分隔写法。
2. `fee` 在各 `BillType` 下的实际符号与组合。
3. `app` / `channel` 的实际取值集合，以及到 `CaptureSource` 的映射（不得新增枚举值，枚举见 `docs/07_自动记账与AutoAccounting集成.md` §5）。
4. 同一账单是否重复投递，以及能否靠通知 identity 去抖。
5. OCR 模式下实际会缺哪些字段。

## 9. 版本锚点如何更新

只有将来真的把该上游编进账然后，才需要按文末专节重跑并改 §1 的 commit。在那之前，§1 只表示这次调研看过的版本，不表示 APK 里的版本。

## 可能的未来方案（未批准、未实施）

本节不是现状。

若另有经批准的切口，才可能把该上游以 Gradle 模块内嵌进账然 APK。未批准、未实施。实施前必须重新做许可证评估。

未批准前不做：不把上游模块写进账然 Gradle，不引入其 UI，不按它的权限清单改账然 Manifest，不建第二套 Room 库。

若将来批准并完成接入，升级时至少复核：

1. `BillInfoModel` 字段有无增删或类型变化（尤其 `money` / `fee` / `time` / `state` / `groupId`）。
2. 该模块的依赖、身份声明、权限、`minSdk` 与第三方库是否变化。
3. `IAppAdapter` 成员是否变化。
4. §5 的事实是否仍成立。
5. §1 的版本锚点是否要改。
