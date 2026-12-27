package com.example

import android.content.Intent
import android.media.AudioManager
import android.net.Uri
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.BackHandler
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.displayCutout
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.union
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.Undo
import androidx.compose.material.icons.filled.AddBox
import androidx.compose.material.icons.filled.CardGiftcard
import androidx.compose.material.icons.filled.Casino
import androidx.compose.material.icons.filled.Category
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.DeleteOutline
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.filled.Lightbulb
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.MonetizationOn
import androidx.compose.material.icons.filled.MusicNote
import androidx.compose.material.icons.filled.Palette
import androidx.compose.material.icons.filled.PersonAdd
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.Shield
import androidx.compose.material.icons.filled.SkipNext
import androidx.compose.material.icons.filled.Star
import androidx.compose.material.icons.filled.Timer
import androidx.compose.material.icons.filled.Vibration
import androidx.compose.material.icons.filled.Visibility
import androidx.compose.material.icons.filled.VolumeUp
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.scale
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.game.AdMobBannerSlot
import com.example.game.AdMobManager
import com.example.game.AdPillButton
import com.example.game.findActivity
import com.example.game.ArtBottleRenderer.drawArtMiniPreview
import com.example.game.ArtSculpture
import com.example.game.CandySagaMapScreen
import com.example.game.CardBorder
import com.example.game.CardGlass
import com.example.game.CoinPill
import com.example.game.GameAudio
import com.example.game.GameBoardCanvas
import com.example.game.GameBoardController
import com.example.game.GameCanvasRenderer
import com.example.game.GameCanvasRenderer.drawContainerBack
import com.example.game.GameCanvasRenderer.drawContainerFront
import com.example.game.GameCanvasRenderer.drawItem
import com.example.game.GameCanvasRenderer.drawMiniPreview
import com.example.game.GameConfig
import com.example.game.GameStorage
import com.example.game.GameToggleSwitch
import com.example.game.GlassIconButton
import com.example.game.GoldEnd
import com.example.game.GoldStart
import com.example.game.InviteFriendsModal
import com.example.game.ModalScrim
import com.example.game.NavyBottom
import com.example.game.NavyTop
import com.example.game.RemoteConfigManager
import com.example.game.SecondaryPillButton
import com.example.game.SpinWheelModal
import com.example.game.SuccessGreen
import com.example.game.TactilePillButton
import com.example.game.WinConfettiOverlay
import com.example.game.WinResult
import kotlinx.coroutines.delay
import kotlin.math.ceil
import kotlin.math.pow
import kotlin.math.sin

private enum class AppScreen {
  SPLASH, HOME, MAP, SKINS, GAME, SETTINGS
}

private sealed class ActiveModal {
  data object None : ActiveModal()
  data object DailyReward : ActiveModal()
  data object SpinWheel : ActiveModal()
  data object InviteFriends : ActiveModal()
  data object ExitConfirm : ActiveModal()
  data object ResetConfirm : ActiveModal()
  data object PrivacyPolicy : ActiveModal()
  data object UndoPack : ActiveModal()
  data object ExtraTube : ActiveModal()
  data object HintOrSkip : ActiveModal()
  data object NoMoves : ActiveModal()
  data object TimeUp : ActiveModal()
  data class Win(val result: WinResult, val baseCoins: Int, val doubled: Boolean) : ActiveModal()
}

/**
 * 100% Native Jetpack Compose Color Sort Mania app.
 * Zero WebView / zero Chromium errors, 60fps Compose Canvas rendering,
 * procedural AudioTrack sound engine, and Google AdMob integration.
 *
 * (The standalone offline HTML5/WebView package remains intact in app/src/main/assets/www/.)
 */
class MainActivity : ComponentActivity() {
  override fun onCreate(savedInstanceState: Bundle?) {
    super.onCreate(savedInstanceState)
    volumeControlStream = AudioManager.STREAM_MUSIC
    val darkBar = SystemBarStyle.dark(android.graphics.Color.parseColor("#0E1330"))
    enableEdgeToEdge(statusBarStyle = darkBar, navigationBarStyle = darkBar)

    setContent {
      ColorSortManiaApp(onExit = { finish() })
    }
  }
}

