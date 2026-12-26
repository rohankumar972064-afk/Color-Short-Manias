package com.example.game

import androidx.compose.ui.graphics.Color

enum class ItemSymbol {
  CIRCLE, TRIANGLE, SQUARE, DIAMOND, STAR, CROSS,
  RING, HEART, PLUS_X, BAR, CRESCENT, HEX
}

enum class GemCut {
  DIAMOND, KITE, OCTA, SHIELD, EMERALD, HEX,
  MARQUISE, PENTA, TRAPEZ, CROWN, HEART_GEM, CUSHION
}

data class ItemColorSpec(
  val id: Int,
  val name: String,
  val color: Color,
  val light: Color,
  val dark: Color,
  val symbol: ItemSymbol,
  val gem: GemCut,
  val hasRing: Boolean,
  val darkSymbol: Boolean = false
)

data class SkinSpec(
  val id: String,
  val name: String,
  val desc: String,
  val free: Boolean,
  val lightTheme: Boolean,
  val accent: Color,
  val bgTop: Color,
  val bgBottom: Color
)

enum class ArtSculpture(val label: String, val targetColor: Int) {
  CORN("Golden Corn", 2),      // Yellow/Gold (matches Screenshot 1!)
  PEACOCK("Royal Peacock", 9), // Purple (matches Screenshot 2!)
  HEART("Ruby Heart", 0),      // Red
  LOTUS("Lotus Vessel", 10),   // Pink
  AMPHORA("Emerald Vase", 4),  // Green
  STAR("Cyan Chalice", 6)      // Cyan
}

data class ModeSpec(
  val index: Int,
  val id: String,
  val name: String,
  val shortName: String,
  val accent: Color,
  val pourMode: Boolean,
  val mystery: Boolean,
  val timed: Boolean,
  val skins: List<SkinSpec>,
  val artMode: Boolean = false
)

data class DifficultyRow(
  val minLevel: Int,
  val maxLevel: Int,
  val colors: Int,
  val empty: Int
)

data class AdConfig(
  val adsEnabled: Boolean = true,
  val bannerEnabled: Boolean = true,
  val interstitialEnabled: Boolean = true,
  val rewardedEnabled: Boolean = true,
  val useTestAdsInDebug: Boolean = true,
  val bannerUnitId: String = "ca-app-pub-9383727861110533/5474063077",
  val interstitialUnitId: String = "ca-app-pub-9383727861110533/8570999703",
  val rewardedUnitId: String = "ca-app-pub-9383727861110533/1503028477",
  val interstitialEvery: Int = 3,
  val interstitialMinGapSec: Int = 90,
  val firstInterstitialLevel: Int = 3,
  val gapAfterRewardedSec: Int = 30,
  val maxInterstitialsPerDay: Int = 15,
  val maxRewardedPerDay: Int = 20,
  val maxInterstitialsPerSession: Int = 0,
  val maxRewardedPerSession: Int = 0
)

data class SpinReward(
  val shortLabel: String,
  val label: String,
  val coins: Int,
  val undos: Int,
  val color: Color
)

data class CompetitionTier(
  val id: String,
  val name: String,
  val modeId: String,
  val level: Int,
  val targetMoves: Int,
  val rewardCoins: Int,
  val color: Color
)

object GameConfig {
  const val GAME_NAME = "Color Sort Mania"
  const val APP_VERSION = "1.0.0"
  const val PRIVACY_URL = "https://example.github.io/privacy.html"
  const val SAVE_KEY = "csm_save_v1"
  const val TUBE_CAPACITY = 4
  const val MAX_LEVEL = 1000
  val FREE_UNDOS_PER_LEVEL: Int get() = RemoteConfigStore.current.coinConfig.freeUndosPerLevel

