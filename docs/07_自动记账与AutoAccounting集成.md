# 07 自动记账采集（无障碍）

版本：v0.1  
定位：本文件是采集侧（当前无障碍捕获、`CaptureSource`、权限、与领域层的边界）的 Single Source of Truth。领域规则见 `docs/03_领域模型与业务规则.md`，层边界见 `docs/04_技术架构.md`，产品行为见 `docs/02_产品规格.md`。文件名不改。上游仓库的调研记录见 `docs/10_AutoAccounting接入结论.md`，那是未接入的调研，不是当前构建事实。

## 1. 当前事实

**v0.1 已交付的采集是账然自建的无障碍捕获，不是上游模块。**

代码事实：

- `app/settings.gradle.kts` 没有子项目 `include`。`app/build.gradle.kts` 没有 AutoAccounting 模块或坐标。当前 APK 未接入该上游。
- 微信 / 支付宝捕获在 `app/src/main/java/com/zhangran/app/capture/accessibility/AccessibilityCaptureService.kt`。服务把白名单支付结果页交给 `AccessibilityCapturePipeline`，再进入既有候选链，**只写待确认**。
- `app/src/main/java/com/zhangran/app/autoaccounting/CaptureSourceMapper.kt` 负责来源字符串到 `CaptureSource` 的映射，不是上游采集核心。
- 主 Manifest 实际声明见 §9。没有第二套采集实现。

账然负责：产品 UI、上述自建捕获、领域模型与领域决策、最终交易、Pending、Dedup、统计、预算、备份、用户修改保护。

## 2. 核心原则

不要：

```text
采集实现 → 直接写账然 Room 里的正式交易并跳过领域链
采集实现 → 自行决定 Pending / Confirmed
再做一套与无障碍捕获并行的采集实现
```

应该：

```text
AccessibilityCaptureService（白名单窗口采样）
      ↓
AccessibilitySnapshotIngest
      ↓
Normalize → Confidence → Dedup → Decision
      ↓
AccessibilityPendingGate（本路径不写 CONFIRMED）
      ↓
Repository → Room（待确认 / 日志 / 证据）
```

高置信自动入账不做。Decision 仍是唯一给出业务结论的地方；本路径的闸门只拒绝把 `CONFIRMED` 或 `DUPLICATE` 写成正式账。

### 2.1 受控上游补丁

当前没有上游模块，也没有宿主补丁仓。双 APK 时期的 `IAppAdapter` 注册方式不是现状。原 zhangran://capture 接收入口已删除。

## 3. 职责划分

### 3.1 无障碍采集（已交付）

`app/src/main/java/com/zhangran/app/capture/accessibility/` 负责：

1. 只读微信、支付宝（包名见 `AccessibilityTargets`）。不通过 PackageManager 查询已安装应用。
2. 采样只认事件包名自己的窗口（`PaymentWindowResolver`）。账然自身、桌面、最近任务和系统界面不当成支付页。
3. 延迟采样后交给应用级作用域（`AccessibilityCapturePipeline`），服务销毁不取消已经采到的快照。
4. 解析支付结果页（`AccessibilitySnapshotParser`）：有结果用语时必须是节点全文；微信在不是会话列表、树里没有结果用语、恰好一笔金额且有「完成」时记为支出。支付宝和其他包没有结果用语时不记。不猜分类、不猜账户。商户不得取导航、按钮、字段标签、支付方式或运营文案。
5. 拒绝原因写入 `capture_logs`（`AccessibilityRejectionLog`），同一原因在限流窗口内只留一条。拒绝不写页面正文，不更新上次成功捕获时间，不创建交易。

### 3.2 账然 capture 根包（接入与保真）

根包还有进程内接口类型，供校验、脱敏和写日志，**当前没有上游产出向它投递**：

- `CollectorEventSource` / `CaptureProcessor`：接口版本校验、脱敏、写 `capture_logs` / evidence。版本不一致时写日志并建议 Pending，不解析产出。
- `CaptureSubmitter`：应用级作用域上的提交入口。生产代码里没有页面再调用它。
- `AccessibilitySnapshotFidelity` 复用 `CaptureProcessor.sanitize` 做脱敏。

本层不决定 Pending / Confirmed，不直接写正式交易的状态。