@Composable
private fun ColorSortManiaApp(onExit: () -> Unit) {
  val context = LocalContext.current
  val lifecycleOwner = LocalLifecycleOwner.current
  val density = LocalDensity.current

  val storage = remember { GameStorage(context) }
  val audio = remember { GameAudio(context, storage) }
  val remoteConfigManager = remember { RemoteConfigManager(context) }
  val liveConfig by remoteConfigManager.config.collectAsStateWithLifecycle()
  val adConfig = liveConfig.adConfig
  val adMobManager = remember { AdMobManager(context, adConfig) }
  val adsSdkReady by adMobManager.sdkInitialized.collectAsStateWithLifecycle()
  val activity = remember(context) { context.findActivity() }

  var save by remember { mutableStateOf(storage.get()) }
  var screen by remember { mutableStateOf(AppScreen.SPLASH) }
  var settingsReturnScreen by remember { mutableStateOf(AppScreen.HOME) }
  var lastNavAtMs by remember { mutableStateOf(0L) }
  var activeModeId by remember { mutableStateOf(save.lastMode) }
  var mapLimit by remember { mutableIntStateOf(60) }
  var bannerVisible by remember { mutableStateOf(false) }
  var bannerHeight by remember { mutableStateOf(0.dp) }
  var modal by remember { mutableStateOf<ActiveModal>(ActiveModal.None) }
  var adShowing by remember { mutableStateOf(false) }
  var lastRewardedAt by remember { mutableStateOf(0L) }
  var toastMsg by remember { mutableStateOf<String?>(null) }
  var appPaused by remember { mutableStateOf(false) }
  var animTime by remember { mutableFloatStateOf(0f) }

  fun navigateTo(target: AppScreen, force: Boolean = false) {
    val now = android.os.SystemClock.uptimeMillis()
    if (!force && now - lastNavAtMs < 240L) return
    lastNavAtMs = now
    if (target == AppScreen.SETTINGS && screen != AppScreen.SETTINGS) {
      settingsReturnScreen = screen
    }
    screen = target
    runCatching { audio.playTap() }
  }

  fun showToast(msg: String) {
    toastMsg = msg
  }

  LaunchedEffect(toastMsg) {
    if (toastMsg != null) {
      delay(2100L)
      toastMsg = null
    }
  }

  val boardController = remember {
    GameBoardController(
      audio = audio,
      onWin = { res ->
        val baseCoins = GameConfig.COIN_WIN_BASE + res.stars * GameConfig.COIN_WIN_PER_STAR
        save = storage.recordWin(res.modeId, res.level, res.stars, baseCoins)
        modal = ActiveModal.Win(res, baseCoins, doubled = false)
      },
      onNoMoves = { modal = ActiveModal.NoMoves },
      onTimeUp = { modal = ActiveModal.TimeUp }
    )
  }

  fun startLevel(modeId: String, level: Int) {
    activeModeId = modeId
    save = storage.setLastMode(modeId)
    boardController.loadLevel(modeId, level, storage.selectedSkin(modeId))
    val bonusU = storage.consumeBonusUndoBank()
    if (bonusU > 0) {
      save = storage.get()
      boardController.addUndos(bonusU)
      showToast("+$bonusU bonus undo${if (bonusU > 1) "s" else ""} applied!")
    }
    screen = AppScreen.GAME
    lastNavAtMs = android.os.SystemClock.uptimeMillis()
  }

  fun requestRewarded(onEarned: () -> Unit) {
    if (!adConfig.rewardedEnabled) return
    if (!storage.canShowRewardedToday(adConfig) || !adMobManager.canShowRewardedInSession()) {
      showToast("Daily ad limit reached. Try tomorrow!")
      return
    }
    if (!adMobManager.isRewardedReady()) {
      adMobManager.preloadRewarded()
      showToast("Ad not ready, try again")
      return
    }
    adShowing = true
    audio.setPaused(true)
    adMobManager.showRewarded(activity) { earned ->
      adShowing = false
      audio.setPaused(appPaused)
      if (earned) {
        storage.recordRewardedShown()
        save = storage.get()
        lastRewardedAt = System.currentTimeMillis()
        onEarned()
      } else {
        showToast("Finish the ad to claim reward")
      }
    }
  }

  fun maybeShowInterstitial(completedLevel: Int, after: () -> Unit) {
    if (adMobManager.canShowInterstitialInSession() &&
      storage.recordInterstitialWinAndShouldShow(completedLevel, lastRewardedAt, adConfig)
    ) {
      save = storage.get()
      if (adMobManager.isInterstitialReady()) {
        adShowing = true
        audio.setPaused(true)
        adMobManager.showInterstitial(activity) {
          storage.recordInterstitialShown()
          save = storage.get()
          adShowing = false
          audio.setPaused(appPaused)
          after()
        }
      } else {
        adMobManager.preloadInterstitial()
        after()
      }
    } else {
      save = storage.get()
      after()
    }
  }

  // Lifecycle pause/resume
  DisposableEffect(lifecycleOwner) {
    val obs = LifecycleEventObserver { _, event ->
      when (event) {
        Lifecycle.Event.ON_PAUSE -> {
          appPaused = true
          audio.setPaused(true)
        }
        Lifecycle.Event.ON_RESUME -> {
          appPaused = false
          audio.setPaused(adShowing)
          remoteConfigManager.refresh()
        }
        Lifecycle.Event.ON_DESTROY -> {
          adMobManager.release()
          audio.release()
        }
        else -> Unit
      }
    }
    lifecycleOwner.lifecycle.addObserver(obs)
    onDispose { lifecycleOwner.lifecycle.removeObserver(obs) }
  }

  // Shared preview animation clock (Home & Skins)
  LaunchedEffect(screen, appPaused, adShowing) {
    if ((screen == AppScreen.HOME || screen == AppScreen.SKINS) && !appPaused && !adShowing) {
      var lastNs = 0L
      while (true) {
        withFrameNanos { ns ->
          if (lastNs == 0L) lastNs = ns
          val dt = ((ns - lastNs) / 1_000_000_000f).coerceIn(0f, 0.05f)
          lastNs = ns
          animTime += dt
        }
      }
    }
  }

  // Keep AdMobManager synced whenever GitHub remote config updates
  LaunchedEffect(adConfig) {
    adMobManager.updateConfig(adConfig)
    if (adConfig.adsEnabled) adMobManager.initialize()
  }

  // Sync live GitHub config & advance splash (~1.25s)
  LaunchedEffect(Unit) {
    remoteConfigManager.refresh(force = true)
    if (adConfig.adsEnabled) adMobManager.initialize()
    delay(1250L)
    if (screen == AppScreen.SPLASH) {
      screen = AppScreen.HOME
      bannerVisible = true
    }
  }

  // Android back button handling
  BackHandler(enabled = !adShowing) {
    when {
      modal != ActiveModal.None -> { modal = ActiveModal.None; runCatching { audio.playTap() } }
      screen == AppScreen.GAME -> navigateTo(AppScreen.MAP, force = true)
      screen == AppScreen.SKINS -> navigateTo(AppScreen.MAP, force = true)
      screen == AppScreen.MAP -> navigateTo(AppScreen.HOME, force = true)
      screen == AppScreen.SETTINGS -> {
        val backTarget = if (settingsReturnScreen == AppScreen.SETTINGS) AppScreen.HOME else settingsReturnScreen
        navigateTo(backTarget, force = true)
      }
      else -> { modal = ActiveModal.ExitConfirm; runCatching { audio.playTap() } }
    }
  }

  val navBottomInset = WindowInsets.navigationBars
  val topSafeInsets = WindowInsets.statusBars.union(WindowInsets.displayCutout)

  Box(
    modifier = Modifier
      .fillMaxSize()
      .background(Brush.verticalGradient(listOf(NavyTop, NavyBottom)))
  ) {
    // Floating ambient glow blobs behind menu screens
    if (screen != AppScreen.GAME) {
      AmbientBackground()
    }

    val contentModifier = Modifier
      .fillMaxSize()
      .windowInsetsPadding(topSafeInsets)
      .windowInsetsPadding(navBottomInset)
      .padding(bottom = bannerHeight)

    when (screen) {
      AppScreen.SPLASH -> SplashScreen(modifier = contentModifier)

      AppScreen.HOME -> HomeScreen(
        save = save,
        animTime = animTime,
        dailyAvailable = storage.isDailyRewardAvailable(),
        spinAvailable = storage.totalSpinsAvailable() > 0,
        inviteAvailable = storage.canClaimInviteBonus(),
        onPlay = {
          audio.playTap()
          val mId = save.lastMode
          startLevel(mId, save.currentLevel[mId] ?: 1)
        },
        onSelectMode = { modeId ->
          activeModeId = modeId
          save = storage.setLastMode(modeId)
          val cur = save.currentLevel[modeId] ?: 1
          mapLimit = maxOf(60, ((cur + 15 + 49) / 50) * 50)
          navigateTo(AppScreen.MAP)
        },
        onSettings = {
          navigateTo(AppScreen.SETTINGS)
        },
        onDaily = {
          audio.playTap()
          modal = ActiveModal.DailyReward
        },
        onSpin = {
          audio.playTap()
          modal = ActiveModal.SpinWheel
        },
        onInvite = {
          audio.playTap()
          modal = ActiveModal.InviteFriends
        },
        modifier = contentModifier
      )

      AppScreen.MAP -> CandySagaMapScreen(
        mode = GameConfig.getMode(activeModeId),
        save = save,
        limit = mapLimit,
        onBack = { navigateTo(AppScreen.HOME, force = true) },
        onOpenSkins = { navigateTo(AppScreen.SKINS) },
        onLoadMore = { audio.playTap(); mapLimit = (mapLimit + 60).coerceAtMost(GameConfig.MAX_LEVEL) },
        onPickLevel = { lv, unlocked ->
          if (!unlocked) {
            audio.playInvalid()
            showToast("Complete Level ${save.currentLevel[activeModeId] ?: 1} first")
          } else {
            audio.playTap()
            startLevel(activeModeId, lv)
          }
        },
        modifier = contentModifier
      )

      AppScreen.SKINS -> SkinPickerScreen(
        mode = GameConfig.getMode(activeModeId),
        save = save,
        selectedSkinId = storage.selectedSkin(activeModeId),
        adsEnabled = adConfig.rewardedEnabled,
        animTime = animTime,
        onBack = { navigateTo(AppScreen.MAP, force = true) },
        onSelect = { skinId ->
          audio.playTap()
          save = storage.selectSkin(activeModeId, skinId)
          boardController.setSkin(skinId)
        },
        onBuy = { skin ->
          if (!storage.spendCoins(GameConfig.COIN_SKIN_UNLOCK)) {
            audio.playInvalid()
            showToast("Need ${GameConfig.COIN_SKIN_UNLOCK} coins")
          } else {
            save = storage.unlockAndSelectSkin(activeModeId, skin.id)
            boardController.setSkin(skin.id)
            audio.playCoin()
            showToast("${skin.name} unlocked!")
          }
        },
        onUnlockAd = { skin ->
          audio.playTap()
          requestRewarded {
            save = storage.unlockAndSelectSkin(activeModeId, skin.id)
            boardController.setSkin(skin.id)
            audio.playCoin()
            showToast("${skin.name} unlocked!")
          }
        },
        modifier = contentModifier
      )

      AppScreen.GAME -> {
        val statusBarPx = topSafeInsets.getTop(density).toFloat()
        val navBarPx = navBottomInset.getBottom(density).toFloat()
        val statusTopPx = statusBarPx + with(density) { (78.dp + if (boardController.mode.timed || boardController.mode.mystery) 48.dp else 0.dp).toPx() }
        val bottomResPx = navBarPx + with(density) { (92.dp + bannerHeight).toPx() }
        val light = boardController.skin.lightTheme

        Box(Modifier.fillMaxSize()) {
          GameBoardCanvas(
            controller = boardController,
            paused = appPaused || adShowing || modal != ActiveModal.None,
            colorBlind = save.settings.colorBlind,
            topReservePx = statusTopPx,
            bottomReservePx = bottomResPx,
            modifier = Modifier.fillMaxSize()
          )

          Column(
            modifier = Modifier
              .fillMaxSize()
              .windowInsetsPadding(topSafeInsets)
              .windowInsetsPadding(navBottomInset)
              .padding(bottom = bannerHeight)
              .padding(horizontal = 14.dp, vertical = 10.dp)
          ) {
            Row(
              modifier = Modifier.fillMaxWidth(),
              verticalAlignment = Alignment.CenterVertically,
              horizontalArrangement = Arrangement.SpaceBetween
            ) {
              GlassIconButton(
                icon = Icons.AutoMirrored.Filled.ArrowBack,
                contentDescription = "Back",
                lightTheme = light,
                onClick = { navigateTo(AppScreen.MAP, force = true) },
                tag = "game_back_button"
              )
              Column(horizontalAlignment = Alignment.CenterHorizontally, modifier = Modifier.weight(1f)) {
                Text(
                  text = "Level ${boardController.level}",
                  color = if (light) Color(0xFF1F1B38) else Color.White,
                  fontSize = 21.sp,
                  fontWeight = FontWeight.Black
                )
                Text(
                  text = if (boardController.mode.artMode) {
                    "ART BOTTLE • ${boardController.artSculpture.label.uppercase()}"
                  } else {
                    boardController.mode.name.uppercase()
                  },
                  color = if (light) Color(0xB81F1B38) else Color(0xB8E2E8FF),
                  fontSize = 11.sp,
                  fontWeight = FontWeight.ExtraBold,
                  letterSpacing = 0.8.sp
                )
              }
              CoinPill(save.coins, lightTheme = light)
            }

            if (boardController.mode.timed) {
              Spacer(Modifier.height(10.dp))
              val pct = (boardController.timeLeft / boardController.timeTotal.coerceAtLeast(1f)).coerceIn(0f, 1f)
              val low = boardController.timeLeft <= 12f
              Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(Icons.Filled.Timer, contentDescription = null, tint = if (low) Color(0xFFFF3B5C) else Color.White, modifier = Modifier.size(20.dp))
                Spacer(Modifier.width(8.dp))
                Box(
                  modifier = Modifier
                    .weight(1f)
                    .height(14.dp)
                    .clip(RoundedCornerShape(999.dp))
                    .background(Color(0x5C000000))
                    .border(1.dp, Color(0x38FFFFFF), RoundedCornerShape(999.dp))
                    .padding(2.dp)
                ) {
                  Box(
                    modifier = Modifier
                      .fillMaxWidth(pct)
                      .height(10.dp)
                      .clip(RoundedCornerShape(999.dp))
                      .background(
                        Brush.horizontalGradient(
                          if (low) listOf(Color(0xFFFF3B5C), Color(0xFFFF6B6B))
                          else listOf(SuccessGreen, Color(0xFFFFD60A), GoldEnd)
                        )
                      )
                  )
                }
                Spacer(Modifier.width(8.dp))
                Text(
                  text = "${ceil(boardController.timeLeft).toInt()}s",
                  color = Color.White,
                  fontWeight = FontWeight.Black,
                  fontSize = 16.sp,
                  modifier = Modifier.width(42.dp),
                  textAlign = TextAlign.End
                )
              }
            }

            if (boardController.mode.mystery && boardController.hasUnrevealed && !boardController.won) {
              Spacer(Modifier.height(10.dp))
              Box(modifier = Modifier.fillMaxWidth(), contentAlignment = Alignment.Center) {
                TactilePillButton(
                  text = if (adConfig.rewardedEnabled) "Reveal All" else "Reveal All (${GameConfig.COIN_REVEAL_ALL})",
                  icon = if (adConfig.rewardedEnabled) Icons.Filled.Visibility else Icons.Filled.Visibility,
                  height = 48.dp,
                  gradient = listOf(Color(0xFFC084FC), Color(0xFF9333EA)),
                  edgeColor = Color(0xFF6B21A8),
                  textColor = Color.White,
                  modifier = Modifier.widthIn(min = 160.dp),
                  onClick = {
                    audio.playTap()
                    if (adConfig.rewardedEnabled) {
                      requestRewarded { boardController.revealAll() }
                    } else {
                      if (!storage.spendCoins(GameConfig.COIN_REVEAL_ALL)) {
                        audio.playInvalid()
                        showToast("Need ${GameConfig.COIN_REVEAL_ALL} coins")
                      } else {
                        save = storage.get()
                        audio.playCoin()
                        boardController.revealAll()
                      }
                    }
                  }
                )
              }
            }

            Spacer(Modifier.weight(1f))

            Row(
              modifier = Modifier.fillMaxWidth(),
              horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
              ActionBarButton(
                label = "Undo",
                icon = Icons.AutoMirrored.Filled.Undo,
                badge = if (boardController.undosLeft > 0) boardController.undosLeft.toString() else "+",
                badgeAd = boardController.undosLeft <= 0 && adConfig.rewardedEnabled,
                lightTheme = light,
                modifier = Modifier.weight(1f),
                onClick = {
                  when (boardController.undo()) {
                    "empty" -> { audio.playInvalid(); showToast("Nothing to undo") }
                    "no_undos" -> { audio.playTap(); modal = ActiveModal.UndoPack }
                  }
                },
                tag = "action_undo"
              )
              ActionBarButton(
                label = "Restart",
                icon = Icons.Filled.Refresh,
                lightTheme = light,
                modifier = Modifier.weight(1f),
                onClick = { boardController.restartLevel() },
                tag = "action_restart"
              )
              ActionBarButton(
                label = "Hint",
                icon = Icons.Filled.Lightbulb,
                lightTheme = light,
                modifier = Modifier.weight(1f),
                onClick = { audio.playTap(); modal = ActiveModal.HintOrSkip },
                tag = "action_hint"
              )
              ActionBarButton(
                label = "+Tube",
                icon = Icons.Filled.AddBox,
                enabled = !boardController.extraTubeUsed,
                lightTheme = light,
                modifier = Modifier.weight(1f),
                onClick = { audio.playTap(); modal = ActiveModal.ExtraTube },
                tag = "action_extra_tube"
              )
            }
          }
        }
      }

      AppScreen.SETTINGS -> SettingsScreen(
        settings = save.settings,
        onBack = {
          val backTarget = if (settingsReturnScreen == AppScreen.SETTINGS) AppScreen.HOME else settingsReturnScreen
          navigateTo(backTarget, force = true)
        },
        onGoHome = { navigateTo(AppScreen.HOME, force = true) },
        onPlayGame = {
          if (settingsReturnScreen == AppScreen.GAME) {
            navigateTo(AppScreen.GAME, force = true)
          } else {
            runCatching { audio.playTap() }
            val mId = save.lastMode
            startLevel(mId, save.currentLevel[mId] ?: 1)
          }
        },
        returnToGame = settingsReturnScreen == AppScreen.GAME,
        onToggleSound = {
          save = storage.updateSettings { it.copy(sound = !it.sound) }
          if (save.settings.sound) {
            audio.playDrop()
            showToast("Sound Effects ON")
          } else {
            audio.stopAllSfx()
            showToast("Sound Effects OFF")
          }
        },
        onTestBallSound = {
          if (!save.settings.sound) save = storage.updateSettings { it.copy(sound = true) }
          audio.playDrop()
          showToast("Ball drop sound")
        },
        onTestWaterDropSound = {
          if (!save.settings.sound) save = storage.updateSettings { it.copy(sound = true) }
          audio.playWaterDrop()
          showToast("Water drop sound")
        },
        onTestLiquidSound = {
          if (!save.settings.sound) save = storage.updateSettings { it.copy(sound = true) }
          audio.playPour(0.38f)
          showToast("Liquid pour sound")
        },
        onToggleVibration = {
          save = storage.updateSettings { it.copy(vibration = !it.vibration) }
          if (save.settings.vibration) audio.vibrate(28)
          if (save.settings.sound) audio.playTap()
          showToast(if (save.settings.vibration) "Vibration ON" else "Vibration OFF")
        },
        onToggleColorBlind = {
          save = storage.updateSettings { it.copy(colorBlind = !it.colorBlind) }
          if (save.settings.sound) audio.playTap()
          showToast(if (save.settings.colorBlind) "Color-Blind Mode ON" else "Color-Blind Mode OFF")
        },
        onPrivacy = {
          if (save.settings.sound) audio.playTap()
          modal = ActiveModal.PrivacyPolicy
        },
        onReset = {
          if (save.settings.sound) audio.playTap()
          modal = ActiveModal.ResetConfirm
        },
        modifier = contentModifier
      )
    }

    // Bottom AdMob Banner slot (controlled from GameControls.BANNER_AD_ENABLED)
    if (bannerVisible && adConfig.bannerEnabled) {
      AdMobBannerSlot(
        unitId = adMobManager.resolveBannerUnitId(adConfig),
        sdkReady = adsSdkReady,
        onReservedHeightChanged = { bannerHeight = it },
        modifier = Modifier
          .align(Alignment.BottomCenter)
          .windowInsetsPadding(navBottomInset)
      )
    }

    // Active Modals
    when (val m = modal) {
      ActiveModal.None -> Unit

      is ActiveModal.Win -> WinConfettiOverlay(
        stars = m.result.stars,
        baseCoins = m.baseCoins,
        adsEnabled = adConfig.rewardedEnabled,
        coinsDoubled = m.doubled,
        onPlayStar = { idx -> audio.playStar(idx) },
        onDoubleCoins = {
          requestRewarded {
            val extra = m.baseCoins * (GameConfig.WIN_AD_MULTIPLIER - 1).coerceAtLeast(1)
            save = storage.addCoins(extra)
            audio.playCoin()
            modal = m.copy(doubled = true)
          }
        },
        onReplay = {
          modal = ActiveModal.None
          startLevel(m.result.modeId, m.result.level)
        },
        onNext = {
          modal = ActiveModal.None
          maybeShowInterstitial(m.result.level) {
            startLevel(m.result.modeId, (m.result.level + 1).coerceAtMost(GameConfig.MAX_LEVEL))
          }
        }
      )

      ActiveModal.DailyReward -> {
        val avail = storage.isDailyRewardAvailable()
        val base = GameConfig.COIN_DAILY_REWARD
        ModalScrim {
          Text("Daily Reward!", color = Color.White, fontSize = 25.sp, fontWeight = FontWeight.Black)
          Spacer(Modifier.height(8.dp))
          if (!avail) {
            Text("Already claimed today! Come back tomorrow for +$base coins.", color = Color(0xB8E2E8FF), fontSize = 15.sp, textAlign = TextAlign.Center)
            Spacer(Modifier.height(20.dp))
            TactilePillButton("Awesome", onClick = { modal = ActiveModal.None }, modifier = Modifier.fillMaxWidth())
          } else {
            Text("Claim your daily bonus coins.", color = Color(0xB8E2E8FF), fontSize = 15.sp, textAlign = TextAlign.Center)
            Spacer(Modifier.height(14.dp))
            Row(
              verticalAlignment = Alignment.CenterVertically,
              modifier = Modifier
                .clip(RoundedCornerShape(999.dp))
                .background(Color(0x24FFC83D))
                .padding(horizontal = 22.dp, vertical = 10.dp)
            ) {
              Icon(Icons.Filled.MonetizationOn, null, tint = Color(0xFFFFC83D), modifier = Modifier.size(26.dp))
              Spacer(Modifier.width(8.dp))
              Text("+$base", color = Color(0xFFFFE285), fontSize = 24.sp, fontWeight = FontWeight.Black)
            }
            Spacer(Modifier.height(20.dp))
            if (adConfig.rewardedEnabled) {
              AdPillButton(
                "Claim x${GameConfig.DAILY_AD_MULTIPLIER} (+${base * GameConfig.DAILY_AD_MULTIPLIER})",
                onClick = {
                requestRewarded {
                  val gained = storage.claimDailyReward(GameConfig.DAILY_AD_MULTIPLIER)
                  save = storage.get()
                  audio.playCoin()
                  modal = ActiveModal.None
                  showToast("+$gained coins claimed!")
                }
              }, modifier = Modifier.fillMaxWidth())
              Spacer(Modifier.height(10.dp))
            }
            TactilePillButton("Claim +$base", onClick = {
              val gained = storage.claimDailyReward(1)
              save = storage.get()
              audio.playCoin()
              modal = ActiveModal.None
              showToast("+$gained coins claimed!")
            }, modifier = Modifier.fillMaxWidth())
          }
        }
      }

      ActiveModal.SpinWheel -> SpinWheelModal(
        freeSpinAvailable = storage.isFreeSpinAvailable(),
        bonusSpins = save.bonusSpins,
        adsEnabled = adConfig.rewardedEnabled,
        onConsumeAndAward = { prize ->
          save = storage.consumeSpinAndAward(prize)
          if (prize.undos > 0) {
            showToast("+${prize.undos} undos saved for your next level!")
          } else {
            showToast("+${prize.coins} coins won!")
          }
        },
        onWatchAdForSpin = {
          audio.playTap()
          requestRewarded {
            save = storage.addBonusSpin(1)
            audio.playCoin()
            showToast("+1 Extra Spin unlocked!")
          }
        },
        onTickSound = { audio.playTick() },
        onWinSound = { audio.playCoin() },
        onClose = { audio.playTap(); modal = ActiveModal.None }
      )

      ActiveModal.InviteFriends -> InviteFriendsModal(
        inviteCode = save.inviteCode,
        inviteClaims = save.inviteClaims,
        canClaimToday = storage.canClaimInviteBonus(),
        onShareSuccess = {
          val gained = storage.recordInviteShareAndReward()
          save = storage.get()
          if (gained > 0) {
            audio.playCoin()
            showToast("+$gained coins invite reward!")
          } else {
            showToast("Invite link ready to share!")
          }
        },
        onCopied = {
          audio.playTap()
          showToast("Invite code copied!")
        },
        onClose = { audio.playTap(); modal = ActiveModal.None }
      )

      ActiveModal.UndoPack -> ModalScrim {
        Text("Out of Undos", color = Color.White, fontSize = 24.sp, fontWeight = FontWeight.Black)
        Spacer(Modifier.height(8.dp))
        Text("Get +${GameConfig.UNDO_PACK_AMOUNT} undos to keep sorting.", color = Color(0xB8E2E8FF), fontSize = 15.sp, textAlign = TextAlign.Center)
        Spacer(Modifier.height(18.dp))
        if (adConfig.rewardedEnabled) {
          AdPillButton("+${GameConfig.UNDO_PACK_AMOUNT} Undos", onClick = {
            requestRewarded {
              boardController.addUndos(GameConfig.UNDO_PACK_AMOUNT)
              modal = ActiveModal.None
              showToast("+${GameConfig.UNDO_PACK_AMOUNT} undos added!")
            }
          }, modifier = Modifier.fillMaxWidth())
          Spacer(Modifier.height(10.dp))
        }
        TactilePillButton("${GameConfig.COIN_UNDO_PACK} Coins", icon = Icons.Filled.MonetizationOn, onClick = {
          if (!storage.spendCoins(GameConfig.COIN_UNDO_PACK)) {
            audio.playInvalid(); showToast("Need ${GameConfig.COIN_UNDO_PACK} coins")
          } else {
            save = storage.get(); audio.playCoin()
            boardController.addUndos(GameConfig.UNDO_PACK_AMOUNT)
            modal = ActiveModal.None
          }
        }, modifier = Modifier.fillMaxWidth())
        Spacer(Modifier.height(10.dp))
        SecondaryPillButton("Close", onClick = { modal = ActiveModal.None }, modifier = Modifier.fillMaxWidth())
      }

      ActiveModal.ExtraTube -> ModalScrim {
        Text("Extra Tube", color = Color.White, fontSize = 24.sp, fontWeight = FontWeight.Black)
        Spacer(Modifier.height(8.dp))
        Text("Add one empty tube to this level (once per level).", color = Color(0xB8E2E8FF), fontSize = 15.sp, textAlign = TextAlign.Center)
        Spacer(Modifier.height(18.dp))
        if (adConfig.rewardedEnabled) {
          AdPillButton("Add +1 Tube", onClick = {
            requestRewarded { modal = ActiveModal.None; boardController.addExtraTube() }
          }, modifier = Modifier.fillMaxWidth())
          Spacer(Modifier.height(10.dp))
        }
        TactilePillButton("${GameConfig.COIN_EXTRA_TUBE} Coins", icon = Icons.Filled.MonetizationOn, onClick = {
          if (!storage.spendCoins(GameConfig.COIN_EXTRA_TUBE)) {
            audio.playInvalid(); showToast("Need ${GameConfig.COIN_EXTRA_TUBE} coins")
          } else {
            save = storage.get(); audio.playCoin(); modal = ActiveModal.None; boardController.addExtraTube()
          }
        }, modifier = Modifier.fillMaxWidth())
        Spacer(Modifier.height(10.dp))
        SecondaryPillButton("Cancel", onClick = { modal = ActiveModal.None }, modifier = Modifier.fillMaxWidth())
      }

      ActiveModal.HintOrSkip -> ModalScrim {
        Text("Need a Hand?", color = Color.White, fontSize = 24.sp, fontWeight = FontWeight.Black)
        Spacer(Modifier.height(8.dp))
        Text("Highlight the next smart move or skip this level.", color = Color(0xB8E2E8FF), fontSize = 15.sp, textAlign = TextAlign.Center)
        Spacer(Modifier.height(18.dp))
        if (adConfig.rewardedEnabled) {
          AdPillButton("Free Hint", onClick = {
            requestRewarded { modal = ActiveModal.None; boardController.showHint() }
          }, modifier = Modifier.fillMaxWidth())
          Spacer(Modifier.height(10.dp))
        }
        TactilePillButton("Hint (${GameConfig.COIN_HINT})", icon = Icons.Filled.Lightbulb, onClick = {
          if (!storage.spendCoins(GameConfig.COIN_HINT)) {
            audio.playInvalid(); showToast("Need ${GameConfig.COIN_HINT} coins")
          } else {
            save = storage.get(); audio.playCoin(); modal = ActiveModal.None; boardController.showHint()
          }
        }, modifier = Modifier.fillMaxWidth())
        Spacer(Modifier.height(10.dp))
        SecondaryPillButton(
          text = if (adConfig.rewardedEnabled) "Skip Level (Ad)" else "Skip (${GameConfig.COIN_SKIP_LEVEL})",
          icon = Icons.Filled.SkipNext,
          onClick = {
            if (adConfig.rewardedEnabled) {
              requestRewarded {
                save = storage.recordWin(boardController.mode.id, boardController.level, 1, 0)
                modal = ActiveModal.None
                startLevel(boardController.mode.id, (boardController.level + 1).coerceAtMost(GameConfig.MAX_LEVEL))
              }
            } else {
              if (!storage.spendCoins(GameConfig.COIN_SKIP_LEVEL)) {
                audio.playInvalid(); showToast("Need ${GameConfig.COIN_SKIP_LEVEL} coins")
              } else {
                save = storage.recordWin(boardController.mode.id, boardController.level, 1, 0)
                audio.playCoin(); modal = ActiveModal.None
                startLevel(boardController.mode.id, (boardController.level + 1).coerceAtMost(GameConfig.MAX_LEVEL))
              }
            }
          },
          modifier = Modifier.fillMaxWidth()
        )
        Spacer(Modifier.height(10.dp))
        SecondaryPillButton("Close", onClick = { modal = ActiveModal.None }, modifier = Modifier.fillMaxWidth())
      }

      ActiveModal.NoMoves -> ModalScrim {
        Text("No Moves Left!", color = Color.White, fontSize = 24.sp, fontWeight = FontWeight.Black)
        Spacer(Modifier.height(8.dp))
        Text("Undo a move, add an extra tube, or restart.", color = Color(0xB8E2E8FF), fontSize = 15.sp, textAlign = TextAlign.Center)
        Spacer(Modifier.height(18.dp))
        SecondaryPillButton("Undo (${boardController.undosLeft})", icon = Icons.AutoMirrored.Filled.Undo, onClick = {
          modal = ActiveModal.None
          if (boardController.undo() == "no_undos") modal = ActiveModal.UndoPack
        }, modifier = Modifier.fillMaxWidth())
        if (!boardController.extraTubeUsed) {
          Spacer(Modifier.height(10.dp))
          if (adConfig.rewardedEnabled) {
            AdPillButton("+1 Extra Tube", onClick = {
              requestRewarded { modal = ActiveModal.None; boardController.addExtraTube() }
            }, modifier = Modifier.fillMaxWidth())
          } else {
            TactilePillButton("+1 Tube (${GameConfig.COIN_EXTRA_TUBE})", onClick = {
              modal = ActiveModal.ExtraTube
            }, modifier = Modifier.fillMaxWidth())
          }
        }
        Spacer(Modifier.height(10.dp))
        TactilePillButton("Restart", icon = Icons.Filled.Refresh, onClick = {
          modal = ActiveModal.None; boardController.restartLevel()
        }, modifier = Modifier.fillMaxWidth())
      }

      ActiveModal.TimeUp -> ModalScrim {
        Text("Time's Up!", color = Color.White, fontSize = 24.sp, fontWeight = FontWeight.Black)
        Spacer(Modifier.height(8.dp))
        Text("Grab +${GameConfig.RUSH_AD_BONUS_SEC} seconds or retry the level.", color = Color(0xB8E2E8FF), fontSize = 15.sp, textAlign = TextAlign.Center)
        Spacer(Modifier.height(18.dp))
        if (adConfig.rewardedEnabled) {
          AdPillButton("+${GameConfig.RUSH_AD_BONUS_SEC} s", onClick = {
            requestRewarded { modal = ActiveModal.None; boardController.addTimeSeconds(GameConfig.RUSH_AD_BONUS_SEC) }
          }, modifier = Modifier.fillMaxWidth())
        } else {
          TactilePillButton("+${GameConfig.RUSH_AD_BONUS_SEC} s (${GameConfig.COIN_TIME_BONUS})", onClick = {
            if (!storage.spendCoins(GameConfig.COIN_TIME_BONUS)) {
              audio.playInvalid(); showToast("Need ${GameConfig.COIN_TIME_BONUS} coins")
            } else {
              save = storage.get(); audio.playCoin(); modal = ActiveModal.None
              boardController.addTimeSeconds(GameConfig.RUSH_AD_BONUS_SEC)
            }
          }, modifier = Modifier.fillMaxWidth())
        }
        Spacer(Modifier.height(10.dp))
        SecondaryPillButton("Retry", icon = Icons.Filled.Refresh, onClick = {
          modal = ActiveModal.None; boardController.restartLevel()
        }, modifier = Modifier.fillMaxWidth())
      }

      ActiveModal.PrivacyPolicy -> ModalScrim {
        Text("Privacy Policy", color = Color.White, fontSize = 24.sp, fontWeight = FontWeight.Black)
        Spacer(Modifier.height(10.dp))
        Text(
          text = "Your levels, coins, stars, and settings are stored locally on your device. This app uses Google AdMob to display banner, interstitial, and rewarded ads, which may process device advertising identifiers according to Google's Privacy Policy.",
          color = Color(0xD8E2E8FF),
          fontSize = 14.5.sp,
          lineHeight = 20.sp,
          textAlign = TextAlign.Center
        )
        Spacer(Modifier.height(18.dp))
        TactilePillButton(
          text = "Got It",
          height = 48.dp,
          onClick = { modal = ActiveModal.None; audio.playTap() },
          modifier = Modifier.fillMaxWidth(),
          tag = "privacy_ok_button"
        )
      }

      ActiveModal.ResetConfirm -> ModalScrim {
        Text("Reset Progress?", color = Color.White, fontSize = 24.sp, fontWeight = FontWeight.Black)
        Spacer(Modifier.height(8.dp))
        Text("This clears all levels, stars, coins, and unlocked skins.", color = Color(0xB8E2E8FF), fontSize = 15.sp, textAlign = TextAlign.Center)
        Spacer(Modifier.height(20.dp))
        Row(horizontalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.fillMaxWidth()) {
          SecondaryPillButton("Cancel", onClick = { modal = ActiveModal.None }, modifier = Modifier.weight(1f))
          TactilePillButton(
            text = "Reset",
            gradient = listOf(Color(0xFFFF5C78), Color(0xFFE11D48)),
            edgeColor = Color(0xFF9F1239),
            textColor = Color.White,
            height = 48.dp,
            onClick = {
              save = storage.resetAll()
              activeModeId = save.lastMode
              audio.syncMusic()
              audio.playTap()
              if (settingsReturnScreen == AppScreen.GAME) {
                settingsReturnScreen = AppScreen.HOME
              }
              modal = ActiveModal.None
              showToast("Progress reset")
            },
            modifier = Modifier.weight(1f)
          )
        }
      }

      ActiveModal.ExitConfirm -> ModalScrim {
        Text("Exit Game?", color = Color.White, fontSize = 24.sp, fontWeight = FontWeight.Black)
        Spacer(Modifier.height(8.dp))
        Text("Your progress is automatically saved.", color = Color(0xB8E2E8FF), fontSize = 15.sp, textAlign = TextAlign.Center)
        Spacer(Modifier.height(20.dp))
        Row(horizontalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.fillMaxWidth()) {
          SecondaryPillButton("Stay", onClick = { modal = ActiveModal.None }, modifier = Modifier.weight(1f))
          TactilePillButton(
            text = "Exit",
            gradient = listOf(Color(0xFFFF5C78), Color(0xFFE11D48)),
            edgeColor = Color(0xFF9F1239),
            textColor = Color.White,
            height = 48.dp,
            onClick = { modal = ActiveModal.None; onExit() },
            modifier = Modifier.weight(1f)
          )
        }
      }
    }

    // Toast overlay
    toastMsg?.let { msg ->
      Box(
        modifier = Modifier
          .align(Alignment.BottomCenter)
          .windowInsetsPadding(navBottomInset)
          .padding(bottom = bannerHeight + 84.dp)
          .clip(RoundedCornerShape(999.dp))
          .background(Color(0xF00F1430))
          .border(1.dp, Color(0x38FFFFFF), RoundedCornerShape(999.dp))
          .padding(horizontal = 20.dp, vertical = 12.dp)
      ) {
        Text(msg, color = Color.White, fontWeight = FontWeight.ExtraBold, fontSize = 14.sp)
      }
    }

  }
}