  // Coin economy & prices (live-synced from GitHub game_config.json; defaults in GameControls.kt)
  val COIN_WIN_BASE: Int get() = RemoteConfigStore.current.coinConfig.winBase
  val COIN_WIN_PER_STAR: Int get() = RemoteConfigStore.current.coinConfig.winPerStar
  val COIN_DAILY_REWARD: Int get() = RemoteConfigStore.current.coinConfig.dailyReward
  val DAILY_AD_MULTIPLIER: Int get() = RemoteConfigStore.current.coinConfig.dailyAdMultiplier
  val WIN_AD_MULTIPLIER: Int get() = RemoteConfigStore.current.coinConfig.winAdMultiplier
  val COIN_SKIN_UNLOCK: Int get() = RemoteConfigStore.current.coinConfig.skinUnlock
  val COIN_UNDO_PACK: Int get() = RemoteConfigStore.current.coinConfig.undoPack
  val UNDO_PACK_AMOUNT: Int get() = RemoteConfigStore.current.coinConfig.undoPackAmount
  val COIN_EXTRA_TUBE: Int get() = RemoteConfigStore.current.coinConfig.extraTube
  val COIN_HINT: Int get() = RemoteConfigStore.current.coinConfig.hint
  val COIN_SKIP_LEVEL: Int get() = RemoteConfigStore.current.coinConfig.skipLevel
  val COIN_REVEAL_ALL: Int get() = RemoteConfigStore.current.coinConfig.revealAll
  val COIN_TIME_BONUS: Int get() = RemoteConfigStore.current.coinConfig.timeBonus

  // Time Rush tuning
  const val RUSH_BASE_SEC = 60
  const val RUSH_EXTRA_PER_COLOR = 8
  const val RUSH_MAX_START_SEC = 135
  const val RUSH_TUBE_BONUS_SEC = 3
  const val RUSH_COMBO_WINDOW_SEC = 6f
  val RUSH_AD_BONUS_SEC: Int get() = RemoteConfigStore.current.coinConfig.rushAdBonusSec
  const val RUSH_STAR3_RATIO = 0.45f
  const val RUSH_STAR2_RATIO = 0.20f

  // Daily Streak (Day 1..7)
  val DAILY_STREAK_REWARDS: List<Int> get() = RemoteConfigStore.current.coinConfig.dailyStreakRewards

  // Invite Friends
  val INVITE_BONUS_COINS: Int get() = RemoteConfigStore.current.coinConfig.inviteBonusCoins
  val MAX_INVITE_REWARDS: Int get() = RemoteConfigStore.current.coinConfig.maxInviteRewards

  // Daily Spin Wheel (8 balanced segments)
  val SPIN_REWARDS: List<SpinReward> = listOf(
    SpinReward("25", "25 Coins", 25, 0, Color(0xFF3B82F6)),
    SpinReward("50", "50 Coins", 50, 0, Color(0xFF14B8A6)),
    SpinReward("100", "100 Coins", 100, 0, Color(0xFF8B5CF6)),
    SpinReward("250", "250 Coins", 250, 0, Color(0xFFFF8A00)),
    SpinReward("75", "75 Coins", 75, 0, Color(0xFF22C55E)),
    SpinReward("+2U", "+2 Undos", 0, 2, Color(0xFFEC4899)),
    SpinReward("150", "150 Coins", 150, 0, Color(0xFF06B6D4)),
    SpinReward("500", "JACKPOT 500", 500, 0, Color(0xFFFFC83D))
  )

  // Challenge Arena (seeded cups with coin rewards)
  val COMPETITION_TIERS: List<CompetitionTier> = listOf(
    CompetitionTier(id = "bronze", name = "Bronze Cup", modeId = "water", level = 8, targetMoves = 22, rewardCoins = 100, color = Color(0xFFCD7F32)),
    CompetitionTier(id = "silver", name = "Silver Cup", modeId = "timerush", level = 15, targetMoves = 26, rewardCoins = 200, color = Color(0xFFCBD5E1)),
    CompetitionTier(id = "gold", name = "Gold Cup", modeId = "mystery", level = 24, targetMoves = 30, rewardCoins = 350, color = Color(0xFFFFD60A))
  )

  val AD_DEFAULTS: AdConfig get() = RemoteConfigStore.current.adConfig