### 3.3 账然 autoaccounting 包

只有 `CaptureSourceMapper`：把来源字符串映射到 §5 的枚举。映射不到时不猜默认值。

不负责：Normalize、Confidence、Dedup、Decision，也不包含上游类型。

### 3.4 账然 Domain

负责：

- Normalize
- Confidence
- Dedup
- **Decision（唯一决定 Pending / Confirmed / Duplicate / ClearlyInvalid 的地方）**
- 用户修改保护（FieldEdit）
- Transaction

阈值与短路顺序见 `docs/03_领域模型与业务规则.md` §16。本文件 §14 只复述，不另定阈值。

### 3.5 采集层到领域层（当前通道）

无 URI scheme、无隐式 Intent、无 Base64URL 载荷。已交付通道是同一进程里的函数调用：

```text
AccessibilityCaptureService
      ↓
AccessibilitySnapshotIngest（白名单 → 窗口校验 → 解析 → 领域链 → 闸门 → 落库）
```

代码里仍保留的进程内接口（没有上游调用方）：

| 项 | 规定 |
|---|---|
| 类型 | `CollectorEventSource`（别名 `CaptureEventSource`），实现是 `CaptureProcessor` |
| 事件 | `CollectorEvent`（别名 `ExternalCaptureEvent`），携带 `CollectorOutput` |
| 接口版本 | `COLLECTOR_INTERFACE_VERSION`。不一致 → 写 `CaptureLog`，不解析产出 |
| 脱敏 | `CaptureProcessor.sanitize`；`rawCaptureRef` 按 `docs/02_产品规格.md` §20 |
| 禁止 | 采集侧直接写正式账、直接决定 Pending / Confirmed |
| 回执 | v0.1 不做回执 |

## 4. 接入类型

当前没有 `AutoAccountingAdapter` 这一类型，也没有上游 `BillInfoModel` 进入构建。来源映射的落点是 `CaptureSourceMapper`。无障碍路径自己组装 `RawCandidate`，再进入 §7 的领域链。

金额与时间口径不在采集侧另写：金额经 `Money`（`Long amountMinor`，禁止 `Double` / `Float` 落库）；页面上能解析的支付时间按 Asia/Shanghai 转成 UTC epoch millis，没有则用捕获时刻。

## 5. CaptureSource 与来源映射（SSOT）

统一枚举：

```text
NOTIFICATION
HOOK
ACCESSIBILITY
OCR
SMS
AI
MANUAL
```

上游来源 → 枚举映射（映射表必须按此执行，不得自行新增枚举值）：

| 上游来源 | 账然枚举 |
|---|---|
| Xposed / LSPosed Hook 系统通知 | NOTIFICATION |
| Xposed / LSPosed Hook 应用内账单数据 | HOOK |
| 无障碍读取页面可见文本 | ACCESSIBILITY |
| Shizuku / 截图 + OCR 识别 | OCR |
| 短信广播解析 | SMS |
| AI 辅助识别（在上游产生） | AI |
| 用户手工记账 | MANUAL |

约束：

- 枚举是 SSOT；`docs/02_产品规格.md`、`docs/03_领域模型与业务规则.md`、`docs/06_UI组件与页面规格.md` 只引用，不重复定义。
- 已交付的无障碍捕获使用 `ACCESSIBILITY`。表中其余来源是映射规则，不是当前 APK 已实现的采集通道（见 §8）。
- UI 展示文案与枚举的映射单独定义（例如 NOTIFICATION → “自动捕获 · 通知”），但存储值必须为枚举。
- 同一笔账若同时命中多个来源，取**可信度最高**的来源作为 `source`，其余来源写入证据。

可信度顺序（高 → 低，用于多来源命中时选 `source`）：

MANUAL > NOTIFICATION > HOOK > SMS > ACCESSIBILITY > AI > OCR

- 该顺序是 `source` 选择的唯一依据；其余命中来源必须写入证据。
- 顺序是 SSOT 的一部分，修改需走文档变更流程；实现不得自行调整。
- 未命中的未知来源不得回退到某个枚举（见本节映射表）：应保留原始值并进入 Pending 建议，
  不得静默归类。

## 6. 识别结果

无障碍解析结果不得直接等价于最终 Transaction。