@Composable
private fun AmbientBackground() {
  Canvas(Modifier.fillMaxSize()) {
    drawCircle(Color(0x363B82F6), size.width * 0.42f, Offset(size.width * 0.1f, size.height * 0.08f))
    drawCircle(Color(0x367C5CFF), size.width * 0.40f, Offset(size.width * 0.96f, size.height * 0.42f))
    drawCircle(Color(0x26F472B6), size.width * 0.36f, Offset(size.width * 0.25f, size.height * 0.92f))
  }
}

@Composable
private fun SplashScreen(modifier: Modifier = Modifier) {
  var elapsed by remember { mutableFloatStateOf(0f) }
  LaunchedEffect(Unit) {
    val startNs = withFrameNanos { it }
    while (elapsed < 1.3f) {
      withFrameNanos { ns -> elapsed = (ns - startNs) / 1_000_000_000f }
    }
  }
  Column(
    modifier = modifier.padding(24.dp),
    verticalArrangement = Arrangement.Center,
    horizontalAlignment = Alignment.CenterHorizontally
  ) {
    Canvas(Modifier.size(190.dp)) {
      val tw = size.width * 0.32f
      val th = size.height * 0.78f
      val tx = (size.width - tw) / 2f
      val ty = size.height * 0.14f
      val r = tw * 0.39f
      drawContainerBack(tx, ty, tw, th, "classic_marbles")
      val dropColors = listOf(0, 2, 6, 4)
      dropColors.forEachIndexed { i, cid ->
        val local = ((elapsed - (0.08f + i * 0.16f)) / 0.34f).coerceIn(0f, 1f)
        if (local > 0f) {
          val eased = if (local < 0.72f) (local / 0.72f).pow(2) else 1f - sin(((local - 0.72f) / 0.28f) * kotlin.math.PI).toFloat() * 0.08f
          val pos = GameCanvasRenderer.itemSlotPos(com.example.game.TubeRect(tx, ty, tw, th, r), i, 4)
          val y = -30f + (pos.y + 30f) * eased
          drawItem(pos.x, y, r, cid, "classic_marbles")
        }
      }
      drawContainerFront(tx, ty, tw, th, "classic_marbles", completed = elapsed > 0.92f, capProgress = ((elapsed - 0.92f) / 0.2f).coerceIn(0f, 1f), time = elapsed)
    }
    Spacer(Modifier.height(16.dp))
    Text(
      text = "COLOR SORT\nMANIA",
      color = GoldStart,
      fontSize = 44.sp,
      lineHeight = 44.sp,
      fontWeight = FontWeight.Black,
      textAlign = TextAlign.Center
    )
    Spacer(Modifier.height(10.dp))
    Text("SORT  •  POUR  •  REVEAL  •  RUSH", color = Color(0xB8E2E8FF), fontSize = 13.sp, fontWeight = FontWeight.ExtraBold, letterSpacing = 1.5.sp)
  }
}

