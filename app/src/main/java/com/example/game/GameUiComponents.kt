package com.example.game

import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.LiveTv
import androidx.compose.material.icons.filled.MonetizationOn
import androidx.compose.material.icons.filled.Star
import androidx.compose.material3.Icon
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.scale
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.delay
import kotlin.random.Random

val NavyTop = Color(0xFF0E1330)
val NavyBottom = Color(0xFF1B2250)
val CardGlass = Color(0x14FFFFFF)
val CardBorder = Color(0x21FFFFFF)
val AccentPurple = Color(0xFF7C5CFF)
val SuccessGreen = Color(0xFF2EE59D)
val GoldStart = Color(0xFFFFC83D)
val GoldEnd = Color(0xFFFF8A00)
val GoldEdge = Color(0xFFC25E00)
val SecBg = Color(0xFF2C3570)
val SecEdge = Color(0xFF1A204A)

@Composable
fun TactilePillButton(
  text: String,
  onClick: () -> Unit,
  modifier: Modifier = Modifier,
  icon: ImageVector? = null,
  height: Dp = 56.dp,
  gradient: List<Color> = listOf(GoldStart, GoldEnd),
  edgeColor: Color = GoldEdge,
  textColor: Color = Color(0xFF241300),
  enabled: Boolean = true,
  tag: String = ""
) {
  val interaction = remember { MutableInteractionSource() }
  val pressed by interaction.collectIsPressedAsState()
  val offsetY by animateDpAsState(if (pressed && enabled) 4.dp else 0.dp, label = "btnOff")

  Box(
    modifier = modifier
      .height(height + 6.dp)
      .let { if (tag.isNotEmpty()) it.testTag(tag) else it }
      .clickable(
        interactionSource = interaction,
        indication = null,
        enabled = enabled,
        onClick = onClick
      )
  ) {
    // Solid bottom lip
    Box(
      modifier = Modifier
        .align(Alignment.BottomCenter)
        .fillMaxWidth()
        .height(height)
        .clip(RoundedCornerShape(999.dp))
        .background(if (enabled) edgeColor else Color(0xFF2A3154))
    )
    // Top glossy pill surface
    Box(
      modifier = Modifier
        .offset(y = offsetY)
        .fillMaxWidth()
        .height(height)
        .clip(RoundedCornerShape(999.dp))
        .background(
          if (enabled) Brush.verticalGradient(gradient)
          else Brush.verticalGradient(listOf(Color(0xFF47507A), Color(0xFF394168)))
        ),
      contentAlignment = Alignment.Center
    ) {
      Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.Center,
        modifier = Modifier.padding(horizontal = 20.dp)
      ) {
        if (icon != null) {
          Icon(icon, contentDescription = null, tint = if (enabled) textColor else Color(0x88FFFFFF), modifier = Modifier.size(20.dp))
          Spacer(Modifier.width(8.dp))
        }
        Text(
          text = text,
          color = if (enabled) textColor else Color(0x88FFFFFF),
          fontSize = if (height >= 58.dp) 21.sp else 16.sp,
          fontWeight = FontWeight.Black,
          letterSpacing = 0.5.sp
        )
      }
    }
  }
}

@Composable
fun AdPillButton(
  text: String,
  onClick: () -> Unit,
  modifier: Modifier = Modifier,
  enabled: Boolean = true,
  tag: String = ""
) {
  TactilePillButton(
    text = text,
    onClick = onClick,
    modifier = modifier,
    icon = Icons.Filled.LiveTv,
    height = 50.dp,
    gradient = listOf(Color(0xFF34D399), Color(0xFF059669)),
    edgeColor = Color(0xFF046C4E),
    textColor = Color(0xFF052E16),
    enabled = enabled,
    tag = tag
  )
}

@Composable
fun SecondaryPillButton(
  text: String,
  onClick: () -> Unit,
  modifier: Modifier = Modifier,
  icon: ImageVector? = null,
  enabled: Boolean = true,
  tag: String = ""
) {
  TactilePillButton(
    text = text,
    onClick = onClick,
    modifier = modifier,
    icon = icon,
    height = 48.dp,
    gradient = listOf(Color(0xFF364187), SecBg),
    edgeColor = SecEdge,
    textColor = Color.White,
    enabled = enabled,
    tag = tag
  )
}

