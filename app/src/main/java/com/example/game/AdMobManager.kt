package com.example.game

import android.app.Activity
import android.content.Context
import android.content.ContextWrapper
import android.os.Handler
import android.os.Looper
import android.util.Log
import android.view.ViewGroup
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import com.example.BuildConfig
import com.google.android.gms.ads.AdError
import com.google.android.gms.ads.AdListener
import com.google.android.gms.ads.AdRequest
import com.google.android.gms.ads.AdSize
import com.google.android.gms.ads.AdView
import com.google.android.gms.ads.FullScreenContentCallback
import com.google.android.gms.ads.LoadAdError
import com.google.android.gms.ads.MobileAds
import com.google.android.gms.ads.interstitial.InterstitialAd
import com.google.android.gms.ads.interstitial.InterstitialAdLoadCallback
import com.google.android.gms.ads.rewarded.RewardedAd
import com.google.android.gms.ads.rewarded.RewardedAdLoadCallback
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import java.util.concurrent.atomic.AtomicBoolean

private const val TAG = "AdMobManager"

// Official Google AdMob test ad unit IDs (used automatically in DEBUG builds
// to avoid invalid traffic on live publisher accounts and ensure immediate test fills).
private const val TEST_BANNER_UNIT_ID = "ca-app-pub-3940256099942544/9214589741"
private const val TEST_INTERSTITIAL_UNIT_ID = "ca-app-pub-3940256099942544/1033173712"
private const val TEST_REWARDED_UNIT_ID = "ca-app-pub-3940256099942544/5224354917"

fun Context.findActivity(): Activity? {
  var current: Context? = this
  while (current is ContextWrapper) {
    if (current is Activity) return current
    current = current.baseContext
  }
  return null
}

/**
 * Manages real Google AdMob initialization, preloading, and playback
 * for Banner, Interstitial, and Rewarded ad units.
 */
