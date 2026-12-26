package com.example.game

import android.content.Context
import org.json.JSONArray
import org.json.JSONObject
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

data class GameSettings(
  val sound: Boolean = true,
  val music: Boolean = false,
  val vibration: Boolean = true,
  val colorBlind: Boolean = false
)

data class SaveData(
  val coins: Int = RemoteConfigStore.current.coinConfig.startingCoins,
  val lastMode: String = "classic",
  val currentLevel: Map<String, Int> = GameConfig.MODES.associate { it.id to 1 },
  val stars: Map<String, Map<Int, Int>> = GameConfig.MODES.associate { it.id to emptyMap() },
  val unlockedSkins: Set<String> = GameConfig.MODES.map { it.skins.first().id }.toSet(),
  val selectedSkin: Map<String, String> = GameConfig.MODES.associate { it.id to it.skins.first().id },
  val settings: GameSettings = GameSettings(),
  val lastDailyRewardDate: String = "",
  val streakCount: Int = 0,
  val lastStreakDate: String = "",
  val lastFreeSpinDate: String = "",
  val bonusSpins: Int = 0,
  val bonusUndoBank: Int = 0,
  val inviteCode: String = "",
  val inviteClaims: Int = 0,
  val lastInviteShareDate: String = "",
  val competitionWins: Int = 0,
  val competitionClaimedDates: Map<String, String> = emptyMap(),
  val competitionBestMoves: Map<String, Int> = emptyMap(),
  val winsSinceInterstitial: Int = 0,
  val lastInterstitialAt: Long = 0L,
  val adCountDate: String = "",
  val interstitialsShownToday: Int = 0,
  val rewardedShownToday: Int = 0
)

class GameStorage(context: Context) {
  private val prefs = context.getSharedPreferences("csm_prefs", Context.MODE_PRIVATE)
  private var state: SaveData = loadFromPrefs()

  fun get(): SaveData = state

  init {
    if (state.inviteCode.isBlank()) {
      state = state.copy(inviteCode = generateInviteCode())
      persist()
    }
  }

  private fun generateInviteCode(): String {
    val chars = "ABCDEFGHJKLMNPQRSTUVWXYZ23456789"
    return "CSM-" + (1..6).map { chars[kotlin.random.Random.nextInt(chars.length)] }.joinToString("")
  }

  private fun todayKey(): String =
    SimpleDateFormat("yyyy-MM-dd", Locale.US).format(Date())

  private fun yesterdayKey(): String {
    val cal = java.util.Calendar.getInstance()
    cal.add(java.util.Calendar.DAY_OF_YEAR, -1)
    return SimpleDateFormat("yyyy-MM-dd", Locale.US).format(cal.time)
  }

  fun isDailyRewardAvailable(): Boolean = state.lastDailyRewardDate != todayKey()

  fun isStreakClaimAvailable(): Boolean = state.lastStreakDate != todayKey()

  fun currentDisplayStreak(): Int {
    val today = todayKey()
    val yesterday = yesterdayKey()
    return when {
      state.lastStreakDate == today -> state.streakCount.coerceAtLeast(1)
      state.lastStreakDate == yesterday -> state.streakCount.coerceAtLeast(0)
      else -> 0
    }
  }

  fun nextStreakDayIndex(): Int {
    val today = todayKey()
    val yesterday = yesterdayKey()
    return when {
      state.lastStreakDate == today -> ((state.streakCount - 1).coerceAtLeast(0)) % GameConfig.DAILY_STREAK_REWARDS.size
      state.lastStreakDate == yesterday -> state.streakCount % GameConfig.DAILY_STREAK_REWARDS.size
      else -> 0
    }
  }

  fun claimDailyStreak(multiplier: Int = 1): Int {
    val today = todayKey()
    if (state.lastStreakDate == today) return 0
    val yesterday = yesterdayKey()
    val newStreak = if (state.lastStreakDate == yesterday) state.streakCount + 1 else 1
    val dayIdx = (newStreak - 1) % GameConfig.DAILY_STREAK_REWARDS.size
    val earned = GameConfig.DAILY_STREAK_REWARDS[dayIdx] * multiplier.coerceAtLeast(1)
    state = state.copy(
      coins = state.coins + earned,
      streakCount = newStreak,
      lastStreakDate = today,
      lastDailyRewardDate = today
    )
    persist()
    return earned
  }

