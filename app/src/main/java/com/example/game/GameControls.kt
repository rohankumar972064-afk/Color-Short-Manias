package com.example.game

/**
 * ============================================================
 *  GAME CONTROLS — AD CONTROL, NO. OF ADS & COIN CONTROL
 * ============================================================
 *  Change any value in this single file to control:
 *   1. Ads ON/OFF & AdMob Unit IDs
 *   2. Number of Ads (frequency, cooldown, daily & session caps)
 *   3. Coins (starting balance, rewards, multipliers & prices)
 *
 *  Note: AndroidManifest.xml also holds your AdMob App ID
 *  (ca-app-pub-9383727861110533~3649845514).
 */
object GameControls {

  // ----------------------------------------------------------
  // 0. LIVE GITHUB REMOTE CONTROL (No APK rebuild needed!)
  // ----------------------------------------------------------
  // Edit "game_config.json" on GitHub -> installed apps automatically
  // download and apply your new ad & coin settings on launch / resume.
  // If you push to a different repo, update USERNAME/REPO below:
  //   https://raw.githubusercontent.com/<USERNAME>/<REPO>/main/game_config.json
  const val REMOTE_CONFIG_ENABLED: Boolean = true
  const val REMOTE_CONFIG_URL: String =
    "https://raw.githubusercontent.com/rohankumar972064-afk/Color-Short-Manias/main/game_config.json"
  const val REMOTE_REFRESH_MIN_GAP_MS: Long = 60_000L

  // ----------------------------------------------------------
  // 1. AD CONTROL (ON / OFF + AdMob Unit IDs)
  // ----------------------------------------------------------

  /** Master switch: set false to turn off ALL ads across the game. */
  const val ADS_ENABLED: Boolean = true

  /** Individual ad format switches (work when ADS_ENABLED = true). */
  const val BANNER_AD_ENABLED: Boolean = true
  const val INTERSTITIAL_AD_ENABLED: Boolean = true
  const val REWARDED_AD_ENABLED: Boolean = true

  /**
   * true  = Use Google's official Test Ad Unit IDs in DEBUG/preview builds
   *         (recommended so your AdMob account stays safe during testing).
   * false = Always use your live unit IDs below even in DEBUG builds.
   * Note: RELEASE (Play Store) builds ALWAYS use your live unit IDs.
   */
  const val USE_TEST_ADS_IN_DEBUG: Boolean = true

  /** Your real Google AdMob Ad Unit IDs. */
  const val BANNER_UNIT_ID: String = "ca-app-pub-9383727861110533/5474063077"
  const val INTERSTITIAL_UNIT_ID: String = "ca-app-pub-9383727861110533/8570999703"
  const val REWARDED_UNIT_ID: String = "ca-app-pub-9383727861110533/1503028477"

  // ----------------------------------------------------------
  // 2. NUMBER OF ADS CONTROL (Frequency, Gaps & Caps)
  // ----------------------------------------------------------

  /** No interstitial ads until the player completes this level. */
  const val FIRST_INTERSTITIAL_LEVEL: Int = 3

  /** Show an interstitial ad after every N level wins. */
  const val INTERSTITIAL_EVERY_N_WINS: Int = 3

  /** Minimum seconds between two interstitial ads. */
  const val INTERSTITIAL_MIN_GAP_SEC: Int = 90

  /** Minimum seconds after watching a rewarded ad before an interstitial can show. */
  const val GAP_AFTER_REWARDED_SEC: Int = 30

  /** Max interstitial ads allowed per day (0 = unlimited). */
  const val MAX_INTERSTITIALS_PER_DAY: Int = 15

  /** Max rewarded ads allowed per day (0 = unlimited). */
  const val MAX_REWARDED_PER_DAY: Int = 20

  /** Max interstitial ads allowed per app session (0 = unlimited). */
  const val MAX_INTERSTITIALS_PER_SESSION: Int = 0

  /** Max rewarded ads allowed per app session (0 = unlimited). */
  const val MAX_REWARDED_PER_SESSION: Int = 0

  // ----------------------------------------------------------
  // 3. COIN CONTROL (Starting Balance, Rewards & Prices)
  // ----------------------------------------------------------

  /** Coins given to a brand-new player (or after Reset Progress). */
  const val STARTING_COINS: Int = 120

  /** Coins earned when winning a level: COIN_WIN_BASE + (stars * COIN_WIN_PER_STAR). */
  const val COIN_WIN_BASE: Int = 10
  const val COIN_WIN_PER_STAR: Int = 5

  /** Rewarded ad multipliers. */
  const val WIN_AD_MULTIPLIER: Int = 2
  const val DAILY_AD_MULTIPLIER: Int = 3

  /** Daily reward & 7-day login streak coins. */
  const val COIN_DAILY_REWARD: Int = 50
  val DAILY_STREAK_REWARDS: List<Int> = listOf(30, 50, 75, 100, 140, 190, 300)

  /** Invite Friends coin bonus & max total claims. */
  const val INVITE_BONUS_COINS: Int = 100
  const val MAX_INVITE_REWARDS: Int = 5

  /** Shop & booster coin prices. */
  const val COIN_SKIN_UNLOCK: Int = 300
  const val COIN_UNDO_PACK: Int = 50
  const val UNDO_PACK_AMOUNT: Int = 5
  const val FREE_UNDOS_PER_LEVEL: Int = 5
  const val COIN_EXTRA_TUBE: Int = 100
  const val COIN_HINT: Int = 40
  const val COIN_SKIP_LEVEL: Int = 150
  const val COIN_REVEAL_ALL: Int = 80
  const val COIN_TIME_BONUS: Int = 60

  /** Extra seconds added in Time Rush (ad or coin time bonus). */
  const val RUSH_AD_BONUS_SEC: Int = 15

  /** Builds the active AdConfig from the constants above. */
  fun toAdConfig(): AdConfig = AdConfig(
    adsEnabled = ADS_ENABLED,
    bannerEnabled = ADS_ENABLED && BANNER_AD_ENABLED,
    interstitialEnabled = ADS_ENABLED && INTERSTITIAL_AD_ENABLED,
    rewardedEnabled = ADS_ENABLED && REWARDED_AD_ENABLED,
    useTestAdsInDebug = USE_TEST_ADS_IN_DEBUG,
    bannerUnitId = BANNER_UNIT_ID,
    interstitialUnitId = INTERSTITIAL_UNIT_ID,
    rewardedUnitId = REWARDED_UNIT_ID,
    interstitialEvery = INTERSTITIAL_EVERY_N_WINS.coerceAtLeast(1),
    interstitialMinGapSec = INTERSTITIAL_MIN_GAP_SEC.coerceAtLeast(0),
    firstInterstitialLevel = FIRST_INTERSTITIAL_LEVEL.coerceAtLeast(1),
    gapAfterRewardedSec = GAP_AFTER_REWARDED_SEC.coerceAtLeast(0),
    maxInterstitialsPerDay = MAX_INTERSTITIALS_PER_DAY.coerceAtLeast(0),
    maxRewardedPerDay = MAX_REWARDED_PER_DAY.coerceAtLeast(0),
    maxInterstitialsPerSession = MAX_INTERSTITIALS_PER_SESSION.coerceAtLeast(0),
    maxRewardedPerSession = MAX_REWARDED_PER_SESSION.coerceAtLeast(0)
  )
}