@Composable
private fun HomeScreen(
  save: com.example.game.SaveData,
  animTime: Float,
  dailyAvailable: Boolean,
  spinAvailable: Boolean,
  inviteAvailable: Boolean,
  onPlay: () -> Unit,
  onSelectMode: (String) -> Unit,
  onSettings: () -> Unit,
  onDaily: () -> Unit,
  onSpin: () -> Unit,
  onInvite: () -> Unit,
  modifier: Modifier = Modifier
) {
  val inf = rememberInfiniteTransition(label = "pulse")
  val playScale by inf.animateFloat(
    initialValue = 1f,
    targetValue = 1.035f,
    animationSpec = infiniteRepeatable(tween(1100, easing = LinearEasing), RepeatMode.Reverse),
    label = "ps"
  )
  val lastMode = GameConfig.getMode(save.lastMode)
  val lastLv = save.currentLevel[lastMode.id] ?: 1

  Column(
    modifier = modifier
      .padding(horizontal = 12.dp, vertical = 12.dp)
      .widthIn(max = 560.dp),
    horizontalAlignment = Alignment.CenterHorizontally
  ) {
    Row(
      modifier = Modifier.fillMaxWidth(),
      verticalAlignment = Alignment.CenterVertically,
      horizontalArrangement = Arrangement.SpaceBetween
    ) {
      // Bonus buttons on left; Settings placed cleanly on right away from top-left Back arrow zone
      Row(
        horizontalArrangement = Arrangement.spacedBy(6.dp),
        modifier = Modifier.weight(1f, fill = false)
      ) {
        GlassIconButton(Icons.Filled.CardGiftcard, "Daily Reward", onDaily, accent = true, badgeDot = dailyAvailable, tag = "home_daily_button")
        GlassIconButton(Icons.Filled.Casino, "Lucky Spin", onSpin, accent = true, badgeDot = spinAvailable, tag = "home_spin_button")
        GlassIconButton(Icons.Filled.PersonAdd, "Invite Friends", onInvite, badgeDot = inviteAvailable, tag = "home_invite_button")
      }
      Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(6.dp)
      ) {
        CoinPill(save.coins)
        GlassIconButton(Icons.Filled.Settings, "Settings", onSettings, tag = "home_settings_button")
      }
    }

    Spacer(Modifier.height(12.dp))
    Text("COLOR SORT", color = GoldStart, fontSize = 38.sp, fontWeight = FontWeight.Black, letterSpacing = (-0.5).sp)
    Text("MANIA", color = Color(0xFFA5B4FC), fontSize = 24.sp, fontWeight = FontWeight.Black, letterSpacing = 3.sp)
    Spacer(Modifier.height(14.dp))

    TactilePillButton(
      text = "PLAY",
      icon = Icons.Filled.PlayArrow,
      height = 60.dp,
      onClick = onPlay,
      modifier = Modifier
        .fillMaxWidth(0.84f)
        .scale(playScale),
      tag = "home_play_button"
    )
    Spacer(Modifier.height(6.dp))
    Text("${lastMode.name} • Level $lastLv", color = Color(0xB8E2E8FF), fontSize = 13.sp, fontWeight = FontWeight.Bold)
    Spacer(Modifier.height(14.dp))

    // 2x2 live animated mode cards + Featured Art Bottle card
    Column(
      modifier = Modifier.weight(1f).fillMaxWidth(),
      verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
      for (row in 0..1) {
        Row(
          modifier = Modifier.weight(1f).fillMaxWidth(),
          horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
          for (col in 0..1) {
            val mode = GameConfig.MODES[row * 2 + col]
            val curLv = save.currentLevel[mode.id] ?: 1
            val totalStars = save.stars[mode.id]?.values?.sum() ?: 0
            val skinId = save.selectedSkin[mode.id] ?: mode.skins.first().id
            val progress = (((curLv - 1) / 50f).coerceIn(0.05f, 1f))
            val cb = save.settings.colorBlind

            Column(
              modifier = Modifier
                .weight(1f)
                .fillMaxSize()
                .clip(RoundedCornerShape(20.dp))
                .background(CardGlass)
                .border(1.dp, CardBorder, RoundedCornerShape(20.dp))
                .clickable { onSelectMode(mode.id) }
                .padding(8.dp)
                .testTag("mode_card_${mode.id}")
            ) {
              Canvas(
                modifier = Modifier
                  .weight(1f)
                  .fillMaxWidth()
                  .clip(RoundedCornerShape(12.dp))
                  .border(1.dp, Color(0x22FFFFFF), RoundedCornerShape(12.dp))
              ) {
                drawMiniPreview(mode, skinId, animTime + (row * 2 + col) * 0.45f, cb)
              }
              Spacer(Modifier.height(5.dp))
              Text(mode.name, color = Color.White, fontSize = 13.sp, fontWeight = FontWeight.Black, maxLines = 1, overflow = TextOverflow.Ellipsis)
              Spacer(Modifier.height(2.dp))
              Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                Text("Level $curLv", color = Color(0xB8E2E8FF), fontSize = 11.sp, fontWeight = FontWeight.Bold)
                Row(verticalAlignment = Alignment.CenterVertically) {
                  Icon(Icons.Filled.Star, null, tint = Color(0xFFFFD60A), modifier = Modifier.size(13.dp))
                  Spacer(Modifier.width(2.dp))
                  Text("$totalStars", color = Color(0xFFFFD60A), fontSize = 11.sp, fontWeight = FontWeight.Black)
                }
              }
              Spacer(Modifier.height(4.dp))
              Box(Modifier.fillMaxWidth().height(6.dp).clip(RoundedCornerShape(999.dp)).background(Color(0x1FFFFFFF))) {
                Box(Modifier.fillMaxWidth(progress).height(6.dp).clip(RoundedCornerShape(999.dp)).background(Brush.horizontalGradient(listOf(SuccessGreen, Color(0xFF38BDF8)))))
              }
            }
          }
        }
      }

      // Featured 5th mode card: Art Bottle (Crystal Sculpture + Potion Vials)
      GameConfig.MODES.getOrNull(4)?.let { artMode ->
        val artLv = save.currentLevel[artMode.id] ?: 1
        val artStars = save.stars[artMode.id]?.values?.sum() ?: 0
        val artSkinId = save.selectedSkin[artMode.id] ?: artMode.skins.first().id
        val artProgress = (((artLv - 1) / 50f).coerceIn(0.05f, 1f))
        val previewSculpture = GameConfig.getArtSculpture(artLv)

        Row(
          modifier = Modifier
            .fillMaxWidth()
            .height(106.dp)
            .clip(RoundedCornerShape(22.dp))
            .background(
              Brush.horizontalGradient(
                listOf(Color(0xE6210C3A), Color(0xE634135E), Color(0xE61B0A30))
              )
            )
            .border(1.5.dp, Color(0x88C084FC), RoundedCornerShape(22.dp))
            .clickable { onSelectMode(artMode.id) }
            .padding(10.dp)
            .testTag("mode_card_${artMode.id}"),
          verticalAlignment = Alignment.CenterVertically
        ) {
          Canvas(
            modifier = Modifier
              .width(98.dp)
              .fillMaxSize()
              .clip(RoundedCornerShape(14.dp))
              .border(1.dp, Color(0x44E9D5FF), RoundedCornerShape(14.dp))
          ) {
            drawArtMiniPreview(artSkinId, animTime, previewSculpture)
          }
          Spacer(Modifier.width(12.dp))
          Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.Center) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
              Text(artMode.name, color = Color.White, fontSize = 17.sp, fontWeight = FontWeight.Black, maxLines = 1, overflow = TextOverflow.Ellipsis)
              Box(
                modifier = Modifier
                  .clip(RoundedCornerShape(999.dp))
                  .background(Brush.horizontalGradient(listOf(GoldStart, GoldEnd)))
                  .padding(horizontal = 7.dp, vertical = 2.dp)
              ) {
                Text("NEW", color = Color(0xFF241300), fontSize = 9.sp, fontWeight = FontWeight.Black)
              }
            }
            Spacer(Modifier.height(2.dp))
            Text(
              text = "Fill ${previewSculpture.label} & potion vials",
              color = Color(0xFFE9D5FF),
              fontSize = 11.5.sp,
              fontWeight = FontWeight.SemiBold,
              maxLines = 1,
              overflow = TextOverflow.Ellipsis
            )
            Spacer(Modifier.height(6.dp))
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
              Text("Level $artLv", color = Color(0xFFD8B4FE), fontSize = 12.sp, fontWeight = FontWeight.Bold)
              Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(Icons.Filled.Star, null, tint = Color(0xFFFFD60A), modifier = Modifier.size(14.dp))
                Spacer(Modifier.width(2.dp))
                Text("$artStars", color = Color(0xFFFFD60A), fontSize = 12.sp, fontWeight = FontWeight.Black)
              }
            }
            Spacer(Modifier.height(5.dp))
            Box(Modifier.fillMaxWidth().height(6.dp).clip(RoundedCornerShape(999.dp)).background(Color(0x28FFFFFF))) {
              Box(Modifier.fillMaxWidth(artProgress).height(6.dp).clip(RoundedCornerShape(999.dp)).background(Brush.horizontalGradient(listOf(Color(0xFFC084FC), GoldStart))))
            }
          }
        }
      }
    }
  }
}