  fun isFreeSpinAvailable(): Boolean = state.lastFreeSpinDate != todayKey()

  fun totalSpinsAvailable(): Int = (if (isFreeSpinAvailable()) 1 else 0) + state.bonusSpins

  fun addBonusSpin(count: Int = 1): SaveData {
    state = state.copy(bonusSpins = state.bonusSpins + count.coerceAtLeast(0))
    persist()
    return state
  }

  fun consumeSpinAndAward(reward: SpinReward): SaveData {
    val today = todayKey()
    val freeAvail = state.lastFreeSpinDate != today
    val newLastFree = if (freeAvail) today else state.lastFreeSpinDate
    val newBonusSpins = if (!freeAvail && state.bonusSpins > 0) state.bonusSpins - 1 else state.bonusSpins
    state = state.copy(
      coins = state.coins + reward.coins,
      bonusUndoBank = state.bonusUndoBank + reward.undos,
      lastFreeSpinDate = newLastFree,
      bonusSpins = newBonusSpins
    )
    persist()
    return state
  }

  fun consumeBonusUndoBank(): Int {
    val amount = state.bonusUndoBank
    if (amount > 0) {
      state = state.copy(bonusUndoBank = 0)
      persist()
    }
    return amount
  }

  fun canClaimInviteBonus(): Boolean =
    state.inviteClaims < GameConfig.MAX_INVITE_REWARDS && state.lastInviteShareDate != todayKey()

  fun recordInviteShareAndReward(): Int {
    val today = todayKey()
    if (!canClaimInviteBonus()) return 0
    val earned = GameConfig.INVITE_BONUS_COINS
    state = state.copy(
      coins = state.coins + earned,
      inviteClaims = state.inviteClaims + 1,
      lastInviteShareDate = today
    )
    persist()
    return earned
  }

  fun isCompetitionClaimedToday(tierId: String): Boolean =
    state.competitionClaimedDates[tierId] == todayKey()

  fun recordCompetitionWin(tier: CompetitionTier, moves: Int): Int {
    val today = todayKey()
    val alreadyClaimed = state.competitionClaimedDates[tier.id] == today
    val reward = if (alreadyClaimed) 0 else tier.rewardCoins
    val bestMap = state.competitionBestMoves.toMutableMap()
    val prevBest = bestMap[tier.id]
    if (prevBest == null || moves < prevBest) bestMap[tier.id] = moves
    val claimedMap = state.competitionClaimedDates.toMutableMap()
    claimedMap[tier.id] = today
    state = state.copy(
      coins = state.coins + reward,
      competitionWins = state.competitionWins + 1,
      competitionClaimedDates = claimedMap,
      competitionBestMoves = bestMap
    )
    persist()
    return reward
  }

  fun totalStars(modeId: String): Int =
    state.stars[modeId]?.values?.sum() ?: 0

  fun starsFor(modeId: String, level: Int): Int =
    state.stars[modeId]?.get(level) ?: 0

  fun selectedSkin(modeId: String): String {
    val mode = GameConfig.getMode(modeId)
    val id = state.selectedSkin[modeId]
    return if (id != null && state.unlockedSkins.contains(id) && mode.skins.any { it.id == id }) {
      id
    } else {
      mode.skins.first().id
    }
  }

  fun isSkinUnlocked(skinId: String): Boolean = state.unlockedSkins.contains(skinId)

  fun addCoins(amount: Int): SaveData {
    if (amount > 0) {
      state = state.copy(coins = state.coins + amount)
      persist()
    }
    return state
  }

  fun spendCoins(amount: Int): Boolean {
    if (amount <= 0) return true
    if (state.coins < amount) return false
    state = state.copy(coins = state.coins - amount)
    persist()
    return true
  }

