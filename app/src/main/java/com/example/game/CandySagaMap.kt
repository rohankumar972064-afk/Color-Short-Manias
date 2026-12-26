package com.example.game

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
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.EmojiEvents
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.Palette
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Star
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.scale
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.roundToInt
import kotlin.math.sin

private data class SagaPalette(
  val skyColors: List<Color>,
  val hillColors: List<Color>,
  val roadCompleted: List<Color>,
  val roadUpcomingFill: Color,
  val roadUpcomingDash: Color,
  val propPrimary: Color,
  val propSecondary: Color,
  val propAccent: Color,
  val hudScrimTop: Color,
  val hudScrimBot: Color,
  val nodePalette: List<Triple<Color, Color, Color>>
)

private fun sagaPaletteFor(modeId: String): SagaPalette = when (modeId) {
  "water" -> SagaPalette(
    skyColors = listOf(Color(0xFF06B6D4), Color(0xFF2DD4BF), Color(0xFF7DD3FC), Color(0xFFA7F3D0)),
    hillColors = listOf(Color(0xFF0891B2), Color(0xFF14B8A6), Color(0xFF34D399)),
    roadCompleted = listOf(Color(0xFFFFE066), Color(0xFFFF8A00), Color(0xFFFF4D8D)),
    roadUpcomingFill = Color(0xFFE0F2FE),
    roadUpcomingDash = Color(0xFF0284C7),
    propPrimary = Color(0xFFFF6B9D),
    propSecondary = Color(0xFFFFD166),
    propAccent = Color(0xFF7DF9FF),
    hudScrimTop = Color(0xB8064E63),
    hudScrimBot = Color(0x99064E63),
    nodePalette = rainbowCandyNodes()
  )
  "mystery" -> SagaPalette(
    skyColors = listOf(Color(0xFF7C3AED), Color(0xFFC084FC), Color(0xFFF472B6), Color(0xFFFDE68A)),
    hillColors = listOf(Color(0xFF6D28D9), Color(0xFFA21CAF), Color(0xFFEC4899)),
    roadCompleted = listOf(Color(0xFFFFF066), Color(0xFFFF9F1C), Color(0xFFFF477E)),
    roadUpcomingFill = Color(0xFFF3E8FF),
    roadUpcomingDash = Color(0xFF9333EA),
    propPrimary = Color(0xFFFFD60A),
    propSecondary = Color(0xFF67E8F9),
    propAccent = Color(0xFFF9A8D4),
    hudScrimTop = Color(0xC03B0764),
    hudScrimBot = Color(0x993B0764),
    nodePalette = rainbowCandyNodes()
  )
  "timerush" -> SagaPalette(
    skyColors = listOf(Color(0xFFFF5E7E), Color(0xFFFF8A4C), Color(0xFFFFC857), Color(0xFFFFE69A)),
    hillColors = listOf(Color(0xFFEA580C), Color(0xFFF43F5E), Color(0xFFF59E0B)),
    roadCompleted = listOf(Color(0xFF00F5D4), Color(0xFF00BBF9), Color(0xFF9B5DE5)),
    roadUpcomingFill = Color(0xFFFFF3E0),
    roadUpcomingDash = Color(0xFFEA580C),
    propPrimary = Color(0xFF38BDF8),
    propSecondary = Color(0xFF34D399),
    propAccent = Color(0xFFF472B6),
    hudScrimTop = Color(0xBF7C2D12),
    hudScrimBot = Color(0x997C2D12),
    nodePalette = rainbowCandyNodes()
  )
  "artfill" -> SagaPalette(
    skyColors = listOf(Color(0xFF5B21B6), Color(0xFFDB2777), Color(0xFFF472B6), Color(0xFFFDE047)),
    hillColors = listOf(Color(0xFF4C1D95), Color(0xFF9D174D), Color(0xFF7E22CE)),
    roadCompleted = listOf(Color(0xFFFFF066), Color(0xFFFB7185), Color(0xFFC084FC)),
    roadUpcomingFill = Color(0xFFFCE7F3),
    roadUpcomingDash = Color(0xFFDB2777),
    propPrimary = Color(0xFFFFD60A),
    propSecondary = Color(0xFF5EEAD4),
    propAccent = Color(0xFFE879F9),
    hudScrimTop = Color(0xCC3B0764),
    hudScrimBot = Color(0xAA3B0764),
    nodePalette = rainbowCandyNodes()
  )
  else -> SagaPalette(
    // Sunny Candy Crush Kingdom sky & mint hills!
    skyColors = listOf(Color(0xFF38BDF8), Color(0xFF67E8F9), Color(0xFFFBCFE8), Color(0xFFFEF08A)),
    hillColors = listOf(Color(0xFF4ADE80), Color(0xFF22C55E), Color(0xFF34D399)),
    roadCompleted = listOf(Color(0xFFFF5C8A), Color(0xFFFFBE0B), Color(0xFF00C2A8)),
    roadUpcomingFill = Color(0xFFFFF7ED),
    roadUpcomingDash = Color(0xFFEC4899),
    propPrimary = Color(0xFFFF4D8D),
    propSecondary = Color(0xFFFFD60A),
    propAccent = Color(0xFF8B5CF6),
    hudScrimTop = Color(0xB80C4A6E),
    hudScrimBot = Color(0x990C4A6E),
    nodePalette = rainbowCandyNodes()
  )
}