class AdMobManager(
  context: Context,
  initialConfig: AdConfig = GameConfig.AD_DEFAULTS
) {
  private val appContext = context.applicationContext
  private val mainHandler = Handler(Looper.getMainLooper())
  private val initStarted = AtomicBoolean(false)

  @Volatile
  private var config: AdConfig = initialConfig

  private val _sdkInitialized = MutableStateFlow(false)
  val sdkInitialized: StateFlow<Boolean> = _sdkInitialized.asStateFlow()

  fun resolveBannerUnitId(activeConfig: AdConfig): String =
    if (BuildConfig.DEBUG && activeConfig.useTestAdsInDebug) TEST_BANNER_UNIT_ID else activeConfig.bannerUnitId

  val bannerUnitId: String
    get() = resolveBannerUnitId(config)
  val interstitialUnitId: String
    get() = if (BuildConfig.DEBUG && config.useTestAdsInDebug) TEST_INTERSTITIAL_UNIT_ID else config.interstitialUnitId
  val rewardedUnitId: String
    get() = if (BuildConfig.DEBUG && config.useTestAdsInDebug) TEST_REWARDED_UNIT_ID else config.rewardedUnitId

  @Volatile
  private var sdkReady = false
  private var released = false

  private var interstitialsShownThisSession = 0
  private var rewardedShownThisSession = 0

  private var interstitialAd: InterstitialAd? = null
  private var loadingInterstitial = false
  private var interstitialRetries = 0
  private val retryInterstitialRunnable = Runnable { preloadInterstitial() }

  private var rewardedAd: RewardedAd? = null
  private var loadingRewarded = false
  private var rewardedRetries = 0
  private val retryRewardedRunnable = Runnable { preloadRewarded() }

  fun updateConfig(newConfig: AdConfig) {
    val prevInterUnit = interstitialUnitId
    val prevRewardUnit = rewardedUnitId
    config = newConfig
    if (!canShowInterstitialInSession() || prevInterUnit != interstitialUnitId) {
      interstitialAd = null
      loadingInterstitial = false
      mainHandler.removeCallbacks(retryInterstitialRunnable)
    }
    if (!canShowRewardedInSession() || prevRewardUnit != rewardedUnitId) {
      rewardedAd = null
      loadingRewarded = false
      mainHandler.removeCallbacks(retryRewardedRunnable)
    }
    if (sdkReady && !released) {
      preloadInterstitial()
      preloadRewarded()
    }
  }

  fun initialize() {
    if (!config.adsEnabled || released) return
    if (!initStarted.compareAndSet(false, true)) return

    runCatching {
      MobileAds.initialize(appContext) {
        mainHandler.post {
          if (released) return@post
          sdkReady = true
          _sdkInitialized.value = true
          preloadInterstitial()
          preloadRewarded()
        }
      }
    }.onFailure { err ->
      initStarted.set(false)
      Log.w(TAG, "MobileAds initialization failed: ${err.message}")
    }
  }

  fun canShowInterstitialInSession(): Boolean =
    config.adsEnabled && config.interstitialEnabled &&
      (config.maxInterstitialsPerSession <= 0 || interstitialsShownThisSession < config.maxInterstitialsPerSession)

  fun canShowRewardedInSession(): Boolean =
    config.adsEnabled && config.rewardedEnabled &&
      (config.maxRewardedPerSession <= 0 || rewardedShownThisSession < config.maxRewardedPerSession)

  fun isInterstitialReady(): Boolean = canShowInterstitialInSession() && interstitialAd != null

  fun isRewardedReady(): Boolean = canShowRewardedInSession() && rewardedAd != null

  fun preloadInterstitial() {
    if (!canShowInterstitialInSession() || !sdkReady || released) return
    if (interstitialAd != null || loadingInterstitial) return
    if (interstitialUnitId.isBlank()) return

    loadingInterstitial = true
    mainHandler.removeCallbacks(retryInterstitialRunnable)

    runCatching {
      InterstitialAd.load(
        appContext,
        interstitialUnitId,
        AdRequest.Builder().build(),
        object : InterstitialAdLoadCallback() {
          override fun onAdLoaded(ad: InterstitialAd) {
            loadingInterstitial = false
            interstitialRetries = 0
            if (!released) {
              interstitialAd = ad
            }
          }

          override fun onAdFailedToLoad(error: LoadAdError) {
            loadingInterstitial = false
            interstitialAd = null
            Log.w(TAG, "Interstitial failed to load (${error.code}): ${error.message}")
            scheduleRetry(retryInterstitialRunnable, ++interstitialRetries)
          }
        }
      )
    }.onFailure { err ->
      loadingInterstitial = false
      Log.w(TAG, "Interstitial load exception: ${err.message}")
    }
  }

  fun preloadRewarded() {
    if (!canShowRewardedInSession() || !sdkReady || released) return
    if (rewardedAd != null || loadingRewarded) return
    if (rewardedUnitId.isBlank()) return

    loadingRewarded = true
    mainHandler.removeCallbacks(retryRewardedRunnable)

    runCatching {
      RewardedAd.load(
        appContext,
        rewardedUnitId,
        AdRequest.Builder().build(),
        object : RewardedAdLoadCallback() {
          override fun onAdLoaded(ad: RewardedAd) {
            loadingRewarded = false
            rewardedRetries = 0
            if (!released) {
              rewardedAd = ad
            }
          }

          override fun onAdFailedToLoad(error: LoadAdError) {
            loadingRewarded = false
            rewardedAd = null
            Log.w(TAG, "Rewarded failed to load (${error.code}): ${error.message}")
            scheduleRetry(retryRewardedRunnable, ++rewardedRetries)
          }
        }
      )
    }.onFailure { err ->
      loadingRewarded = false
      Log.w(TAG, "Rewarded load exception: ${err.message}")
    }
  }

  fun showInterstitial(activity: Activity?, onFinished: () -> Unit) {
    val ad = interstitialAd
    if (activity == null || activity.isFinishing || activity.isDestroyed || ad == null) {
      preloadInterstitial()
      onFinished()
      return
    }

    val finished = AtomicBoolean(false)
    fun finishOnce() {
      if (finished.compareAndSet(false, true)) {
        mainHandler.post { onFinished() }
      }
    }

    interstitialAd = null
    ad.fullScreenContentCallback = object : FullScreenContentCallback() {
      override fun onAdShowedFullScreenContent() {
        interstitialsShownThisSession++
      }

      override fun onAdDismissedFullScreenContent() {
        preloadInterstitial()
        finishOnce()
      }

      override fun onAdFailedToShowFullScreenContent(error: AdError) {
        Log.w(TAG, "Interstitial failed to show (${error.code}): ${error.message}")
        preloadInterstitial()
        finishOnce()
      }
    }

    runCatching {
      ad.show(activity)
    }.onFailure { err ->
      Log.w(TAG, "Interstitial show exception: ${err.message}")
      preloadInterstitial()
      finishOnce()
    }
  }

  fun showRewarded(activity: Activity?, onFinished: (Boolean) -> Unit) {
    val ad = rewardedAd
    if (activity == null || activity.isFinishing || activity.isDestroyed || ad == null) {
      preloadRewarded()
      onFinished(false)
      return
    }

    val earned = AtomicBoolean(false)
    val finished = AtomicBoolean(false)
    fun finishOnce() {
      if (finished.compareAndSet(false, true)) {
        mainHandler.post { onFinished(earned.get()) }
      }
    }

    rewardedAd = null
    ad.fullScreenContentCallback = object : FullScreenContentCallback() {
      override fun onAdShowedFullScreenContent() {
        rewardedShownThisSession++
      }

      override fun onAdDismissedFullScreenContent() {
        preloadRewarded()
        finishOnce()
      }

      override fun onAdFailedToShowFullScreenContent(error: AdError) {
        Log.w(TAG, "Rewarded failed to show (${error.code}): ${error.message}")
        preloadRewarded()
        finishOnce()
      }
    }

    runCatching {
      ad.show(activity) {
        earned.set(true)
      }
    }.onFailure { err ->
      Log.w(TAG, "Rewarded show exception: ${err.message}")
      preloadRewarded()
      finishOnce()
    }
  }

  private fun scheduleRetry(runnable: Runnable, attempt: Int) {
    if (released) return
    val delayMs = (15_000L * attempt.coerceIn(1, 4))
    mainHandler.removeCallbacks(runnable)
    mainHandler.postDelayed(runnable, delayMs)
  }

  fun release() {
    released = true
    mainHandler.removeCallbacks(retryInterstitialRunnable)
    mainHandler.removeCallbacks(retryRewardedRunnable)
    interstitialAd = null
    rewardedAd = null
  }
}

