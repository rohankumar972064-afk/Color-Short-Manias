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
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.clipPath
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.graphics.drawscope.withTransform
import androidx.compose.ui.graphics.nativeCanvas
import kotlin.math.PI
import kotlin.math.atan2
import kotlin.math.ceil
import kotlin.math.cos
import kotlin.math.hypot
import kotlin.math.max
import kotlin.math.min
import kotlin.math.pow
import kotlin.math.sin

data class TubeRect(val x: Float, val y: Float, val w: Float, val h: Float, val itemR: Float)

data class BoardLayout(
  val rects: List<TubeRect>,
  val tubeW: Float,
  val tubeH: Float,
  val itemR: Float,
  val rows: Int
)

object GameCanvasRenderer {

  private val questionPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
    color = android.graphics.Color.parseColor("#E9D5FF")
    textAlign = Paint.Align.CENTER
    typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
  }

  private val floatTextFillPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
    textAlign = Paint.Align.CENTER
    typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
  }

  private val floatTextStrokePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
    textAlign = Paint.Align.CENTER
    style = Paint.Style.STROKE
    strokeJoin = Paint.Join.ROUND
    color = android.graphics.Color.argb(180, 0, 0, 0)
    typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
  }

  fun tubePath(x: Float, y: Float, w: Float, h: Float, skinId: String): Path {
    val p = Path()
    when (skinId) {
      "water_juice" -> {
        val inset = w * 0.09f
        val br = w * 0.18f
        p.moveTo(x, y)
        p.lineTo(x + w, y)
        p.lineTo(x + w - inset, y + h - br)
        p.quadraticTo(x + w - inset, y + h, x + w - inset - br, y + h)
        p.lineTo(x + inset + br, y + h)
        p.quadraticTo(x + inset, y + h, x + inset, y + h - br)
        p.close()
      }
      "classic_candy" -> {
        val r = w * 0.34f
        p.moveTo(x + w * 0.08f, y)
        p.lineTo(x + w * 0.92f, y)
        p.quadraticTo(x + w, y + h * 0.16f, x + w, y + h * 0.35f)
        p.lineTo(x + w, y + h - r)
        p.quadraticTo(x + w, y + h, x + w - r, y + h)
        p.lineTo(x + r, y + h)
        p.quadraticTo(x, y + h, x, y + h - r)
        p.lineTo(x, y + h * 0.35f)
        p.quadraticTo(x, y + h * 0.16f, x + w * 0.08f, y)
        p.close()
      }
      else -> {
        val r = w * 0.48f
        p.moveTo(x, y)
        p.lineTo(x + w, y)
        p.lineTo(x + w, y + h - r)
        p.arcTo(Rect(x, y + h - r * 2f, x + w, y + h), 0f, 180f, false)
        p.close()
      }
    }
    return p
  }

  private fun gemPath(r: Float, cut: GemCut): Path {
    val p = Path()
    when (cut) {
      GemCut.DIAMOND -> {
        p.moveTo(0f, -r * 1.02f); p.lineTo(r * 0.94f, 0f); p.lineTo(0f, r * 1.02f); p.lineTo(-r * 0.94f, 0f); p.close()
      }
      GemCut.KITE -> {
        p.moveTo(0f, -r * 1.04f); p.lineTo(r * 0.88f, -r * 0.18f); p.lineTo(0f, r * 1.04f); p.lineTo(-r * 0.88f, -r * 0.18f); p.close()
      }
      GemCut.OCTA -> {
        val c = r * 0.42f; val a = r * 0.95f
        p.moveTo(-c, -a); p.lineTo(c, -a); p.lineTo(a, -c); p.lineTo(a, c)
        p.lineTo(c, a); p.lineTo(-c, a); p.lineTo(-a, c); p.lineTo(-a, -c); p.close()
      }
      GemCut.SHIELD -> {
        p.moveTo(0f, -r * 0.98f); p.lineTo(r * 0.88f, -r * 0.56f); p.lineTo(r * 0.72f, r * 0.42f)
        p.lineTo(0f, r * 1.02f); p.lineTo(-r * 0.72f, r * 0.42f); p.lineTo(-r * 0.88f, -r * 0.56f); p.close()
      }
      GemCut.EMERALD -> {
        p.addRoundRect(androidx.compose.ui.geometry.RoundRect(-r * 0.86f, -r * 0.92f, r * 0.86f, r * 0.92f, CornerRadius(r * 0.24f)))
      }
      GemCut.HEX -> {
        for (i in 0 until 6) {
          val ang = i * PI / 3.0 - PI / 2.0
          val px = (cos(ang) * r * 0.98f).toFloat()
          val py = (sin(ang) * r * 0.98f).toFloat()
          if (i == 0) p.moveTo(px, py) else p.lineTo(px, py)
        }
        p.close()
      }
      GemCut.MARQUISE -> {
        p.moveTo(0f, -r * 1.05f)
        p.quadraticTo(r * 1.15f, 0f, 0f, r * 1.05f)
        p.quadraticTo(-r * 1.15f, 0f, 0f, -r * 1.05f)
        p.close()
      }
      GemCut.PENTA -> {
        for (i in 0 until 5) {
          val ang = i * PI * 2.0 / 5.0 - PI / 2.0
          val px = (cos(ang) * r * 0.98f).toFloat()
          val py = (sin(ang) * r * 0.98f).toFloat()
          if (i == 0) p.moveTo(px, py) else p.lineTo(px, py)
        }
        p.close()
      }
      GemCut.TRAPEZ -> {
        p.moveTo(-r * 0.62f, -r * 0.86f); p.lineTo(r * 0.62f, -r * 0.86f)
        p.lineTo(r * 0.98f, r * 0.78f); p.lineTo(-r * 0.98f, r * 0.78f); p.close()
      }
      GemCut.CROWN -> {
        p.moveTo(-r * 0.65f, -r * 0.86f); p.lineTo(r * 0.65f, -r * 0.86f)
        p.lineTo(r * 1.0f, -r * 0.1f); p.lineTo(0f, r * 0.98f); p.lineTo(-r * 1.0f, -r * 0.1f); p.close()
      }
      GemCut.HEART_GEM -> {
        p.moveTo(0f, r * 0.96f)
        p.cubicTo(-r * 1.32f, r * 0.18f, -r * 1.12f, -r * 0.98f, 0f, -r * 0.34f)
        p.cubicTo(r * 1.12f, -r * 0.98f, r * 1.32f, r * 0.18f, 0f, r * 0.96f)
        p.close()
      }
      GemCut.CUSHION -> {
        p.addRoundRect(androidx.compose.ui.geometry.RoundRect(-r * 0.88f, -r * 0.88f, r * 0.88f, r * 0.88f, CornerRadius(r * 0.56f)))
      }
    }
    return p
  }

  fun DrawScope.drawSkinBackground(skinId: String, time: Float) {
    val w = size.width
    val h = size.height
    when (skinId) {
      "classic_candy" -> {
        drawRect(Brush.linearGradient(listOf(Color(0xFFFFD6E8), Color(0xFFFFF1F7), Color(0xFFCCFBF1)), Offset.Zero, Offset(w * 0.4f, h)))
        val dots = listOf(
          Triple(0.14f, 0.2f, 58f to Color(0x28F472B6)),
          Triple(0.84f, 0.18f, 72f to Color(0x282DD4BF)),
          Triple(0.24f, 0.72f, 86f to Color(0x22FBBF24)),
          Triple(0.78f, 0.68f, 66f to Color(0x26A78BFA))
        )
        dots.forEachIndexed { i, (px, py, spec) ->
          val dx = sin(time * 0.5f + i * 1.7f) * 14f
          val dy = cos(time * 0.4f + i * 2.1f) * 12f
          drawCircle(spec.second, spec.first * (w / 380f), Offset(w * px + dx, h * py + dy))
        }
      }
      "water_neon" -> {
        drawRect(Brush.verticalGradient(listOf(Color(0xFF041118), Color(0xFF08202B), Color(0xFF04151D))))
        val step = 40f * (w / 380f).coerceAtLeast(0.7f)
        var x = 0f
        while (x < w) {
          drawLine(Color(0x1222D3EE), Offset(x, 0f), Offset(x, h), strokeWidth = 1.2f)
          x += step
        }
        var y = 0f
        while (y < h) {
          drawLine(Color(0x1222D3EE), Offset(0f, y), Offset(w, y), strokeWidth = 1.2f)
          y += step
        }
        for (i in 0 until 14) {
          val bx = (((i * 73.1f + sin(time * 0.8f + i) * 14f) % w) + w) % w
          val speed = 18f + (i % 5) * 9f
          val by = h - (((time * speed + i * 97f) % (h + 60f)) - 30f)
          val br = (2.5f + (i % 4) * 2.1f) * (w / 380f).coerceAtLeast(0.6f)
          drawCircle(if (i % 2 == 0) Color(0x3822D3EE) else Color(0x2E2EE59D), br, Offset(bx, by), style = Stroke(1.5f))
        }
      }
      "water_juice" -> {
        drawRect(Brush.verticalGradient(listOf(Color(0xFFFFF8DF), Color(0xFFF2FDE9), Color(0xFFD6F5E3))))
        drawCircle(Color(0x24FFA826), w * 0.25f, Offset(w * 0.12f + sin(time * 0.4f) * 12f, h * 0.25f))
        drawCircle(Color(0x244ADE80), w * 0.24f, Offset(w * 0.88f + cos(time * 0.3f) * 10f, h * 0.30f))
        drawCircle(Color(0x24FDE047), w * 0.35f, Offset(w * 0.50f, h * 0.86f))
      }
      "mystery_gems" -> {
        drawRect(Brush.radialGradient(listOf(Color(0xFF441B72), Color(0xFF260E45), Color(0xFF120522)), Offset(w * 0.5f, h * 0.28f), max(w, h) * 0.85f))
        for (i in 0 until 16) {
          val sx = ((i * 89.3f) % 100f) / 100f * w
          val sy = ((i * 53.7f) % 100f) / 100f * h
          val pulse = 0.25f + 0.75f * sin(time * 1.6f + i * 1.9f).coerceAtLeast(0f).pow(3)
          val sr = (3f + (i % 3) * 2f) * (w / 380f).coerceAtLeast(0.7f)
          val p = Path().apply {
            moveTo(sx, sy - sr); lineTo(sx + sr * 0.32f, sy - sr * 0.32f); lineTo(sx + sr, sy)
            lineTo(sx + sr * 0.32f, sy + sr * 0.32f); lineTo(sx, sy + sr); lineTo(sx - sr * 0.32f, sy + sr * 0.32f)
            lineTo(sx - sr, sy); lineTo(sx - sr * 0.32f, sy - sr * 0.32f); close()
          }
          drawPath(p, Color(0xFFFFDE8C).copy(alpha = pulse * 0.5f))
        }
      }
      "mystery_galaxy" -> {
        drawRect(Brush.verticalGradient(listOf(Color(0xFF040619), Color(0xFF0F0E3B), Color(0xFF1D0F4A))))
        drawRect(Brush.radialGradient(listOf(Color(0x388B5CF6), Color.Transparent), Offset(w * 0.22f, h * 0.3f), w * 0.55f))
        drawRect(Brush.radialGradient(listOf(Color(0x2822D3EE), Color.Transparent), Offset(w * 0.8f, h * 0.72f), w * 0.55f))
        for (i in 0 until 38) {
          val sx = (((i * 61.7f + time * (2f + (i % 3) * 1.2f)) % w) + w) % w
          val sy = (i * 97.3f) % h
          val tw = 0.3f + 0.7f * (0.5f + 0.5f * sin(time * (1.2f + (i % 4) * 0.5f) + i * 2.3f))
          drawCircle(Color.White.copy(alpha = tw * 0.8f), if (i % 7 == 0) 2.4f else 1.4f, Offset(sx, sy))
        }
      }
      "rush_arcade" -> {
        drawRect(Brush.verticalGradient(listOf(Color(0xFF0D0624), Color(0xFF2B0D4B), Color(0xFF5E165E), Color(0xFF120526))))
        val sunY = h * 0.56f
        val sunR = min(w, h) * 0.25f
        drawArc(
          brush = Brush.verticalGradient(listOf(Color(0x58FFE066), Color(0x58FF6B6B), Color(0x58C026D3)), sunY - sunR, sunY + sunR),
          startAngle = 180f,
          sweepAngle = 180f,
          useCenter = true,
          topLeft = Offset(w * 0.5f - sunR, sunY - sunR),
          size = Size(sunR * 2f, sunR * 2f)
        )
        val horizonY = h * 0.62f
        val lineCol = Color(0x38F472B6)
        for (i in -7..7) {
          drawLine(lineCol, Offset(w * 0.5f + i * w * 0.045f, horizonY), Offset(w * 0.5f + i * w * 0.22f, h), 1.6f)
        }
        val scroll = (time * 0.45f) % 1f
        for (j in 0 until 7) {
          val p = (j + scroll) / 7f
          val gy = horizonY + p * p * (h - horizonY)
          drawLine(lineCol, Offset(0f, gy), Offset(w, gy), 1.6f)
        }
      }
      "rush_gold" -> {
        drawRect(Brush.radialGradient(listOf(Color(0xFF44300B), Color(0xFF211706), Color(0xFF0F0A02)), Offset(w * 0.5f, h * 0.32f), max(w, h) * 0.85f))
        for (i in 0 until 20) {
          val gx = (((i * 79.3f + sin(time * 0.6f + i) * 16f) % w) + w) % w
          val gy = (((i * 47.9f - time * (12f + (i % 4) * 5f)) % h) + h) % h
          val a = 0.2f + 0.55f * (0.5f + 0.5f * sin(time * 2f + i))
          drawCircle(Color(0xFFFFD646).copy(alpha = a * 0.55f), 2f + (i % 3), Offset(gx, gy))
        }
      }
      else -> {
        drawRect(Brush.radialGradient(listOf(Color(0xFF1B3B7A), Color(0xFF10214A), Color(0xFF09112A)), Offset(w * 0.5f, h * 0.25f), max(w, h) * 0.85f))
        drawRect(Brush.radialGradient(listOf(Color(0x2638BDF8), Color.Transparent), Offset(w * 0.18f, h * 0.22f), w * 0.45f))
        drawRect(Brush.radialGradient(listOf(Color(0x247C5CFF), Color.Transparent), Offset(w * 0.84f, h * 0.78f), w * 0.48f))
      }
    }
  }

  private fun DrawScope.drawColorSymbol(cx: Float, cy: Float, sz: Float, symbol: ItemSymbol, dark: Boolean) {
    val fill = if (dark) Color(0xE60F142D) else Color(0xF0FFFFFF)
    val stroke = if (dark) Color(0xD9FFFFFF) else Color(0x73000000)
    val s = sz * 0.44f
    val sw = max(1.6f, sz * 0.13f)

    withTransform({ translate(cx, cy) }) {
      val path = Path()
      when (symbol) {
        ItemSymbol.CIRCLE -> drawCircle(fill, s * 0.82f, Offset.Zero).also { drawCircle(stroke, s * 0.82f, Offset.Zero, style = Stroke(sw)); return@withTransform }
        ItemSymbol.RING -> { drawCircle(fill, s * 0.82f, Offset.Zero, style = Stroke(max(2.2f, sz * 0.2f))); return@withTransform }
        ItemSymbol.PLUS_X -> {
          drawLine(fill, Offset(-s * 0.7f, -s * 0.7f), Offset(s * 0.7f, s * 0.7f), strokeWidth = max(2.4f, sz * 0.22f), cap = StrokeCap.Round)
          drawLine(fill, Offset(s * 0.7f, -s * 0.7f), Offset(-s * 0.7f, s * 0.7f), strokeWidth = max(2.4f, sz * 0.22f), cap = StrokeCap.Round)
          return@withTransform
        }
        ItemSymbol.TRIANGLE -> { path.moveTo(0f, -s); path.lineTo(s * 0.95f, s * 0.78f); path.lineTo(-s * 0.95f, s * 0.78f); path.close() }
        ItemSymbol.SQUARE -> path.addRect(Rect(-s * 0.75f, -s * 0.75f, s * 0.75f, s * 0.75f))
        ItemSymbol.DIAMOND -> { path.moveTo(0f, -s); path.lineTo(s * 0.84f, 0f); path.lineTo(0f, s); path.lineTo(-s * 0.84f, 0f); path.close() }
        ItemSymbol.STAR -> {
          for (i in 0 until 10) {
            val rad = if (i % 2 == 0) s * 1.05f else s * 0.46f
            val ang = i * PI / 5.0 - PI / 2.0
            val px = (cos(ang) * rad).toFloat(); val py = (sin(ang) * rad).toFloat()
            if (i == 0) path.moveTo(px, py) else path.lineTo(px, py)
          }
          path.close()
        }
        ItemSymbol.CROSS -> {
          val w = s * 0.34f
          path.moveTo(-w, -s); path.lineTo(w, -s); path.lineTo(w, -w); path.lineTo(s, -w)
          path.lineTo(s, w); path.lineTo(w, w); path.lineTo(w, s); path.lineTo(-w, s)
          path.lineTo(-w, w); path.lineTo(-s, w); path.lineTo(-s, -w); path.lineTo(-w, -w); path.close()
        }
        ItemSymbol.HEART -> {
          path.moveTo(0f, s * 0.88f)
          path.cubicTo(-s * 1.2f, s * 0.1f, -s * 1.08f, -s * 0.88f, 0f, -s * 0.28f)
          path.cubicTo(s * 1.08f, -s * 0.88f, s * 1.2f, s * 0.1f, 0f, s * 0.88f)
          path.close()
        }
        ItemSymbol.BAR -> path.addRect(Rect(-s * 0.9f, -s * 0.32f, s * 0.9f, s * 0.32f))
        ItemSymbol.CRESCENT -> {
          path.addArc(Rect(-s * 0.8f, -s * 0.8f, s * 0.8f, s * 0.8f), 60f, 240f)
          path.quadraticTo(-s * 0.1f, 0f, s * 0.4f, s * 0.69f); path.close()
        }
        ItemSymbol.HEX -> {
          for (i in 0 until 6) {
            val ang = i * PI / 3.0 - PI / 6.0
            val px = (cos(ang) * s).toFloat(); val py = (sin(ang) * s).toFloat()
            if (i == 0) path.moveTo(px, py) else path.lineTo(px, py)
          }
          path.close()
        }
      }
      drawPath(path, stroke, style = Stroke(sw, join = StrokeJoin.Round))
      drawPath(path, fill)
    }
  }

  fun DrawScope.drawItem(
    cx: Float,
    cy: Float,
    r: Float,
    colorId: Int,
    skinId: String,
    hidden: Boolean = false,
    scaleX: Float = 1f,
    scaleY: Float = 1f,
    colorBlind: Boolean = false
  ) {
    withTransform({
      translate(cx, cy)
      scale(scaleX, scaleY, Offset.Zero)
    }) {
      if (hidden) {
        val colors = if (skinId == "mystery_galaxy") {
          listOf(Color(0xFF4C4F82), Color(0xFF23244A), Color(0xFF101028))
        } else {
          listOf(Color(0xFF5A3F7A), Color(0xFF2B1B42), Color(0xFF140B21))
        }
        drawCircle(Brush.radialGradient(colors, Offset(-r * 0.3f, -r * 0.35f), r * 1.25f), r * 0.96f, Offset.Zero)
        drawCircle(Color(0x38FFFFFF), r * 0.96f, Offset.Zero, style = Stroke(max(1.5f, r * 0.08f)))
        drawOval(Color(0x28FFFFFF), Offset(-r * 0.5f, -r * 0.5f), Size(r * 0.5f, r * 0.25f))
        questionPaint.textSize = r * 1.15f
        val fm = questionPaint.fontMetrics
        drawContext.canvas.nativeCanvas.drawText("?", 0f, -(fm.ascent + fm.descent) / 2f, questionPaint)
        return@withTransform
      }

      val col = GameConfig.colorSpec(colorId)
      when (skinId) {
        "mystery_gems" -> {
          val outer = gemPath(r * 0.95f, col.gem)
          val inner = gemPath(r * 0.52f, col.gem)
          drawPath(outer, Brush.linearGradient(listOf(col.light, col.color, col.dark), Offset(-r, -r), Offset(r, r)))
          drawPath(outer, Color(0x88FFFFFF), style = Stroke(max(1.5f, r * 0.08f)))
          drawPath(inner, Color(0x3DFFFFFF))
          drawPath(inner, Color(0x66FFFFFF), style = Stroke(max(1f, r * 0.05f)))
          drawCircle(Color(0xE0FFFFFF), r * 0.13f, Offset(-r * 0.25f, -r * 0.32f))
          if (colorBlind) drawColorSymbol(0f, r * 0.03f, r * 0.85f, col.symbol, col.darkSymbol)
        }
        "mystery_galaxy" -> {
          if (col.hasRing) {
            rotate(-18f, Offset.Zero) {
              drawArc(col.light.copy(alpha = 0.72f), 180f, 180f, false, Offset(-r * 1.18f, -r * 0.34f), Size(r * 2.36f, r * 0.68f), style = Stroke(max(2.5f, r * 0.18f)))
            }
          }
          drawCircle(col.color.copy(alpha = 0.28f), r * 1.1f, Offset.Zero)
          drawCircle(Brush.radialGradient(listOf(Color.White, col.light, col.color, col.dark), Offset(-r * 0.32f, -r * 0.32f), r * 1.2f), r * 0.9f, Offset.Zero)
          if (col.hasRing) {
            rotate(-18f, Offset.Zero) {
              drawArc(col.light.copy(alpha = 0.95f), 0f, 180f, false, Offset(-r * 1.18f, -r * 0.34f), Size(r * 2.36f, r * 0.68f), style = Stroke(max(2.5f, r * 0.18f)))
            }
          }
          if (colorBlind) drawColorSymbol(0f, 0f, r * 0.88f, col.symbol, col.darkSymbol)
        }
        "classic_candy" -> {
          drawCircle(Brush.radialGradient(listOf(col.light, col.color, col.dark), Offset(-r * 0.3f, -r * 0.34f), r * 1.25f), r * 0.95f, Offset.Zero)
          val clip = Path().apply { addOval(Rect(-r * 0.95f, -r * 0.95f, r * 0.95f, r * 0.95f)) }
          clipPath(clip) {
            rotate(-32f, Offset.Zero) {
              drawRect(Color(0x4AFFFFFF), Offset(-r * 1.2f, -r * 0.56f), Size(r * 2.4f, r * 0.24f))
              drawRect(Color(0x4AFFFFFF), Offset(-r * 1.2f, r * 0.16f), Size(r * 2.4f, r * 0.24f))
            }
          }
          rotate(-32f, Offset(-r * 0.28f, -r * 0.34f)) {
            drawOval(Color(0xC0FFFFFF), Offset(-r * 0.54f, -r * 0.48f), Size(r * 0.52f, r * 0.28f))
          }
          if (colorBlind) drawColorSymbol(0f, r * 0.06f, r * 0.86f, col.symbol, col.darkSymbol)
        }
        "rush_gold" -> {
          drawCircle(Brush.linearGradient(listOf(Color(0xFFFFF5B8), Color(0xFFFFD60A), Color(0xFFC27800), Color(0xFFFFE680)), Offset(-r, -r), Offset(r, r)), r * 0.96f, Offset.Zero)
          drawCircle(Color(0x73543000), r * 0.96f, Offset.Zero, style = Stroke(max(1.2f, r * 0.06f)))
          drawCircle(Brush.radialGradient(listOf(col.light, col.color, col.dark), Offset(-r * 0.2f, -r * 0.24f), r * 0.95f), r * 0.72f, Offset.Zero)
          rotate(-30f, Offset(-r * 0.22f, -r * 0.26f)) {
            drawOval(Color(0x94FFFFFF), Offset(-r * 0.44f, -r * 0.36f), Size(r * 0.44f, r * 0.22f))
          }
          if (colorBlind) drawColorSymbol(0f, r * 0.02f, r * 0.76f, col.symbol, col.darkSymbol)
        }
        "rush_arcade" -> {
          drawCircle(col.color.copy(alpha = 0.32f), r * 1.12f, Offset.Zero)
          drawCircle(Brush.radialGradient(listOf(Color.White, col.light, col.color, col.dark), Offset(-r * 0.25f, -r * 0.28f), r * 1.2f), r * 0.93f, Offset.Zero)
          drawCircle(Color(0x73FFFFFF), r * 0.92f, Offset.Zero, style = Stroke(max(1.2f, r * 0.06f)))
          if (colorBlind) drawColorSymbol(0f, r * 0.02f, r * 0.86f, col.symbol, col.darkSymbol)
        }
        else -> {
          // Glossy 3D Marble
          drawCircle(Brush.radialGradient(listOf(Color.White, col.light, col.color, col.dark), Offset(-r * 0.3f, -r * 0.34f), r * 1.28f), r * 0.95f, Offset.Zero)
          drawOval(col.light.copy(alpha = 0.28f), Offset(-r * 0.16f, r * 0.42f), Size(r * 0.64f, r * 0.26f))
          rotate(-35f, Offset(-r * 0.28f, -r * 0.34f)) {
            drawOval(Color(0xC8FFFFFF), Offset(-r * 0.54f, -r * 0.48f), Size(r * 0.52f, r * 0.27f))
          }
          drawCircle(Color(0x2EFFFFFF), r * 0.95f, Offset.Zero, style = Stroke(1.2f))
          if (colorBlind) drawColorSymbol(0f, r * 0.05f, r * 0.86f, col.symbol, col.darkSymbol)
        }
      }
    }
  }

  fun DrawScope.drawLiquidLayers(
    x: Float,
    y: Float,
    w: Float,
    h: Float,
    cap: Int,
    layers: List<Int>,
    skinId: String,
    time: Float,
    wobble: Float = 0f,
    colorBlind: Boolean = false,
    topFillOverride: Float? = null
  ) {
    if (layers.isEmpty()) return
    val innerBottom = y + h - 3f
    val innerHeight = h - max(18f, h * 0.14f)
    val layerH = innerHeight / cap
    val clip = tubePath(x + 2f, y + 2f, w - 4f, h - 4f, skinId)

    clipPath(clip) {
      layers.forEachIndexed { i, colorId ->
        val col = GameConfig.colorSpec(colorId)
        val isTop = i == layers.lastIndex
        val frac = if (isTop && topFillOverride != null) topFillOverride else 1f
        val segTop = innerBottom - (i + frac) * layerH
        val segBottom = innerBottom - i * layerH + 2f
        val brush = Brush.horizontalGradient(listOf(col.light, col.color, col.color, col.dark), x, x + w)

        if (isTop) {
          val amp = min(7f, 1.5f + wobble * 6f)
          val phase = time * 6.5f + i
          val wavePath = Path().apply {
            moveTo(x, segBottom)
            lineTo(x, segTop)
            val steps = 12
            for (s in 0..steps) {
              val px = x + w * s / steps
              val wy = segTop + sin(s.toFloat() / steps * PI * 2 + phase).toFloat() * amp
              lineTo(px, wy)
            }
            lineTo(x + w, segBottom)
            close()
          }
          drawPath(wavePath, brush)

          val meniscus = Path().apply {
            val steps = 12
            for (s in 0..steps) {
              val px = x + w * s / steps
              val wy = segTop + sin(s.toFloat() / steps * PI * 2 + phase).toFloat() * amp
              if (s == 0) moveTo(px, wy) else lineTo(px, wy)
            }
          }
          drawPath(meniscus, Color.White.copy(alpha = if (skinId == "water_neon") 0.78f else 0.58f), style = Stroke(if (skinId == "water_neon") 3f else 2.2f))
        } else {
          drawRect(brush, Offset(x, segTop), Size(w, segBottom - segTop))
        }

        if (skinId == "water_neon") {
          for (b in 0 until 2) {
            val bx = x + w * (0.28f + b * 0.42f + sin(time * 2f + i + b) * 0.06f)
            val prog = (time * 0.65f + i * 0.37f + b * 0.51f) % 1f
            val by = segBottom - 2f - prog * max(4f, segBottom - segTop - 4f)
            drawCircle(Color(0x66FFFFFF), max(2f, w * 0.045f), Offset(bx, by))
          }
        }

        if (colorBlind) {
          drawColorSymbol(x + w / 2f, segTop + layerH * frac * 0.5f, min(w, layerH) * 0.44f, col.symbol, col.darkSymbol)
        }
      }
    }
  }

  /**
   * Renders liquid inside a pouring bottle tilted by [bottleRotRad], counter-rotating
   * the fluid layers toward world horizontal so the liquid looks gravity-bound and
   * pours toward the mouth lip rather than sticking rigidly to the side wall.
   */
  fun DrawScope.drawTiltedBottleLiquid(
    w: Float,
    h: Float,
    cap: Int,
    layers: List<Int>,
    skinId: String,
    time: Float,
    bottleRotRad: Float,
    topFillOverride: Float? = null,
    colorBlind: Boolean = false
  ) {
    if (layers.isEmpty()) return
    val x = -w / 2f
    val y = -h / 2f
    val clip = tubePath(x + 2f, y + 2f, w - 4f, h - 4f, skinId)
    val totalUnits = (layers.size - 1).coerceAtLeast(0) + (topFillOverride ?: 1f)
    val fillFrac = (totalUnits / cap.coerceAtLeast(1)).coerceIn(0f, 1f)
    // Gravity-level counter rotation (clamped slightly so layers never completely disappear at extreme tilt)
    val counterDeg = (-bottleRotRad * 180.0 / PI).toFloat() * 0.72f
    // Span wide enough to cover the rotated tube diagonal cleanly
    val spanW = hypot(w, h) * 1.15f
    val innerHeight = h - max(18f, h * 0.14f)
    val layerSpanH = innerHeight / cap.coerceAtLeast(1)
    // Map fillFrac between bottom corner and spout rim in bottle space
    val bottomPivotY = h * 0.46f - fillFrac * innerHeight * 0.58f

    clipPath(clip) {
      withTransform({
        translate(0f, bottomPivotY)
        rotate(counterDeg, Offset.Zero)
      }) {
        // Draw layers bottom-to-top relative to the surface at y = 0 in counter-rotated space
        var cursorY = spanW * 0.7f
        for (i in layers.indices) {
          val col = GameConfig.colorSpec(layers[i])
          val isTop = i == layers.lastIndex
          val frac = if (isTop && topFillOverride != null) topFillOverride else 1f
          val bandH = if (i == 0) spanW * 0.7f + layerSpanH * frac * 0.72f else layerSpanH * frac * 0.72f
          val segTop = if (isTop) 0f else (totalUnits - (i + frac)) * layerSpanH * 0.72f
          val segBottom = if (i == 0) cursorY else (totalUnits - i) * layerSpanH * 0.72f + 2f
          val brush = Brush.horizontalGradient(listOf(col.light, col.color, col.color, col.dark), -spanW * 0.4f, spanW * 0.4f)

          if (isTop) {
            val amp = 3.2f
            val phase = time * 11f
            val wavePath = Path().apply {
              moveTo(-spanW / 2f, segBottom)
              lineTo(-spanW / 2f, 0f)
              val steps = 14
              for (s in 0..steps) {
                val px = -spanW / 2f + spanW * s / steps
                val wy = sin(s.toFloat() / steps * PI * 2.5 + phase).toFloat() * amp
                lineTo(px, wy)
              }
              lineTo(spanW / 2f, segBottom)
              close()
            }
            drawPath(wavePath, brush)
            val meniscus = Path().apply {
              val steps = 14
              for (s in 0..steps) {
                val px = -spanW / 2f + spanW * s / steps
                val wy = sin(s.toFloat() / steps * PI * 2.5 + phase).toFloat() * amp
                if (s == 0) moveTo(px, wy) else lineTo(px, wy)
              }
            }
            drawPath(meniscus, Color.White.copy(alpha = 0.65f), style = Stroke(2.4f))
          } else {
            drawRect(brush, Offset(-spanW / 2f, segTop), Size(spanW, (segBottom - segTop).coerceAtLeast(2f)))
          }
          if (colorBlind) {
            drawColorSymbol(0f, (segTop + min(segBottom, segTop + bandH)) * 0.5f, min(w, layerSpanH) * 0.36f, col.symbol, col.darkSymbol)
          }
          cursorY = segTop
        }
      }
    }
  }

  fun DrawScope.drawContainerBack(x: Float, y: Float, w: Float, h: Float, skinId: String) {
    val lightBg = skinId == "classic_candy" || skinId == "water_juice"
    drawOval(if (lightBg) Color(0x2028193C) else Color(0x55000000), Offset(x + w * 0.06f, y + h + 2f), Size(w * 0.88f, 12f))
    val fill = when {
      lightBg -> Color(0x88FFFFFF)
      skinId == "rush_arcade" -> Color(0x9E160C30)
      skinId == "rush_gold" -> Color(0x9E221808)
      else -> Color(0x14FFFFFF)
    }
    drawPath(tubePath(x, y, w, h, skinId), fill)
  }

  fun DrawScope.drawContainerFront(
    x: Float,
    y: Float,
    w: Float,
    h: Float,
    skinId: String,
    selected: Boolean = false,
    completed: Boolean = false,
    capProgress: Float = 0f,
    time: Float = 0f,
    validTarget: Boolean = false,
    hoverTarget: Boolean = false,
    invalidFlash: Float = 0f
  ) {
    val lightBg = skinId == "classic_candy" || skinId == "water_juice"
    val path = tubePath(x, y, w, h, skinId)

    val sheen = Brush.horizontalGradient(
      if (lightBg) listOf(Color(0x85FFFFFF), Color(0x1FFFFFFF), Color(0x0DFFFFFF), Color(0x61FFFFFF))
      else listOf(Color(0x33FFFFFF), Color(0x0AFFFFFF), Color(0x05FFFFFF), Color(0x29FFFFFF)),
      x,
      x + w
    )
    drawPath(path, sheen)

    // Shine sweep micro-animation
    clipPath(path) {
      val sp = (time * 0.28f + x * 0.002f) % 1f
      if (sp < 0.25f) {
        val sx = x - w + (sp / 0.25f) * w * 3f
        val sweep = Path().apply {
          moveTo(sx, y); lineTo(sx + w * 0.28f, y)
          lineTo(sx - w * 0.1f, y + h); lineTo(sx - w * 0.38f, y + h); close()
        }
        drawPath(sweep, if (lightBg) Color(0x47FFFFFF) else Color(0x1DFFFFFF))
      }
    }

    if (skinId == "water_neon") {
      for (i in 1..3) {
        val ty = y + h - 3f - ((h - max(18f, h * 0.14f)) * i) / 4f
        drawLine(Color(0x6222D3EE), Offset(x + w - 10f, ty), Offset(x + w - 2f, ty), 1.8f)
      }
    }

    val outlineColor = when {
      invalidFlash > 0.05f -> Color(0xFFFF4D6D).copy(alpha = (0.45f + 0.55f * invalidFlash).coerceIn(0f, 1f))
      hoverTarget && validTarget -> Color(0xFF2EE59D)
      validTarget -> Color(0xFF2EE59D).copy(alpha = 0.55f + 0.25f * sin(time * 6f))
      skinId == "rush_arcade" -> if (selected) Color(0xFFFFE066) else Color(0xDBF472B6)
      skinId == "rush_gold" -> if (selected) Color(0xFFFFF08A) else Color(0xE0FFC83D)
      skinId == "water_neon" -> if (selected) Color.White else Color(0xAD22D3EE)
      skinId == "mystery_gems" -> if (selected) Color(0xFFF5D0FE) else Color(0xB8E8C170)
      skinId == "mystery_galaxy" -> if (selected) Color.White else Color(0xA3A5B4FC)
      lightBg -> if (selected) Color(0xFFEC4899) else Color(0x47645078)
      else -> if (selected) Color.White else Color(0x88FFFFFF)
    }

    if (hoverTarget && validTarget) {
      drawPath(
        tubePath(x - 4f, y - 4f, w + 8f, h + 8f, skinId),
        Color(0x522EE59D),
        style = Stroke(7f)
      )
    } else if (selected) {
      drawPath(
        tubePath(x - 3f, y - 3f, w + 6f, h + 6f, skinId),
        outlineColor.copy(alpha = 0.34f),
        style = Stroke(6f)
      )
    } else if (invalidFlash > 0.05f) {
      drawPath(
        tubePath(x - 3f, y - 3f, w + 6f, h + 6f, skinId),
        Color(0xFFFF4D6D).copy(alpha = invalidFlash * 0.45f),
        style = Stroke(6f)
      )
    }

    val strokeW = when {
      hoverTarget && validTarget -> 4.6f
      selected -> 4.2f
      invalidFlash > 0.05f -> 4.0f
      validTarget -> 3.4f
      else -> 2.6f
    }
    drawPath(path, outlineColor, style = Stroke(strokeW))

    // Left glass reflection strip
    drawRoundRect(
      color = if (lightBg) Color(0xADFFFFFF) else Color(0x3DFFFFFF),
      topLeft = Offset(x + w * 0.14f, y + h * 0.1f),
      size = Size(max(3f, w * 0.09f), h * 0.62f),
      cornerRadius = CornerRadius(4f, 4f)
    )

    // Top rim lip
    val rimH = (w * 0.17f).coerceIn(7f, 12f)
    val rimPad = if (skinId == "classic_candy") 2f else 4f
    val rimColors = when (skinId) {
      "rush_gold" -> listOf(Color(0xFFC27800), Color(0xFFFFF3B0), Color(0xFFB56B00))
      "rush_arcade" -> listOf(Color(0xFFC026D3), Color(0xFFF9A8D4), Color(0xFF22D3EE))
      "water_neon" -> listOf(Color(0xFF0891B2), Color(0xFFCFFAFE), Color(0xFF0891B2))
      "mystery_gems" -> listOf(Color(0xFF9A6B26), Color(0xFFFDE68A), Color(0xFF9A6B26))
      "classic_candy" -> listOf(Color(0xFFF472B6), Color(0xFFFCE7F3), Color(0xFF2DD4BF))
      "water_juice" -> listOf(Color(0xA6FFFFFF), Color.White, Color(0xA6FFFFFF))
      else -> listOf(Color(0x94C8E1FF), Color(0xEBFFFFFF), Color(0x85C8E1FF))
    }
    drawRoundRect(
      brush = Brush.horizontalGradient(rimColors, x - rimPad, x + w + rimPad),
      topLeft = Offset(x - rimPad, y - rimH * 0.45f),
      size = Size(w + rimPad * 2f, rimH),
      cornerRadius = CornerRadius(rimH * 0.5f, rimH * 0.5f)
    )

    // Closing cap when tube is complete
    if (completed && capProgress > 0f) {
      val p = capProgress.coerceIn(0f, 1f)
      val dropY = (1f - p) * -32f
      val capW = w * 0.86f
      val capH = max(12f, rimH * 1.45f)
      val capX = x + (w - capW) / 2f
      val capY = y - rimH * 0.45f - capH + 3f + dropY
      drawRoundRect(
        brush = Brush.linearGradient(listOf(Color(0xFFFFE066), Color(0xFFFFC83D), Color(0xFFD97706)), Offset(capX, capY), Offset(capX + capW, capY + capH)),
        topLeft = Offset(capX, capY),
        size = Size(capW, capH),
        cornerRadius = CornerRadius(6f, 6f),
        alpha = (p * 1.5f).coerceAtMost(1f)
      )
      drawRoundRect(
        color = Color(0xFF7C3E00),
        topLeft = Offset(capX, capY),
        size = Size(capW, capH),
        cornerRadius = CornerRadius(6f, 6f),
        style = Stroke(2f),
        alpha = (p * 1.5f).coerceAtMost(1f)
      )
      drawRoundRect(
        color = Color(0xA6FFFFFF),
        topLeft = Offset(capX + 6f, capY + 3f),
        size = Size(capW * 0.45f, 3.5f),
        cornerRadius = CornerRadius(2f, 2f),
        alpha = p
      )
    }
  }

  fun computeLayout(tubeCount: Int, width: Float, height: Float, cap: Int, topReserve: Float, bottomReserve: Float): BoardLayout {
    val usableH = max(180f, height - topReserve - bottomReserve)
    val padX = max(18f, width * 0.045f)
    val padTop = max(56f, usableH * 0.14f)
    val padBottom = max(24f, usableH * 0.055f)
    val rows = if (tubeCount > 6) 2 else 1
    val topCount = if (rows == 2) ceil(tubeCount / 2.0).toInt() else tubeCount
    val botCount = if (rows == 2) tubeCount - topCount else 0
    val maxCols = max(topCount, botCount)

    val availW = max(180f, width - padX * 2f)
    val availH = max(140f, usableH - padTop - padBottom)
    val rowGap = if (rows == 2) max(56f, min(96f, availH * 0.18f)) else 0f
    val maxTubeH = (availH - rowGap) / rows

    val gapRatio = 0.24f
    var tubeW = availW / (maxCols + (maxCols - 1) * gapRatio)
    tubeW = min(tubeW, min(width * 0.19f, maxTubeH * 0.35f)).coerceAtLeast(36f)
    var tubeH = min(maxTubeH, tubeW * (cap * 0.8f + 0.56f))
    val itemR = min(tubeW * 0.42f, (tubeH - 22f) / (cap * 2.08f))
    tubeH = max(itemR * 2.08f * cap + 20f, min(tubeH, itemR * 2.25f * cap + 28f))

    val gapX = if (maxCols > 1) min(max(10f, tubeW * 0.32f), max(6f, (availW - maxCols * tubeW) / (maxCols - 1))) else 0f
    val totalH = if (rows == 2) tubeH * 2f + rowGap else tubeH
    val startY = topReserve + padTop + max(0f, (availH - totalH) / 2f)

    val rects = ArrayList<TubeRect>(tubeCount)
    for (r in 0 until rows) {
      val count = if (r == 0) topCount else botCount
      val rowW = count * tubeW + max(0, count - 1) * gapX
      val startX = (width - rowW) / 2f
      val y = startY + r * (tubeH + rowGap)
      for (c in 0 until count) {
        rects.add(TubeRect(startX + c * (tubeW + gapX), y, tubeW, tubeH, itemR))
      }
    }
    return BoardLayout(rects, tubeW, tubeH, itemR, rows)
  }

  fun itemSlotPos(rect: TubeRect, slot: Int, cap: Int): Offset {
    val step = (rect.h - 16f) / cap
    val cy = rect.y + rect.h - 9f - step * (slot + 0.5f)
    return Offset(rect.x + rect.w / 2f, cy)
  }

  fun DrawScope.drawHintArrow(fromRect: TubeRect, toRect: TubeRect, time: Float) {
    val pulse = 0.72f + 0.28f * sin(time * 7f)
    val sx = fromRect.x + fromRect.w / 2f
    val sy = fromRect.y - 18f
    val ex = toRect.x + toRect.w / 2f
    val ey = toRect.y - 18f
    val midX = (sx + ex) / 2f
    val lift = min(100f, max(44f, hypot(ex - sx, ey - sy) * 0.28f))
    val midY = min(sy, ey) - lift

    val curve = Path().apply {
      moveTo(sx, sy)
      quadraticTo(midX, midY, ex, ey)
    }
    drawPath(
      curve,
      Color(0xFFFFD60A).copy(alpha = pulse),
      style = Stroke(
        width = 6f,
        cap = StrokeCap.Round,
        pathEffect = PathEffect.dashPathEffect(floatArrayOf(12f, 9f), -time * 55f)
      )
    )
    val ang = atan2(ey - midY, ex - midX)
    withTransform({
      translate(ex, ey)
      rotate((ang * 180.0 / PI).toFloat(), Offset.Zero)
    }) {
      val head = Path().apply { moveTo(8f, 0f); lineTo(-12f, -10f); lineTo(-12f, 10f); close() }
      drawPath(head, Color(0xFFFFD60A).copy(alpha = pulse))
    }

    drawPath(tubePath(fromRect.x - 5f, fromRect.y - 5f, fromRect.w + 10f, fromRect.h + 10f, "classic_marbles"), Color(0xFFFFD60A).copy(alpha = pulse * 0.85f), style = Stroke(3.6f))
    drawPath(tubePath(toRect.x - 5f, toRect.y - 5f, toRect.w + 10f, toRect.h + 10f, "classic_marbles"), Color(0xFF2EE59D).copy(alpha = pulse * 0.85f), style = Stroke(3.6f))
  }

  fun DrawScope.drawFloatText(x: Float, y: Float, text: String, color: Color, alpha: Float, sizePx: Float) {
    val a = (alpha.coerceIn(0f, 1f) * 255).toInt()
    floatTextStrokePaint.textSize = sizePx
    floatTextStrokePaint.strokeWidth = sizePx * 0.2f
    floatTextStrokePaint.alpha = (a * 0.85f).toInt()
    floatTextFillPaint.textSize = sizePx
    floatTextFillPaint.color = android.graphics.Color.argb(
      a,
      (color.red * 255).toInt(),
      (color.green * 255).toInt(),
      (color.blue * 255).toInt()
    )
    drawContext.canvas.nativeCanvas.drawText(text, x, y, floatTextStrokePaint)
    drawContext.canvas.nativeCanvas.drawText(text, x, y, floatTextFillPaint)
  }

  fun DrawScope.drawMiniPreview(mode: ModeSpec, skinId: String, time: Float, colorBlind: Boolean) {
    drawSkinBackground(skinId, time)
    val sample = listOf(listOf(0, 6, 2, 0), listOf(2, 4, 6, 2), listOf(6, 0, 4, 4))
    val w = size.width
    val h = size.height
    val tubeH = min(h * 0.68f, 190f)
    val tubeW = min(tubeH * 0.35f, w / 4.3f)
    val gap = max(12f, tubeW * 0.42f)
    val totalW = sample.size * tubeW + (sample.size - 1) * gap
    val startX = (w - totalW) / 2f
    val startY = (h - tubeH) / 2f + h * 0.08f
    val itemR = min(tubeW * 0.42f, (tubeH - 18f) / 8.5f)

    sample.forEachIndexed { i, items ->
      val tx = startX + i * (tubeW + gap)
      val ty = startY
      val rect = TubeRect(tx, ty, tubeW, tubeH, itemR)
      drawContainerBack(tx, ty, tubeW, tubeH, skinId)
      if (mode.pourMode) {
        drawLiquidLayers(tx, ty, tubeW, tubeH, 4, items, skinId, time, wobble = 0.25f + 0.15f * sin(time * 2.5f + i), colorBlind = colorBlind)
      } else {
        items.forEachIndexed { s, colId ->
          val pos = itemSlotPos(rect, s, 4)
          val lifted = i == 1 && s == 3
          val y = if (lifted) ty - itemR * 0.9f + sin(time * 3.1f) * 6f else pos.y
          drawItem(pos.x, y, itemR, colId, skinId, hidden = mode.mystery && s < 3, colorBlind = colorBlind)
        }
      }
      drawContainerFront(tx, ty, tubeW, tubeH, skinId, selected = i == 1 && !mode.pourMode, time = time)
    }
  }
}