private fun rainbowCandyNodes(): List<Triple<Color, Color, Color>> = listOf(
  Triple(Color(0xFFFF9EC4), Color(0xFFFF3B82), Color(0xFFBE1256)), // Strawberry Pink
  Triple(Color(0xFF93F5E4), Color(0xFF14B8A6), Color(0xFF0F766E)), // Mint Aqua
  Triple(Color(0xFFFFDF80), Color(0xFFFF9900), Color(0xFFC25900)), // Mango Gold
  Triple(Color(0xFFB3DAFF), Color(0xFF3B82F6), Color(0xFF1D4ED8)), // Blueberry Pop
  Triple(Color(0xFFE0B3FF), Color(0xFFA855F7), Color(0xFF6B21A8)), // Grape Jelly
  Triple(Color(0xFFB2F58A), Color(0xFF4ADE80), Color(0xFF15803D))  // Lime Fizz
)

/**
 * Returns the horizontal fraction (0.22..0.78) along the winding Candy Crush-style S-curve.
 */
private fun sagaXFrac(levelIndex: Int): Float {
  return 0.50f + 0.28f * sin(levelIndex * 0.85f + 0.25f)
}

/**
 * Ultra-colorful Candy Crush Saga-style ascending winding level map.
 * Each mode renders its own vibrant sunny/tropical/enchanted/carnival/royal candy world
 * with scrolling hills, lollipops, floating balloons, rainbow roads, and glossy 3D nodes.
 */
