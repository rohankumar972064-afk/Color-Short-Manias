package com.example.game

import android.content.Context
import android.os.SystemClock
import android.util.Log
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import org.json.JSONObject
import java.io.ByteArrayOutputStream
import java.net.HttpURLConnection
import java.net.URL
import java.util.concurrent.atomic.AtomicBoolean

private const val REMOTE_TAG = "RemoteConfig"
private const val PREFS_NAME = "csm_remote_config"
private const val KEY_JSON = "cached_json"
private const val MAX_CONFIG_BYTES = 64 * 1024
private val AD_UNIT_ID_REGEX = Regex("^ca-app-pub-\\d{10,20}/\\d{6,16}$")

data class CoinConfig(
  val startingCoins: Int = GameControls.STARTING_COINS,
  val winBase: Int = GameControls.COIN_WIN_BASE,
  val winPerStar: Int = GameControls.COIN_WIN_PER_STAR,
  val winAdMultiplier: Int = GameControls.WIN_AD_MULTIPLIER,
  val dailyReward: Int = GameControls.COIN_DAILY_REWARD,
  val dailyAdMultiplier: Int = GameControls.DAILY_AD_MULTIPLIER,
  val dailyStreakRewards: List<Int> = GameControls.DAILY_STREAK_REWARDS,
  val inviteBonusCoins: Int = GameControls.INVITE_BONUS_COINS,
  val maxInviteRewards: Int = GameControls.MAX_INVITE_REWARDS,
  val skinUnlock: Int = GameControls.COIN_SKIN_UNLOCK,
  val undoPack: Int = GameControls.COIN_UNDO_PACK,
  val undoPackAmount: Int = GameControls.UNDO_PACK_AMOUNT,
  val freeUndosPerLevel: Int = GameControls.FREE_UNDOS_PER_LEVEL,
  val extraTube: Int = GameControls.COIN_EXTRA_TUBE,
  val hint: Int = GameControls.COIN_HINT,
  val skipLevel: Int = GameControls.COIN_SKIP_LEVEL,
  val revealAll: Int = GameControls.COIN_REVEAL_ALL,
  val timeBonus: Int = GameControls.COIN_TIME_BONUS,
  val rushAdBonusSec: Int = GameControls.RUSH_AD_BONUS_SEC
)

data class LiveGameConfig(
  val version: Int = 0,
  val adConfig: AdConfig = GameControls.toAdConfig(),
  val coinConfig: CoinConfig = CoinConfig()
)

/**
 * In-memory holder so GameConfig getters always read the latest
 * validated GitHub remote config without blocking the UI thread.
 */
object RemoteConfigStore {
  @Volatile
  var current: LiveGameConfig = LiveGameConfig()
    internal set
}

/**
 * Fetches game_config.json over HTTPS from GitHub Raw, validates all fields,
 * caches the last valid copy in SharedPreferences for offline use, and updates
 * RemoteConfigStore + StateFlow so running apps react immediately.
 */
class RemoteConfigManager(context: Context) {
  private val prefs = context.applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
  private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
  private val fetching = AtomicBoolean(false)
  @Volatile
  private var lastFetchElapsedMs = 0L

  private val _config: MutableStateFlow<LiveGameConfig>
  val config: StateFlow<LiveGameConfig>

  init {
    val cached = loadCachedConfig()
    val initial = cached ?: LiveGameConfig()
    RemoteConfigStore.current = initial
    _config = MutableStateFlow(initial)
    config = _config.asStateFlow()
  }