  fun setLastMode(modeId: String): SaveData {
    state = state.copy(lastMode = modeId)
    persist()
    return state
  }

  fun recordWin(modeId: String, level: Int, starsEarned: Int, coinsEarned: Int): SaveData {
    val modeStars = state.stars[modeId].orEmpty().toMutableMap()
    val prev = modeStars[level] ?: 0
    if (starsEarned > prev) modeStars[level] = starsEarned

    val newStarsMap = state.stars.toMutableMap()
    newStarsMap[modeId] = modeStars

    val newCurrent = state.currentLevel.toMutableMap()
    val curLv = newCurrent[modeId] ?: 1
    if (level >= curLv && level < GameConfig.MAX_LEVEL) {
      newCurrent[modeId] = level + 1
    }

    state = state.copy(
      coins = state.coins + coinsEarned,
      stars = newStarsMap,
      currentLevel = newCurrent
    )
    persist()
    return state
  }

  fun claimDailyReward(multiplier: Int): Int {
    val today = todayKey()
    if (state.lastDailyRewardDate == today) return 0
    val earned = GameConfig.COIN_DAILY_REWARD * multiplier.coerceAtLeast(1)
    state = state.copy(
      coins = state.coins + earned,
      lastDailyRewardDate = today
    )
    persist()
    return earned
  }

  fun unlockAndSelectSkin(modeId: String, skinId: String): SaveData {
    val unlocked = state.unlockedSkins.toMutableSet().apply { add(skinId) }
    val selected = state.selectedSkin.toMutableMap().apply { put(modeId, skinId) }
    state = state.copy(unlockedSkins = unlocked, selectedSkin = selected)
    persist()
    return state
  }

  fun selectSkin(modeId: String, skinId: String): SaveData {
    if (!state.unlockedSkins.contains(skinId)) return state
    val selected = state.selectedSkin.toMutableMap().apply { put(modeId, skinId) }
    state = state.copy(selectedSkin = selected)
    persist()
    return state
  }

  fun updateSettings(transform: (GameSettings) -> GameSettings): SaveData {
    state = state.copy(settings = transform(state.settings))
    persist()
    return state
  }

  private fun syncedAdCountsToday(): Pair<Int, Int> {
    val today = todayKey()
    return if (state.adCountDate == today) {
      state.interstitialsShownToday to state.rewardedShownToday
    } else {
      0 to 0
    }
  }

  fun canShowRewardedToday(config: AdConfig = GameConfig.AD_DEFAULTS): Boolean {
    if (!config.adsEnabled || !config.rewardedEnabled) return false
    if (config.maxRewardedPerDay <= 0) return true
    val (_, rewardedToday) = syncedAdCountsToday()
    return rewardedToday < config.maxRewardedPerDay
  }

  fun recordRewardedShown() {
    val today = todayKey()
    val (interToday, rewardedToday) = syncedAdCountsToday()
    state = state.copy(
      adCountDate = today,
      interstitialsShownToday = interToday,
      rewardedShownToday = rewardedToday + 1
    )
    persist()
  }

  fun recordInterstitialWinAndShouldShow(
    completedLevel: Int,
    lastRewardedAtMs: Long,
    config: AdConfig = GameConfig.AD_DEFAULTS
  ): Boolean {
    if (!config.adsEnabled || !config.interstitialEnabled) return false
    val now = System.currentTimeMillis()
    val today = todayKey()
    val (interToday, rewardedToday) = syncedAdCountsToday()

    if (lastRewardedAtMs > 0L && now - lastRewardedAtMs < config.gapAfterRewardedSec * 1000L) {
      return false
    }

    val wins = state.winsSinceInterstitial + 1
    val dailyLimitHit = config.maxInterstitialsPerDay > 0 && interToday >= config.maxInterstitialsPerDay
    val gapNotMet = state.lastInterstitialAt > 0L &&
      now - state.lastInterstitialAt < config.interstitialMinGapSec * 1000L

    if (dailyLimitHit ||
      completedLevel < config.firstInterstitialLevel ||
      wins < config.interstitialEvery ||
      gapNotMet
    ) {
      state = state.copy(
        winsSinceInterstitial = wins,
        adCountDate = today,
        interstitialsShownToday = interToday,
        rewardedShownToday = rewardedToday
      )
      persist()
      return false
    }

    // Counter resets & daily count increments only when interstitial actually shows.
    state = state.copy(
      winsSinceInterstitial = wins,
      adCountDate = today,
      interstitialsShownToday = interToday,
      rewardedShownToday = rewardedToday
    )
    persist()
    return true
  }