@Composable
fun CandySagaMapScreen(
  mode: ModeSpec,
  save: SaveData,
  limit: Int,
  onBack: () -> Unit,
  onOpenSkins: () -> Unit,
  onLoadMore: () -> Unit,
  onPickLevel: (Int, Boolean) -> Unit,
  modifier: Modifier = Modifier
) {
  val palette = sagaPaletteFor(mode.id)
  val curLv = (save.currentLevel[mode.id] ?: 1).coerceAtLeast(1)
  val totalStars = save.stars[mode.id]?.values?.sum() ?: 0
  val shown = limit.coerceIn(curLv.coerceAtLeast(20), GameConfig.MAX_LEVEL)
  val listState = rememberLazyListState()
  val density = LocalDensity.current

  val inf = rememberInfiniteTransition(label = "sagaColorPulse")
  val pulse by inf.animateFloat(
    initialValue = 0f,
    targetValue = 1f,
    animationSpec = infiniteRepeatable(tween(950, easing = LinearEasing), RepeatMode.Reverse),
    label = "p"
  )
  val floatPhase by inf.animateFloat(
    initialValue = 0f,
    targetValue = 1f,
    animationSpec = infiniteRepeatable(tween(2600, easing = LinearEasing), RepeatMode.Reverse),
    label = "fp"
  )

  // Auto-scroll right to the player's current unlocked level
  LaunchedEffect(mode.id, curLv) {
    val targetIdx = (curLv - 1).coerceIn(0, shown - 1)
    listState.scrollToItem(index = (targetIdx - 1).coerceAtLeast(0))
  }

  Box(
    modifier = modifier
      .fillMaxSize()
      .background(Brush.verticalGradient(palette.skyColors))
  ) {
    // Rich sunlit atmosphere, rolling pastel hills, clouds & twinkling confetti
    Canvas(modifier = Modifier.fillMaxSize()) {
      val w = size.width
      val h = size.height

      // Glowing soft sunbeam halo near top-right
      drawCircle(
        brush = Brush.radialGradient(
          listOf(Color(0x88FFFBEB), Color(0x28FFF3B0), Color.Transparent),
          center = Offset(w * 0.80f, h * 0.14f),
          radius = w * 0.56f
        ),
        radius = w * 0.56f,
        center = Offset(w * 0.80f, h * 0.14f)
      )

      // Distant soft clouds
      drawFluffyCloud(w * 0.16f + floatPhase * 12f, h * 0.16f, w * 0.12f, Color(0xAAFFFFFF))
      drawFluffyCloud(w * 0.82f - floatPhase * 10f, h * 0.34f, w * 0.10f, Color(0x99FFFFFF))
      drawFluffyCloud(w * 0.14f + floatPhase * 8f, h * 0.62f, w * 0.11f, Color(0x88FFFFFF))

      // Rolling pastel candy meadow hills anchored at bottom
      val hill1 = Path().apply {
        moveTo(0f, h * 0.72f)
        quadraticTo(w * 0.32f, h * 0.58f, w * 0.68f, h * 0.70f)
        quadraticTo(w * 0.88f, h * 0.76f, w, h * 0.65f)
        lineTo(w, h)
        lineTo(0f, h)
        close()
      }
      drawPath(hill1, palette.hillColors[0].copy(alpha = 0.28f))

      val hill2 = Path().apply {
        moveTo(0f, h * 0.80f)
        quadraticTo(w * 0.25f, h * 0.88f, w * 0.58f, h * 0.76f)
        quadraticTo(w * 0.82f, h * 0.68f, w, h * 0.80f)
        lineTo(w, h)
        lineTo(0f, h)
        close()
      }
      drawPath(hill2, palette.hillColors[1].copy(alpha = 0.34f))

      // Soft twinkling rainbow sprinkles/sparkles across the sky
      val sparkleColors = listOf(Color.White, Color(0xFFFFF066), palette.propPrimary, palette.propAccent)
      for (i in 0 until 26) {
        val sx = ((i * 197 + 31) % 100) / 100f * w
        val sy = ((i * 131 + 17) % 100) / 100f * h
        val r = 2.6f + (i % 4) * 1.4f
        val a = 0.35f + 0.45f * sin(pulse * PI + i * 0.9f).toFloat().coerceAtLeast(0f)
        drawCircle(sparkleColors[i % sparkleColors.size].copy(alpha = a), r, Offset(sx, sy))
      }
    }

    // Main winding S-curve level list (bottom = Level 1, ascending upward)
    BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
      val rowHeightDp = 112.dp
      val rowHeightPx = with(density) { rowHeightDp.toPx() }
      val widthPx = with(density) { maxWidth.toPx() }

      LazyColumn(
        state = listState,
        reverseLayout = true,
        contentPadding = PaddingValues(top = 122.dp, bottom = 104.dp),
        modifier = Modifier.fillMaxSize()
      ) {
        items(count = shown, key = { it }) { idx ->
          val lv = idx + 1
          val stars = save.stars[mode.id]?.get(lv) ?: 0
          val isCurrent = lv == curLv
          val unlocked = lv <= curLv
          val isMilestone = lv % 5 == 0
          val xCurr = sagaXFrac(idx)
          val xPrev = if (idx > 0) sagaXFrac(idx - 1) else xCurr
          val xNext = if (idx < shown - 1) sagaXFrac(idx + 1) else xCurr

          val nodeSizeDp = if (isCurrent) 72.dp else if (isMilestone) 66.dp else 58.dp
          val nodeSizePx = with(density) { nodeSizeDp.toPx() }
          val candyTri = palette.nodePalette[(lv - 1) % palette.nodePalette.size]

          Box(
            modifier = Modifier
              .fillMaxWidth()
              .height(rowHeightDp)
          ) {
            // 1. Continuous rainbow winding road + playful Candy Crush props
            Canvas(modifier = Modifier.fillMaxSize()) {
              val w = size.width
              val h = size.height
              val cx = xCurr * w
              val cy = h * 0.5f
              val botX = ((xPrev + xCurr) * 0.5f) * w
              val topX = ((xCurr + xNext) * 0.5f) * w

              // Colorful organic landscape patches & Candy World props on the open bend side!
              val sideSign = if (xCurr > 0.5f) -1f else 1f
              val propX = (cx + sideSign * w * 0.34f).coerceIn(38f, w - 38f)
              val bobY = sin(floatPhase * PI + idx * 0.8f).toFloat() * 6f

              // Pastel island mound beneath the prop
              drawOval(
                color = palette.hillColors[idx % palette.hillColors.size].copy(alpha = 0.42f),
                topLeft = Offset(propX - 42f, cy + 12f),
                size = Size(84f, 34f)
              )
              drawOval(
                color = Color(0x55FFFFFF),
                topLeft = Offset(propX - 28f, cy + 14f),
                size = Size(56f, 12f)
              )

              when (idx % 5) {
                0 -> drawCandyLollipop(propX, cy - 6f + bobY * 0.25f, palette.propPrimary, Color.White)
                1 -> drawHotAirBalloon(propX, cy - 18f + bobY, palette.propPrimary, palette.propSecondary)
                2 -> drawCandyGemOrFlower(propX, cy - 2f + bobY * 0.4f, palette.propAccent, palette.propSecondary, mode.id)
                3 -> drawCandyLollipop(propX, cy - 4f + bobY * 0.25f, palette.propSecondary, palette.propPrimary)
                else -> drawFloatingBubblesCluster(propX, cy - 6f + bobY * 0.5f, palette.propAccent, palette.propPrimary)
              }

              // Small scattered sugar sprinkles on opposite edge
              val sprinkleX = (cx - sideSign * w * 0.22f).coerceIn(18f, w - 18f)
              drawCircle(palette.propPrimary.copy(alpha = 0.65f), 5f, Offset(sprinkleX, cy - 20f))
              drawCircle(palette.propSecondary.copy(alpha = 0.72f), 4f, Offset(sprinkleX + sideSign * 14f, cy + 18f))

              // Lower half of winding candy road
              if (idx > 0) {
                val lowerPath = Path().apply {
                  moveTo(botX, h + 1f)
                  quadraticTo((botX + cx) * 0.5f + (cx - botX) * 0.14f, h * 0.75f, cx, cy)
                }
                val completedSeg = idx < curLv
                drawPath(lowerPath, Color(0x40000000), style = Stroke(34f, cap = StrokeCap.Round))
                // Thick crisp sugar-icing white border
                drawPath(lowerPath, Color(0xF0FFFFFF), style = Stroke(27f, cap = StrokeCap.Round))
                if (completedSeg) {
                  drawPath(
                    lowerPath,
                    Brush.verticalGradient(palette.roadCompleted, startY = h, endY = cy),
                    style = Stroke(17f, cap = StrokeCap.Round)
                  )
                  drawPath(
                    lowerPath,
                    Color(0x88FFFFFF),
                    style = Stroke(4f, cap = StrokeCap.Round, pathEffect = PathEffect.dashPathEffect(floatArrayOf(10f, 14f)))
                  )
                } else {
                  drawPath(lowerPath, palette.roadUpcomingFill, style = Stroke(17f, cap = StrokeCap.Round))
                  drawPath(
                    lowerPath,
                    palette.roadUpcomingDash.copy(alpha = 0.70f),
                    style = Stroke(5f, cap = StrokeCap.Round, pathEffect = PathEffect.dashPathEffect(floatArrayOf(11f, 11f)))
                  )
                }
              }

              // Upper half of winding candy road
              if (idx < shown - 1) {
                val upperPath = Path().apply {
                  moveTo(cx, cy)
                  quadraticTo((cx + topX) * 0.5f - (topX - cx) * 0.14f, h * 0.25f, topX, -1f)
                }
                val completedSeg = lv < curLv
                drawPath(upperPath, Color(0x40000000), style = Stroke(34f, cap = StrokeCap.Round))
                drawPath(upperPath, Color(0xF0FFFFFF), style = Stroke(27f, cap = StrokeCap.Round))
                if (completedSeg) {
                  drawPath(
                    upperPath,
                    Brush.verticalGradient(palette.roadCompleted.reversed(), startY = cy, endY = 0f),
                    style = Stroke(17f, cap = StrokeCap.Round)
                  )
                  drawPath(
                    upperPath,
                    Color(0x88FFFFFF),
                    style = Stroke(4f, cap = StrokeCap.Round, pathEffect = PathEffect.dashPathEffect(floatArrayOf(10f, 14f)))
                  )
                } else {
                  drawPath(upperPath, palette.roadUpcomingFill, style = Stroke(17f, cap = StrokeCap.Round))
                  drawPath(
                    upperPath,
                    palette.roadUpcomingDash.copy(alpha = 0.70f),
                    style = Stroke(5f, cap = StrokeCap.Round, pathEffect = PathEffect.dashPathEffect(floatArrayOf(11f, 11f)))
                  )
                }
              }

              // Colorful sunburst rays behind Milestone nodes & Active level
              if (isCurrent || isMilestone) {
                val rayCount = if (isCurrent) 12 else 10
                val innerR = nodeSizePx * 0.42f
                val outerR = nodeSizePx * (if (isCurrent) 0.78f + pulse * 0.14f else 0.68f)
                val rayColor = if (isCurrent) Color(0x99FFF066) else Color(0x55FFFFFF)
                for (r in 0 until rayCount) {
                  val ang = (r * (2.0 * PI / rayCount)) + floatPhase * 0.55
                  drawLine(
                    color = rayColor,
                    start = Offset(cx + (cos(ang) * innerR).toFloat(), cy + (sin(ang) * innerR).toFloat()),
                    end = Offset(cx + (cos(ang) * outerR).toFloat(), cy + (sin(ang) * outerR).toFloat()),
                    strokeWidth = if (isCurrent) 6f else 4f,
                    cap = StrokeCap.Round
                  )
                }
              }

              // Pulsing rainbow halo ring around active level
              if (isCurrent) {
                drawCircle(
                  color = Color(0xFFFF4D8D).copy(alpha = 0.30f + pulse * 0.24f),
                  radius = nodeSizePx * (0.64f + pulse * 0.16f),
                  center = Offset(cx, cy)
                )
                drawCircle(
                  color = Color.White.copy(alpha = 0.85f * (1f - pulse * 0.3f)),
                  radius = nodeSizePx * (0.58f + pulse * 0.14f),
                  center = Offset(cx, cy),
                  style = Stroke(4f)
                )
              }
            }

            // 2. Glossy 3D Rainbow Candy Node
            val offsetX = (xCurr * widthPx - nodeSizePx / 2f).roundToInt()
            val offsetY = (rowHeightPx * 0.5f - nodeSizePx / 2f).roundToInt()

            Box(
              modifier = Modifier
                .offset { IntOffset(offsetX, offsetY) }
                .size(nodeSizeDp)
                .scale(if (isCurrent) 1f + pulse * 0.06f else 1f)
                .shadow(
                  elevation = if (isCurrent) 14.dp else 9.dp,
                  shape = CircleShape,
                  clip = false
                )
                .clip(CircleShape)
                .background(
                  when {
                    isCurrent -> Brush.verticalGradient(listOf(Color(0xFFFFFA9E), Color(0xFFFFC800), Color(0xFFFF6B00)))
                    stars > 0 -> Brush.verticalGradient(listOf(candyTri.first, candyTri.second, candyTri.third))
                    isMilestone && unlocked -> Brush.verticalGradient(listOf(Color(0xFFFFB3D9), Color(0xFFFF3385), Color(0xFF9D174D)))
                    unlocked -> Brush.verticalGradient(listOf(candyTri.first, candyTri.second, candyTri.third))
                    else -> Brush.verticalGradient(listOf(Color(0xFFD8D0F5), Color(0xFFA79BD6), Color(0xFF7166A8)))
                  }
                )
                .border(
                  width = if (isCurrent) 4.dp else 3.dp,
                  color = when {
                    isCurrent -> Color.White
                    stars >= 3 -> Color(0xFFFFF066)
                    unlocked -> Color.White
                    else -> Color(0xCCFFFFFF)
                  },
                  shape = CircleShape
                )
                .clickable { onPickLevel(lv, unlocked) }
                .testTag("saga_node_$lv"),
              contentAlignment = Alignment.Center
            ) {
              // Glossy candy top jelly sheen
              Box(
                modifier = Modifier
                  .align(Alignment.TopCenter)
                  .padding(top = 5.dp)
                  .fillMaxWidth(0.58f)
                  .height(11.dp)
                  .clip(RoundedCornerShape(999.dp))
                  .background(Color(0x80FFFFFF))
              )
              // Bottom inner rim bounce light
              Box(
                modifier = Modifier
                  .align(Alignment.BottomCenter)
                  .padding(bottom = 4.dp)
                  .fillMaxWidth(0.42f)
                  .height(5.dp)
                  .clip(RoundedCornerShape(999.dp))
                  .background(Color(0x38FFFFFF))
              )

              Column(horizontalAlignment = Alignment.CenterHorizontally) {
                if (isMilestone && !isCurrent && unlocked && stars == 0) {
                  Icon(Icons.Filled.EmojiEvents, contentDescription = null, tint = Color(0xFFFFF3B0), modifier = Modifier.size(16.dp))
                }
                Text(
                  text = "$lv",
                  color = if (isCurrent) Color(0xFF421900) else if (unlocked) Color.White else Color(0xEE3B2F63),
                  fontWeight = FontWeight.Black,
                  fontSize = if (isCurrent) 22.sp else if (isMilestone) 18.sp else 18.sp
                )
                if (!unlocked) {
                  Icon(Icons.Filled.Lock, contentDescription = "Locked", tint = Color(0xCC3B2F63), modifier = Modifier.size(12.dp))
                }
              }
            }

            // 3. Vibrant golden stars ribbon tucked cleanly below completed nodes
            if (stars > 0) {
              val starsY = (rowHeightPx * 0.5f + nodeSizePx * 0.39f).roundToInt()
              val starsW = with(density) { 56.dp.toPx() }
              val starsX = (xCurr * widthPx - starsW / 2f).roundToInt()
              Row(
                modifier = Modifier
                  .offset { IntOffset(starsX, starsY) }
                  .shadow(4.dp, RoundedCornerShape(999.dp))
                  .clip(RoundedCornerShape(999.dp))
                  .background(Color(0xF0FFFFFF))
                  .border(1.5.dp, Color(0xFFFFC800), RoundedCornerShape(999.dp))
                  .padding(horizontal = 5.dp, vertical = 2.dp),
                horizontalArrangement = Arrangement.spacedBy(1.dp)
              ) {
                for (s in 1..3) {
                  Icon(
                    Icons.Filled.Star,
                    contentDescription = null,
                    tint = if (s <= stars) Color(0xFFFFB703) else Color(0xFFCBD5E1),
                    modifier = Modifier.size(13.dp)
                  )
                }
              }
            }

            // 4. Bouncy Candy-Red "PLAY" marker pill above active level
            if (isCurrent) {
              val bob = (sin(pulse * PI) * 8f).roundToInt()
              val tagW = with(density) { 68.dp.toPx() }
              val tagX = (xCurr * widthPx - tagW / 2f).roundToInt()
              val tagY = (rowHeightPx * 0.5f - nodeSizePx * 0.5f - with(density) { 30.dp.toPx() }).roundToInt() - bob
              Column(
                modifier = Modifier
                  .offset { IntOffset(tagX, tagY) }
                  .width(68.dp),
                horizontalAlignment = Alignment.CenterHorizontally
              ) {
                Box(
                  modifier = Modifier
                    .fillMaxWidth()
                    .shadow(6.dp, RoundedCornerShape(999.dp))
                    .clip(RoundedCornerShape(999.dp))
                    .background(Brush.horizontalGradient(listOf(Color(0xFFFF3B6B), Color(0xFFFF7043))))
                    .border(2.dp, Color.White, RoundedCornerShape(999.dp))
                    .padding(vertical = 3.dp),
                  contentAlignment = Alignment.Center
                ) {
                  Text("PLAY!", color = Color.White, fontSize = 10.sp, fontWeight = FontWeight.Black, letterSpacing = 0.8.sp)
                }
              }
            }
          }
        }

        // Top of the ascending path: Show More Levels button
        if (shown < GameConfig.MAX_LEVEL) {
          item(key = "load_more") {
            Box(
              modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 24.dp, vertical = 14.dp),
              contentAlignment = Alignment.Center
            ) {
              TactilePillButton(
                text = "Load Next 60 Levels",
                height = 48.dp,
                gradient = listOf(Color(0xFFF472B6), Color(0xFF9333EA)),
                edgeColor = Color(0xFF6B21A8),
                textColor = Color.White,
                onClick = onLoadMore,
                modifier = Modifier.fillMaxWidth(0.75f)
              )
            }
          }
        }
      }
    }

    // Vibrant frosted Top HUD header
    Column(
      modifier = Modifier
        .align(Alignment.TopCenter)
        .fillMaxWidth()
        .background(
          Brush.verticalGradient(
            listOf(palette.hudScrimTop, palette.hudScrimTop.copy(alpha = 0.55f), Color.Transparent)
          )
        )
        .padding(horizontal = 16.dp, vertical = 10.dp)
    ) {
      Row(
        Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween
      ) {
        GlassIconButton(Icons.AutoMirrored.Filled.ArrowBack, "Back", onBack)
        Column(horizontalAlignment = Alignment.CenterHorizontally, modifier = Modifier.weight(1f)) {
          Text(mode.name, color = Color.White, fontSize = 20.sp, fontWeight = FontWeight.Black)
          Row(
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier
              .padding(top = 2.dp)
              .clip(RoundedCornerShape(999.dp))
              .background(Color(0x45000000))
              .padding(horizontal = 10.dp, vertical = 2.dp)
          ) {
            Icon(Icons.Filled.Star, contentDescription = null, tint = Color(0xFFFFD60A), modifier = Modifier.size(13.dp))
            Spacer(Modifier.width(3.dp))
            Text("$totalStars Stars  •  Level $curLv", color = Color.White, fontSize = 11.sp, fontWeight = FontWeight.ExtraBold)
          }
        }
        CoinPill(save.coins)
      }
      Spacer(Modifier.height(6.dp))
      Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End) {
        TactilePillButton(
          text = "Skins",
          icon = Icons.Filled.Palette,
          height = 48.dp,
          gradient = listOf(Color(0xFFFF7EB3), Color(0xFFFF4D8D)),
          edgeColor = Color(0xFFB5175B),
          textColor = Color.White,
          onClick = onOpenSkins,
          modifier = Modifier.width(122.dp),
          tag = "map_skins_button"
        )
      }
    }

    // Floating colorful bottom Play Level pill
    Box(
      modifier = Modifier
        .align(Alignment.BottomCenter)
        .fillMaxWidth()
        .background(
          Brush.verticalGradient(
            listOf(Color.Transparent, palette.hudScrimBot)
          )
        )
        .padding(horizontal = 24.dp, vertical = 12.dp),
      contentAlignment = Alignment.Center
    ) {
      TactilePillButton(
        text = "PLAY LEVEL $curLv",
        icon = Icons.Filled.PlayArrow,
        height = 56.dp,
        gradient = listOf(Color(0xFFFFE45E), Color(0xFFFF9F1C)),
        edgeColor = Color(0xFFC25900),
        textColor = Color(0xFF3A1800),
        onClick = { onPickLevel(curLv, true) },
        modifier = Modifier.fillMaxWidth(0.86f),
        tag = "saga_play_current_button"
      )
    }
  }
}