  fun refresh(force: Boolean = false) {
    if (!GameControls.REMOTE_CONFIG_ENABLED) return
    val rawUrl = GameControls.REMOTE_CONFIG_URL.trim()
    if (!rawUrl.startsWith("https://")) {
      Log.w(REMOTE_TAG, "Rejected non-HTTPS remote config URL.")
      return
    }
    val now = SystemClock.elapsedRealtime()
    if (!force && lastFetchElapsedMs > 0L && now - lastFetchElapsedMs < GameControls.REMOTE_REFRESH_MIN_GAP_MS) {
      return
    }
    if (!fetching.compareAndSet(false, true)) return

    scope.launch {
      try {
        val jsonText = downloadJson(rawUrl)
        if (jsonText != null) {
          val parsed = parseConfig(jsonText)
          if (parsed != null) {
            lastFetchElapsedMs = SystemClock.elapsedRealtime()
            RemoteConfigStore.current = parsed
            _config.value = parsed
            prefs.edit().putString(KEY_JSON, jsonText).apply()
            Log.i(REMOTE_TAG, "Applied live config v${parsed.version}")
          }
        }
      } catch (e: Exception) {
        Log.w(REMOTE_TAG, "Remote config refresh skipped: ${e.message}")
      } finally {
        fetching.set(false)
      }
    }
  }

  private fun loadCachedConfig(): LiveGameConfig? {
    val cached = prefs.getString(KEY_JSON, null) ?: return null
    return runCatching { parseConfig(cached) }.getOrNull()
  }

  private fun downloadJson(urlString: String): String? {
    val conn = (URL(urlString).openConnection() as? HttpURLConnection) ?: return null
    return try {
      conn.requestMethod = "GET"
      conn.connectTimeout = 6_000
      conn.readTimeout = 6_000
      conn.useCaches = false
      conn.instanceFollowRedirects = false
      conn.setRequestProperty("Cache-Control", "no-cache")
      conn.setRequestProperty("Accept", "application/json")

      if (conn.responseCode != HttpURLConnection.HTTP_OK) {
        Log.w(REMOTE_TAG, "Remote config HTTP ${conn.responseCode}")
        return null
      }

      conn.inputStream.use { input ->
        val out = ByteArrayOutputStream()
        val buf = ByteArray(4096)
        var total = 0
        while (true) {
          val read = input.read(buf)
          if (read <= 0) break
          total += read
          if (total > MAX_CONFIG_BYTES) {
            Log.w(REMOTE_TAG, "Remote config exceeded size cap")
            return null
          }
          out.write(buf, 0, read)
        }
        out.toString(Charsets.UTF_8.name())
      }
    } finally {
      conn.disconnect()
    }
  }

