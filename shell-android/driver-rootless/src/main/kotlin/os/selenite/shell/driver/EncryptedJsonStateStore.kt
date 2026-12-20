package os.selenite.shell.driver

import android.content.Context
import kotlinx.serialization.Serializable
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json
import os.selenite.core.ai.ByomConfig
import os.selenite.core.memory.CrystalTemplates
import os.selenite.core.memory.MemoryRepository
import os.selenite.core.memory.SelenitePersistedState
import java.io.File

@Serializable
private data class EncryptedByomRecord(
    val providerId: String,
    val displayName: String,
    val baseUrl: String,
    val model: String,
    val encryptedApiKey: String,
    val temperature: Double = 0.3,
)

/**
 * Local-first JSON state store in app-private storage,
 * with BYOM API keys encrypted via AndroidKeyStore AES-256-GCM.
 */
class EncryptedJsonStateStore(
    context: Context,
    private val crypto: AndroidKeystoreCrypto = AndroidKeystoreCrypto(),
) : MemoryRepository {

    private val appContext = context.applicationContext
    private val stateFile = File(appContext.filesDir, "selenite_state_v1.json")
    private val byomFile = File(appContext.filesDir, "selenite_byom_v1.enc.json")

    private val json = Json {
        ignoreUnknownKeys = true
        encodeDefaults = true
        prettyPrint = false
        classDiscriminator = "type"
    }

    @Synchronized
    override fun loadState(): SelenitePersistedState {
        if (!stateFile.exists()) {
            return defaultFirstLaunchState()
        }
        return runCatching {
            json.decodeFromString<SelenitePersistedState>(stateFile.readText(Charsets.UTF_8))
        }.getOrElse { defaultFirstLaunchState() }
    }

    @Synchronized
    override fun saveState(state: SelenitePersistedState) {
        writeAtomically(stateFile, json.encodeToString(state))
    }

    @Synchronized
    fun loadByomConfig(): ByomConfig {
        if (!byomFile.exists()) return ByomConfig.DEEPSEEK_CHAT
        return runCatching {
            val rec = json.decodeFromString<EncryptedByomRecord>(byomFile.readText(Charsets.UTF_8))
            ByomConfig(
                providerId = rec.providerId,
                displayName = rec.displayName,
                baseUrl = rec.baseUrl,
                model = rec.model,
                apiKey = crypto.decryptFromBase64(rec.encryptedApiKey),
                temperature = rec.temperature,
            )
        }.getOrDefault(ByomConfig.DEEPSEEK_CHAT)
    }

    @Synchronized
    fun saveByomConfig(config: ByomConfig) {
        val rec = EncryptedByomRecord(
            providerId = config.providerId,
            displayName = config.displayName,
            baseUrl = config.baseUrl,
            model = config.model,
            encryptedApiKey = crypto.encryptToBase64(config.apiKey),
            temperature = config.temperature,
        )
        writeAtomically(byomFile, json.encodeToString(rec))
    }

    private fun writeAtomically(target: File, content: String) {
        val tmp = File(target.parentFile, "${target.name}.tmp")
        tmp.writeText(content, Charsets.UTF_8)
        if (!tmp.renameTo(target)) {
            target.writeText(content, Charsets.UTF_8)
            tmp.delete()
        }
    }

    private fun defaultFirstLaunchState(): SelenitePersistedState {
        val now = System.currentTimeMillis()
        return SelenitePersistedState(
            activeMicroApps = listOf(CrystalTemplates.tokyoTripTemplate(now)),
            prismShards = listOf(
                os.selenite.core.driver.PrismShard(
                    id = "seed-1",
                    sourcePackage = "com.tencent.mm",
                    sourceLabel = "微信群聊",
                    contentLabel = "行程文本",
                    text = "周三 10:25 落地羽田后先去新宿酒店寄存行李",
                    createdAtMillis = now - 60_000L,
                ),
                os.selenite.core.driver.PrismShard(
                    id = "seed-2",
                    sourcePackage = "com.xingin.xhs",
                    sourceLabel = "小红书",
                    contentLabel = "美食攻略",
                    text = "新宿 AFURI 柚子盐拉面 人均 ¥1400 日元",
                    createdAtMillis = now - 30_000L,
                ),
            ),
            alchemySnapshot = os.selenite.core.safety.NotificationAlchemySnapshot(
                chatFloodCount = 31,
                promoCount = 12,
                newsCount = 4,
                redBypassCount = 1,
                latestHighlight = "项目群把明天评审改到了 3 号会议室",
                pickupCodes = listOf(
                    os.selenite.core.safety.PickupCodeItem(
                        id = "seed-pickup-1",
                        courier = "顺丰",
                        code = "4-2-8819",
                        station = "菜鸟驿站",
                        sourceApp = "菜鸟",
                        timestampMillis = now - 180_000L,
                    ),
                ),
            ),
            auditLogs = listOf(
                os.selenite.core.safety.AuditEvent(
                    id = "seed-a1",
                    timestampMillis = now - 120_000L,
                    status = os.selenite.core.safety.AuditStatus.RED_BYPASS,
                    zone = os.selenite.core.safety.SafetyZone.RED,
                    source = "NotificationAlchemy",
                    detail = "红区直通（招商银行）：敏感/金融/验证码通知零读取零摄入",
                ),
                os.selenite.core.safety.AuditEvent(
                    id = "seed-a2",
                    timestampMillis = now - 240_000L,
                    status = os.selenite.core.safety.AuditStatus.ABSORBED,
                    zone = os.selenite.core.safety.SafetyZone.GREEN,
                    source = "NotificationAlchemy",
                    detail = "已静默吸收 47 条低优通知（群聊 31 / 促销 12 / 资讯 4）",
                ),
                os.selenite.core.safety.AuditEvent(
                    id = "seed-a3",
                    timestampMillis = now - 360_000L,
                    status = os.selenite.core.safety.AuditStatus.CRYSTALLIZED,
                    zone = os.selenite.core.safety.SafetyZone.GREEN,
                    source = "PrismDrop",
                    detail = "已加载示例原生微应用「东京 4 天行程微应用」",
                ),
            ),
        )
    }
}