需要转换：

```text
AccessibilityParsedFields
 ↓
RawCandidate → Candidate + CaptureEvidence
```

候选可以不完整（见 `docs/03_领域模型与业务规则.md` §3.2）。

## 7. Pipeline

```text
AccessibilityCaptureService
 ↓
AccessibilitySnapshotParser
 ↓
Candidate（账然）
 ↓
Normalize
 ↓
Confidence
 ↓
Dedup（只产出判重结论，不决定最终状态）
 ↓  判重结论：Duplicate | PossibleDuplicate | NoDuplicate
Decision（账然 Domain，唯一决定状态的地方）
 ├─ Duplicate         → DUPLICATE（保留候选与证据）
 ├─ PossibleDuplicate → PENDING（reason = POSSIBLE_DUPLICATE）
 ├─ ClearlyInvalid    → 不创建 Transaction，写 CaptureLog(IGNORED_INVALID)
 ├─ Uncertain         → PENDING（带 reason 集合）
 └─ 全部条件通过      → CONFIRMED
 ↓
AccessibilityPendingGate（仅无障碍这条路径）
```

约束：

- Dedup 与 Decision 是两个独立环节：Dedup 只回答“是否重复”，Decision 才决定 CONFIRMED / PENDING / DUPLICATE / ClearlyInvalid。
- `CONFIRMED` 只能由 Domain 的 Decision 环节产出；解析、Normalize、Confidence、Dedup、Repository 都不得直接产出 Confirmed 或 Pending。
- Decision 规则见 `docs/03_领域模型与业务规则.md` §16（顺序短路，规则 8 优先于 Confirmed）。
- 无障碍路径额外经过 `AccessibilityPendingGate`：Decision 给出 `CONFIRMED` 时改记待确认；`DUPLICATE` 与 `PossibleDuplicate` 也改记待确认并带上疑似重复。`ClearlyInvalid` 不创建 Transaction。本闸门不替代 Decision。

## 8. 采集来源（当前只做无障碍）

当前 APK 的采集通道只有 §10 的无障碍。不是账然自建的 `NotificationListenerService`，也没有通知、短信、OCR、Shizuku 或 Xposed / LSPosed 通道。这些都未实施，不得当作验收路径。

| 通道 | 现状 |
|---|---|
| 无障碍（微信 / 支付宝结果页） | 已交付，见 §10 |
| 通知监听 | 未实施；Manifest 未声明 `BIND_NOTIFICATION_LISTENER_SERVICE` |
| Xposed / LSPosed | 未实施 |
| OCR / Shizuku | 未实施，见 §11 |
| 短信 | 未实施；Manifest 未声明 `RECEIVE_SMS` / `READ_SMS` |
| 手工记账 | 用户在账然内直接记，`CaptureSource = MANUAL`，不经过本采集链 |

通知形态产出若以后出现，其 Envelope 字段仍以 `docs/03_领域模型与业务规则.md` §2 为准（含 `captureId` / `captureSource` / `listenerConnectedAt` / `isHistoricalReplay`）。缺失字段留空，不得用默认值伪造。解析通知 extras 时优先使用 `CharSequence`。

### 8.1 历史回灌隔离（通知形态产出的规则）

本小节是通知形态产出的规则，`CaptureProcessor` 仍按 `isHistoricalReplay` 记日志。无障碍路径写入的该标志为 false，不把支付结果页当历史回灌。

首次启用监听时，系统可能补发大量历史通知；重启后也可能补发。

规则：

- 以 `listenerConnectedAt` 为界：早于该时刻的 `postTime` 一律标记 `isHistoricalReplay = true`。
- 历史回灌事件**不得直接进入 CONFIRMED**，只能：
  - 进入 PENDING（reason = LOW_CONFIDENCE），或
  - 写捕获日志（若判定为 ClearlyInvalid）。
- 历史回灌事件同样参与去重（`docs/03_领域模型与业务规则.md` §12），避免与已有交易重复入账。
- 单次连接内的历史回灌数量必须写入捕获日志，便于用户排查。

### 8.2 去抖与重复投递

