package com.example.game

import android.graphics.Paint
import android.graphics.Typeface
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.clipPath
import androidx.compose.ui.graphics.drawscope.withTransform
import androidx.compose.ui.graphics.nativeCanvas
import kotlin.math.PI
import kotlin.math.ceil
import kotlin.math.cos
import kotlin.math.max
import kotlin.math.min
import kotlin.math.sin

object ArtBottleRenderer {

  private val badgePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
    textAlign = Paint.Align.CENTER
    typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
  }

  /**
   * Computes a balanced ring layout of sleek potion vials surrounding the giant
   * centerpiece Art Sculpture without overlapping on any phone or tablet screen.
   */
  fun computeArtLayout(
    outerVialCount: Int,
    width: Float,
    height: Float,
    cap: Int,
    topReserve: Float,
    bottomReserve: Float
  ): BoardLayout {
    val usableH = max(240f, height - topReserve - bottomReserve)
    val padX = max(10f, width * 0.03f)
    val availW = max(220f, width - padX * 2f)
    val availH = max(220f, usableH - 20f)
    val centerX = width / 2f
    val centerY = topReserve + 10f + availH * 0.50f

    // Distribute outer vials around Top arc, Bottom arc, Left side, Right side
    val sidePairs = when {
      outerVialCount >= 8 -> 2
      outerVialCount >= 6 -> 1
      else -> 1
    }
    val remaining = (outerVialCount - sidePairs * 2).coerceAtLeast(0)
    val topCount = ceil(remaining / 2.0).toInt()
    val botCount = remaining - topCount

    val maxRowCols = max(topCount, botCount).coerceAtLeast(3)
    val sideVialsPerSide = sidePairs

    // Determine crisp vial size so top/bottom/sides all breathe nicely
    var vialW = min(
      availW / (maxRowCols + (maxRowCols - 1) * 0.30f + 0.5f),
      availW / (sideVialsPerSide * 2 + 2.8f)
    )
    vialW = min(vialW, min(width * 0.145f, availH * 0.115f)).coerceIn(30f, 64f)
    val vialH = (vialW * 2.48f).coerceAtMost(availH * 0.245f).coerceAtLeast(78f)
    val itemR = vialW * 0.38f

    val rects = ArrayList<TubeRect>(outerVialCount + 1)
    val topY = (topReserve + 18f).coerceAtMost(centerY - vialH * 1.62f)
    val botY = (topReserve + usableH - vialH - 18f).coerceAtLeast(centerY + vialH * 0.62f)

    // 1. Top row (gentle upward arch)
    if (topCount > 0) {
      val rowGap = if (topCount > 1) min(vialW * 0.42f, max(8f, (availW - topCount * vialW) / (topCount - 1))) else 0f
      val rowW = topCount * vialW + max(0, topCount - 1) * rowGap
      val startX = centerX - rowW / 2f
      for (i in 0 until topCount) {
        val norm = if (topCount > 1) (i.toFloat() / (topCount - 1)) * 2f - 1f else 0f
        val archY = (norm * norm) * 14f
        rects.add(TubeRect(startX + i * (vialW + rowGap), topY + archY, vialW, vialH, itemR))
      }
    }

    // 2. Left side vials
    val leftX = padX + 4f
    val rightX = width - padX - 4f - vialW
    val sideStartY = centerY - ((sideVialsPerSide - 1) * (vialH * 1.12f) + vialH) / 2f
    for (i in 0 until sideVialsPerSide) {
      val y = sideStartY + i * vialH * 1.12f
      rects.add(TubeRect(leftX, y, vialW, vialH, itemR))
    }

    // 3. Right side vials
    for (i in 0 until sideVialsPerSide) {
      val y = sideStartY + i * vialH * 1.12f
      rects.add(TubeRect(rightX, y, vialW, vialH, itemR))
    }

    // 4. Bottom row (gentle downward arch)
    if (botCount > 0) {
      val rowGap = if (botCount > 1) min(vialW * 0.42f, max(8f, (availW - botCount * vialW) / (botCount - 1))) else 0f
      val rowW = botCount * vialW + max(0, botCount - 1) * rowGap
      val startX = centerX - rowW / 2f
      for (i in 0 until botCount) {
        val norm = if (botCount > 1) (i.toFloat() / (botCount - 1)) * 2f - 1f else 0f
        val archY = -(norm * norm) * 12f
        rects.add(TubeRect(startX + i * (vialW + rowGap), botY + archY, vialW, vialH, itemR))
      }
    }

    // 5. Giant Center Art Sculpture (ALWAYS last index = artTubeIdx)
    val midInnerW = max(90f, (rightX - (leftX + vialW)) - 22f)
    val midInnerH = max(120f, (botY - (topY + vialH)) - 12f)
    val artW = min(midInnerW * 0.88f, midInnerH * 0.78f).coerceIn(110f, 220f)
    val artH = (artW * 1.28f).coerceAtMost(midInnerH * 0.96f).coerceAtLeast(135f)
    rects.add(
      TubeRect(
        x = centerX - artW / 2f,
        y = centerY - artH / 2f + 4f,
        w = artW,
        h = artH,
        itemR = artW * 0.25f
      )
    )

    return BoardLayout(rects, vialW, vialH, itemR, rows = 3)
  }

  fun DrawScope.drawArtBackground(skinId: String, targetColor: Color, time: Float) {
    val w = size.width
    val h = size.height
    if (skinId == "art_obsidian") {
      drawRect(Brush.verticalGradient(listOf(Color(0xFF070812), Color(0xFF141022), Color(0xFF1D150A), Color(0xFF070812))))
      drawRect(Brush.radialGradient(listOf(Color(0x2EFFD60A), Color.Transparent), Offset(w * 0.5f, h * 0.48f), min(w, h) * 0.52f))
    } else {
      // Deep studio violet velvet matching both reference screenshots
      drawRect(Brush.verticalGradient(listOf(Color(0xFF100420), Color(0xFF1E0838), Color(0xFF2B0B4F), Color(0xFF18062E))))
      drawRect(
        Brush.radialGradient(
          listOf(targetColor.copy(alpha = 0.20f), Color(0x18A855F7), Color.Transparent),
          Offset(w * 0.5f, h * 0.49f),
          min(w, h) * 0.55f
        )
      )
    }
    // Subtle shimmering dust particles
    for (i in 0 until 20) {
      val sx = (((i * 67.3f + sin(time * 0.4f + i) * 14f) % w) + w) % w
      val sy = (((i * 83.7f - time * (6f + (i % 3) * 3f)) % h) + h) % h
      val alpha = 0.14f + 0.30f * (0.5f + 0.5f * sin(time * 1.8f + i * 2.1f))
      drawCircle(Color.White.copy(alpha = alpha), if (i % 4 == 0) 2.2f else 1.3f, Offset(sx, sy))
    }
  }

  /**
   * Sleek narrow-neck glass potion vial path matching the surrounding bottles in the screenshots.
   */
  fun potionVialPath(x: Float, y: Float, w: Float, h: Float): Path {
    val cx = x + w / 2f
    val neckW = w * 0.44f
    val neckH = h * 0.11f
    val shoulderY = y + neckH + w * 0.26f
    val br = w * 0.28f
    return Path().apply {
      moveTo(cx - neckW / 2f, y)
      lineTo(cx + neckW / 2f, y)
      lineTo(cx + neckW / 2f, y + neckH)
      cubicTo(cx + neckW / 2f, y + neckH + w * 0.08f, x + w, shoulderY - w * 0.14f, x + w, shoulderY)
      lineTo(x + w, y + h - br)
      quadraticTo(x + w, y + h, x + w - br, y + h)
      lineTo(x + br, y + h)
      quadraticTo(x, y + h, x, y + h - br)
      lineTo(x, shoulderY)
      cubicTo(x, shoulderY - w * 0.14f, cx - neckW / 2f, y + neckH + w * 0.08f, cx - neckW / 2f, y + neckH)
      close()
    }
  }

  fun DrawScope.drawPotionVial(
    x: Float,
    y: Float,
    w: Float,
    h: Float,
    cap: Int,
    layers: List<Int>,
    skinId: String,
    time: Float,
    wobble: Float = 0f,
    selected: Boolean = false,
    completed: Boolean = false,
    capProgress: Float = 0f,
    validTarget: Boolean = false,
    hoverTarget: Boolean = false,
    invalidFlash: Float = 0f,
    colorBlind: Boolean = false,
    topFillOverride: Float? = null
  ) {
    val goldSkin = skinId == "art_obsidian"
    val path = potionVialPath(x, y, w, h)

    // Soft drop shadow
    drawOval(Color(0x55000000), Offset(x + w * 0.08f, y + h + 2f), Size(w * 0.84f, 9f))

    // Back translucent glass
    drawPath(path, Color(0x1CFFFFFF))

    // Clipped liquid layers inside potion body
    if (layers.isNotEmpty()) {
      val innerBottom = y + h - 4f
      val bodyTop = y + h * 0.21f
      val innerH = innerBottom - bodyTop
      val layerH = innerH / cap.coerceAtLeast(1)
      val clip = potionVialPath(x + 2f, y + 2f, w - 4f, h - 4f)
      clipPath(clip) {
        layers.forEachIndexed { i, colorId ->
          val col = GameConfig.colorSpec(colorId)
          val isTop = i == layers.lastIndex
          val frac = if (isTop && topFillOverride != null) topFillOverride else 1f
          val segTop = innerBottom - (i + frac) * layerH
          val segBottom = innerBottom - i * layerH + 2f
          val brush = Brush.horizontalGradient(listOf(col.light, col.color, col.color, col.dark), x, x + w)

          if (isTop) {
            val amp = min(5.5f, 1.2f + wobble * 4.5f)
            val phase = time * 6.5f + i
            val wp = Path().apply {
              moveTo(x, segBottom)
              val steps = 10
              for (s in 0..steps) {
                val px = x + w * s / steps
                val wy = segTop + sin(s.toFloat() / steps * PI * 2 + phase).toFloat() * amp
                lineTo(px, wy)
              }
              lineTo(x + w, segBottom)
              close()
            }
            drawPath(wp, brush)
            val meniscus = Path().apply {
              val steps = 10
              for (s in 0..steps) {
                val px = x + w * s / steps
                val wy = segTop + sin(s.toFloat() / steps * PI * 2 + phase).toFloat() * amp
                if (s == 0) moveTo(px, wy) else lineTo(px, wy)
              }
            }
            drawPath(meniscus, Color.White.copy(alpha = 0.62f), style = Stroke(2f))
          } else {
            drawRect(brush, Offset(x, segTop), Size(w, segBottom - segTop))
          }
          if (colorBlind) {
            val sym = if (col.darkSymbol) Color(0xCC111827) else Color(0xDDFFFFFF)
            drawCircle(sym, min(w, layerH) * 0.14f, Offset(x + w / 2f, segTop + layerH * frac * 0.5f))
          }
        }
      }
    }

    // Gloss sheen & left specular strip
    drawPath(
      path,
      Brush.horizontalGradient(listOf(Color(0x40FFFFFF), Color(0x08FFFFFF), Color(0x05FFFFFF), Color(0x28FFFFFF)), x, x + w)
    )
    drawRoundRect(
      color = Color(0x4AFFFFFF),
      topLeft = Offset(x + w * 0.14f, y + h * 0.25f),
      size = Size(max(2.5f, w * 0.08f), h * 0.56f),
      cornerRadius = CornerRadius(4f, 4f)
    )

    // Outline glow state
    val outlineCol = when {
      invalidFlash > 0.05f -> Color(0xFFFF4D6D)
      hoverTarget && validTarget -> Color(0xFF2EE59D)
      validTarget -> Color(0xFF2EE59D).copy(alpha = 0.60f + 0.25f * sin(time * 6f))
      selected -> Color.White
      goldSkin -> Color(0xD8FFD646)
      else -> Color(0x9CE2E8FF)
    }
    if ((hoverTarget && validTarget) || selected) {
      drawPath(path, outlineCol.copy(alpha = 0.35f), style = Stroke(6.5f))
    }
    drawPath(path, outlineCol, style = Stroke(if (selected || (hoverTarget && validTarget)) 3.4f else 2.2f))

    // Narrow bottle rim lip
    val neckW = w * 0.56f
    val rimH = max(5.5f, h * 0.055f)
    val rimColors = if (goldSkin) listOf(Color(0xFFB56B00), Color(0xFFFFF3B0), Color(0xFFB56B00))
    else listOf(Color(0x88A5B4FC), Color(0xF0FFFFFF), Color(0x88A5B4FC))
    drawRoundRect(
      brush = Brush.horizontalGradient(rimColors, x + (w - neckW) / 2f, x + (w + neckW) / 2f),
      topLeft = Offset(x + (w - neckW) / 2f, y - rimH * 0.35f),
      size = Size(neckW, rimH),
      cornerRadius = CornerRadius(rimH * 0.5f, rimH * 0.5f)
    )

    // Cork/Gold stopper when sorted
    if (completed && capProgress > 0f) {
      val p = capProgress.coerceIn(0f, 1f)
      val cw = neckW * 0.78f
      val ch = max(8f, rimH * 1.35f)
      val cx = x + (w - cw) / 2f
      val cy = y - rimH * 0.35f - ch + 3f + (1f - p) * -22f
      drawRoundRect(
        brush = Brush.linearGradient(listOf(Color(0xFFFFE066), Color(0xFFFFC83D), Color(0xFFD97706)), Offset(cx, cy), Offset(cx + cw, cy + ch)),
        topLeft = Offset(cx, cy),
        size = Size(cw, ch),
        cornerRadius = CornerRadius(4f, 4f),
        alpha = p
      )
    }
  }

  /**
   * Builds the silhouette path for each of the 6 ornate crystal Art Sculptures.
   */
  fun sculpturePath(sculpture: ArtSculpture, x: Float, y: Float, w: Float, h: Float): Path {
    val cx = x + w / 2f
    return Path().apply {
      when (sculpture) {
        ArtSculpture.CORN -> {
          // Graceful crystal Golden Corn Cob with neck on top & tapered husk base
          val nw = w * 0.14f
          moveTo(cx - nw, y)
          lineTo(cx + nw, y)
          lineTo(cx + nw, y + h * 0.08f)
          cubicTo(cx + w * 0.25f, y + h * 0.14f, cx + w * 0.31f, y + h * 0.30f, cx + w * 0.32f, y + h * 0.44f)
          // Right husk flare
          cubicTo(cx + w * 0.48f, y + h * 0.36f, cx + w * 0.50f, y + h * 0.48f, cx + w * 0.42f, y + h * 0.62f)
          cubicTo(cx + w * 0.38f, y + h * 0.82f, cx + w * 0.18f, y + h * 0.90f, cx + w * 0.10f, y + h * 0.98f)
          quadraticTo(cx, y + h * 1.01f, cx - w * 0.10f, y + h * 0.98f)
          cubicTo(cx - w * 0.18f, y + h * 0.90f, cx - w * 0.38f, y + h * 0.82f, cx - w * 0.42f, y + h * 0.62f)
          // Left husk flare
          cubicTo(cx - w * 0.50f, y + h * 0.48f, cx - w * 0.48f, y + h * 0.36f, cx - w * 0.32f, y + h * 0.44f)
          cubicTo(cx - w * 0.31f, y + h * 0.30f, cx - w * 0.25f, y + h * 0.14f, cx - nw, y + h * 0.08f)
          close()
        }
        ArtSculpture.PEACOCK -> {
          // Graceful Royal Peacock crystal bottle matching Screenshot 2!
          moveTo(cx - w * 0.11f, y)
          lineTo(cx + w * 0.10f, y)
          lineTo(cx + w * 0.09f, y + h * 0.08f)
          // Back of head -> sweeping arched neck -> plump chest -> cascading scalloped tail feathers
          cubicTo(cx + w * 0.18f, y + h * 0.14f, cx + w * 0.10f, y + h * 0.26f, cx + w * 0.18f, y + h * 0.36f)
          cubicTo(cx + w * 0.38f, y + h * 0.48f, cx + w * 0.47f, y + h * 0.68f, cx + w * 0.44f, y + h * 0.86f)
          // Scalloped tail feather bottom waves
          cubicTo(cx + w * 0.42f, y + h * 0.96f, cx + w * 0.30f, y + h * 0.95f, cx + w * 0.26f, y + h * 0.88f)
          cubicTo(cx + w * 0.20f, y + h * 1.00f, cx + w * 0.05f, y + h * 1.02f, cx - w * 0.02f, y + h * 0.92f)
          cubicTo(cx - w * 0.10f, y + h * 1.02f, cx - w * 0.26f, y + h * 0.95f, cx - w * 0.24f, y + h * 0.82f)
          cubicTo(cx - w * 0.36f, y + h * 0.80f, cx - w * 0.34f, y + h * 0.64f, cx - w * 0.20f, y + h * 0.56f)
          cubicTo(cx - w * 0.12f, y + h * 0.48f, cx - w * 0.22f, y + h * 0.38f, cx - w * 0.20f, y + h * 0.28f)
          // Beak silhouette on left
          cubicTo(cx - w * 0.28f, y + h * 0.24f, cx - w * 0.36f, y + h * 0.22f, cx - w * 0.35f, y + h * 0.17f)
          cubicTo(cx - w * 0.28f, y + h * 0.12f, cx - w * 0.20f, y + h * 0.08f, cx - w * 0.11f, y + h * 0.08f)
          close()
        }
        ArtSculpture.HEART -> {
          val nw = w * 0.14f
          moveTo(cx - nw, y)
          lineTo(cx + nw, y)
          lineTo(cx + nw, y + h * 0.12f)
          cubicTo(cx + w * 0.46f, y + h * 0.08f, cx + w * 0.56f, y + h * 0.44f, cx, y + h * 0.98f)
          cubicTo(cx - w * 0.56f, y + h * 0.44f, cx - w * 0.46f, y + h * 0.08f, cx - nw, y + h * 0.12f)
          close()
        }
        ArtSculpture.LOTUS -> {
          val nw = w * 0.14f
          moveTo(cx - nw, y)
          lineTo(cx + nw, y)
          lineTo(cx + nw, y + h * 0.14f)
          cubicTo(cx + w * 0.30f, y + h * 0.20f, cx + w * 0.48f, y + h * 0.38f, cx + w * 0.46f, y + h * 0.54f)
          cubicTo(cx + w * 0.50f, y + h * 0.72f, cx + w * 0.30f, y + h * 0.92f, cx, y + h * 0.98f)
          cubicTo(cx - w * 0.30f, y + h * 0.92f, cx - w * 0.50f, y + h * 0.72f, cx - w * 0.46f, y + h * 0.54f)
          cubicTo(cx - w * 0.48f, y + h * 0.38f, cx - w * 0.30f, y + h * 0.20f, cx - nw, y + h * 0.14f)
          close()
        }
        ArtSculpture.AMPHORA -> {
          val nw = w * 0.14f
          moveTo(cx - nw, y)
          lineTo(cx + nw, y)
          lineTo(cx + nw * 0.85f, y + h * 0.22f)
          cubicTo(cx + w * 0.46f, y + h * 0.36f, cx + w * 0.48f, y + h * 0.78f, cx + w * 0.18f, y + h * 0.98f)
          lineTo(cx - w * 0.18f, y + h * 0.98f)
          cubicTo(cx - w * 0.48f, y + h * 0.78f, cx - w * 0.46f, y + h * 0.36f, cx - nw * 0.85f, y + h * 0.22f)
          close()
        }
        ArtSculpture.STAR -> {
          val nw = w * 0.13f
          moveTo(cx - nw, y)
          lineTo(cx + nw, y)
          lineTo(cx + nw, y + h * 0.12f)
          lineTo(cx + w * 0.48f, y + h * 0.40f)
          lineTo(cx + w * 0.26f, y + h * 0.64f)
          lineTo(cx + w * 0.34f, y + h * 0.98f)
          lineTo(cx, y + h * 0.82f)
          lineTo(cx - w * 0.34f, y + h * 0.98f)
          lineTo(cx - w * 0.26f, y + h * 0.64f)
          lineTo(cx - w * 0.48f, y + h * 0.40f)
          lineTo(cx - nw, y + h * 0.12f)
          close()
        }
      }
    }
  }

  /**
   * Draws decorative inner glass relief (corn kernels, peacock feather eyes, eye glint, etc.).
   */
  private fun DrawScope.drawSculptureRelief(
    sculpture: ArtSculpture,
    x: Float,
    y: Float,
    w: Float,
    h: Float,
    tint: Color,
    filledFrac: Float
  ) {
    val cx = x + w / 2f
    when (sculpture) {
      ArtSculpture.CORN -> {
        val rows = 6
        val cols = 4
        for (r in 0 until rows) {
          val ry = y + h * (0.20f + r * 0.115f)
          val rowSpread = w * (0.20f + sin((r + 0.8f) / rows * PI).toFloat() * 0.11f)
          val kw = (rowSpread * 2f) / cols * 0.80f
          val kh = h * 0.088f
          for (c in 0 until cols) {
            val kx = cx - rowSpread + (c + 0.5f) * (rowSpread * 2f / cols) - kw / 2f
            val alpha = if (1f - (ry - y) / h <= filledFrac + 0.05f) 0.34f else 0.22f
            drawRoundRect(
              color = Color.White.copy(alpha = alpha),
              topLeft = Offset(kx, ry),
              size = Size(kw, kh),
              cornerRadius = CornerRadius(kw * 0.42f, kw * 0.42f),
              style = Stroke(1.8f)
            )
            drawRoundRect(
              color = Color.White.copy(alpha = alpha * 0.45f),
              topLeft = Offset(kx + kw * 0.16f, ry + kh * 0.14f),
              size = Size(kw * 0.38f, kh * 0.32f),
              cornerRadius = CornerRadius(4f, 4f)
            )
          }
        }
      }
      ArtSculpture.PEACOCK -> {
        // Sparkling peacock eye
        val eyeCenter = Offset(cx - w * 0.12f, y + h * 0.185f)
        drawCircle(Color.White.copy(alpha = 0.85f), max(3f, w * 0.032f), eyeCenter)
        drawCircle(Color(0xFF1A0B2E), max(1.8f, w * 0.017f), eyeCenter)
        drawCircle(Color.White, max(0.9f, w * 0.008f), Offset(eyeCenter.x - 1.2f, eyeCenter.y - 1.2f))
        // Teardrop feather highlights cascading down the tail
        val spots = listOf(
          Offset(0.06f, 0.54f), Offset(0.24f, 0.62f), Offset(-0.08f, 0.68f),
          Offset(0.14f, 0.74f), Offset(0.32f, 0.78f), Offset(-0.04f, 0.86f), Offset(0.18f, 0.88f)
        )
        spots.forEach { (ox, oy) ->
          val sc = Offset(cx + w * ox, y + h * oy)
          drawOval(
            color = tint.copy(alpha = 0.42f),
            topLeft = Offset(sc.x - w * 0.045f, sc.y - h * 0.04f),
            size = Size(w * 0.09f, h * 0.075f),
            style = Stroke(2f)
          )
          drawCircle(Color.White.copy(alpha = 0.48f), w * 0.018f, Offset(sc.x, sc.y))
        }
      }
      ArtSculpture.HEART -> {
        drawOval(Color.White.copy(alpha = 0.30f), Offset(cx - w * 0.28f, y + h * 0.26f), Size(w * 0.16f, h * 0.10f))
      }
      ArtSculpture.LOTUS -> {
        // Inner petal curves
        val petal = Path().apply {
          moveTo(cx, y + h * 0.94f)
          cubicTo(cx + w * 0.26f, y + h * 0.68f, cx + w * 0.24f, y + h * 0.38f, cx, y + h * 0.20f)
          cubicTo(cx - w * 0.24f, y + h * 0.38f, cx - w * 0.26f, y + h * 0.68f, cx, y + h * 0.94f)
        }
        drawPath(petal, Color.White.copy(alpha = 0.25f), style = Stroke(2f))
      }
      else -> Unit
    }
  }

  /**
   * Renders the full giant Crystal Art Sculpture in the center of the board, including
   * glassy floor reflection, rising target liquid with bubbles, relief details, and progress pill.
   */
  fun DrawScope.drawArtSculpture(
    sculpture: ArtSculpture,
    rect: TubeRect,
    fillUnits: Int,
    cap: Int,
    skinId: String,
    time: Float,
    wobble: Float = 0f,
    validTarget: Boolean = false,
    hoverTarget: Boolean = false,
    invalidFlash: Float = 0f,
    partialFillOverride: Float? = null,
    showBadge: Boolean = true,
    liquidColorId: Int = sculpture.targetColor
  ) {
    val x = rect.x
    val y = rect.y
    val w = rect.w
    val h = rect.h
    val cx = x + w / 2f
    val col = GameConfig.colorSpec(liquidColorId)
    val path = sculpturePath(sculpture, x, y, w, h)
    val goldSkin = skinId == "art_obsidian"
    val totalFill = ((fillUnits + (partialFillOverride ?: 0f)) / cap.coerceAtLeast(1)).coerceIn(0f, 1f)

    // 1. Soft floor reflection mirroring the sculpture (matches both screenshots!)
    withTransform({
      translate(cx, y + h + 4f)
      scale(1f, -0.34f, Offset.Zero)
      translate(-cx, -(y + h))
    }) {
      drawPath(path, col.color.copy(alpha = 0.08f + totalFill * 0.14f))
      drawPath(path, Color.White.copy(alpha = 0.09f), style = Stroke(2.2f))
    }

    // 2. Ambient target spotlight halo behind the sculpture
    val haloAlpha = if (hoverTarget && validTarget) 0.48f else if (validTarget) 0.26f + 0.12f * sin(time * 5.5f) else 0.16f + totalFill * 0.16f
    drawCircle(
      brush = Brush.radialGradient(listOf(col.color.copy(alpha = haloAlpha), Color.Transparent), Offset(cx, y + h * 0.56f), w * 0.85f),
      radius = w * 0.85f,
      center = Offset(cx, y + h * 0.56f)
    )

    // 3. Translucent smoked crystal shell fill
    drawPath(path, Brush.verticalGradient(listOf(Color(0x28FFFFFF), Color(0x140E0822), Color(0x22FFFFFF)), y, y + h))

    // 4. Clipped rising glowing liquid inside the sculpture
    clipPath(path) {
      val fillBottom = y + h
      val fillTopLimit = y + h * 0.13f
      val fillHeight = (fillBottom - fillTopLimit) * totalFill
      val surfY = fillBottom - fillHeight

      if (totalFill > 0.005f) {
        val amp = min(8f, 2.2f + wobble * 6.5f)
        val phase = time * 5.2f
        val wave = Path().apply {
          moveTo(x - 6f, fillBottom + 6f)
          lineTo(x - 6f, surfY)
          val steps = 16
          for (s in 0..steps) {
            val px = x - 6f + (w + 12f) * s / steps
            val wy = surfY + sin(s.toFloat() / steps * PI * 2.5 + phase).toFloat() * amp
            lineTo(px, wy)
          }
          lineTo(x + w + 6f, fillBottom + 6f)
          close()
        }
        drawPath(
          wave,
          Brush.verticalGradient(listOf(col.light, col.color, col.dark), surfY, fillBottom)
        )
        // Bright liquid meniscus crest
        val crest = Path().apply {
          val steps = 16
          for (s in 0..steps) {
            val px = x - 6f + (w + 12f) * s / steps
            val wy = surfY + sin(s.toFloat() / steps * PI * 2.5 + phase).toFloat() * amp
            if (s == 0) moveTo(px, wy) else lineTo(px, wy)
          }
        }
        drawPath(crest, Color.White.copy(alpha = 0.72f), style = Stroke(3.2f))

        // Rising sparkling bubbles inside the sculpture liquid
        for (b in 0 until 8) {
          val bx = cx + sin(b * 2.4f + time * 1.4f) * w * 0.24f
          val prog = (time * (0.28f + (b % 3) * 0.11f) + b * 0.19f) % 1f
          val by = fillBottom - prog * max(12f, fillHeight - 6f)
          drawCircle(Color.White.copy(alpha = 0.55f * (1f - prog * 0.4f)), 2.5f + (b % 3) * 1.6f, Offset(bx, by))
        }
      } else {
        // Gentle target-color glow wave at the base when empty so the player instantly knows what color belongs here
        val pulse = 0.24f + 0.16f * sin(time * 3.8f)
        drawRect(
          Brush.verticalGradient(listOf(Color.Transparent, col.color.copy(alpha = pulse)), y + h * 0.72f, y + h),
          Offset(x, y + h * 0.72f),
          Size(w, h * 0.28f)
        )
      }

      // Draw sculptural interior relief right across the crystal + liquid!
      drawSculptureRelief(sculpture, x, y, w, h, col.light, totalFill)
    }

    // 5. Outer crystal edge highlight & state glow
    val outlineCol = when {
      invalidFlash > 0.05f -> Color(0xFFFF4D6D)
      hoverTarget && validTarget -> Color(0xFF2EE59D)
      validTarget -> Color(0xFF2EE59D).copy(alpha = 0.65f + 0.28f * sin(time * 6f))
      totalFill >= 0.99f -> Color(0xFFFFE066)
      goldSkin -> Color(0xE0FFD646)
      else -> col.light.copy(alpha = 0.78f)
    }
    if ((hoverTarget && validTarget) || validTarget || totalFill >= 0.99f || invalidFlash > 0.05f) {
      drawPath(path, outlineCol.copy(alpha = 0.35f), style = Stroke(8f))
    }
    drawPath(path, outlineCol, style = Stroke(if (hoverTarget && validTarget) 4.4f else 3.0f))
    drawPath(path, Color.White.copy(alpha = 0.52f), style = Stroke(1.3f))

    // Crown neck rim tinted with target color so players clearly see which color to pour in
    val neckW = w * 0.32f
    val rimH = max(8f, h * 0.048f)
    drawRoundRect(
      brush = Brush.horizontalGradient(listOf(col.dark, col.light, Color.White, col.light, col.dark), cx - neckW / 2f, cx + neckW / 2f),
      topLeft = Offset(cx - neckW / 2f, y - rimH * 0.35f),
      size = Size(neckW, rimH),
      cornerRadius = CornerRadius(rimH * 0.5f, rimH * 0.5f)
    )

    // 6. Neat target color progress pill below the sculpture
    if (showBadge) {
      val badgeW = max(56f, w * 0.44f)
      val badgeH = 22f
      val bx = cx - badgeW / 2f
      val by = y + h + 8f
      drawRoundRect(Color(0xB8110722), Offset(bx, by), Size(badgeW, badgeH), CornerRadius(999f, 999f))
      drawRoundRect(col.color.copy(alpha = 0.85f), Offset(bx, by), Size(badgeW, badgeH), CornerRadius(999f, 999f), style = Stroke(1.6f))
      drawCircle(col.color, 5.5f, Offset(bx + 12f, by + badgeH / 2f))
      badgePaint.textSize = 13f
      badgePaint.color = android.graphics.Color.WHITE
      val label = if (fillUnits >= cap) "FULL!" else "$fillUnits/$cap"
      val fm = badgePaint.fontMetrics
      drawContext.canvas.nativeCanvas.drawText(label, bx + badgeW * 0.60f, by + badgeH / 2f - (fm.ascent + fm.descent) / 2f, badgePaint)
    }
  }

  /**
   * Compact animated preview for the Home screen featured banner & Skin Picker cards.
   */
  fun DrawScope.drawArtMiniPreview(skinId: String, time: Float, sculpture: ArtSculpture = ArtSculpture.PEACOCK) {
    val col = GameConfig.colorSpec(sculpture.targetColor).color
    drawArtBackground(skinId, col, time)
    val w = size.width
    val h = size.height
    val artH = h * 0.78f
    val artW = artH * 0.76f
    val centerRect = TubeRect((w - artW) / 2f, (h - artH) / 2f, artW, artH, artW * 0.25f)

    // Surrounding miniature potion vials
    val vialW = min(w * 0.11f, h * 0.18f)
    val vialH = vialW * 2.25f
    val leftColors = listOf(listOf(2, 4, 6, 9), listOf(0, 1, 2, 4))
    val rightColors = listOf(listOf(9, 2, 6, 0), listOf(4, 9, 2))
    val leftX1 = (centerRect.x - vialW * 2.4f).coerceAtLeast(8f)
    val leftX2 = (centerRect.x - vialW * 1.2f).coerceAtLeast(leftX1 + vialW + 6f)
    val rightX1 = (centerRect.x + artW + vialW * 0.2f).coerceAtMost(w - vialW - 8f)
    val rightX2 = (rightX1 + vialW * 1.2f).coerceAtMost(w - vialW - 8f)
    val vy = (h - vialH) / 2f

    if (leftX2 + vialW < centerRect.x - 4f) {
      drawPotionVial(leftX1, vy - 10f, vialW, vialH, 4, leftColors[0], skinId, time)
      drawPotionVial(leftX2, vy + 12f, vialW, vialH, 4, leftColors[1], skinId, time + 0.6f)
    }
    if (rightX1 > centerRect.x + artW + 4f) {
      drawPotionVial(rightX1, vy + 10f, vialW, vialH, 4, rightColors[0], skinId, time + 1.1f)
      if (rightX2 > rightX1 + vialW * 0.6f) {
        drawPotionVial(rightX2, vy - 10f, vialW, vialH, 4, rightColors[1], skinId, time + 1.6f)
      }
    }

    val fillWave = 0.56f + 0.08f * sin(time * 1.8f)
    drawArtSculpture(
      sculpture = sculpture,
      rect = centerRect,
      fillUnits = 0,
      cap = 4,
      skinId = skinId,
      time = time,
      wobble = 0.35f,
      partialFillOverride = fillWave * 4f,
      showBadge = false
    )
  }
}