  fun recordInterstitialShown() {
    val today = todayKey()
    val (interToday, rewardedToday) = syncedAdCountsToday()
    state = state.copy(
      winsSinceInterstitial = 0,
      lastInterstitialAt = System.currentTimeMillis(),
      adCountDate = today,
      interstitialsShownToday = interToday + 1,
      rewardedShownToday = rewardedToday
    )
    persist()
  }

  fun resetAll(): SaveData {
    state = SaveData(inviteCode = generateInviteCode())
    persist()
    return state
  }

  private fun loadFromPrefs(): SaveData {
    val raw = prefs.getString(GameConfig.SAVE_KEY, null) ?: return SaveData()
    return runCatching {
      val obj = JSONObject(raw)
      val def = SaveData()

      val unlocked = def.unlockedSkins.toMutableSet()
      val unlockedArr = obj.optJSONArray("unlockedSkins")
      if (unlockedArr != null) {
        for (i in 0 until unlockedArr.length()) {
          unlocked.add(unlockedArr.getString(i))
        }
      }

      val curMap = def.currentLevel.toMutableMap()
      val curObj = obj.optJSONObject("currentLevel")
      if (curObj != null) {
        GameConfig.MODES.forEach { m ->
          val lv = curObj.optInt(m.id, 1)
          curMap[m.id] = lv.coerceIn(1, GameConfig.MAX_LEVEL)
        }
      }

      val starsMap = def.stars.toMutableMap()
      val starsObj = obj.optJSONObject("stars")
      if (starsObj != null) {
        GameConfig.MODES.forEach { m ->
          val mObj = starsObj.optJSONObject(m.id)
          if (mObj != null) {
            val map = mutableMapOf<Int, Int>()
            val keys = mObj.keys()
            while (keys.hasNext()) {
              val k = keys.next()
              val lv = k.toIntOrNull()
              val v = mObj.optInt(k, 0)
              if (lv != null && v in 1..3) map[lv] = v
            }
            starsMap[m.id] = map
          }
        }
      }

      val selMap = def.selectedSkin.toMutableMap()
      val selObj = obj.optJSONObject("selectedSkin")
      if (selObj != null) {
        GameConfig.MODES.forEach { m ->
          val s = selObj.optString(m.id, m.skins.first().id)
          if (unlocked.contains(s) && m.skins.any { it.id == s }) selMap[m.id] = s
        }
      }

      val sObj = obj.optJSONObject("settings")
      val settings = if (sObj != null) {
        GameSettings(
          sound = sObj.optBoolean("sound", true),
          music = false,
          vibration = sObj.optBoolean("vibration", true),
          colorBlind = sObj.optBoolean("colorBlind", false)
        )
      } else GameSettings()

      val compDates = mutableMapOf<String, String>()
      obj.optJSONObject("competitionClaimedDates")?.let { cdObj ->
        val keys = cdObj.keys()
        while (keys.hasNext()) {
          val k = keys.next()
          compDates[k] = cdObj.optString(k, "")
        }
      }
      val compBest = mutableMapOf<String, Int>()
      obj.optJSONObject("competitionBestMoves")?.let { cbObj ->
        val keys = cbObj.keys()
        while (keys.hasNext()) {
          val k = keys.next()
          val v = cbObj.optInt(k, 0)
          if (v > 0) compBest[k] = v
        }
      }

      val lm = obj.optString("lastMode", "classic")
      val loadedCode = obj.optString("inviteCode", "")
      SaveData(
        coins = obj.optInt("coins", def.coins).coerceAtLeast(0),
        lastMode = if (GameConfig.MODES.any { it.id == lm }) lm else "classic",
        currentLevel = curMap,
        stars = starsMap,
        unlockedSkins = unlocked,
        selectedSkin = selMap,
        settings = settings,
        lastDailyRewardDate = obj.optString("lastDailyRewardDate", ""),
        streakCount = obj.optInt("streakCount", 0).coerceAtLeast(0),
        lastStreakDate = obj.optString("lastStreakDate", ""),
        lastFreeSpinDate = obj.optString("lastFreeSpinDate", ""),
        bonusSpins = obj.optInt("bonusSpins", 0).coerceAtLeast(0),
        bonusUndoBank = obj.optInt("bonusUndoBank", 0).coerceAtLeast(0),
        inviteCode = if (loadedCode.isNotBlank()) loadedCode else generateInviteCode(),
        inviteClaims = obj.optInt("inviteClaims", 0).coerceAtLeast(0),
        lastInviteShareDate = obj.optString("lastInviteShareDate", ""),
        competitionWins = obj.optInt("competitionWins", 0).coerceAtLeast(0),
        competitionClaimedDates = compDates,
        competitionBestMoves = compBest,
        winsSinceInterstitial = obj.optInt("winsSinceInterstitial", 0).coerceAtLeast(0),
        lastInterstitialAt = obj.optLong("lastInterstitialAt", 0L).coerceAtLeast(0L),
        adCountDate = obj.optString("adCountDate", ""),
        interstitialsShownToday = obj.optInt("interstitialsShownToday", 0).coerceAtLeast(0),
        rewardedShownToday = obj.optInt("rewardedShownToday", 0).coerceAtLeast(0)
      )
    }.getOrElse { SaveData(inviteCode = generateInviteCode()) }
  }