- 同一 `packageName + notificationId + postTime` 的重复投递必须被识别为同一事件（按 notification identity 去重）。
- 采集事件缺失 identity 字段时，按 `merchant + amountMinor` 相等且时间差 ≤ **180 秒**的语义兜底规则处理，仍不能确定则进入 Pending。该窗口与 `docs/03_领域模型与业务规则.md` §12 一致，不在这里另定。
- 无障碍另有同页停留合并：同一窗口、没有单号也没有支付时间、间隔 ≤ 15 秒的连续采样合成一条待确认（`SAME_PAGE_STAY_MILLIS`）。这是采样合并，不替换上一款 180 秒规则。

## 9. 权限（以主 Manifest 实际声明为准）

权威文件：`app/src/main/AndroidManifest.xml`。debug 清单 `app/src/debug/AndroidManifest.xml` 不新增 `uses-permission`。

主清单**没有**任何 `<uses-permission>`。已声明的组件：

| 组件 | 声明 |
|---|---|
| `AccessibilityCaptureService` | `android:exported="true"`，`android:permission="android.permission.BIND_ACCESSIBILITY_SERVICE"`。这是系统绑定服务时要持有的权限，不是应用用 `uses-permission` 申请的运行时权限 |
| `MainActivity` | 启动器 Activity |
| `FileProvider` | 导出日志用，`android:exported="false"` |

无障碍服务的读取范围在 `app/src/main/res/xml/accessibility_service_config.xml`：`canRetrieveWindowContent="true"`，`packageNames` 只含 `com.tencent.mm` 与 `com.eg.android.AlipayGphone`。

引导（`OnboardScreen`，见 `docs/06_UI组件与页面规格.md` §4.11）只含无障碍和电池优化。电池优化可以跳过，不是阻断条件。对象是本应用。

规则：

- 无障碍被关闭后，自动记账状态变为不可用；已捕获未处理的 Pending 保留。
- 不把通知监听、短信、悬浮窗或 `INTERNET` 写成当前采集的必需项。

### 9.1 当前未声明的权限

主清单未声明，采集实现也未持有：

| 权限 / 能力 | 当前 |
|---|---|
| `INTERNET`、`ACCESS_NETWORK_STATE` | 未声明。识别不走网络，也不走本机回环 |
| `BIND_NOTIFICATION_LISTENER_SERVICE` | 未声明 |
| `RECEIVE_SMS`、`READ_SMS` | 未声明 |
| `QUERY_ALL_PACKAGES` | 未声明。白名单包名写在代码里 |
| `FOREGROUND_SERVICE`、`FOREGROUND_SERVICE_SPECIAL_USE` | 未声明。不得用永久前台服务做保活 |
| `SYSTEM_ALERT_WINDOW` | 未声明。没有悬浮窗采集 UI |
| `POST_NOTIFICATIONS` | 未声明 |
| 电池优化豁免 | 仅引导，不阻断 |

## 10. 无障碍

实现类：`AccessibilityCaptureService`。

原则：

- 最小读取范围：只有微信、支付宝包名。
- 不持续把账然、桌面、多任务或系统界面当成支付页。
- 结果进入 §7 的统一候选链，再经闸门，只落待确认。
- 服务绑定时写连通诊断（状态与时间戳），不写交易。
- debug 包可把白名单采样写成应用私有目录里的脱敏 JSON；release 不写。

## 11. OCR

当前未实施。APK 里没有截图识别，也没有 Shizuku。

若将来另有切口要做 OCR，仍然：

- 截图只临时保存，完成后删除
- 不默认上传
- 不进入备份包
- 账然不把截图当账务数据持久化

## 12. AI

当前未实施。APK 里没有 AI 识别器。

规则（一旦存在识别器也必须遵守）：

不能：

```text
AI → 直接写 Transaction
```

必须：

```text
AI JSON
 ↓
Schema Validation
 ↓
Domain Validation
 ↓
Dedup
 ↓
Decision
 ↓
Pending / Confirmed
```

- AI 默认关闭。
- AI 返回非法 JSON 或 schema 校验失败 → 候选标记不完整并进入 Pending（reason = LOW_CONFIDENCE），同时写捕获日志；不得重试到静默失败。

## 13. 规则

v0.1 只有**一个**规则对象（解析规则），可以来自用户在账然侧维护的规则。当前 APK 没有上游规则库。

