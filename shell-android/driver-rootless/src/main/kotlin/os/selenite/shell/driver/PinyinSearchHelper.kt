package os.selenite.shell.driver

/**
 * Lightweight zero-dependency Chinese app-name to pinyin initials helper
 * for instant app drawer filtering (e.g. "wx" -> 微信, "zfb" -> 支付宝, "gd" -> 高德).
 */
object PinyinSearchHelper {
    private val KNOWN_APP_MAP: List<Pair<String, String>> = listOf(
        "微信" to "wx weixin",
        "支付宝" to "zfb zhifubao",
        "高德地图" to "gd gddt gaode",
        "百度地图" to "bd bddt baidu",
        "美团" to "mt meituan",
        "饿了么" to "elm eleme",
        "淘宝" to "tb taobao",
        "京东" to "jd jingdong",
        "拼多多" to "pdd pinduoduo",
        "小红书" to "xhs xiaohongshu",
        "抖音" to "dy douyin",
        "哔哩哔哩" to "blbl bilibili",
        "知乎" to "zh zhihu",
        "微博" to "wb weibo",
        "滴滴" to "dd didi",
        "飞书" to "fs feishu lark",
        "钉钉" to "dd dingding",
        "招商银行" to "zs zsyh cmb zhaoshang",
        "工商银行" to "gs gsyh icbc",
        "建设银行" to "js jsyh ccb",
        "农业银行" to "ny nyyh abc",
        "中国银行" to "zg zgyh boc",
        "云闪付" to "ysf unionpay",
        "个人所得税" to "grsds shui tax",
        "铁路12306" to "tl 12306",
        "王者荣耀" to "wz wzry wangzhe",
        "和平精英" to "hp hpjy",
        "原神" to "ys yuanshen",
        "浏览器" to "llq liulanqi browser",
        "日历" to "rl rili calendar",
        "时钟" to "sz shizhong clock",
        "闹钟" to "nz naozhong alarm",
        "计算器" to "jsq jisuanqi calc",
        "笔记" to "bj biji note",
        "邮件" to "yj youjian mail",
        "文件" to "wj wenjian files",
        "相机" to "xj xiangji camera",
        "相册" to "xc xiangce gallery",
        "设置" to "sz shezhi settings",
        "短信" to "dx duanxin sms",
        "电话" to "dh dianhua phone",
        "月光水晶" to "yg ygss selenite",
    )

    fun initialsFor(label: String): String {
        val lower = label.lowercase()
        val matched = KNOWN_APP_MAP.firstOrNull { (k, _) -> lower.contains(k.lowercase()) }?.second
        if (matched != null) return matched
        return lower.filter { it.isLetterOrDigit() }
    }

    fun matches(label: String, packageName: String, initials: String, query: String): Boolean {
        val q = query.trim().lowercase()
        if (q.isEmpty()) return true
        return label.lowercase().contains(q) ||
            packageName.lowercase().contains(q) ||
            initials.lowercase().contains(q)
    }
}