@Composable
private fun LevelMapScreen(
  mode: com.example.game.ModeSpec,
  save: com.example.game.SaveData,
  limit: Int,
  onBack: () -> Unit,
  onOpenSkins: () -> Unit,
  onLoadMore: () -> Unit,
  onPickLevel: (Int, Boolean) -> Unit,
  modifier: Modifier = Modifier
) {
  val curLv = save.currentLevel[mode.id] ?: 1
  val totalStars = save.stars[mode.id]?.values?.sum() ?: 0
  val shown = limit.coerceAtMost(GameConfig.MAX_LEVEL)

  Column(modifier = modifier.padding(horizontal = 16.dp, vertical = 12.dp)) {
    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.SpaceBetween) {
      GlassIconButton(Icons.AutoMirrored.Filled.ArrowBack, "Back", onBack)
      Column(horizontalAlignment = Alignment.CenterHorizontally, modifier = Modifier.weight(1f)) {
        Text(mode.name, color = Color.White, fontSize = 20.sp, fontWeight = FontWeight.Black)
        Text("CURRENT: LEVEL $curLv", color = Color(0xB8E2E8FF), fontSize = 11.sp, fontWeight = FontWeight.ExtraBold)
      }
      CoinPill(save.coins)
    }
    Spacer(Modifier.height(12.dp))
    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
      Row(
        verticalAlignment = Alignment.CenterVertically,
        modifier = Modifier
          .height(44.dp)
          .clip(RoundedCornerShape(999.dp))
          .background(CardGlass)
          .border(1.dp, CardBorder, RoundedCornerShape(999.dp))
          .padding(horizontal = 14.dp)
      ) {
        Icon(Icons.Filled.Star, null, tint = Color(0xFFFFD60A), modifier = Modifier.size(18.dp))
        Spacer(Modifier.width(6.dp))
        Text("$totalStars", color = Color(0xFFFFE285), fontWeight = FontWeight.Black, fontSize = 14.sp)
      }
      SecondaryPillButton("Skins", icon = Icons.Filled.Palette, onClick = onOpenSkins, modifier = Modifier.width(126.dp), tag = "map_skins_button")
    }
    Spacer(Modifier.height(12.dp))

    LazyVerticalGrid(
      columns = GridCells.Fixed(5),
      verticalArrangement = Arrangement.spacedBy(10.dp),
      horizontalArrangement = Arrangement.spacedBy(10.dp),
      contentPadding = PaddingValues(bottom = 18.dp),
      modifier = Modifier.weight(1f)
    ) {
      items(shown) { idx ->
        val lv = idx + 1
        val stars = save.stars[mode.id]?.get(lv) ?: 0
        val isCurrent = lv == curLv
        val unlocked = lv <= curLv
        Box(
          modifier = Modifier
            .aspectRatio(1f)
            .clip(RoundedCornerShape(18.dp))
            .background(
              when {
                isCurrent -> Brush.verticalGradient(listOf(GoldStart, GoldEnd))
                stars > 0 -> Brush.verticalGradient(listOf(Color(0x302EE59D), Color(0x222EE59D)))
                else -> Brush.verticalGradient(listOf(Color(0x14FFFFFF), Color(0x0EFFFFFF)))
              }
            )
            .border(
              1.dp,
              when {
                isCurrent -> Color(0xFFFFF3B0)
                stars > 0 -> Color(0x732EE59D)
                else -> Color(0x1FFFFFFF)
              },
              RoundedCornerShape(18.dp)
            )
            .clickable { onPickLevel(lv, unlocked) },
          contentAlignment = Alignment.Center
        ) {
          Column(horizontalAlignment = Alignment.CenterHorizontally) {
            Text(
              text = "$lv",
              color = if (isCurrent) Color(0xFF241300) else if (unlocked) Color.White else Color(0x70FFFFFF),
              fontWeight = FontWeight.Black,
              fontSize = 17.sp
            )
            if (stars > 0) {
              Row {
                for (s in 1..3) {
                  Icon(Icons.Filled.Star, null, tint = if (s <= stars) Color(0xFFFFD60A) else Color(0x40FFFFFF), modifier = Modifier.size(11.dp))
                }
              }
            } else if (!unlocked) {
              Icon(Icons.Filled.Lock, null, tint = Color(0x70FFFFFF), modifier = Modifier.size(13.dp))
            }
          }
        }
      }
    }

    if (shown < GameConfig.MAX_LEVEL) {
      SecondaryPillButton("Show More Levels", onClick = onLoadMore, modifier = Modifier.fillMaxWidth())
    }
  }
}

