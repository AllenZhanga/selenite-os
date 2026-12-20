package os.selenite.core.memory

object CrystalTemplates {
    fun tokyoTripTemplate(nowMillis: Long = System.currentTimeMillis()): CrystalMicroApp = CrystalMicroApp(
        id = "template-tokyo-trip",
        title = "东京 4 天行程微应用",
        origin = "由光棱 3 颗碎片结晶 · 纯本地",
        ttl = CrystalTtl.EPHEMERAL_UNTIL_ARCHIVED,
        createdAtMillis = nowMillis,
        blocks = listOf(
            CrystalBlock.CurrencyConverterBlock(
                id = "tokyo-cur",
                fromCurrency = "JPY",
                toCurrency = "CNY",
                rate = 0.048,
                amount = 3800.0,
            ),
            CrystalBlock.ChecklistBlock(
                id = "tokyo-chk",
                heading = "行前清单",
                items = listOf(
                    ChecklistItem(id = "t1", label = "护照与签证复印件", done = true),
                    ChecklistItem(id = "t2", label = "日标转换插头", done = false),
                    ChecklistItem(id = "t3", label = "新宿格拉斯丽酒店确认", done = false),
                ),
            ),
            CrystalBlock.BudgetBarBlock(
                id = "tokyo-bdg",
                label = "旅行预算进度",
                spent = 1240.0,
                total = 6000.0,
                currencySymbol = "¥",
            ),
            CrystalBlock.IntentActionRowBlock(
                id = "tokyo-act",
                actions = listOf(
                    CrystalActionChip(id = "a1", label = "导航浦东 T2", actionType = "navigate", payload = "上海浦东国际机场 T2"),
                    CrystalActionChip(id = "a2", label = "添加航班日程", actionType = "calendar", payload = "NH972 上海浦东 → 东京羽田"),
                ),
            ),
        ),
    )

    fun aaBillSplitTemplate(
        total: Double = 480.0,
        people: Int = 4,
        nowMillis: Long = System.currentTimeMillis(),
    ): CrystalMicroApp = CrystalMicroApp(
        id = "template-aa-$nowMillis",
        title = "$people 人聚餐 AA 分账",
        origin = "对话即造物 · 阅后即焚",
        createdAtMillis = nowMillis,
        blocks = listOf(
            CrystalBlock.BillSplitBlock(
                id = "aa-main",
                totalAmount = total,
                peopleCount = people,
                serviceFeeRate = 0.0,
                paidFlags = List(people) { it == 0 },
            ),
        ),
    )

    fun pomodoroTemplate(
        minutes: Int = 25,
        nowMillis: Long = System.currentTimeMillis(),
    ): CrystalMicroApp = CrystalMicroApp(
        id = "template-pomo-$nowMillis",
        title = "$minutes 分钟深潜番茄钟",
        origin = "对话即造物 · 搭配晶体结界",
        createdAtMillis = nowMillis,
        blocks = listOf(
            CrystalBlock.CountdownTimerBlock(
                id = "pomo-main",
                label = "深潜专注",
                durationSeconds = minutes * 60,
                remainingSeconds = minutes * 60,
                running = false,
            ),
        ),
    )

    fun hydrationTemplate(
        goal: Int = 8,
        nowMillis: Long = System.currentTimeMillis(),
    ): CrystalMicroApp = CrystalMicroApp(
        id = "template-water-$nowMillis",
        title = "今日饮水 $goal 杯打卡",
        origin = "对话即造物 · 阅后即焚",
        ttl = CrystalTtl.DAILY_RESET,
        createdAtMillis = nowMillis,
        blocks = listOf(
            CrystalBlock.ProgressCounterBlock(
                id = "water-main",
                label = "今日进度",
                current = 3,
                goal = goal,
                unit = "杯",
            ),
        ),
    )
}