/**
 * Anchored adaptive AdMob Banner container with lifecycle management
 * and safe height reporting so game content never overlaps the ad.
 */
@Composable
fun AdMobBannerSlot(
  unitId: String,
  sdkReady: Boolean,
  onReservedHeightChanged: (Dp) -> Unit,
  modifier: Modifier = Modifier
) {
  val context = LocalContext.current
  val density = LocalDensity.current
  val lifecycleOwner = LocalLifecycleOwner.current

  BoxWithConstraints(
    modifier = modifier
      .fillMaxWidth()
      .background(Color(0xFF0B1028))
      .testTag("admob_banner_slot"),
    contentAlignment = Alignment.Center
  ) {
    val widthDp = maxWidth.value.toInt().coerceAtLeast(320)
    val adSize = remember(context, widthDp) {
      runCatching {
        AdSize.getLargeAnchoredAdaptiveBannerAdSize(context, widthDp)
      }.getOrNull()?.takeIf { it.getHeightInPixels(context) > 0 } ?: AdSize.BANNER
    }
    val reservedHeight = remember(context, density, adSize) {
      val px = adSize.getHeightInPixels(context)
      if (px > 0) with(density) { px.toDp() } else 50.dp
    }

    var adLoaded by remember(context, unitId, adSize) { mutableStateOf(false) }
    var retryCount by remember(context, unitId, adSize) { mutableIntStateOf(0) }
    var loadRequested by remember(context, unitId, adSize) { mutableStateOf(false) }

    LaunchedEffect(adLoaded, reservedHeight) {
      onReservedHeightChanged(if (adLoaded) reservedHeight else 0.dp)
    }

    val adView = remember(context, unitId, adSize) {
      AdView(context).apply {
        layoutParams = ViewGroup.LayoutParams(
          ViewGroup.LayoutParams.MATCH_PARENT,
          ViewGroup.LayoutParams.WRAP_CONTENT
        )
        adUnitId = unitId
        setAdSize(adSize)
        adListener = object : AdListener() {
          override fun onAdLoaded() {
            adLoaded = true
            retryCount = 0
          }

          override fun onAdFailedToLoad(error: LoadAdError) {
            adLoaded = false
            loadRequested = false
            retryCount = (retryCount + 1).coerceAtMost(4)
            Log.w(TAG, "Banner failed to load (${error.code}): ${error.message}")
          }
        }
      }
    }

    LaunchedEffect(adView, sdkReady, retryCount, loadRequested, adLoaded) {
      if (!sdkReady || adLoaded || loadRequested) return@LaunchedEffect
      if (retryCount > 0) {
        delay(12_000L * retryCount)
      }
      loadRequested = true
      runCatching {
        adView.loadAd(AdRequest.Builder().build())
      }.onFailure { err ->
        loadRequested = false
        Log.w(TAG, "Banner load exception: ${err.message}")
      }
    }

    DisposableEffect(lifecycleOwner, adView) {
      val observer = LifecycleEventObserver { _, event ->
        when (event) {
          Lifecycle.Event.ON_RESUME -> runCatching { adView.resume() }
          Lifecycle.Event.ON_PAUSE -> runCatching { adView.pause() }
          else -> Unit
        }
      }
      lifecycleOwner.lifecycle.addObserver(observer)
      onDispose {
        lifecycleOwner.lifecycle.removeObserver(observer)
        onReservedHeightChanged(0.dp)
        runCatching { adView.destroy() }
      }
    }

    AndroidView(
      factory = { adView },
      modifier = Modifier
        .fillMaxWidth()
        .height(if (adLoaded) reservedHeight else 1.dp)
        .alpha(if (adLoaded) 1f else 0f)
    )
  }
}