@Composable
private fun SkinPickerScreen(
  mode: com.example.game.ModeSpec,
  save: com.example.game.SaveData,
  selectedSkinId: String,
  adsEnabled: Boolean,
  animTime: Float,
  onBack: () -> Unit,
  onSelect: (String) -> Unit,
  onBuy: (com.example.game.SkinSpec) -> Unit,
  onUnlockAd: (com.example.game.SkinSpec) -> Unit,
  modifier: Modifier = Modifier
) {
  Column(modifier = modifier.padding(horizontal = 16.dp, vertical = 12.dp)) {
    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.SpaceBetween) {
      GlassIconButton(Icons.AutoMirrored.Filled.ArrowBack, "Back", onBack)
      Column(horizontalAlignment = Alignment.CenterHorizontally, modifier = Modifier.weight(1f)) {
        Text("${mode.shortName} Skins", color = Color.White, fontSize = 20.sp, fontWeight = FontWeight.Black)
        Text("LIVE PREVIEW", color = Color(0xB8E2E8FF), fontSize = 11.sp, fontWeight = FontWeight.ExtraBold)
      }
      CoinPill(save.coins)
    }
    Spacer(Modifier.height(14.dp))
    LazyColumn(verticalArrangement = Arrangement.spacedBy(14.dp), modifier = Modifier.weight(1f)) {
      items(mode.skins) { skin ->
        val unlocked = save.unlockedSkins.contains(skin.id)
        val isSelected = skin.id == selectedSkinId
        Column(
          modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(24.dp))
            .background(CardGlass)
            .border(2.dp, if (isSelected) SuccessGreen else CardBorder, RoundedCornerShape(24.dp))
            .padding(14.dp)
        ) {
          Canvas(
            modifier = Modifier
              .fillMaxWidth()
              .height(165.dp)
              .clip(RoundedCornerShape(18.dp))
              .border(1.dp, Color(0x28FFFFFF), RoundedCornerShape(18.dp))
          ) {
            if (mode.artMode) {
              drawArtMiniPreview(
                skinId = skin.id,
                time = animTime,
                sculpture = if (skin.id == "art_obsidian") ArtSculpture.CORN else ArtSculpture.PEACOCK
              )
            } else {
              drawMiniPreview(mode, skin.id, animTime, save.settings.colorBlind)
            }
          }
          Spacer(Modifier.height(12.dp))
          Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f)) {
              Text(skin.name, color = Color.White, fontSize = 19.sp, fontWeight = FontWeight.Black)
              Text(skin.desc, color = Color(0xB8E2E8FF), fontSize = 13.sp)
            }
            if (isSelected || unlocked) {
              Box(
                modifier = Modifier
                  .clip(RoundedCornerShape(999.dp))
                  .background(Color(0x332EE59D))
                  .border(1.dp, Color(0x802EE59D), RoundedCornerShape(999.dp))
                  .padding(horizontal = 12.dp, vertical = 6.dp)
              ) {
                Text(if (isSelected) "Selected" else "Owned", color = SuccessGreen, fontSize = 12.sp, fontWeight = FontWeight.Black)
              }
            }
          }
          Spacer(Modifier.height(12.dp))
          when {
            isSelected -> SecondaryPillButton("Selected", icon = Icons.Filled.Check, enabled = false, onClick = {}, modifier = Modifier.fillMaxWidth())
            unlocked -> TactilePillButton("Select Skin", onClick = { onSelect(skin.id) }, modifier = Modifier.fillMaxWidth())
            else -> Row(horizontalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.fillMaxWidth()) {
              TactilePillButton("Unlock ${GameConfig.COIN_SKIN_UNLOCK}", icon = Icons.Filled.MonetizationOn, onClick = { onBuy(skin) }, modifier = Modifier.weight(1f))
              if (adsEnabled) AdPillButton("Unlock", onClick = { onUnlockAd(skin) }, modifier = Modifier.weight(1f))
            }
          }
        }
      }
    }
  }
}