@Composable
fun GlassIconButton(
  icon: ImageVector,
  contentDescription: String,
  onClick: () -> Unit,
  modifier: Modifier = Modifier,
  lightTheme: Boolean = false,
  accent: Boolean = false,
  badgeDot: Boolean = false,
  tag: String = ""
) {
  Box(
    modifier = modifier
      .size(48.dp)
      .let { if (tag.isNotEmpty()) it.testTag(tag) else it }
      .clip(RoundedCornerShape(16.dp))
      .background(
        when {
          accent -> Brush.linearGradient(listOf(Color(0xFFFF5F8A), Color(0xFFFF8A00)))
          lightTheme -> Brush.linearGradient(listOf(Color(0xE6FFFFFF), Color(0xD6FFFFFF)))
          else -> Brush.linearGradient(listOf(CardGlass, CardGlass))
        }
      )
      .border(1.dp, if (lightTheme) Color(0x2828193C) else CardBorder, RoundedCornerShape(16.dp))
      .clickable(onClick = onClick),
    contentAlignment = Alignment.Center
  ) {
    Icon(
      imageVector = icon,
      contentDescription = contentDescription,
      tint = if (lightTheme && !accent) Color(0xFF1F1B38) else Color.White,
      modifier = Modifier.size(24.dp)
    )
    if (badgeDot) {
      Box(
        modifier = Modifier
          .align(Alignment.TopEnd)
          .padding(6.dp)
          .size(11.dp)
          .clip(CircleShape)
          .background(SuccessGreen)
          .border(2.dp, NavyTop, CircleShape)
      )
    }
  }
}

@Composable
fun CoinPill(coins: Int, lightTheme: Boolean = false) {
  Row(
    modifier = Modifier
      .height(48.dp)
      .clip(RoundedCornerShape(999.dp))
      .background(if (lightTheme) Color(0xE6FFFFFF) else Color(0x8F0C1028))
      .border(1.dp, if (lightTheme) Color(0x5CC25E00) else Color(0x61FFC83D), RoundedCornerShape(999.dp))
      .padding(start = 10.dp, end = 14.dp),
    verticalAlignment = Alignment.CenterVertically
  ) {
    Icon(
      imageVector = Icons.Filled.MonetizationOn,
      contentDescription = "Coins",
      tint = Color(0xFFFFC83D),
      modifier = Modifier.size(22.dp)
    )
    Spacer(Modifier.width(6.dp))
    Text(
      text = coins.toString(),
      color = if (lightTheme) Color(0xFF8A4300) else Color(0xFFFFE285),
      fontWeight = FontWeight.Black,
      fontSize = 16.sp
    )
  }
}

@Composable
fun GameToggleSwitch(checked: Boolean, onToggle: () -> Unit, tag: String = "") {
  val thumbOffset by animateDpAsState(if (checked) 24.dp else 0.dp, spring(stiffness = Spring.StiffnessMediumLow), label = "thumb")
  Box(
    modifier = Modifier
      .size(width = 60.dp, height = 48.dp)
      .let { if (tag.isNotEmpty()) it.testTag(tag) else it }
      .clickable(onClick = onToggle),
    contentAlignment = Alignment.CenterEnd
  ) {
    Box(
      modifier = Modifier
        .size(width = 56.dp, height = 32.dp)
        .clip(RoundedCornerShape(999.dp))
        .background(if (checked) SuccessGreen else Color(0x30FFFFFF))
        .padding(4.dp)
    ) {
      Box(
        modifier = Modifier
          .offset(x = thumbOffset)
          .size(24.dp)
          .clip(CircleShape)
          .background(Color.White)
      )
    }
  }
}

@Composable
fun ModalScrim(content: @Composable () -> Unit) {
  Box(
    modifier = Modifier
      .fillMaxSize()
      .background(Color(0xB8050816))
      .padding(24.dp),
    contentAlignment = Alignment.Center
  ) {
    Surface(
      shape = RoundedCornerShape(26.dp),
      color = Color(0xFF1A214B),
      modifier = Modifier
        .fillMaxWidth()
        .widthIn(max = 360.dp)
        .border(1.dp, Color(0x2BFFFFFF), RoundedCornerShape(26.dp))
    ) {
      Column(
        modifier = Modifier.padding(22.dp),
        horizontalAlignment = Alignment.CenterHorizontally
      ) {
        content()
      }
    }
  }
}

private class ConfettiPiece(var x: Float, var y: Float, val vx: Float, var vy: Float, val size: Float, var rot: Float, val vRot: Float, val color: Color)