  val ITEM_COLORS: List<ItemColorSpec> = listOf(
    ItemColorSpec(0, "Red", Color(0xFFFF3B5C), Color(0xFFFF8599), Color(0xFFB51737), ItemSymbol.CIRCLE, GemCut.DIAMOND, false),
    ItemColorSpec(1, "Orange", Color(0xFFFF8A00), Color(0xFFFFC066), Color(0xFFB55300), ItemSymbol.TRIANGLE, GemCut.KITE, false),
    ItemColorSpec(2, "Yellow", Color(0xFFFFD60A), Color(0xFFFFF08A), Color(0xFFB58900), ItemSymbol.SQUARE, GemCut.OCTA, true, darkSymbol = true),
    ItemColorSpec(3, "Lime", Color(0xFF9BE564), Color(0xFFD2F8AC), Color(0xFF4F8F20), ItemSymbol.DIAMOND, GemCut.SHIELD, false, darkSymbol = true),
    ItemColorSpec(4, "Green", Color(0xFF22C55E), Color(0xFF7AF0A4), Color(0xFF117A38), ItemSymbol.STAR, GemCut.EMERALD, false),
    ItemColorSpec(5, "Teal", Color(0xFF14B8A6), Color(0xFF74E9DC), Color(0xFF0B6E63), ItemSymbol.CROSS, GemCut.HEX, true),
    ItemColorSpec(6, "Cyan", Color(0xFF22D3EE), Color(0xFF99F0FC), Color(0xFF0E7D91), ItemSymbol.RING, GemCut.MARQUISE, true),
    ItemColorSpec(7, "Blue", Color(0xFF3B82F6), Color(0xFF93C0FF), Color(0xFF1C4DA8), ItemSymbol.HEART, GemCut.PENTA, false),
    ItemColorSpec(8, "Indigo", Color(0xFF6366F1), Color(0xFFADAFF9), Color(0xFF35349E), ItemSymbol.PLUS_X, GemCut.TRAPEZ, false),
    ItemColorSpec(9, "Purple", Color(0xFFA855F7), Color(0xFFD6A8FF), Color(0xFF6620AA), ItemSymbol.BAR, GemCut.CROWN, true),
    ItemColorSpec(10, "Pink", Color(0xFFF472B6), Color(0xFFFBB8DC), Color(0xFFA62D6C), ItemSymbol.CRESCENT, GemCut.HEART_GEM, false),
    ItemColorSpec(11, "Brown", Color(0xFFA0522D), Color(0xFFD28B67), Color(0xFF5C2C14), ItemSymbol.HEX, GemCut.CUSHION, false)
  )

  val DIFFICULTY_TABLE: List<DifficultyRow> = listOf(
    DifficultyRow(1, 1, 3, 2),
    DifficultyRow(2, 3, 4, 2),
    DifficultyRow(4, 6, 5, 2),
    DifficultyRow(7, 12, 6, 2),
    DifficultyRow(13, 22, 7, 2),
    DifficultyRow(23, 38, 8, 2),
    DifficultyRow(39, 60, 9, 2),
    DifficultyRow(61, 95, 10, 2),
    DifficultyRow(96, 150, 11, 2),
    DifficultyRow(151, 1000, 12, 2)
  )