@Composable
private fun ActionBarButton(
  label: String,
  icon: ImageVector,
  onClick: () -> Unit,
  modifier: Modifier = Modifier,
  badge: String? = null,
  badgeAd: Boolean = false,
  enabled: Boolean = true,
  lightTheme: Boolean = false,
  tag: String = ""
) {
  Box(
    modifier = modifier
      .height(66.dp)
      .let { if (tag.isNotEmpty()) it.testTag(tag) else it }
      .clickable(enabled = enabled, onClick = onClick)
  ) {
    Column(
      modifier = Modifier
        .align(Alignment.BottomCenter)
        .fillMaxWidth()
        .height(62.dp)
        .clip(RoundedCornerShape(18.dp))
        .background(if (lightTheme) Color(0xE0FFFFFF) else Color(0xB812183A))
        .border(1.dp, if (lightTheme) Color(0x2828193C) else Color(0x28FFFFFF), RoundedCornerShape(18.dp)),
      verticalArrangement = Arrangement.Center,
      horizontalAlignment = Alignment.CenterHorizontally
    ) {
      Icon(
        icon,
        contentDescription = label,
        tint = (if (lightTheme) Color(0xFF1F1B38) else Color.White).copy(alpha = if (enabled) 1f else 0.4f),
        modifier = Modifier.size(23.dp)
      )
      Spacer(Modifier.height(2.dp))
      Text(
        label,
        color = (if (lightTheme) Color(0xFF1F1B38) else Color.White).copy(alpha = if (enabled) 1f else 0.4f),
        fontSize = 11.sp,
        fontWeight = FontWeight.ExtraBold
      )
    }
    if (badge != null) {
      Box(
        modifier = Modifier
          .align(Alignment.TopEnd)
          .clip(CircleShape)
          .background(if (badgeAd) SuccessGreen else GoldStart)
          .border(2.dp, NavyTop, CircleShape)
          .padding(horizontal = 7.dp, vertical = 2.dp),
        contentAlignment = Alignment.Center
      ) {
        Text(badge, color = Color(0xFF241300), fontSize = 11.sp, fontWeight = FontWeight.Black)
      }
    }
  }
}

