package com.example.game

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.CubicBezierEasing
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
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CardGiftcard
import androidx.compose.material.icons.filled.Casino
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.MonetizationOn
import androidx.compose.material.icons.filled.PersonAdd
import androidx.compose.material.icons.filled.Share
import androidx.compose.material.icons.filled.Star
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.scale
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.graphics.nativeCanvas
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.launch
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.floor
import kotlin.math.sin
import kotlin.random.Random

/**
 * Vibrant 8-slice Spin Wheel modal:
 *  - 1 free daily spin automatically available every calendar day
 *  - Watch a rewarded ad to earn +1 extra spin attempt anytime
 *  - Smooth cubic deceleration physics with perimeter lights & tick audio
 */
@Composable
fun SpinWheelModal(
  freeSpinAvailable: Boolean,
  bonusSpins: Int,
  adsEnabled: Boolean,
  onConsumeAndAward: (SpinReward) -> Unit,
  onWatchAdForSpin: () -> Unit,
  onTickSound: () -> Unit,
  onWinSound: () -> Unit,
  onClose: () -> Unit
) {
  val rewards = GameConfig.SPIN_REWARDS
  val sliceCount = rewards.size
  val sliceDeg = 360f / sliceCount
  val scope = rememberCoroutineScope()
  val rotation = remember { Animatable(0f) }

  var isSpinning by remember { mutableStateOf(false) }
  var wonReward by remember { mutableStateOf<SpinReward?>(null) }
  var lastTickSlice by remember { mutableIntStateOf(-1) }

  val totalSpins = (if (freeSpinAvailable) 1 else 0) + bonusSpins
  val inf = rememberInfiniteTransition(label = "lights")
  val lightPulse by inf.animateFloat(
    initialValue = 0f,
    targetValue = 1f,
    animationSpec = infiniteRepeatable(tween(700, easing = LinearEasing), RepeatMode.Reverse),
    label = "lp"
  )

  fun triggerSpin() {
    if (isSpinning || totalSpins <= 0) return
    isSpinning = true
    wonReward = null
    val pickedIdx = weightedSpinIndex()
    val desiredMod = ((270f - (pickedIdx * sliceDeg + sliceDeg / 2f)) % 360f + 360f) % 360f
    val currentMod = ((rotation.value % 360f) + 360f) % 360f
    val forwardDelta = (desiredMod - currentMod + 360f) % 360f
    val targetAngle = rotation.value + 360f * 5f + forwardDelta

    lastTickSlice = floor(rotation.value / sliceDeg).toInt()

    scope.launch {
      rotation.animateTo(
        targetValue = targetAngle,
        animationSpec = tween(
          durationMillis = 3400,
          easing = CubicBezierEasing(0.14f, 0.82f, 0.22f, 1.0f)
        )
      ) {
        val curSlice = floor(value / sliceDeg).toInt()
        if (curSlice != lastTickSlice) {
          lastTickSlice = curSlice
          onTickSound()
        }
      }
      isSpinning = false
      val prize = rewards[pickedIdx]
      wonReward = prize
      onConsumeAndAward(prize)
      onWinSound()
    }
  }

  ModalScrim {
    Row(
      modifier = Modifier.fillMaxWidth(),
      verticalAlignment = Alignment.CenterVertically,
      horizontalArrangement = Arrangement.SpaceBetween
    ) {
      Row(verticalAlignment = Alignment.CenterVertically) {
        Icon(Icons.Filled.Casino, contentDescription = null, tint = GoldStart, modifier = Modifier.size(24.dp))
        Spacer(Modifier.width(8.dp))
        Text("Lucky Spin", color = Color.White, fontSize = 23.sp, fontWeight = FontWeight.Black)
      }
      IconButton(
        onClick = { if (!isSpinning) onClose() },
        modifier = Modifier.testTag("spin_close_button")
      ) {
        Icon(Icons.Filled.Close, contentDescription = "Close", tint = Color(0xCCFFFFFF))
      }
    }

    // Spins badge
    Box(
      modifier = Modifier
        .padding(top = 2.dp, bottom = 10.dp)
        .clip(RoundedCornerShape(999.dp))
        .background(if (totalSpins > 0) Color(0x2E2EE59D) else Color(0x26FFFFFF))
        .border(1.dp, if (totalSpins > 0) Color(0x882EE59D) else Color(0x38FFFFFF), RoundedCornerShape(999.dp))
        .padding(horizontal = 14.dp, vertical = 5.dp)
    ) {
      val badgeText = when {
        freeSpinAvailable && bonusSpins > 0 -> "1 Free Daily + $bonusSpins Bonus"
        freeSpinAvailable -> "1 Free Daily Spin Ready!"
        bonusSpins > 0 -> "$bonusSpins Bonus Spin${if (bonusSpins > 1) "s" else ""} Ready!"
        else -> "No spins left today — Watch Ad for +1!"
      }
      Text(
        text = badgeText,
        color = if (totalSpins > 0) SuccessGreen else Color(0xFFE2E8FF),
        fontSize = 12.sp,
        fontWeight = FontWeight.ExtraBold
      )
    }

    // Wheel Canvas + Top Pointer
    Box(
      modifier = Modifier
        .size(248.dp)
        .padding(4.dp),
      contentAlignment = Alignment.Center
    ) {
      val textPaint = remember {
        android.graphics.Paint(android.graphics.Paint.ANTI_ALIAS_FLAG).apply {
          color = android.graphics.Color.WHITE
          textAlign = android.graphics.Paint.Align.CENTER
          typeface = android.graphics.Typeface.create(android.graphics.Typeface.DEFAULT, android.graphics.Typeface.BOLD)
          setShadowLayer(4f, 0f, 2f, android.graphics.Color.argb(180, 0, 0, 0))
        }
      }

      Canvas(modifier = Modifier.fillMaxSize()) {
        val cx = size.width / 2f
        val cy = size.height / 2f
        val outerR = size.minDimension / 2f - 4f
        val wheelR = outerR - 14f

        // Outer metallic gold rim + soft glow
        drawCircle(
          brush = Brush.radialGradient(
            listOf(Color(0x55FFD60A), Color(0x00FFD60A)),
            center = Offset(cx, cy),
            radius = outerR + 8f
          ),
          radius = outerR + 6f,
          center = Offset(cx, cy)
        )
        drawCircle(
          brush = Brush.linearGradient(listOf(Color(0xFFFFF3B0), GoldStart, Color(0xFFB45309), GoldEnd)),
          radius = outerR,
          center = Offset(cx, cy)
        )
        drawCircle(Color(0xFF1A0E2E), radius = wheelR + 4f, center = Offset(cx, cy))

        // Rotating pie slices
        rotate(degrees = rotation.value, pivot = Offset(cx, cy)) {
          rewards.forEachIndexed { idx, reward ->
            val startAng = idx * sliceDeg
            drawArc(
              color = reward.color,
              startAngle = startAng,
              sweepAngle = sliceDeg,
              useCenter = true,
              topLeft = Offset(cx - wheelR, cy - wheelR),
              size = Size(wheelR * 2f, wheelR * 2f)
            )
            // Subtle inner sheen arc
            drawArc(
              color = Color(0x28FFFFFF),
              startAngle = startAng,
              sweepAngle = sliceDeg,
              useCenter = true,
              topLeft = Offset(cx - wheelR, cy - wheelR),
              size = Size(wheelR * 2f, wheelR * 2f),
              style = Stroke(width = 3f)
            )
            // Slice label rotated radially
            val midRad = Math.toRadians((startAng + sliceDeg / 2f).toDouble())
            val labelR = wheelR * 0.64f
            val lx = cx + (cos(midRad) * labelR).toFloat()
            val ly = cy + (sin(midRad) * labelR).toFloat()
            textPaint.textSize = (wheelR * 0.175f).coerceIn(22f, 34f)
            val canvas = drawContext.canvas.nativeCanvas
            canvas.save()
            canvas.rotate(startAng + sliceDeg / 2f + 90f, lx, ly)
            canvas.drawText(reward.shortLabel, lx, ly + textPaint.textSize * 0.34f, textPaint)
            canvas.restore()
          }
          // Divider lines
          for (i in 0 until sliceCount) {
            val a = Math.toRadians((i * sliceDeg).toDouble())
            drawLine(
              color = Color(0xAAFFFFFF),
              start = Offset(cx, cy),
              end = Offset(cx + (cos(a) * wheelR).toFloat(), cy + (sin(a) * wheelR).toFloat()),
              strokeWidth = 2.5f
            )
          }
        }

        // Animated rim bulb pegs
        val pegCount = 16
        for (i in 0 until pegCount) {
          val ang = (i * (360f / pegCount)) * (PI / 180.0)
          val px = cx + (cos(ang) * (outerR - 7f)).toFloat()
          val py = cy + (sin(ang) * (outerR - 7f)).toFloat()
          val bright = if (i % 2 == 0) lightPulse > 0.5f else lightPulse <= 0.5f
          drawCircle(
            color = if (bright) Color(0xFFFFFBEB) else Color(0xFFF59E0B),
            radius = if (bright) 4.4f else 3.2f,
            center = Offset(px, py)
          )
        }

        // Top pointer flapper pointing straight down at 270 deg
        val tipY = cy - wheelR + 14f
        val topY = cy - outerR - 6f
        val ptr = Path().apply {
          moveTo(cx, tipY)
          lineTo(cx - 14f, topY)
          lineTo(cx + 14f, topY)
          close()
        }
        drawPath(ptr, Color(0xFFFF3B5C))
        drawPath(ptr, Color.White, style = Stroke(2.5f))
      }

      // Glossy center hub cap
      Box(
        modifier = Modifier
          .size(54.dp)
          .clip(CircleShape)
          .background(Brush.verticalGradient(listOf(GoldStart, GoldEnd)))
          .border(3.dp, Color.White, CircleShape)
          .clickable(enabled = !isSpinning && totalSpins > 0) { triggerSpin() },
        contentAlignment = Alignment.Center
      ) {
        Text("GO", color = Color(0xFF241300), fontSize = 14.sp, fontWeight = FontWeight.Black)
      }
    }

    // Won reward banner
    wonReward?.let { prize ->
      Spacer(Modifier.height(10.dp))
      Row(
        verticalAlignment = Alignment.CenterVertically,
        modifier = Modifier
          .clip(RoundedCornerShape(999.dp))
          .background(Color(0x33FFC83D))
          .border(1.dp, GoldStart, RoundedCornerShape(999.dp))
          .padding(horizontal = 16.dp, vertical = 7.dp)
      ) {
        Icon(
          if (prize.undos > 0) Icons.Filled.CardGiftcard else Icons.Filled.MonetizationOn,
          contentDescription = null,
          tint = GoldStart,
          modifier = Modifier.size(20.dp)
        )
        Spacer(Modifier.width(6.dp))
        Text(
          text = "You won ${prize.label}!",
          color = Color(0xFFFFF3B0),
          fontWeight = FontWeight.Black,
          fontSize = 14.sp
        )
      }
    }

    Spacer(Modifier.height(14.dp))

    if (totalSpins > 0) {
      TactilePillButton(
        text = if (isSpinning) "Spinning..." else "SPIN NOW",
        icon = Icons.Filled.Casino,
        enabled = !isSpinning,
        onClick = { triggerSpin() },
        modifier = Modifier.fillMaxWidth(),
        tag = "spin_now_button"
      )
      if (adsEnabled && !isSpinning) {
        Spacer(Modifier.height(8.dp))
        SecondaryPillButton(
          text = "Watch Ad: +1 Extra Spin",
          onClick = onWatchAdForSpin,
          modifier = Modifier.fillMaxWidth(),
          tag = "spin_ad_bonus_button"
        )
      }
    } else if (adsEnabled) {
      AdPillButton(
        text = "Watch Ad for +1 Spin",
        onClick = { if (!isSpinning) onWatchAdForSpin() },
        modifier = Modifier.fillMaxWidth(),
        tag = "spin_ad_button"
      )
    } else {
      Text(
        "Come back tomorrow for your free daily spin!",
        color = Color(0xB8E2E8FF),
        fontSize = 13.sp,
        textAlign = TextAlign.Center
      )
    }
  }
}