  private fun persist() {
    runCatching {
      val root = JSONObject().apply {
        put("coins", state.coins)
        put("lastMode", state.lastMode)
        put("lastDailyRewardDate", state.lastDailyRewardDate)
        put("streakCount", state.streakCount)
        put("lastStreakDate", state.lastStreakDate)
        put("lastFreeSpinDate", state.lastFreeSpinDate)
        put("bonusSpins", state.bonusSpins)
        put("bonusUndoBank", state.bonusUndoBank)
        put("inviteCode", state.inviteCode)
        put("inviteClaims", state.inviteClaims)
        put("lastInviteShareDate", state.lastInviteShareDate)
        put("competitionWins", state.competitionWins)
        put("competitionClaimedDates", JSONObject().apply { state.competitionClaimedDates.forEach { (k, v) -> put(k, v) } })
        put("competitionBestMoves", JSONObject().apply { state.competitionBestMoves.forEach { (k, v) -> put(k, v) } })
        put("winsSinceInterstitial", state.winsSinceInterstitial)
        put("lastInterstitialAt", state.lastInterstitialAt)
        put("adCountDate", state.adCountDate)
        put("interstitialsShownToday", state.interstitialsShownToday)
        put("rewardedShownToday", state.rewardedShownToday)

        put("unlockedSkins", JSONArray().apply { state.unlockedSkins.forEach { put(it) } })
        put("currentLevel", JSONObject().apply { state.currentLevel.forEach { (k, v) -> put(k, v) } })
        put("selectedSkin", JSONObject().apply { state.selectedSkin.forEach { (k, v) -> put(k, v) } })
        put("stars", JSONObject().apply {
          state.stars.forEach { (m, map) ->
            put(m, JSONObject().apply { map.forEach { (lv, st) -> put(lv.toString(), st) } })
          }
        })
        put("settings", JSONObject().apply {
          put("sound", state.settings.sound)
          put("music", state.settings.music)
          put("vibration", state.settings.vibration)
          put("colorBlind", state.settings.colorBlind)
        })
      }
      prefs.edit().putString(GameConfig.SAVE_KEY, root.toString()).apply()
    }
  }
}