private fun DrawScope.drawFluffyCloud(cx: Float, cy: Float, r: Float, color: Color) {
  drawCircle(color, r * 0.72f, Offset(cx - r * 0.7f, cy + r * 0.14f))
  drawCircle(color, r * 0.92f, Offset(cx, cy - r * 0.12f))
  drawCircle(color, r * 0.68f, Offset(cx + r * 0.72f, cy + r * 0.16f))
  drawCircle(color, r * 0.56f, Offset(cx - r * 0.2f, cy + r * 0.28f))
  drawCircle(color, r * 0.58f, Offset(cx + r * 0.28f, cy + r * 0.28f))
}

private fun DrawScope.drawCandyLollipop(x: Float, y: Float, colorA: Color, colorB: Color) {
  // Stick
  drawLine(
    color = Color(0xFFFFF8E1),
    start = Offset(x, y + 4f),
    end = Offset(x, y + 42f),
    strokeWidth = 6f,
    cap = StrokeCap.Round
  )
  // Candy disc + swirl rings
  drawCircle(Color(0x40000000), 21f, Offset(x, y + 4f))
  drawCircle(colorA, 20f, Offset(x, y))
  drawCircle(colorB, 14f, Offset(x, y), style = Stroke(4.5f))
  drawCircle(colorA, 9f, Offset(x, y), style = Stroke(4f))
  drawCircle(colorB, 4f, Offset(x, y))
  // Shine dot
  drawCircle(Color(0xB8FFFFFF), 4.5f, Offset(x - 7f, y - 8f))
}