private fun weightedSpinIndex(): Int {
  // Balanced weights totaling 100
  val weights = intArrayOf(22, 20, 14, 7, 16, 10, 8, 3)
  val r = Random.nextInt(100)
  var acc = 0
  for (i in weights.indices) {
    acc += weights[i]
    if (r < acc) return i
  }
  return 0
}

/**
 * Native offline-ready Invite Friends modal using Android Share Sheet + ClipboardManager
 * with daily referral coin rewards tracked locally in GameStorage.
 */
@Composable
fun InviteFriendsModal(
  inviteCode: String,
  inviteClaims: Int,
  canClaimToday: Boolean,
  onShareSuccess: () -> Unit,
  onCopied: () -> Unit,
  onClose: () -> Unit
) {
  val context = LocalContext.current
  val maxClaims = GameConfig.MAX_INVITE_REWARDS
  val bonus = GameConfig.INVITE_BONUS_COINS
  var copied by remember { mutableStateOf(false) }

  ModalScrim {
    Row(
      modifier = Modifier.fillMaxWidth(),
      verticalAlignment = Alignment.CenterVertically,
      horizontalArrangement = Arrangement.SpaceBetween
    ) {
      Row(verticalAlignment = Alignment.CenterVertically) {
        Icon(Icons.Filled.PersonAdd, contentDescription = null, tint = SuccessGreen, modifier = Modifier.size(24.dp))
        Spacer(Modifier.width(8.dp))
        Text("Invite Friends", color = Color.White, fontSize = 23.sp, fontWeight = FontWeight.Black)
      }
      IconButton(
        onClick = onClose,
        modifier = Modifier.testTag("invite_close_button")
      ) {
        Icon(Icons.Filled.Close, contentDescription = "Close", tint = Color(0xCCFFFFFF))
      }
    }

    Text(
      text = "Share your code with friends & earn +$bonus coins for each daily invite reward (up to $maxClaims times).",
      color = Color(0xCBE2E8FF),
      fontSize = 13.5.sp,
      textAlign = TextAlign.Center,
      modifier = Modifier.padding(top = 4.dp, bottom = 14.dp)
    )

    // Invite Code pill with Copy action
    Row(
      modifier = Modifier
        .fillMaxWidth()
        .clip(RoundedCornerShape(18.dp))
        .background(Color(0x55060B22))
        .border(1.5.dp, Color(0x66C084FC), RoundedCornerShape(18.dp))
        .padding(start = 16.dp, end = 6.dp, top = 6.dp, bottom = 6.dp),
      verticalAlignment = Alignment.CenterVertically,
      horizontalArrangement = Arrangement.SpaceBetween
    ) {
      Column {
        Text("YOUR INVITE CODE", color = Color(0x99E2E8FF), fontSize = 10.sp, fontWeight = FontWeight.ExtraBold, letterSpacing = 1.sp)
        Text(inviteCode, color = GoldStart, fontSize = 20.sp, fontWeight = FontWeight.Black, letterSpacing = 1.4.sp)
      }
      IconButton(
        onClick = {
          val cm = context.getSystemService(Context.CLIPBOARD_SERVICE) as? ClipboardManager
          cm?.setPrimaryClip(ClipData.newPlainText("Invite Code", inviteCode))
          copied = true
          onCopied()
        },
        modifier = Modifier
          .size(48.dp)
          .clip(RoundedCornerShape(14.dp))
          .background(Color(0x28FFFFFF))
          .testTag("invite_copy_button")
      ) {
        Icon(
          if (copied) Icons.Filled.Check else Icons.Filled.ContentCopy,
          contentDescription = "Copy Code",
          tint = if (copied) SuccessGreen else Color.White,
          modifier = Modifier.size(20.dp)
        )
      }
    }

    Spacer(Modifier.height(14.dp))

    // Milestone Progress (0..5 invites)
    Column(
      modifier = Modifier
        .fillMaxWidth()
        .clip(RoundedCornerShape(18.dp))
        .background(CardGlass)
        .border(1.dp, CardBorder, RoundedCornerShape(18.dp))
        .padding(12.dp)
    ) {
      Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
      ) {
        Text("Invite Rewards Claimed", color = Color.White, fontSize = 13.sp, fontWeight = FontWeight.Bold)
        Text("$inviteClaims / $maxClaims", color = GoldStart, fontSize = 13.sp, fontWeight = FontWeight.Black)
      }
      Spacer(Modifier.height(8.dp))
      Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
        for (i in 1..maxClaims) {
          val done = i <= inviteClaims
          Box(
            modifier = Modifier
              .weight(1f)
              .height(34.dp)
              .clip(RoundedCornerShape(10.dp))
              .background(if (done) Color(0x402EE59D) else Color(0x18FFFFFF))
              .border(1.dp, if (done) SuccessGreen else Color(0x26FFFFFF), RoundedCornerShape(10.dp)),
            contentAlignment = Alignment.Center
          ) {
            if (done) {
              Icon(Icons.Filled.Star, contentDescription = null, tint = GoldStart, modifier = Modifier.size(16.dp))
            } else {
              Text("+$bonus", color = Color(0x99E2E8FF), fontSize = 10.sp, fontWeight = FontWeight.ExtraBold)
            }
          }
        }
      }
    }

    Spacer(Modifier.height(16.dp))

    // Native Android Share button
    TactilePillButton(
      text = if (canClaimToday) "Share & Claim +$bonus" else "Share with Friends",
      icon = Icons.Filled.Share,
      onClick = {
        val shareText = "Play ${GameConfig.GAME_NAME} with me! Use my code $inviteCode and enjoy Ball Sort, Water Sort & Crystal Art Bottle puzzles!"
        val intent = Intent(Intent.ACTION_SEND).apply {
          type = "text/plain"
          putExtra(Intent.EXTRA_SUBJECT, GameConfig.GAME_NAME)
          putExtra(Intent.EXTRA_TEXT, shareText)
        }
        runCatching {
          context.startActivity(Intent.createChooser(intent, "Invite Friends"))
        }
        onShareSuccess()
      },
      modifier = Modifier.fillMaxWidth(),
      tag = "invite_share_button"
    )

    Spacer(Modifier.height(8.dp))
    val note = when {
      inviteClaims >= maxClaims -> "All $maxClaims invite bonuses claimed — you can still share anytime!"
      canClaimToday -> "1 daily invite bonus ready!"
      else -> "Today's invite bonus claimed! Come back tomorrow for +$bonus coins."
    }
    Text(note, color = if (canClaimToday) SuccessGreen else Color(0x99E2E8FF), fontSize = 12.sp, fontWeight = FontWeight.Bold, textAlign = TextAlign.Center)
  }
}