@Composable
fun WinConfettiOverlay(
  stars: Int,
  baseCoins: Int,
  adsEnabled: Boolean,
  coinsDoubled: Boolean,
  onPlayStar: (Int) -> Unit,
  onNext: () -> Unit,
  onDoubleCoins: () -> Unit,
  onReplay: () -> Unit
) {
  var revealedStars by remember { mutableIntStateOf(0) }
  var shownCoins by remember { mutableIntStateOf(0) }
  var tick by remember { mutableFloatStateOf(0f) }
  val pieces = remember {
    List(75) { i ->
      ConfettiPiece(
        x = Random.nextFloat(),
        y = -Random.nextFloat() * 0.5f,
        vx = (Random.nextFloat() - 0.5f) * 0.25f,
        vy = 0.28f + Random.nextFloat() * 0.35f,
        size = 10f + Random.nextFloat() * 12f,
        rot = Random.nextFloat() * 360f,
        vRot = (Random.nextFloat() - 0.5f) * 240f,
        color = GameConfig.ITEM_COLORS[i % GameConfig.ITEM_COLORS.size].color
      )
    }
  }

  LaunchedEffect(stars) {
    for (s in 1..stars) {
      delay(220L)
      revealedStars = s
      onPlayStar(s - 1)
    }
  }
  LaunchedEffect(baseCoins, coinsDoubled) {
    val mult = GameConfig.WIN_AD_MULTIPLIER.coerceAtLeast(2)
    val target = if (coinsDoubled) baseCoins * mult else baseCoins
    while (shownCoins < target) {
      shownCoins = (shownCoins + maxOf(1, target / 18)).coerceAtMost(target)
      delay(30L)
    }
  }
  LaunchedEffect(Unit) {
    var lastNs = 0L
    while (true) {
      withFrameNanos { ns ->
        if (lastNs == 0L) lastNs = ns
        val dt = ((ns - lastNs) / 1_000_000_000f).coerceIn(0f, 0.05f)
        lastNs = ns
        pieces.forEach { p ->
          p.x += p.vx * dt
          p.y += p.vy * dt
          p.vy += 0.16f * dt
          p.rot += p.vRot * dt
          if (p.y > 1.15f) {
            p.y = -0.1f
            p.x = Random.nextFloat()
          }
        }
        tick += dt
      }
    }
  }

  Box(Modifier.fillMaxSize()) {
    ModalScrim {
      Text(
        text = "LEVEL COMPLETE!",
        color = GoldStart,
        fontSize = 27.sp,
        fontWeight = FontWeight.Black,
        textAlign = TextAlign.Center
      )
      Spacer(Modifier.height(14.dp))
      Row(
        horizontalArrangement = Arrangement.spacedBy(10.dp),
        verticalAlignment = Alignment.Bottom
      ) {
        for (s in 1..3) {
          val earned = s <= revealedStars
          val sc by animateFloatAsState(if (earned) 1f else 0.65f, spring(dampingRatio = Spring.DampingRatioMediumBouncy), label = "star$s")
          Icon(
            imageVector = Icons.Filled.Star,
            contentDescription = null,
            tint = if (earned) Color(0xFFFFD60A) else Color(0x28FFFFFF),
            modifier = Modifier
              .size(if (s == 2) 64.dp else 50.dp)
              .scale(sc)
          )
        }
      }
      Spacer(Modifier.height(14.dp))
      Row(
        verticalAlignment = Alignment.CenterVertically,
        modifier = Modifier
          .clip(RoundedCornerShape(999.dp))
          .background(Color(0x24FFC83D))
          .border(1.dp, Color(0x6BFFCC3D), RoundedCornerShape(999.dp))
          .padding(horizontal = 22.dp, vertical = 10.dp)
      ) {
        Icon(Icons.Filled.MonetizationOn, contentDescription = null, tint = Color(0xFFFFC83D), modifier = Modifier.size(26.dp))
        Spacer(Modifier.width(8.dp))
        Text("+$shownCoins", color = Color(0xFFFFE285), fontSize = 24.sp, fontWeight = FontWeight.Black)
      }
      Spacer(Modifier.height(20.dp))
      TactilePillButton("NEXT LEVEL", onClick = onNext, modifier = Modifier.fillMaxWidth(), tag = "win_next_button")
      if (adsEnabled && !coinsDoubled) {
        Spacer(Modifier.height(10.dp))
        val mult = GameConfig.WIN_AD_MULTIPLIER.coerceAtLeast(2)
        AdPillButton("x$mult Coins (+${baseCoins * (mult - 1)})", onClick = onDoubleCoins, modifier = Modifier.fillMaxWidth(), tag = "win_x2_ad_button")
      }
      Spacer(Modifier.height(10.dp))
      SecondaryPillButton("Replay", onClick = onReplay, modifier = Modifier.fillMaxWidth(), tag = "win_replay_button")
    }

    // Confetti floating across screen
    Canvas(Modifier.fillMaxSize()) {
      @Suppress("UNUSED_VARIABLE")
      val t = tick
      pieces.forEach { p ->
        val px = p.x * size.width
        val py = p.y * size.height
        rotate(p.rot, Offset(px, py)) {
          drawRect(p.color, Offset(px - p.size / 2f, py - p.size * 0.3f), Size(p.size, p.size * 0.6f))
        }
      }
    }
  }
}

