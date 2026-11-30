/**
 * 关于页的静态文案（`M4d` §4.2/§4.3；SSOT：`docs/06` §4.18、`docs/02` §18）。
 *
 * 集中存放的原因：
 * - 隐私 4 条必须**逐字**使用当前口径，禁止出现"不申请 INTERNET / 整个方案不联网"等旧措辞；
 * - TODO(U3): 声明 INTERNET 后，按 06 §4.18 恢复"仅用于本机回环"的精确表述（当前 Manifest 零权限）。
 * - 版本号不在这里（来自 `BuildConfig`，见 `AboutScreen`）；
 * - 采集核心来源与 commit 来自 `docs/07` §20 的版本锚点（冻结 commit `34b38f8`）。
 *
 * 本页**不实现** GitHub / 反馈 / 检查更新三个网络入口（`06` §562）。
 */
package com.zhangran.app.ui.screen.about

object AboutInfo {

    const val APP_NAME: String = "账然"

    const val SLOGAN_LINE_1: String = "不主动，不打扰"
    const val SLOGAN_LINE_2: String = "账目自然清晰"

    /** 隐私承诺（D1 口径，逐字；顺序固定）。 */
    val PRIVACY_LINES: List<String> = listOf(
        "所有数据仅存储在本地",
        "账务数据不出本机",
        "不收集、不上传任何信息",
        "接入采集核心后，无障碍服务只读取可见文本",
    )

    /** 开源协议摘要（点「开源协议」展开）。 */
    const val LICENSE_SUMMARY: String =
        "账然自身未声明开源许可（个人自用项目）。\n" +
            "当前 APK 未含 AutoAccounting 上游代码，不构成 GPL 衍生。" +
            "若将来经批准接入，须重新做许可证评估。"

    const val LICENSE_ROW_DESCRIPTION: String = "账然未声明开源许可"

    /** 采集核心现状（点「采集核心」展开）。不是已接入的上游模块。 */
    const val CAPTURE_CORE_ROW_DESCRIPTION: String = "自建无障碍捕获 · 未接入上游"

    /** 采集核心摘要（页内展开）。 */
    const val CAPTURE_CORE_SUMMARY: String =
        "采集是账然自建的无障碍捕获（微信、支付宝的支付结果页）。\n" +
            "识别结果进入统一候选链，只进待确认。\n" +
            "AutoAccounting 未接入，工程里没有该 Gradle 模块。\n" +
            "若另有经批准的切口才可能内嵌，须重新做许可证评估。"

    /** 版本文案前缀（实际值来自 `BuildConfig`，格式：`版本 0.1.0 (1)`）。 */
    const val VERSION_PREFIX: String = "版本 "

    /**
     * 明确**禁止**在本页出现的措辞/入口（供单测防回归）。
     *
     * - 旧双 APK 时代的隐私措辞（D1 已改口径）；
     * - 产品范围决定不提供的网络入口。
     */
    val FORBIDDEN_TEXTS: List<String> = listOf(
        "不申请 INTERNET",
        "不申请网络权限",
        "整个方案不联网",
        "完全离线",
        "零网络",
        "GitHub 仓库",
        "反馈与建议",
        "检查更新",
        "版本 1.0.0",
    )
}