  val MODES: List<ModeSpec> = listOf(
    ModeSpec(
      index = 0,
      id = "classic",
      name = "Classic Ball Sort",
      shortName = "Classic",
      accent = Color(0xFF3B82F6),
      pourMode = false,
      mystery = false,
      timed = false,
      skins = listOf(
        SkinSpec("classic_marbles", "Glossy Marbles", "Clear glass tubes & shiny 3D marbles", true, false, Color(0xFF38BDF8), Color(0xFF0A193A), Color(0xFF102C60)),
        SkinSpec("classic_candy", "Candy Pop", "Candy jars & pastel swirl spheres", false, true, Color(0xFFEC4899), Color(0xFFFFE4F0), Color(0xFFD6F9F0))
      )
    ),
    ModeSpec(
      index = 1,
      id = "water",
      name = "Water Sort",
      shortName = "Water Sort",
      accent = Color(0xFF14B8A6),
      pourMode = true,
      mystery = false,
      timed = false,
      skins = listOf(
        SkinSpec("water_neon", "Neon Lab", "Glowing neon liquids & rising bubbles", true, false, Color(0xFF22D3EE), Color(0xFF06151C), Color(0xFF0B2430)),
        SkinSpec("water_juice", "Fresh Juice", "Juice glasses with wavy fruity layers", false, true, Color(0xFFFF8A00), Color(0xFFFFF8E1), Color(0xFFDDFBE7))
      )
    ),
    ModeSpec(
      index = 2,
      id = "mystery",
      name = "Mystery Sort",
      shortName = "Mystery",
      accent = Color(0xFFA855F7),
      pourMode = false,
      mystery = true,
      timed = false,
      skins = listOf(
        SkinSpec("mystery_gems", "Royal Gems", "Cut gemstones & purple velvet stage", true, false, Color(0xFFC084FC), Color(0xFF1E0D36), Color(0xFF351659)),
        SkinSpec("mystery_galaxy", "Galaxy Orbs", "Ringed planet orbs & animated stars", false, false, Color(0xFF818CF8), Color(0xFF06081F), Color(0xFF161142))
      )
    ),
    ModeSpec(
      index = 3,
      id = "timerush",
      name = "Time Rush",
      shortName = "Time Rush",
      accent = Color(0xFFFF8A00),
      pourMode = false,
      mystery = false,
      timed = true,
      skins = listOf(
        SkinSpec("rush_arcade", "Arcade Neon", "Synthwave grid & glowing neon tubes", true, false, Color(0xFFF472B6), Color(0xFF160B2E), Color(0xFF3B1152)),
        SkinSpec("rush_gold", "Gold Rush", "Gold-rimmed tubes & coin-style balls", false, false, Color(0xFFFFD60A), Color(0xFF1A1307), Color(0xFF38250A))
      )
    ),
    ModeSpec(
      index = 4,
      id = "artfill",
      name = "Art Bottle",
      shortName = "Art Bottle",
      accent = Color(0xFFC084FC),
      pourMode = true,
      mystery = false,
      timed = false,
      artMode = true,
      skins = listOf(
        SkinSpec("art_royal", "Royal Velvet", "Crystal corn, peacock & velvet studio glow", true, false, Color(0xFFC084FC), Color(0xFF140724), Color(0xFF2B0B4E)),
        SkinSpec("art_obsidian", "Obsidian Gold", "Gold-rimmed glass vials & champagne shine", false, false, Color(0xFFFFD60A), Color(0xFF0A0C1B), Color(0xFF241B0A))
      )
    )
  )

  fun getMode(id: String): ModeSpec = MODES.find { it.id == id } ?: MODES.first()

  fun getSkin(modeId: String, skinId: String): SkinSpec {
    val mode = getMode(modeId)
    return mode.skins.find { it.id == skinId } ?: mode.skins.first()
  }

  fun getDifficulty(level: Int): DifficultyRow {
    val lv = level.coerceIn(1, MAX_LEVEL)
    return DIFFICULTY_TABLE.find { lv in it.minLevel..it.maxLevel } ?: DIFFICULTY_TABLE.last()
  }

  fun getTimeRushSeconds(colors: Int): Int {
    val extra = (colors - 3).coerceAtLeast(0)
    return (RUSH_BASE_SEC + extra * RUSH_EXTRA_PER_COLOR).coerceAtMost(RUSH_MAX_START_SEC)
  }

  fun getArtSculpture(level: Int): ArtSculpture {
    val vals = ArtSculpture.entries
    return vals[((level - 1).coerceAtLeast(0)) % vals.size]
  }

  fun colorSpec(id: Int): ItemColorSpec = ITEM_COLORS.getOrElse(id) { ITEM_COLORS.first() }
}