  private fun parseConfig(rawJson: String): LiveGameConfig? {
    val root = JSONObject(rawJson)
    val baseAds = GameControls.toAdConfig()
    val baseCoins = CoinConfig()

    val version = root.optInt("configVersion", 1).coerceAtLeast(1)

    val adsObj = root.optJSONObject("ads")
    val adConfig = if (adsObj != null) {
      val adsOn = adsObj.optBoolean("adsEnabled", baseAds.adsEnabled)
      val bannerOn = adsObj.optBoolean("bannerEnabled", GameControls.BANNER_AD_ENABLED)
      val interOn = adsObj.optBoolean("interstitialEnabled", GameControls.INTERSTITIAL_AD_ENABLED)
      val rewardOn = adsObj.optBoolean("rewardedEnabled", GameControls.REWARDED_AD_ENABLED)
      AdConfig(
        adsEnabled = adsOn,
        bannerEnabled = adsOn && bannerOn,
        interstitialEnabled = adsOn && interOn,
        rewardedEnabled = adsOn && rewardOn,
        useTestAdsInDebug = adsObj.optBoolean("useTestAdsInDebug", baseAds.useTestAdsInDebug),
        bannerUnitId = validUnitId(adsObj.optString("bannerUnitId", ""), baseAds.bannerUnitId),
        interstitialUnitId = validUnitId(adsObj.optString("interstitialUnitId", ""), baseAds.interstitialUnitId),
        rewardedUnitId = validUnitId(adsObj.optString("rewardedUnitId", ""), baseAds.rewardedUnitId),
        firstInterstitialLevel = adsObj.optInt("firstInterstitialLevel", baseAds.firstInterstitialLevel).coerceIn(1, 1000),
        interstitialEvery = adsObj.optInt("interstitialEveryNWins", baseAds.interstitialEvery).coerceIn(1, 100),
        interstitialMinGapSec = adsObj.optInt("interstitialMinGapSec", baseAds.interstitialMinGapSec).coerceIn(0, 86_400),
        gapAfterRewardedSec = adsObj.optInt("gapAfterRewardedSec", baseAds.gapAfterRewardedSec).coerceIn(0, 86_400),
        maxInterstitialsPerDay = adsObj.optInt("maxInterstitialsPerDay", baseAds.maxInterstitialsPerDay).coerceIn(0, 500),
        maxRewardedPerDay = adsObj.optInt("maxRewardedPerDay", baseAds.maxRewardedPerDay).coerceIn(0, 500),
        maxInterstitialsPerSession = adsObj.optInt("maxInterstitialsPerSession", baseAds.maxInterstitialsPerSession).coerceIn(0, 200),
        maxRewardedPerSession = adsObj.optInt("maxRewardedPerSession", baseAds.maxRewardedPerSession).coerceIn(0, 200)
      )
    } else baseAds

    val coinsObj = root.optJSONObject("coins")
    val coinConfig = if (coinsObj != null) {
      val streakArr = coinsObj.optJSONArray("dailyStreakRewards")
      val streakList = if (streakArr != null && streakArr.length() > 0) {
        buildList {
          for (i in 0 until streakArr.length().coerceAtMost(31)) {
            add(streakArr.optInt(i, 30).coerceIn(1, 100_000))
          }
        }.ifEmpty { baseCoins.dailyStreakRewards }
      } else baseCoins.dailyStreakRewards

      CoinConfig(
        startingCoins = coinsObj.optInt("startingCoins", baseCoins.startingCoins).coerceIn(0, 1_000_000),
        winBase = coinsObj.optInt("winBase", baseCoins.winBase).coerceIn(0, 100_000),
        winPerStar = coinsObj.optInt("winPerStar", baseCoins.winPerStar).coerceIn(0, 50_000),
        winAdMultiplier = coinsObj.optInt("winAdMultiplier", baseCoins.winAdMultiplier).coerceIn(2, 10),
        dailyReward = coinsObj.optInt("dailyReward", baseCoins.dailyReward).coerceIn(0, 100_000),
        dailyAdMultiplier = coinsObj.optInt("dailyAdMultiplier", baseCoins.dailyAdMultiplier).coerceIn(2, 10),
        dailyStreakRewards = streakList,
        inviteBonusCoins = coinsObj.optInt("inviteBonusCoins", baseCoins.inviteBonusCoins).coerceIn(0, 100_000),
        maxInviteRewards = coinsObj.optInt("maxInviteRewards", baseCoins.maxInviteRewards).coerceIn(0, 100),
        skinUnlock = coinsObj.optInt("skinUnlock", baseCoins.skinUnlock).coerceIn(0, 1_000_000),
        undoPack = coinsObj.optInt("undoPack", baseCoins.undoPack).coerceIn(0, 100_000),
        undoPackAmount = coinsObj.optInt("undoPackAmount", baseCoins.undoPackAmount).coerceIn(1, 100),
        freeUndosPerLevel = coinsObj.optInt("freeUndosPerLevel", baseCoins.freeUndosPerLevel).coerceIn(0, 50),
        extraTube = coinsObj.optInt("extraTube", baseCoins.extraTube).coerceIn(0, 100_000),
        hint = coinsObj.optInt("hint", baseCoins.hint).coerceIn(0, 100_000),
        skipLevel = coinsObj.optInt("skipLevel", baseCoins.skipLevel).coerceIn(0, 100_000),
        revealAll = coinsObj.optInt("revealAll", baseCoins.revealAll).coerceIn(0, 100_000),
        timeBonus = coinsObj.optInt("timeBonus", baseCoins.timeBonus).coerceIn(0, 100_000),
        rushAdBonusSec = coinsObj.optInt("rushAdBonusSec", baseCoins.rushAdBonusSec).coerceIn(5, 300)
      )
    } else baseCoins

    return LiveGameConfig(version = version, adConfig = adConfig, coinConfig = coinConfig)
  }

  private fun validUnitId(candidate: String, fallback: String): String {
    val trimmed = candidate.trim()
    return if (AD_UNIT_ID_REGEX.matches(trimmed)) trimmed else fallback
  }
}