private fun DrawScope.drawHotAirBalloon(x: Float, y: Float, colorA: Color, colorB: Color) {
  // Ropes
  drawLine(Color(0xAAFFFFFF), Offset(x - 7f, y + 16f), Offset(x - 5f, y + 29f), strokeWidth = 2f)
  drawLine(Color(0xAAFFFFFF), Offset(x + 7f, y + 16f), Offset(x + 5f, y + 29f), strokeWidth = 2f)
  // Basket
  drawRoundRect(
    color = Color(0xFFB45309),
    topLeft = Offset(x - 7f, y + 27f),
    size = Size(14f, 10f),
    cornerRadius = androidx.compose.ui.geometry.CornerRadius(3f, 3f)
  )
  // Striped balloon body
  drawCircle(colorA, 20f, Offset(x, y))
  drawOval(colorB, Offset(x - 10f, y - 20f), Size(20f, 40f))
  drawCircle(Color.White.copy(alpha = 0.85f), 20f, Offset(x, y), style = Stroke(2.2f))
  drawCircle(Color(0x88FFFFFF), 5f, Offset(x - 7f, y - 8f))
}

private fun DrawScope.drawCandyGemOrFlower(
  x: Float,
  y: Float,
  colorA: Color,
  colorB: Color,
  modeId: String
) {
  if (modeId == "mystery" || modeId == "artfill") {
    // Sparkling cut diamond gem
    val gem = Path().apply {
      moveTo(x, y - 22f)
      lineTo(x + 18f, y - 4f)
      lineTo(x, y + 22f)
      lineTo(x - 18f, y - 4f)
      close()
    }
    drawPath(gem, colorA)
    drawPath(gem, Color.White, style = Stroke(2.5f))
    drawCircle(colorB.copy(alpha = 0.85f), 6f, Offset(x - 5f, y - 6f))
  } else {
    // Cheerful pastel candy blossom
    for (p in 0 until 6) {
      val ang = p * (PI / 3.0)
      drawCircle(
        color = if (p % 2 == 0) colorA else Color(0xFFFF85B3),
        radius = 10f,
        center = Offset(x + (cos(ang) * 12f).toFloat(), y + (sin(ang) * 12f).toFloat())
      )
    }
    drawCircle(colorB, 9f, Offset(x, y))
    drawCircle(Color.White, 3.5f, Offset(x - 2.5f, y - 2.5f))
  }
}

private fun DrawScope.drawFloatingBubblesCluster(x: Float, y: Float, colorA: Color, colorB: Color) {
  val specs = listOf(
    Triple(Offset(x - 12f, y - 4f), 14f, colorA),
    Triple(Offset(x + 14f, y + 6f), 11f, colorB),
    Triple(Offset(x + 2f, y - 18f), 8f, Color(0xFFFFF066))
  )
  specs.forEach { (pos, rad, col) ->
    drawCircle(col.copy(alpha = 0.72f), rad, pos)
    drawCircle(Color.White.copy(alpha = 0.85f), rad, pos, style = Stroke(2f))
    drawCircle(Color.White, rad * 0.28f, Offset(pos.x - rad * 0.34f, pos.y - rad * 0.34f))
  }
}
