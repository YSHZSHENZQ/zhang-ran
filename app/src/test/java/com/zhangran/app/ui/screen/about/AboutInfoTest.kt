/**
 * 关于页文案断言（`M4d` §3/A11；防止后人写回禁用措辞或示例版本）。
 *
 * 纯 JVM：只校验 [AboutInfo] 的静态文案。
 */
package com.zhangran.app.ui.screen.about

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class AboutInfoTest {

    @Test
    fun A3_隐私四条逐字且顺序固定() {
        assertEquals(
            listOf(
                "所有数据仅存储在本地",
                "账务数据不出本机",
                "不收集、不上传任何信息",
                "接入采集核心后，无障碍服务只读取可见文本",
            ),
            AboutInfo.PRIVACY_LINES,
        )
    }

    @Test
    fun A3_不含任何禁用措辞() {
        val allText = AboutInfo.allText()
        listOf("不申请 INTERNET", "不申请网络权限", "整个方案不联网", "完全离线", "零网络")
            .forEach { forbidden ->
                assertFalse("不得出现「$forbidden」", allText.contains(forbidden))
            }
        // D2：U3 声明 INTERNET 前，当前文案不得出现该字样
        assertFalse("当前文案不得出现 INTERNET", allText.contains("INTERNET"))
    }

    @Test
    fun A4_开源信息与采集核心为未接入口径() {
        assertTrue(AboutInfo.LICENSE_SUMMARY.contains("账然自身未声明开源许可（个人自用项目）"))
        assertTrue(AboutInfo.LICENSE_SUMMARY.contains("当前 APK 未含 AutoAccounting 上游代码，不构成 GPL 衍生"))
        assertTrue(AboutInfo.LICENSE_SUMMARY.contains("若将来经批准接入，须重新做许可证评估"))
        assertFalse(AboutInfo.LICENSE_SUMMARY.contains("内嵌采集核心"))
        assertEquals("账然未声明开源许可", AboutInfo.LICENSE_ROW_DESCRIPTION)

        assertTrue(AboutInfo.CAPTURE_CORE_SUMMARY.contains("账然自建的无障碍捕获"))
        assertTrue(AboutInfo.CAPTURE_CORE_SUMMARY.contains("只进待确认"))
        assertTrue(AboutInfo.CAPTURE_CORE_SUMMARY.contains("AutoAccounting 未接入"))
        assertTrue(AboutInfo.CAPTURE_CORE_SUMMARY.contains("没有该 Gradle 模块"))
        assertFalse(AboutInfo.CAPTURE_CORE_SUMMARY.contains("Gradle 模块内嵌"))
        assertFalse(AboutInfo.CAPTURE_CORE_SUMMARY.contains("冻结 commit"))
        assertEquals("自建无障碍捕获 · 未接入上游", AboutInfo.CAPTURE_CORE_ROW_DESCRIPTION)
    }

    @Test
    fun A5_不含三个网络入口名称与原型示例版本() {
        val allText = AboutInfo.allText()
        listOf("GitHub 仓库", "反馈与建议", "检查更新", "版本 1.0.0").forEach { forbidden ->
            assertFalse("不得出现「$forbidden」", allText.contains(forbidden))
        }
    }

    @Test
    fun 标语与版本前缀正确() {
        assertEquals("账然", AboutInfo.APP_NAME)
        assertEquals("不主动，不打扰", AboutInfo.SLOGAN_LINE_1)
        assertEquals("账目自然清晰", AboutInfo.SLOGAN_LINE_2)
        assertEquals("版本 ", AboutInfo.VERSION_PREFIX)
    }

    private fun AboutInfo.allText(): String = buildString {
        append(APP_NAME)
        append(SLOGAN_LINE_1)
        append(SLOGAN_LINE_2)
        append(PRIVACY_LINES.joinToString())
        append(LICENSE_SUMMARY)
        append(LICENSE_ROW_DESCRIPTION)
        append(CAPTURE_CORE_ROW_DESCRIPTION)
        append(CAPTURE_CORE_SUMMARY)
    }
}