规则字段清单（ruleId / priority / include / exclude / direction / engineVersion / matchedKeywords / rejectedKeywords）的权威定义见 `docs/02_产品规格.md` §16，本节只补充识别侧的语义约束，不重复定义字段。

补充约束：

- `priority`：数值越小优先级越高；多规则命中时取 priority 最小者，其余命中写入证据。
- 匹配语义（contains / exact / regex、大小写与全半角、multi-hit 裁决）见 `docs/02_产品规格.md` §16。
- 规则引擎输出证据，证据必须落库。
- 若同时存在外部规则与用户规则：外部规则优先用于识别，用户规则用于分类与账户推荐；冲突时以候选 confidence 高者为准，并在证据中同时记录两者。当前构建没有外部规则。
- `parserVersion` 在本项目统一解释为规则/版本标识，账然侧字段名为 `engineVersion`；账然不维护自有 Parser 版本号。

## 14. 置信度

至少包含：

```text
merchantConfidence
amountConfidence
directionConfidence
categoryConfidence
accountConfidence
overallConfidence
```

判定规则（权威定义见 `docs/03_领域模型与业务规则.md` §16）：

- 关键字段（amount、direction）缺失或 confidence `< 0.5` → 整笔 Pending。
- `overallConfidence < 0.8`（默认阈值，可配置）→ Pending（reason = LOW_CONFIDENCE）。
- 分类无法确定（`categoryConfidence` 不足）→ Pending（reason = CATEGORY_UNCERTAIN），不允许猜分类入账。
- 阈值来源：账然配置（DataStore）。

## 15. 重复

重复判断由账然负责（`app/src/main/java/com/zhangran/app/domain/service/Dedup.kt`）。

判定规则见 `docs/03_领域模型与业务规则.md` §12（三级判定 + ±180 秒窗口）。当前 APK 未接入 AutoAccounting，没有另一套判重。

## 16. UI

当前 APK 没有上游界面，也没有悬浮窗记账面板。待确认的查看、编辑和入账使用账然自己的页面：

- `AutoLedgerScreen`
- `PendingScreen`
- `PendingEditScreen`
- `DuplicateReviewScreen`
- `LogsScreen`
- `OnboardScreen`

导航图不引用任何上游 UI 类。

## 17. 生命周期

自动识别不能假设主 Activity 一直停在前台。

无障碍路径（`AccessibilitySnapshotIngest.ingest`）在同一次调用中完成解析、领域链、闸门和落库：先得到闸门结论，再写待确认交易、`capture_logs` 与 evidence。失败写 `FAILED` 日志。不把事件只放在内存里就返回。

`AccessibilityCapturePipeline` 使用应用级作用域，避免服务销毁取消已经采到的快照。不使用永久前台服务。UI 通过 Flow 观察结果。

## 18. 故障隔离

单次识别失败不得：

- 让账然数据库不可用
- 让 UI 崩溃
- 破坏已有 Transaction

失败时：

- 写捕获日志（状态 `FAILED`）并保留已脱敏的原始事件
- 可重试；重试仍失败则保持失败日志供用户查看

无障碍服务不可用时：

- 自动记账状态必须显式展示不可用或疑似失效（§19），不得静默表现为“运行正常”
- 初始化与采样失败不得阻塞 App 启动；主界面与手动记账照常可用
- 授权被撤销后，不得崩溃、不得反复弹权限框、不得阻止手动记账
- 服务恢复后应能继续捕获；若必须重启应用，界面要写明

当前只有账然自己的 Room 库，没有第二套采集库。

## 19. 采集健康度（静默失效检测）

为避免采集静默失效导致漏账：

| 条件 | 系统行为 |
|---|---|
| 自动记账开启且连续 24 小时无任何捕获事件 | 自动记账状态置“疑似失效”，首页与自动记账页展示提示 |
| 用户主动关闭自动记账 | 不触发任何提示 |

约束：

