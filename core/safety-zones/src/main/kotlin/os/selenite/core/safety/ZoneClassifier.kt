package os.selenite.core.safety

/**
 * Classifies Android packages into Green / Yellow / Red safety zones.
 *
 * Principles:
 * 1. Core financial, payment, government/tax, password vault, and anti-cheat games are LOCKED Red.
 * 2. Unknown packages fail-safe to YELLOW (never GREEN).
 * 3. Users can adjust non-locked apps, or upgrade any app to a stricter zone.
 */
class ZoneClassifier(
    initialOverrides: Map<String, SafetyZone> = emptyMap(),
) {
    private val userOverrides = LinkedHashMap<String, SafetyZone>()

    init {
        initialOverrides.forEach { (pkg, zone) ->
            val defaultRule = defaultRuleFor(pkg)
            if (defaultRule == null || !defaultRule.locked || zone == SafetyZone.RED) {
                userOverrides[pkg] = zone
            }
        }
    }

    fun classify(packageName: String, appLabelHint: String = ""): ZoneRule {
        val normalizedPkg = packageName.trim().lowercase()
        val lockedRule = lockedRedRule(normalizedPkg, appLabelHint)
        if (lockedRule != null) return lockedRule

        userOverrides[packageName]?.let { overrideZone ->
            return ZoneRule(
                packageName = packageName,
                zone = overrideZone,
                locked = false,
                reason = "用户自定义分区",
            )
        }

        defaultRuleFor(normalizedPkg)?.let { return it }

        // Heuristic fallback
        val label = appLabelHint.lowercase()
        if (GREEN_PACKAGE_KEYWORDS.any { normalizedPkg.contains(it) } ||
            GREEN_LABEL_KEYWORDS.any { label.contains(it) }
        ) {
            return ZoneRule(
                packageName = packageName,
                zone = SafetyZone.GREEN,
                locked = false,
                reason = "识别为工具/效率/开放协议类应用",
            )
        }

        // Fail-safe default
        return ZoneRule(
            packageName = packageName,
            zone = SafetyZone.YELLOW,
            locked = false,
            reason = "未知应用默认保守归入黄区（Fail-Safe）",
        )
    }

    /**
     * Attempts to set a user override. Rejects downgrading locked Red apps.
     */
    fun setUserOverride(packageName: String, newZone: SafetyZone): Result<ZoneRule> {
        val locked = lockedRedRule(packageName.trim().lowercase(), "")
        if (locked != null && newZone != SafetyZone.RED) {
            return Result.failure(
                IllegalArgumentException("核心红区应用（${packageName}）已锁定，不可降级为 ${newZone.name}"),
            )
        }
        userOverrides[packageName] = newZone
        return Result.success(
            ZoneRule(packageName, newZone, locked = false, reason = "用户自定义分区"),
        )
    }

    fun getOverridesSnapshot(): Map<String, SafetyZone> = LinkedHashMap(userOverrides)

    fun getAllKnownDefaultRules(): List<ZoneRule> = BUILT_IN_RULES.values.toList()

    private fun lockedRedRule(normalizedPkg: String, appLabelHint: String): ZoneRule? {
        BUILT_IN_RULES[normalizedPkg]?.let { rule ->
            if (rule.locked && rule.zone == SafetyZone.RED) return rule
        }
        if (RED_PACKAGE_KEYWORDS.any { normalizedPkg.contains(it) }) {
            return ZoneRule(
                packageName = normalizedPkg,
                zone = SafetyZone.RED,
                locked = true,
                reason = "金融/支付/政务/密码安全或反作弊硬隔离",
            )
        }
        val label = appLabelHint.lowercase()
        if (label.isNotEmpty() && RED_LABEL_KEYWORDS.any { label.contains(it) }) {
            return ZoneRule(
                packageName = normalizedPkg,
                zone = SafetyZone.RED,
                locked = true,
                reason = "识别为金融/实名/凭证类红区应用",
            )
        }
        return null
    }

    private fun defaultRuleFor(normalizedPkg: String): ZoneRule? = BUILT_IN_RULES[normalizedPkg]

    companion object {
        private val RED_PACKAGE_KEYWORDS = listOf(
            "alipay", "cmb.pb", "icbc", "chinamworld", "abchina", "boc.", "unionpay",
            "pingan", "bank", "wallet", "payment", "gov.tax", "gov.cn", "mobileticket",
            "keepass", "bitwarden", "1password", "authenticator", "totp", "metamask",
            "tmgp.sgame", "tmgp.pubgmhd", "yuanshen", "genshin", "deltaforce",
        )

        private val RED_LABEL_KEYWORDS = listOf(
            "银行", "支付宝", "云闪付", "钱包", "个人所得税", "税务", "社保", "政务",
            "12306", "密码", "验证器", "王者荣耀", "和平精英", "原神",
        )

        private val GREEN_PACKAGE_KEYWORDS = listOf(
            "os.selenite", "browser", "firefox", "chrome", "edge", "mark.via",
            "calendar", "deskclock", "clock", "alarm", "calculator", "notes", "obsidian",
            "thunderbird", "k9mail", "filemanager", "documentsui", "autonavi.minimap",
            "baidu.baidumap", "recorder", "rss", "feereader",
        )

        private val GREEN_LABEL_KEYWORDS = listOf(
            "浏览器", "日历", "时钟", "闹钟", "计算器", "笔记", "邮件", "文件", "高德地图", "百度地图",
        )

        val BUILT_IN_RULES: Map<String, ZoneRule> = listOf(
            // Locked Red
            ZoneRule("com.eg.android.alipaygphone", SafetyZone.RED, true, "核心支付与账单硬隔离"),
            ZoneRule("cmb.pb", SafetyZone.RED, true, "银行金融核心禁区"),
            ZoneRule("com.icbc", SafetyZone.RED, true, "银行金融核心禁区"),
            ZoneRule("com.chinamworld.main", SafetyZone.RED, true, "银行金融核心禁区"),
            ZoneRule("com.android.bankabc", SafetyZone.RED, true, "银行金融核心禁区"),
            ZoneRule("com.chinamworld.bocmbci", SafetyZone.RED, true, "银行金融核心禁区"),
            ZoneRule("com.unionpay", SafetyZone.RED, true, "银行卡与支付安全禁区"),
            ZoneRule("com.pingan.paces.ccms", SafetyZone.RED, true, "金融/信用卡核心禁区"),
            ZoneRule("com.mobileticket", SafetyZone.RED, true, "12306 实名核验与购票"),
            ZoneRule("cn.gov.tax.its", SafetyZone.RED, true, "政务税务与身份隐私"),
            ZoneRule("com.x8bit.bitwarden", SafetyZone.RED, true, "密码管理器硬隔离"),
            ZoneRule("keepass2android.keepass2android", SafetyZone.RED, true, "密码库硬隔离"),
            ZoneRule("com.tencent.tmgp.sgame", SafetyZone.RED, true, "竞技手游反作弊保护"),
            ZoneRule("com.tencent.tmgp.pubgmhd", SafetyZone.RED, true, "竞技手游反作弊保护"),
            ZoneRule("com.mihoyo.yuanshen", SafetyZone.RED, true, "游戏反作弊保护"),

            // Yellow (closed commercial apps)
            ZoneRule("com.tencent.mm", SafetyZone.YELLOW, false, "社交封闭生态：仅前台辅助，发消息必确认"),
            ZoneRule("com.tencent.mobileqq", SafetyZone.YELLOW, false, "社交封闭生态：仅前台辅助，发消息必确认"),
            ZoneRule("com.sankuai.meituan", SafetyZone.YELLOW, false, "生活服务：直达页面，下单由人工完成"),
            ZoneRule("me.ele", SafetyZone.YELLOW, false, "外卖服务：直达页面，下单由人工完成"),
            ZoneRule("com.taobao.taobao", SafetyZone.YELLOW, false, "电商平台：禁止静默操作"),
            ZoneRule("com.jingdong.app.mall", SafetyZone.YELLOW, false, "电商平台：禁止静默操作"),
            ZoneRule("com.xunmeng.pinduoduo", SafetyZone.YELLOW, false, "电商平台：禁止静默操作"),
            ZoneRule("com.xingin.xhs", SafetyZone.YELLOW, false, "内容社区：仅透明识屏/收集公开笔记"),
            ZoneRule("com.ss.android.ugc.aweme", SafetyZone.YELLOW, false, "内容社区：仅透明辅助"),
            ZoneRule("tv.danmaku.bili", SafetyZone.YELLOW, false, "内容社区：仅透明辅助"),
            ZoneRule("com.zhihu.android", SafetyZone.YELLOW, false, "内容社区：仅透明辅助"),
            ZoneRule("com.sina.weibo", SafetyZone.YELLOW, false, "内容社区：仅透明辅助"),
            ZoneRule("com.sdu.didi.psnger", SafetyZone.YELLOW, false, "出行服务：下单需人工确认"),
            ZoneRule("com.alibaba.android.rimet", SafetyZone.YELLOW, false, "办公IM：发送需人工确认"),
            ZoneRule("com.ss.android.lark", SafetyZone.YELLOW, false, "办公协作：发送需人工确认"),

            // Green (local tools, browsers, official Intent/MCP)
            ZoneRule("os.selenite.shell", SafetyZone.GREEN, false, "SeleniteOS 自身核心外壳"),
            ZoneRule("os.selenite.notes", SafetyZone.GREEN, false, "本地优先笔记"),
            ZoneRule("com.android.chrome", SafetyZone.GREEN, false, "浏览器网页检索与摘要"),
            ZoneRule("org.mozilla.focus", SafetyZone.GREEN, false, "隐私浏览器"),
            ZoneRule("org.mozilla.firefox", SafetyZone.GREEN, false, "开源浏览器"),
            ZoneRule("com.microsoft.emmx", SafetyZone.GREEN, false, "浏览器"),
            ZoneRule("mark.via", SafetyZone.GREEN, false, "极简浏览器"),
            ZoneRule("com.android.calendar", SafetyZone.GREEN, false, "系统日历 Intent"),
            ZoneRule("com.google.android.calendar", SafetyZone.GREEN, false, "日历 Intent"),
            ZoneRule("com.android.deskclock", SafetyZone.GREEN, false, "系统时钟与闹钟 Intent"),
            ZoneRule("com.android.calculator2", SafetyZone.GREEN, false, "本地计算器"),
            ZoneRule("org.thunderbird.android", SafetyZone.GREEN, false, "开源邮件（发送仍需确认）"),
            ZoneRule("com.autonavi.minimap", SafetyZone.GREEN, false, "官方 DeepLink 导航快车道"),
            ZoneRule("com.baidu.baidumap", SafetyZone.GREEN, false, "官方 DeepLink 导航快车道"),
        ).associateBy { it.packageName }
    }
}
