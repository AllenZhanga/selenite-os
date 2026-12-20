package os.selenite.shell.driver

import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class PinyinSearchHelperTest {

    @Test
    fun `matches common chinese apps by pinyin initials`() {
        val wxInitials = PinyinSearchHelper.initialsFor("微信")
        assertTrue(PinyinSearchHelper.matches("微信", "com.tencent.mm", wxInitials, "wx"))

        val zfbInitials = PinyinSearchHelper.initialsFor("支付宝")
        assertTrue(PinyinSearchHelper.matches("支付宝", "com.eg.android.AlipayGphone", zfbInitials, "zfb"))

        val gdInitials = PinyinSearchHelper.initialsFor("高德地图")
        assertTrue(PinyinSearchHelper.matches("高德地图", "com.autonavi.minimap", gdInitials, "gd"))
        assertFalse(PinyinSearchHelper.matches("高德地图", "com.autonavi.minimap", gdInitials, "wx"))
    }
}