- 健康度在进程内计算。`ZhangRanApp.onCreate` 启动 `AutoLedgerStaleFlipMonitor`（应用级协程作用域，`app/src/main/java/com/zhangran/app/di/AppScopeModule.kt` 写明不引入 WorkManager）。`app/gradle/libs.versions.toml` 与 `app/build.gradle.kts` 无该项依赖。状态由 `AutoLedgerStatusSource` 按开关、无障碍授权、上次捕获时间调用 `AutoLedgerHealth.resolve`（`app/src/main/java/com/zhangran/app/domain/service/AutoLedgerHealth.kt` 的 `STALE_AFTER_MILLIS` 为 24 小时，状态 `SUSPECTED_STALE`，文案「疑似失效」）。进入疑似失效时写一条可导出日志，同一次静默只写一条。自动记账页（`app/src/main/java/com/zhangran/app/ui/screen/autoLedger/AutoLedgerScreen.kt`）提示为「已超过 24 小时没有捕获。这只是状态提示，不会新增待确认。」
- “疑似失效”是状态提示，不得自动创建 Pending 记录，也不得自动关闭自动记账。
- 首次安装 / 首次开启后的 24 小时内不触发提示（`watchStartedAtMillis`，避免误报）。

### 19.1 必须能被发现的失效模式

| 失效模式 | 现象 | 检测方式 |
|---|---|---|
| 无障碍被关或总开关关闭 | 状态为不可用 | `AutoLedgerHealth` |
| 连续无捕获 | 状态为疑似失效 | 上表 24 小时 |
| 接口版本不匹配 | 进程内接口收到不受支持的版本 | 写 `CaptureLog`，不解析产出（§3.5） |
| 看错窗口或不是支付结果页 | 不入账 | 拒绝日志（§3.1） |

原则：宁可显示“疑似失效”，也不要静默表现为“运行正常”。

## 20. 许可证

当前 APK 未含 AutoAccounting 上游代码，不构成 GPL 衍生。

上游仓库若声明 GPL-3.0，只作为调研事实记在 `docs/10_AutoAccounting接入结论.md`。本构建没有编入该代码，因此不随包携带其 `LICENSE`，也不把账然 APK 写成 GPL 衍生作品。

## 21. 集成现状

AutoAccounting **未接入**。没有对应的 Gradle 模块，也没有进行中的库化或权限合并。

## 22. 升级

当前没有已接入的上游模块，因此没有版本合并流程在执行。映射表（§5）与权限表（§9）的修改仍须走文档变更，不得在实现里自行加枚举或权限。

## 23. 已交付采集的完成判据

- 无障碍服务的可用性在自动记账状态中可见
- 微信支付可捕获，支付宝支付可捕获，且只进待确认
- 金额正确（`amountMinor`）
- 方向按结果页用语；无法判断时不猜
- 商户只取解析结果，不取按钮或运营文案
- 来源为 `ACCESSIBILITY`，取值属于 §5
- 原始证据可查看，且已脱敏
- 重复可检测（`docs/03_领域模型与业务规则.md` §12）
- 不确定进入 Pending，且 reason 正确
- 明确无效写捕获日志，不产生 Transaction
- 用户修改不会被覆盖
- 捕获失败有日志
- 识别失败不破坏已有账务
- 连续 24 小时无捕获可显示疑似失效（§19）
- 主 Manifest 的权限与 §9 一致：无 `<uses-permission>`，无障碍服务使用 `BIND_ACCESSIBILITY_SERVICE` 作为组件权限

## 可能的未来方案（未批准、未实施）

本节不是现状，也不是排期。当前构建没有这些工作。

若另有经批准的切口，才可能讨论把 AutoAccounting 以 Gradle 模块内嵌进同一 APK。那一步未批准、未实施。一旦实施，必须重新做许可证评估：届时 APK 是否构成 GPL 衍生，以重新评估的结论为准，不能用现在的“未含上游代码”继续概括。

未批准前不做的事：

- 不把上游源码或坐标写进 `app/settings.gradle.kts` / `app/build.gradle.kts`
- 不把上游 UI 放进账然导航
- 不按旧的多权限矩阵去改 Manifest（现行权限以 §9 为准）
- 不恢复 zhangran://capture
- 不把 Xposed / LSPosed、Shizuku、OCR、短信或通知监听当成已经可用的通道

旧讨论里出现过、但没有落地的步骤（库化、剥离 Xposed、进程内交出上游产出、两套 Room 库隔离、悬浮窗面板、按上游版本重跑映射）全部属于本节，不是 §1 到 §23 的现状。