@Composable
private fun SettingsScreen(
  settings: com.example.game.GameSettings,
  onBack: () -> Unit,
  onGoHome: () -> Unit,
  onPlayGame: () -> Unit,
  returnToGame: Boolean,
  onToggleSound: () -> Unit,
  onTestBallSound: () -> Unit,
  onTestWaterDropSound: () -> Unit,
  onTestLiquidSound: () -> Unit,
  onToggleVibration: () -> Unit,
  onToggleColorBlind: () -> Unit,
  onPrivacy: () -> Unit,
  onReset: () -> Unit,
  modifier: Modifier = Modifier
) {
  Column(modifier = modifier.padding(horizontal = 16.dp, vertical = 14.dp)) {
    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.SpaceBetween) {
      Row(
        verticalAlignment = Alignment.CenterVertically,
        modifier = Modifier
          .height(48.dp)
          .clip(RoundedCornerShape(16.dp))
          .background(Color(0x38FFFFFF))
          .border(1.5.dp, Color(0x88FFFFFF), RoundedCornerShape(16.dp))
          .clickable(onClick = onBack)
          .padding(horizontal = 12.dp)
          .testTag("settings_back_button")
      ) {
        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back", tint = Color.White, modifier = Modifier.size(22.dp))
        Spacer(Modifier.width(4.dp))
        Text("Back", color = Color.White, fontSize = 14.sp, fontWeight = FontWeight.Black)
      }
      Column(horizontalAlignment = Alignment.CenterHorizontally, modifier = Modifier.weight(1f)) {
        Text("Settings", color = Color.White, fontSize = 20.sp, fontWeight = FontWeight.Black)
        Text("PREFERENCES", color = Color(0xB8E2E8FF), fontSize = 11.sp, fontWeight = FontWeight.ExtraBold)
      }
      GlassIconButton(Icons.Filled.Home, "Home", onGoHome, tag = "settings_home_button")
    }
    Spacer(Modifier.height(14.dp))
    Column(
      verticalArrangement = Arrangement.spacedBy(12.dp),
      modifier = Modifier
        .weight(1f)
        .verticalScroll(rememberScrollState())
    ) {
      SettingToggleRow(Icons.Filled.VolumeUp, "Sound Effects", "Ball drops, liquid pours & chimes", settings.sound, onToggleSound, tag = "settings_sound_row")
      Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
        SecondaryPillButton(
          text = "Ball",
          icon = Icons.Filled.VolumeUp,
          onClick = onTestBallSound,
          modifier = Modifier.weight(1f),
          tag = "settings_test_ball_button"
        )
        SecondaryPillButton(
          text = "Drop",
          icon = Icons.Filled.VolumeUp,
          onClick = onTestWaterDropSound,
          modifier = Modifier.weight(1f),
          tag = "settings_test_drop_button"
        )
        SecondaryPillButton(
          text = "Pour",
          icon = Icons.Filled.VolumeUp,
          onClick = onTestLiquidSound,
          modifier = Modifier.weight(1f),
          tag = "settings_test_liquid_button"
        )
      }
      SettingToggleRow(Icons.Filled.Vibration, "Vibration", "Tactile haptic taps", settings.vibration, onToggleVibration, tag = "settings_vibration_row")
      SettingToggleRow(Icons.Filled.Category, "Color-Blind Mode", "Unique symbol on each color", settings.colorBlind, onToggleColorBlind, tag = "settings_colorblind_row")

      Row(
        modifier = Modifier
          .fillMaxWidth()
          .height(68.dp)
          .clip(RoundedCornerShape(20.dp))
          .background(CardGlass)
          .border(1.dp, CardBorder, RoundedCornerShape(20.dp))
          .clickable(onClick = onPrivacy)
          .padding(horizontal = 16.dp)
          .testTag("settings_privacy_row"),
        verticalAlignment = Alignment.CenterVertically
      ) {
        Icon(Icons.Filled.Shield, contentDescription = "Privacy Policy", tint = Color.White, modifier = Modifier.size(24.dp))
        Spacer(Modifier.width(12.dp))
        Column {
          Text("Privacy Policy", color = Color.White, fontWeight = FontWeight.Bold, fontSize = 16.sp)
          Text("100% offline • No personal data", color = Color(0xB8E2E8FF), fontSize = 12.sp)
        }
      }

      Row(
        modifier = Modifier
          .fillMaxWidth()
          .height(68.dp)
          .clip(RoundedCornerShape(20.dp))
          .background(CardGlass)
          .border(1.dp, Color(0x59FF5C78), RoundedCornerShape(20.dp))
          .clickable(onClick = onReset)
          .padding(horizontal = 16.dp)
          .testTag("settings_reset_row"),
        verticalAlignment = Alignment.CenterVertically
      ) {
        Icon(Icons.Filled.DeleteOutline, contentDescription = "Reset Progress", tint = Color(0xFFFF8599), modifier = Modifier.size(24.dp))
        Spacer(Modifier.width(12.dp))
        Column {
          Text("Reset Progress", color = Color(0xFFFF8599), fontWeight = FontWeight.Bold, fontSize = 16.sp)
          Text("Clear levels, stars & coins", color = Color(0xB8E2E8FF), fontSize = 12.sp)
        }
      }
      Spacer(Modifier.height(6.dp))
    }

    Spacer(Modifier.height(10.dp))
    TactilePillButton(
      text = if (returnToGame) "RESUME GAME" else "BACK TO GAME",
      icon = Icons.Filled.PlayArrow,
      height = 52.dp,
      onClick = onPlayGame,
      modifier = Modifier.fillMaxWidth(),
      tag = "settings_play_game_button"
    )
    Spacer(Modifier.height(8.dp))
    SecondaryPillButton(
      text = "Home Screen",
      icon = Icons.Filled.Home,
      onClick = onGoHome,
      modifier = Modifier.fillMaxWidth(),
      tag = "settings_back_home_button"
    )
    Spacer(Modifier.height(6.dp))
    Text(
      text = "${GameConfig.GAME_NAME} • Version ${GameConfig.APP_VERSION}",
      color = Color(0x99E2E8FF),
      fontSize = 12.sp,
      fontWeight = FontWeight.Bold,
      textAlign = TextAlign.Center,
      modifier = Modifier.fillMaxWidth().padding(vertical = 4.dp)
    )
  }
}

@Composable
private fun SettingToggleRow(
  icon: ImageVector,
  title: String,
  subtitle: String,
  checked: Boolean,
  onToggle: () -> Unit,
  tag: String = ""
) {
  Row(
    modifier = Modifier
      .fillMaxWidth()
      .clip(RoundedCornerShape(20.dp))
      .background(CardGlass)
      .border(1.dp, if (checked) Color(0x662EE59D) else CardBorder, RoundedCornerShape(20.dp))
      .clickable(onClick = onToggle)
      .let { if (tag.isNotEmpty()) it.testTag(tag) else it }
      .padding(horizontal = 16.dp, vertical = 10.dp),
    verticalAlignment = Alignment.CenterVertically,
    horizontalArrangement = Arrangement.SpaceBetween
  ) {
    Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.weight(1f)) {
      Icon(icon, contentDescription = title, tint = if (checked) SuccessGreen else Color.White, modifier = Modifier.size(24.dp))
      Spacer(Modifier.width(12.dp))
      Column {
        Text(title, color = Color.White, fontWeight = FontWeight.Bold, fontSize = 16.sp)
        Text(subtitle, color = Color(0xB8E2E8FF), fontSize = 12.sp)
      }
    }
    GameToggleSwitch(checked = checked, onToggle = onToggle, tag = if (tag.isNotEmpty()) "${tag}_switch" else "")
  }
}