@Composable
fun AdOverlayDialog(
  isRewarded: Boolean,
  onFinish: (Boolean) -> Unit
) {
  var secondsLeft by remember(isRewarded) { mutableIntStateOf(if (isRewarded) 3 else 2) }
  LaunchedEffect(isRewarded) {
    while (secondsLeft > 0) {
      delay(1000L)
      secondsLeft--
    }
  }
  val ready = secondsLeft <= 0

  Box(
    modifier = Modifier
      .fillMaxSize()
      .background(Color(0xF5090D1C))
      .padding(24.dp),
    contentAlignment = Alignment.Center
  ) {
    Surface(
      shape = RoundedCornerShape(24.dp),
      color = Color(0xFF1F2937),
      modifier = Modifier
        .fillMaxWidth()
        .widthIn(max = 340.dp)
        .border(1.dp, Color(0x28FFFFFF), RoundedCornerShape(24.dp))
    ) {
      Column(
        modifier = Modifier.padding(24.dp),
        horizontalAlignment = Alignment.CenterHorizontally
      ) {
        Box(
          modifier = Modifier
            .clip(RoundedCornerShape(999.dp))
            .background(if (isRewarded) Color(0xFF065F46) else Color(0xFF374151))
            .padding(horizontal = 12.dp, vertical = 4.dp)
        ) {
          Text(
            text = if (isRewarded) "REWARDED TEST AD" else "TEST AD",
            color = if (isRewarded) Color(0xFF6EE7B7) else Color(0xFFD1D5DB),
            fontSize = 11.sp,
            fontWeight = FontWeight.Black
          )
        }
        Spacer(Modifier.height(14.dp))
        Text(
          text = if (isRewarded) "Test Rewarded Ad" else "Test Interstitial Ad",
          color = Color.White,
          fontSize = 23.sp,
          fontWeight = FontWeight.Black,
          textAlign = TextAlign.Center
        )
        Spacer(Modifier.height(10.dp))
        if (isRewarded) {
          Box(
            modifier = Modifier
              .size(68.dp)
              .clip(CircleShape)
              .background(if (ready) Color(0xFF065F46) else Color(0xFF111827))
              .border(4.dp, Color(0xFF34D399), CircleShape),
            contentAlignment = Alignment.Center
          ) {
            Text(
              text = if (ready) "OK" else "$secondsLeft",
              color = if (ready) Color.White else Color(0xFF34D399),
              fontSize = if (ready) 20.sp else 28.sp,
              fontWeight = FontWeight.Black
            )
          }
          Spacer(Modifier.height(10.dp))
        }
        Text(
          text = if (isRewarded) "Finish watching to earn your reward." else "Preview placeholder for AdMob interstitial.",
          color = Color(0xFF9CA3AF),
          fontSize = 14.sp,
          textAlign = TextAlign.Center
        )
        Spacer(Modifier.height(20.dp))
        if (isRewarded && ready) {
          TactilePillButton("Claim Reward", onClick = { onFinish(true) }, modifier = Modifier.fillMaxWidth())
        } else {
          SecondaryPillButton(
            text = when {
              isRewarded -> "Close Early (No Reward)"
              ready -> "Close Ad"
              else -> "Close in ${secondsLeft}s"
            },
            onClick = { onFinish(false) },
            enabled = isRewarded || ready,
            modifier = Modifier.fillMaxWidth()
          )
        }
      }
    }
  }
}
