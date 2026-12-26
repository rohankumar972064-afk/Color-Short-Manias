package com.example.game

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.withTransform
import androidx.compose.ui.input.pointer.changedToUpIgnoreConsumed
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.input.pointer.positionChange
import com.example.game.ArtBottleRenderer.drawArtBackground
import com.example.game.ArtBottleRenderer.drawArtSculpture
import com.example.game.ArtBottleRenderer.drawPotionVial
import com.example.game.GameCanvasRenderer.drawContainerBack
import com.example.game.GameCanvasRenderer.drawContainerFront
import com.example.game.GameCanvasRenderer.drawFloatText
import com.example.game.GameCanvasRenderer.drawHintArrow
import com.example.game.GameCanvasRenderer.drawItem
import com.example.game.GameCanvasRenderer.drawLiquidLayers
import com.example.game.GameCanvasRenderer.drawSkinBackground
import com.example.game.GameCanvasRenderer.drawTiltedBottleLiquid
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.ceil
import kotlin.math.cos
import kotlin.math.floor
import kotlin.math.hypot
import kotlin.math.max
import kotlin.math.min
import kotlin.math.pow
import kotlin.math.sin
import kotlin.random.Random

private fun easeOutCubic(t: Float): Float = 1f - (1f - t).pow(3)
private fun easeInOutCubic(t: Float): Float =
  if (t < 0.5f) 4f * t * t * t else 1f - (-2f * t + 2f).pow(3) / 2f
private fun easeOutBack(t: Float): Float {
  val c1 = 1.70158f
  val c3 = c1 + 1f
  return 1f + c3 * (t - 1f).pow(3) + c1 * (t - 1f).pow(2)
}

data class WinResult(
  val modeId: String,
  val level: Int,
  val stars: Int,
  val moves: Int,
  val parMoves: Int
)

private data class GameSnapshot(
  val tubes: List<List<Int>>,
  val revealed: List<List<Boolean>>,
  val moves: Int,
  val completed: List<Boolean>
)

private sealed class MoveAnim(var t: Float = 0f, val dur: Float) {
  class Ball(
    val fromIdx: Int,
    val toIdx: Int,
    val colorId: Int,
    val toSlot: Int,
    val startX: Float,
    val startY: Float,
    val directDrop: Boolean = false,
    var soundStarted: Boolean = false,
    dur: Float = 0.21f
  ) : MoveAnim(dur = dur)

  class Pour(
    val fromIdx: Int,
    val toIdx: Int,
    val colorId: Int,
    val count: Int,
    val dstLenBefore: Int,
    val startCenterX: Float,
    val startCenterY: Float,
    val startRotRad: Float,
    var lastSplash: Float = 0f,
    var soundStarted: Boolean = false,
    dur: Float
  ) : MoveAnim(dur = dur)
}

private class RevealAnim(val tubeIdx: Int, val slotIdx: Int, var t: Float = 0f, val dur: Float = 0.34f)
private class Particle(
  var x: Float,
  var y: Float,
  var vx: Float,
  var vy: Float,
  val size: Float,
  val color: Color,
  var life: Float = 0f,
  val maxLife: Float,
  val gravity: Float
)
private class FloatText(
  val x: Float,
  var y: Float,
  val text: String,
  val color: Color,
  var life: Float = 0f,
  val maxLife: Float = 1.05f
)

private data class DragState(
  val fromIdx: Int,
  val startPos: Offset,
  var currentPos: Offset,
  val startTimeNs: Long,
  var active: Boolean = false,
  var autoSelectedByDrag: Boolean = false,
  var hoverIdx: Int = -1
)

class GameBoardController(
  private val audio: GameAudio,
  private val onWin: (WinResult) -> Unit,
  private val onNoMoves: () -> Unit,
  private val onTimeUp: () -> Unit
) {
  var mode by mutableStateOf(GameConfig.MODES.first())
    private set
  var skin by mutableStateOf(GameConfig.MODES.first().skins.first())
    private set
  var level by mutableIntStateOf(1)
    private set
  var undosLeft by mutableIntStateOf(GameConfig.FREE_UNDOS_PER_LEVEL)
    private set
  var extraTubeUsed by mutableStateOf(false)
    private set
  var timeLeft by mutableFloatStateOf(60f)
    private set
  var timeTotal by mutableFloatStateOf(60f)
    private set
  var hasUnrevealed by mutableStateOf(false)
    private set
  var won by mutableStateOf(false)
    private set
  var lost by mutableStateOf(false)
    private set
  var artSculpture by mutableStateOf(ArtSculpture.CORN)
    private set

  private var capacity = GameConfig.TUBE_CAPACITY
  private var artTubeIdx = -1
  private var artTargetColor = -1
  private var parMoves = 12
  private var movesCount = 0
  private var initialTubes: List<List<Int>> = emptyList()
  private var tubes = mutableListOf<MutableList<Int>>()
  private var revealed = mutableListOf<MutableList<Boolean>>()
  private var undoStack = mutableListOf<GameSnapshot>()
  private var selectedIdx = -1
  private var selectLift = 0f
  private var dragState: DragState? = null
  private var pendingTapIdx = -1
  private var pendingTapPos = Offset.Zero
  private var handledOnDown = false
  private var hintMove: Pair<Int, Int>? = null
  private var timerStarted = false
  private var lastCompleteAt = 0f
  private var comboCount = 0
  private var lastTickSec = -1

  private var tubeShakes = mutableListOf<Float>()
  private var tubeInvalidFlash = mutableListOf<Float>()
  private var tubeWobbles = mutableListOf<Float>()
  private var tubeLandBounce = mutableListOf<Float>()
  private var completedFlags = mutableListOf<Boolean>()
  private var tubeCaps = mutableListOf<Float>()
  private var revealAnims = mutableListOf<RevealAnim>()
  private var activeAnim: MoveAnim? = null
  private var particles = mutableListOf<Particle>()
  private var floatTexts = mutableListOf<FloatText>()

  private var boardWidth = 360f
  private var boardHeight = 640f
  private var topReserve = 120f
  private var bottomReserve = 110f
  private var layout: BoardLayout? = null
  private var frameTick by mutableIntStateOf(0)
  private var simTime = 0f
  private var pendingWinTriggerAt = -1f
  private var pendingWinResult: WinResult? = null

  fun loadLevel(modeId: String, levelNum: Int, selectedSkinId: String) {
    mode = GameConfig.getMode(modeId)
    skin = GameConfig.getSkin(mode.id, selectedSkinId)
    level = levelNum
    artSculpture = GameConfig.getArtSculpture(levelNum)
    artTargetColor = if (mode.artMode) artSculpture.targetColor else -1
    val gen = GameSolver.generateLevel(mode.id, levelNum)
    capacity = gen.capacity
    parMoves = gen.parMoves
    initialTubes = gen.tubes.map { it.toList() }
    timeTotal = GameConfig.getTimeRushSeconds(gen.colors).toFloat()
    resetFromInitial()
  }

  private fun canMoveIdx(fromIdx: Int, toIdx: Int): Boolean =
    GameSolver.canMove(tubes, fromIdx, toIdx, capacity, artTubeIdx, artTargetColor)

  private fun moveCountIdx(fromIdx: Int, toIdx: Int): Int =
    GameSolver.getMoveCount(tubes, fromIdx, toIdx, capacity, mode.pourMode, artTubeIdx, artTargetColor)

  fun setSkin(skinId: String) {
    skin = GameConfig.getSkin(mode.id, skinId)
    frameTick++
  }

  fun restartLevel() {
    audio.playTap()
    resetFromInitial()
  }

  private fun resetFromInitial() {
    tubes = initialTubes.map { it.toMutableList() }.toMutableList()
    artTubeIdx = if (mode.artMode && tubes.isNotEmpty()) tubes.lastIndex else -1
    revealed = tubes.map { t ->
      MutableList(t.size) { idx -> if (!mode.mystery) true else idx == t.lastIndex }
    }.toMutableList()
    undoStack.clear()
    undosLeft = GameConfig.FREE_UNDOS_PER_LEVEL
    extraTubeUsed = false
    movesCount = 0
    selectedIdx = -1
    selectLift = 0f
    dragState = null
    pendingTapIdx = -1
    handledOnDown = false
    hintMove = null
    won = false
    lost = false
    activeAnim = null
    revealAnims.clear()
    particles.clear()
    floatTexts.clear()
    pendingWinTriggerAt = -1f
    pendingWinResult = null

    timeLeft = timeTotal
    timerStarted = false
    lastCompleteAt = 0f
    comboCount = 0
    lastTickSec = -1

    tubeShakes = MutableList(tubes.size) { 0f }
    tubeInvalidFlash = MutableList(tubes.size) { 0f }
    tubeWobbles = MutableList(tubes.size) { 0f }
    tubeLandBounce = MutableList(tubes.size) { 0f }
    completedFlags = MutableList(tubes.size) { GameSolver.isTubeComplete(tubes[it], capacity) }
    tubeCaps = completedFlags.map { if (it) 1f else 0f }.toMutableList()
    recomputeLayout()
    updateUnrevealedFlag()
    frameTick++
  }

  fun updateBounds(w: Float, h: Float, topPad: Float, bottomPad: Float) {
    if (w <= 0f || h <= 0f) return
    if (boardWidth != w || boardHeight != h || topReserve != topPad || bottomReserve != bottomPad) {
      boardWidth = w
      boardHeight = h
      topReserve = topPad
      bottomReserve = bottomPad
      recomputeLayout()
    }
  }

  private fun recomputeLayout() {
    if (tubes.isEmpty()) return
    layout = if (mode.artMode && tubes.size >= 2) {
      ArtBottleRenderer.computeArtLayout(tubes.size - 1, boardWidth, boardHeight, capacity, topReserve, bottomReserve)
    } else {
      GameCanvasRenderer.computeLayout(tubes.size, boardWidth, boardHeight, capacity, topReserve, bottomReserve)
    }
  }

  private fun updateUnrevealedFlag() {
    hasUnrevealed = mode.mystery && revealed.any { list -> list.any { !it } }
  }

  /**
   * Immediately finishes any in-flight ball/pour animation so rapid taps and drags
   * are never dropped or swallowed.
   */
  private fun finishActiveAnimImmediately() {
    val anim = activeAnim ?: return
    activeAnim = null
    when (anim) {
      is MoveAnim.Ball -> {
        tubes[anim.toIdx].add(anim.colorId)
        if (mode.mystery) revealed[anim.toIdx].add(true)
        tubeLandBounce[anim.toIdx] = 0.7f
        if (!anim.soundStarted) {
          anim.soundStarted = true
          audio.playDrop()
        }
        checkTubeComplete(anim.toIdx)
        checkBoardOutcome()
      }
      is MoveAnim.Pour -> {
        // Don't blast a late stale pour over the user's new tap/move
        audio.stopPour()
        repeat(anim.count) { tubes[anim.toIdx].add(anim.colorId) }
        tubeWobbles[anim.toIdx] = 0.85f
        checkTubeComplete(anim.toIdx)
        checkBoardOutcome()
      }
    }
  }

  /**
   * Computes the vertical lift offset (in px) for a selected bottle,
   * making the lift unmistakably clear while never clipping beneath the top bar.
   */
  private fun liftOffsetPx(i: Int, r: TubeRect): Float {
    if (!mode.pourMode) return 0f
    val desired = if (mode.artMode) max(26f, r.h * 0.22f) else max(40f, r.h * 0.24f)
    val maxAllowed = (r.y - (topReserve + 6f)).coerceAtLeast(14f)
    return min(desired, maxAllowed)
  }

  /**
   * Computes the vertical bounds of each tube row so row padding never overlaps
   * and steals touches/drops from an adjacent row on 2-row boards.
   */
  private fun rowVerticalBounds(lay: BoardLayout, i: Int): Pair<Float, Float> {
    if (mode.artMode) {
      return (topReserve + 4f) to (boardHeight - bottomReserve + 30f)
    }
    val r = lay.rects[i]
    val rowCenterY = r.y + r.h / 2f
    val rowTops = lay.rects.map { it.y }.distinct().sorted()
    if (rowTops.size < 2) {
      return (topReserve + 4f) to (boardHeight - bottomReserve + 30f)
    }
    val myRowIdx = rowTops.indexOfFirst { abs(it - r.y) < r.h * 0.35f }.coerceAtLeast(0)
    val minY = if (myRowIdx == 0) {
      topReserve + 4f
    } else {
      val prevTop = rowTops[myRowIdx - 1]
      val prevBottom = prevTop + lay.tubeH
      (prevBottom + r.y) * 0.5f - (if (!mode.pourMode) r.itemR * 0.35f else 0f)
    }
    val maxY = if (myRowIdx == rowTops.lastIndex) {
      boardHeight - bottomReserve + 30f
    } else {
      val nextTop = rowTops[myRowIdx + 1]
      val myBottom = r.y + r.h
      (myBottom + nextTop) * 0.5f - (if (!mode.pourMode) r.itemR * 0.35f else 0f)
    }
    return min(minY, rowCenterY - 8f) to max(maxY, rowCenterY + 8f)
  }

  /**
   * Exact visual top of tube [i], accounting for both bottle lift (water/art modes)
   * and floating lifted ball (classic/mystery/timerush ball modes).
   */
  private fun visualTubeTop(i: Int, r: TubeRect, isSelected: Boolean): Float {
    if (!isSelected) return r.y
    return if (mode.pourMode) {
      r.y - liftOffsetPx(i, r)
    } else {
      r.y - r.itemR * 2.35f
    }
  }

  /**
   * Two-pass hit testing:
   * 1) Strict glass body (plus lifted ball/bottle area) so direct taps always match the exact tube.
   * 2) Row-clamped generous margin area so tapping slightly off-center or in the gap never gets ignored;
   *    when [preferValidForIdx] is set, overlapping margins prefer a valid destination tube.
   */
  private fun hitTestTube(pos: Offset, preferValidForIdx: Int = -1): Int {
    val lay = layout ?: return -1

    // Pass 1: strict body + lifted ball/bottle area
    var strictIdx = -1
    var strictDist = Float.MAX_VALUE
    for (i in lay.rects.indices) {
      val r = lay.rects[i]
      val isSelected = selectedIdx == i
      val visualTop = visualTubeTop(i, r, isSelected)
      val visualBottom = r.y + r.h
      val padX = max(8f, r.w * 0.10f)
      val padTop = if (isSelected) max(14f, r.itemR * 0.45f) else max(12f, r.h * 0.08f)
      val padBottom = max(10f, r.h * 0.06f)
      if (pos.x in (r.x - padX)..(r.x + r.w + padX) &&
        pos.y in (visualTop - padTop)..(visualBottom + padBottom)
      ) {
        val cx = r.x + r.w / 2f
        val cy = (visualTop + visualBottom) / 2f
        val dist = hypot(pos.x - cx, pos.y - cy) - (if (isSelected) 18f else 0f)
        if (dist < strictDist) {
          strictDist = dist
          strictIdx = i
        }
      }
    }
    if (strictIdx != -1) return strictIdx

    // Pass 2: generous row-clamped hit zone (never steals touches from an adjacent row)
    var bestIdx = -1
    var bestScore = Float.MAX_VALUE
    var bestValidIdx = -1
    var bestValidScore = Float.MAX_VALUE
    for (i in lay.rects.indices) {
      val r = lay.rects[i]
      val isSelected = selectedIdx == i
      val visualTop = visualTubeTop(i, r, isSelected)
      val visualBottom = r.y + r.h
      val (rowMinY, rowMaxY) = rowVerticalBounds(lay, i)
      val padX = max(18f, r.w * 0.28f)
      val padTop = if (isSelected) max(42f, r.h * 0.28f) else max(34f, r.h * 0.24f)
      val padBottom = max(18f, r.h * 0.12f)
      val zoneTop = if (isSelected) min(visualTop - padTop, rowMinY) else max(visualTop - padTop, rowMinY)
      val zoneBottom = min(visualBottom + padBottom, rowMaxY)
      if (pos.x in (r.x - padX)..(r.x + r.w + padX) &&
        pos.y in zoneTop..zoneBottom
      ) {
        val cx = r.x + r.w / 2f
        val cy = (visualTop + visualBottom) / 2f
        val dx = abs(pos.x - cx)
        val dy = abs(pos.y - cy)
        val score = hypot(dx * 1.15f, dy * 0.8f) - (if (isSelected) 16f else 0f)
        if (score < bestScore) {
          bestScore = score
          bestIdx = i
        }
        if (preferValidForIdx in tubes.indices && i != preferValidForIdx && canMoveIdx(preferValidForIdx, i)) {
          if (score < bestValidScore) {
            bestValidScore = score
            bestValidIdx = i
          }
        }
      }
    }
    return if (bestValidIdx != -1) bestValidIdx else bestIdx
  }

  /**
   * Forgiving magnetic target finder used while dragging so dropping/pouring into any
   * valid tube feels effortless even if the finger moves along the overhead rail or between tubes.
   */
  private fun findBestDropTarget(pos: Offset, fromIdx: Int): Int {
    val lay = layout ?: return -1

    // 1. Check strict glass body first (never skip a direct drop on a specific tube)
    for (i in lay.rects.indices) {
      if (i == fromIdx) continue
      val r = lay.rects[i]
      val padX = max(6f, r.w * 0.08f)
      if (pos.x in (r.x - padX)..(r.x + r.w + padX) &&
        pos.y in (r.y - 6f)..(r.y + r.h + 10f)
      ) {
        return i
      }
    }

    // 2. Check magnetic valid targets within row-safe overhead rail & side margins
    var bestValidIdx = -1
    var bestValidScore = Float.MAX_VALUE
    for (i in lay.rects.indices) {
      if (i == fromIdx || !canMoveIdx(fromIdx, i)) continue
      val r = lay.rects[i]
      val isArt = mode.artMode && i == artTubeIdx
      val (rowMinY, rowMaxY) = rowVerticalBounds(lay, i)
      val padX = if (isArt) max(30f, r.w * 0.30f) else max(24f, r.w * 0.45f)
      val zoneTop = if (isArt) max(topReserve + 4f, r.y - max(42f, r.h * 0.25f)) else rowMinY
      val zoneBottom = if (isArt) min(boardHeight, r.y + r.h + max(26f, r.h * 0.16f)) else rowMaxY
      if (pos.x in (r.x - padX)..(r.x + r.w + padX) &&
        pos.y in zoneTop..zoneBottom
      ) {
        val cx = r.x + r.w / 2f
        val cy = r.y + r.h * (if (isArt) 0.50f else 0.32f)
        // Strongly reward horizontal column alignment so dragging along the rail locks accurately
        val dx = abs(pos.x - cx)
        val dy = abs(pos.y - cy)
        val score = dx * 1.45f + dy * 0.55f
        if (score < bestValidScore) {
          bestValidScore = score
          bestValidIdx = i
        }
      }
    }
    if (bestValidIdx != -1) return bestValidIdx

    // 3. Fallback to normal hitTest (so dropping clearly on an invalid tube still shakes it cleanly)
    val fallback = hitTestTube(pos, preferValidForIdx = fromIdx)
    return if (fallback == fromIdx) fromIdx else fallback
  }

  /**
   * Single source of truth for Classic Ball Sort dragged-ball visual position,
   * guaranteeing the ball smoothly tracks between row rails and drops from its exact shown spot.
   */
  private fun computeBallDragPos(drag: DragState, lay: BoardLayout): Offset {
    val srcRect = lay.rects[drag.fromIdx]
    val hoverIdx = drag.hoverIdx
    if (hoverIdx in lay.rects.indices && hoverIdx != drag.fromIdx && canMoveIdx(drag.fromIdx, hoverIdx)) {
      val dstRect = lay.rects[hoverIdx]
      return Offset(dstRect.x + dstRect.w / 2f, dstRect.y - dstRect.itemR * 1.15f)
    }
    val minX = lay.rects.minOf { it.x + it.w / 2f }
    val maxX = lay.rects.maxOf { it.x + it.w / 2f }
    val rowTops = lay.rects.map { it.y }.distinct().sorted()
    val minRailY = max(topReserve + srcRect.itemR * 1.1f, rowTops.first() - srcRect.itemR * 1.2f)
    val maxRailY = rowTops.last() - srcRect.itemR * 1.2f
    val clampedX = drag.currentPos.x.coerceIn(minX, maxX)
    val clampedY = if (rowTops.size >= 2) {
      drag.currentPos.y.coerceIn(minRailY, maxRailY)
    } else {
      minRailY
    }
    return Offset(clampedX, clampedY)
  }

  /**
   * Chooses which side of the destination bottle the pouring bottle docks on,
   * guaranteeing edge bottles always tilt inward inside the screen.
   */
  private fun pourDirection(srcRect: TubeRect, dstRect: TubeRect): Float {
    val srcCx = srcRect.x + srcRect.w / 2f
    val dstCx = dstRect.x + dstRect.w / 2f
    val clearance = srcRect.h * 0.90f
    if (dstCx - clearance < 14f) return -1f
    if (dstCx + clearance > boardWidth - 14f) return 1f
    return if (dstCx >= srcCx) 1f else -1f
  }

  private fun androidx.compose.ui.graphics.drawscope.DrawScope.drawGuideRoute(
    fromRect: TubeRect,
    toRect: TubeRect,
    color: Color,
    isPour: Boolean,
    time: Float
  ) {
    val sx = fromRect.x + fromRect.w / 2f
    val sy = fromRect.y - (if (isPour) 26f else fromRect.itemR * 1.15f)
    val ex = toRect.x + toRect.w / 2f
    val ey = toRect.y - 16f
    val laneY = max(topReserve + 18f, min(sy, ey) - max(28f, min(58f, abs(ex - sx) * 0.16f)))
    val guide = Path().apply {
      moveTo(sx, sy)
      if (isPour) {
        quadraticTo((sx + ex) / 2f, laneY, ex, ey)
      } else {
        lineTo(sx, laneY)
        lineTo(ex, laneY)
        lineTo(ex, ey)
      }
    }
    val dash = PathEffect.dashPathEffect(floatArrayOf(12f, 9f), -time * 65f)
    drawPath(guide, color.copy(alpha = 0.85f), style = Stroke(width = 4.5f, cap = StrokeCap.Round, pathEffect = dash))
    drawCircle(color, 7f, Offset(ex, ey))
    drawCircle(Color.White, 3.2f, Offset(ex, ey))
  }

  private fun markInvalid(idx: Int) {
    if (idx in tubeShakes.indices) {
      tubeShakes[idx] = 1f
      tubeInvalidFlash[idx] = 1f
    }
    audio.playInvalid()
  }

  fun onPointerDown(pos: Offset, eventTimeNs: Long = System.nanoTime()): Boolean {
    if (won || lost) return false
    handledOnDown = false
    if (activeAnim != null) {
      finishActiveAnimImmediately()
      if (won || lost) return false
    }
    val hit = hitTestTube(pos, preferValidForIdx = selectedIdx)
    if (hit < 0) {
      dragState = null
      pendingTapIdx = -1
      // Immediately put down & play tap sound on ACTION_DOWN when touching empty background
      if (selectedIdx != -1) {
        selectedIdx = -1
        audio.playTap()
        handledOnDown = true
      }
      return true
    }

    pendingTapIdx = hit
    pendingTapPos = pos

    // Case 1: Nothing selected yet -> lift & play sound INSTANTLY on finger-down (0ms wait for finger-up!)
    if (selectedIdx == -1) {
      if (tubes[hit].isEmpty() || completedFlags[hit]) {
        markInvalid(hit)
        dragState = null
        handledOnDown = true
        return true
      }
      selectedIdx = hit
      selectLift = 0f
      audio.playPick()
      dragState = DragState(
        fromIdx = hit,
        startPos = pos,
        currentPos = pos,
        startTimeNs = eventTimeNs,
        autoSelectedByDrag = true
      )
      return true
    }

    // Case 2: Touching the already-lifted tube -> keep drag ready; ACTION_UP toggles it down if not dragged
    if (selectedIdx == hit) {
      dragState = DragState(
        fromIdx = hit,
        startPos = pos,
        currentPos = pos,
        startTimeNs = eventTimeNs,
        autoSelectedByDrag = false
      )
      return true
    }

    // Case 3: Another tube is ALREADY lifted and user touches a different tube -> execute/reject INSTANTLY on ACTION_DOWN!
    dragState = null
    handledOnDown = true
    if (!canMoveIdx(selectedIdx, hit)) {
      markInvalid(hit)
      return true
    }
    executeMove(selectedIdx, hit)
    return true
  }

  fun onPointerMove(pos: Offset, touchSlopPx: Float) {
    val drag = dragState ?: return
    drag.currentPos = pos
    if (!drag.active) {
      // Firm drag threshold so quick taps with slight thumb roll NEVER become accidental drags
      val dragThreshold = max(touchSlopPx * 1.15f, 34f)
      val moved = hypot(pos.x - drag.startPos.x, pos.y - drag.startPos.y)
      if (moved >= dragThreshold) {
        drag.active = true
        if (selectedIdx != drag.fromIdx) {
          selectedIdx = drag.fromIdx
          drag.autoSelectedByDrag = true
          selectLift = 0f
          audio.playPick()
        }
      }
    }
    if (drag.active) {
      drag.hoverIdx = findBestDropTarget(pos, drag.fromIdx)
    }
    frameTick++
  }

  fun onPointerUp(pos: Offset, eventTimeNs: Long = System.nanoTime()) {
    if (won || lost) {
      dragState = null
      pendingTapIdx = -1
      handledOnDown = false
      return
    }
    if (handledOnDown) {
      handledOnDown = false
      dragState = null
      pendingTapIdx = -1
      return
    }
    val drag = dragState
    val tapIdx = pendingTapIdx
    val tapStartPos = pendingTapPos
    dragState = null
    pendingTapIdx = -1

    if (drag != null && drag.active) {
      val lay = layout
      val releasedHover = drag.hoverIdx
      val foundIdx = findBestDropTarget(pos, drag.fromIdx)
      // Trust the live valid hover target if the finger lifted right on/near it (avoids ACTION_UP micro-jump misses)
      val dropIdx = when {
        foundIdx != -1 && foundIdx != drag.fromIdx && canMoveIdx(drag.fromIdx, foundIdx) -> foundIdx
        releasedHover in tubes.indices && releasedHover != drag.fromIdx && canMoveIdx(drag.fromIdx, releasedHover) &&
          hypot(pos.x - drag.currentPos.x, pos.y - drag.currentPos.y) < 64f -> releasedHover
        else -> foundIdx
      }
      val elapsedMs = (eventTimeNs - drag.startTimeNs) / 1_000_000L
      if (dropIdx != -1 && dropIdx != drag.fromIdx) {
        if (!canMoveIdx(drag.fromIdx, dropIdx)) {
          markInvalid(dropIdx)
          // Keep source tube/bottle lifted so player can immediately tap a valid tube
          selectedIdx = drag.fromIdx
          return
        }
        val startVisual = if (!mode.pourMode && lay != null) {
          computeBallDragPos(drag, lay)
        } else {
          null
        }
        executeMove(drag.fromIdx, dropIdx, customStartPos = startVisual)
        return
      }
      // Released back on the same tube:
      //  - If this touch just lifted it on ACTION_DOWN, KEEP it lifted!
      //  - If it was already lifted before this tap, toggle it cleanly down.
      if (elapsedMs < 260L || dropIdx == drag.fromIdx) {
        val hit = hitTestTube(pos, preferValidForIdx = selectedIdx).let { if (it >= 0) it else drag.fromIdx }
        if (hit >= 0) {
          if (hit == drag.fromIdx && drag.autoSelectedByDrag) {
            selectedIdx = drag.fromIdx
          } else {
            onTubeTapped(hit)
          }
          return
        }
      }
      // Released on empty background after a long drag — gently set down
      selectedIdx = -1
      audio.playTap()
      return
    }

    // No drag happened:
    // If this touch ALREADY lifted the tube on ACTION_DOWN, keep it lifted cleanly!
    if (drag != null && drag.autoSelectedByDrag) {
      selectedIdx = drag.fromIdx
      return
    }
    var hit = hitTestTube(pos, preferValidForIdx = selectedIdx)
    if (hit < 0 && tapIdx in tubes.indices && hypot(pos.x - tapStartPos.x, pos.y - tapStartPos.y) < 96f) {
      hit = tapIdx
    }
    if (hit < 0) {
      if (selectedIdx != -1) {
        selectedIdx = -1
        audio.playTap()
      }
      return
    }
    onTubeTapped(hit)
  }

  fun onPointerCancel() {
    dragState = null
    pendingTapIdx = -1
    handledOnDown = false
  }

  private fun onTubeTapped(idx: Int) {
    if (selectedIdx == -1) {
      if (tubes[idx].isEmpty() || completedFlags[idx]) {
        markInvalid(idx)
        return
      }
      selectedIdx = idx
      selectLift = 0f
      audio.playPick()
      return
    }
    if (selectedIdx == idx) {
      selectedIdx = -1
      audio.playTap()
      return
    }
    if (!canMoveIdx(selectedIdx, idx)) {
      markInvalid(idx)
      // Keep the lifted bottle UP so the user can just tap the correct bottle right away!
      return
    }
    executeMove(selectedIdx, idx)
  }

  private fun executeMove(fromIdx: Int, toIdx: Int, customStartPos: Offset? = null) {
    val count = moveCountIdx(fromIdx, toIdx)
    if (count <= 0) return
    if (mode.timed && !timerStarted) timerStarted = true

    hintMove = null
    undoStack.add(
      GameSnapshot(
        tubes = tubes.map { it.toList() },
        revealed = revealed.map { it.toList() },
        moves = movesCount,
        completed = completedFlags.toList()
      )
    )

    val movingColor = tubes[fromIdx].last()
    val dstLenBefore = tubes[toIdx].size
    if (mode.artMode && toIdx == artTubeIdx && dstLenBefore == 0) {
      artTargetColor = movingColor
    }
    movesCount++
    selectedIdx = -1
    selectLift = 0f

    val lay = layout ?: return
    val srcRect = lay.rects[fromIdx]
    if (mode.pourMode) {
      repeat(count) { tubes[fromIdx].removeAt(tubes[fromIdx].lastIndex) }
      if (mode.artMode && fromIdx == artTubeIdx && tubes[fromIdx].isEmpty()) {
        artTargetColor = artSculpture.targetColor
      }
      val dur = 0.20f + count * 0.085f
      val startCx = customStartPos?.x ?: (srcRect.x + srcRect.w / 2f)
      val startCy = customStartPos?.y ?: (srcRect.y + srcRect.h / 2f - 18f)
      val startRot = if (customStartPos != null) {
        ((customStartPos.x - (srcRect.x + srcRect.w / 2f)) / 240f).coerceIn(-0.4f, 0.4f)
      } else 0f
      activeAnim = MoveAnim.Pour(
        fromIdx = fromIdx,
        toIdx = toIdx,
        colorId = movingColor,
        count = count,
        dstLenBefore = dstLenBefore,
        startCenterX = startCx,
        startCenterY = startCy,
        startRotRad = startRot,
        soundStarted = true,
        dur = dur
      )
      // Start liquid sound immediately on touch so there is zero lag
      audio.playPour(dur * 0.72f)
    } else {
      tubes[fromIdx].removeAt(tubes[fromIdx].lastIndex)
      if (mode.mystery) {
        revealed[fromIdx].removeAt(revealed[fromIdx].lastIndex)
        checkRevealTop(fromIdx)
      }
      val dstRect = lay.rects[toIdx]
      val startX = customStartPos?.x ?: (srcRect.x + srcRect.w / 2f)
      val startY = customStartPos?.y ?: (srcRect.y - srcRect.itemR * 1.05f)
      val directDrop = customStartPos != null && abs(startX - (dstRect.x + dstRect.w / 2f)) < dstRect.w * 0.65f
      activeAnim = MoveAnim.Ball(
        fromIdx = fromIdx,
        toIdx = toIdx,
        colorId = movingColor,
        toSlot = dstLenBefore,
        startX = startX,
        startY = startY,
        directDrop = directDrop,
        dur = if (directDrop) 0.14f else 0.21f
      )
    }
  }

  private fun checkRevealTop(tubeIdx: Int) {
    if (!mode.mystery) return
    val t = tubes[tubeIdx]
    if (t.isEmpty()) return
    val top = t.lastIndex
    if (!revealed[tubeIdx][top]) {
      revealed[tubeIdx][top] = true
      revealAnims.add(RevealAnim(tubeIdx, top))
      audio.playReveal()
      layout?.rects?.getOrNull(tubeIdx)?.let { r ->
        val pos = GameCanvasRenderer.itemSlotPos(r, top, capacity)
        spawnBurst(pos.x, pos.y, GameConfig.colorSpec(t[top]).color, 10)
      }
      updateUnrevealedFlag()
    }
  }

  private fun checkTubeComplete(tubeIdx: Int) {
    val t = tubes[tubeIdx]
    if (!completedFlags[tubeIdx] && GameSolver.isTubeComplete(t, capacity)) {
      completedFlags[tubeIdx] = true
      tubeCaps[tubeIdx] = 0.01f
      val col = GameConfig.colorSpec(t[0]).color
      audio.playTubeComplete()
      val r = layout?.rects?.getOrNull(tubeIdx)
      if (r != null) spawnBurst(r.x + r.w / 2f, r.y + 8f, col, 20)

      if (mode.timed && !won && !lost) {
        comboCount = if (lastCompleteAt > 0f && simTime - lastCompleteAt <= GameConfig.RUSH_COMBO_WINDOW_SEC) comboCount + 1 else 1
        lastCompleteAt = simTime
        val bonus = GameConfig.RUSH_TUBE_BONUS_SEC
        timeLeft = (timeLeft + bonus).coerceAtMost(timeTotal)
        if (r != null) {
          floatTexts.add(FloatText(r.x + r.w / 2f, r.y - 18f, "+${bonus}s", Color(0xFF2EE59D)))
          if (comboCount >= 2) {
            audio.playCombo(comboCount)
            floatTexts.add(FloatText(r.x + r.w / 2f, r.y - 52f, "Combo x$comboCount!", Color(0xFFFFD60A)))
          }
        }
      }
    }
  }

  private fun checkBoardOutcome() {
    val analysis = GameSolver.analyzeBoard(tubes, mode.pourMode, capacity, artTubeIdx, artTargetColor)
    if (analysis.isWon && !won) {
      won = true
      hintMove = null
      selectedIdx = -1
      dragState = null
      val stars = if (mode.timed) {
        val ratio = if (timeTotal > 0f) timeLeft / timeTotal else 0f
        when {
          ratio >= GameConfig.RUSH_STAR3_RATIO -> 3
          ratio >= GameConfig.RUSH_STAR2_RATIO -> 2
          else -> 1
        }
      } else {
        when {
          movesCount <= parMoves -> 3
          movesCount <= ceil(parMoves * 1.38).toInt() -> 2
          else -> 1
        }
      }
      audio.playLevelWin()
      pendingWinResult = WinResult(mode.id, level, stars, movesCount, parMoves)
      pendingWinTriggerAt = simTime + 0.42f
    } else if (!analysis.hasMoves && !won && !lost) {
      onNoMoves()
    }
  }

  fun undo(): String {
    if (won || lost) return "blocked"
    if (activeAnim != null) finishActiveAnimImmediately()
    if (won || lost) return "blocked"
    if (undoStack.isEmpty()) return "empty"
    if (undosLeft <= 0) return "no_undos"
    val snap = undoStack.removeAt(undoStack.lastIndex)
    tubes = snap.tubes.map { it.toMutableList() }.toMutableList()
    revealed = snap.revealed.map { it.toMutableList() }.toMutableList()
    movesCount = snap.moves
    completedFlags = snap.completed.toMutableList()
    tubeCaps = completedFlags.map { if (it) 1f else 0f }.toMutableList()
    if (mode.artMode && artTubeIdx in tubes.indices) {
      artTargetColor = tubes[artTubeIdx].lastOrNull() ?: artSculpture.targetColor
    }
    undosLeft--
    selectedIdx = -1
    dragState = null
    pendingTapIdx = -1
    hintMove = null
    updateUnrevealedFlag()
    audio.playTap()
    return "ok"
  }

  fun addUndos(count: Int) {
    undosLeft += count
  }

  fun addExtraTube(): Boolean {
    if (extraTubeUsed || won || lost) return false
    if (activeAnim != null) finishActiveAnimImmediately()
    extraTubeUsed = true
    val insertIdx = if (mode.artMode && artTubeIdx >= 0) artTubeIdx else tubes.size
    tubes.add(insertIdx, mutableListOf())
    revealed.add(insertIdx, mutableListOf())
    tubeShakes.add(insertIdx, 0f)
    tubeInvalidFlash.add(insertIdx, 0f)
    tubeWobbles.add(insertIdx, 0f)
    tubeLandBounce.add(insertIdx, 0f)
    completedFlags.add(insertIdx, false)
    tubeCaps.add(insertIdx, 0f)
    if (mode.artMode && artTubeIdx >= 0) artTubeIdx++
    selectedIdx = -1
    dragState = null
    pendingTapIdx = -1
    hintMove = null
    recomputeLayout()
    layout?.rects?.getOrNull(insertIdx)?.let { spawnBurst(it.x + it.w / 2f, it.y + it.h / 2f, Color(0xFF2EE59D), 14) }
    audio.playTubeComplete()
    return true
  }

  fun showHint(): Boolean {
    if (won || lost) return false
    if (activeAnim != null) finishActiveAnimImmediately()
    selectedIdx = -1
    dragState = null
    pendingTapIdx = -1
    val mv = GameSolver.findHintMove(tubes, mode.pourMode, capacity, artTubeIdx, artTargetColor)
    if (mv == null) {
      onNoMoves()
      return false
    }
    hintMove = mv
    audio.playTap()
    return true
  }

  fun revealAll(): Boolean {
    if (!mode.mystery || won || lost) return false
    var revealedAny = false
    for (i in tubes.indices) {
      for (s in tubes[i].indices) {
        if (!revealed[i][s]) {
          revealed[i][s] = true
          revealAnims.add(RevealAnim(i, s))
          revealedAny = true
        }
      }
    }
    if (revealedAny) {
      updateUnrevealedFlag()
      audio.playTubeComplete()
    }
    return revealedAny
  }

  fun addTimeSeconds(sec: Int) {
    timeLeft = (timeLeft + sec).coerceAtMost(timeTotal)
    lost = false
    timerStarted = true
    lastTickSec = -1
    floatTexts.add(FloatText(boardWidth / 2f, topReserve + 40f, "+${sec}s", Color(0xFF2EE59D)))
    audio.playCoin()
  }

  private fun spawnBurst(x: Float, y: Float, color: Color, count: Int) {
    repeat(count) { i ->
      val ang = (PI * 2.0 * i / count) + (Random.nextFloat() - 0.5f) * 0.4f
      val spd = 90f + Random.nextFloat() * 190f
      particles.add(
        Particle(
          x = x, y = y,
          vx = (cos(ang) * spd).toFloat(),
          vy = (sin(ang) * spd - 80f).toFloat(),
          size = 4f + Random.nextFloat() * 5f,
          color = when { i % 3 == 0 -> Color.White; i % 2 == 0 -> Color(0xFFFFD60A); else -> color },
          maxLife = 0.55f + Random.nextFloat() * 0.35f,
          gravity = 320f
        )
      )
    }
  }

  private fun spawnSplash(x: Float, y: Float, color: Color) {
    repeat(3) {
      particles.add(
        Particle(
          x = x + (Random.nextFloat() - 0.5f) * 12f,
          y = y,
          vx = (Random.nextFloat() - 0.5f) * 120f,
          vy = -55f - Random.nextFloat() * 95f,
          size = 3f + Random.nextFloat() * 3.2f,
          color = if (Random.nextFloat() < 0.25f) Color.White else color,
          maxLife = 0.30f + Random.nextFloat() * 0.18f,
          gravity = 430f
        )
      )
    }
  }

  fun step(dt: Float) {
    simTime += dt

    if (pendingWinTriggerAt > 0f && simTime >= pendingWinTriggerAt) {
      val res = pendingWinResult
      pendingWinTriggerAt = -1f
      pendingWinResult = null
      if (res != null) onWin(res)
    }

    if (selectedIdx != -1) {
      selectLift = (selectLift + dt * 7.5f).coerceAtMost(1f)
    } else {
      selectLift = (selectLift - dt * 8.5f).coerceAtLeast(0f)
    }

    if (mode.timed && timerStarted && !won && !lost) {
      timeLeft = (timeLeft - dt).coerceAtLeast(0f)
      if (timeLeft <= 10f && timeLeft > 0f) {
        val sec = ceil(timeLeft).toInt()
        if (sec != lastTickSec) {
          lastTickSec = sec
          audio.playTick()
        }
      }
      if (timeLeft <= 0f) {
        lost = true
        selectedIdx = -1
        dragState = null
        activeAnim = null
        audio.playInvalid()
        onTimeUp()
      }
    }

    for (i in tubes.indices) {
      if (tubeShakes[i] > 0f) tubeShakes[i] = (tubeShakes[i] - dt * 4.2f).coerceAtLeast(0f)
      if (tubeInvalidFlash[i] > 0f) tubeInvalidFlash[i] = (tubeInvalidFlash[i] - dt * 2.8f).coerceAtLeast(0f)
      if (tubeWobbles[i] > 0f) tubeWobbles[i] = (tubeWobbles[i] - dt * 1.4f).coerceAtLeast(0f)
      if (tubeLandBounce[i] > 0f) tubeLandBounce[i] = (tubeLandBounce[i] - dt * 4.5f).coerceAtLeast(0f)
      if (completedFlags[i] && tubeCaps[i] < 1f) tubeCaps[i] = (tubeCaps[i] + dt * 4.4f).coerceAtMost(1f)
    }

    revealAnims.forEach { it.t += dt }
    revealAnims.removeAll { it.t >= it.dur }

    val anim = activeAnim
    if (anim != null) {
      anim.t += dt
      val p = (anim.t / anim.dur).coerceIn(0f, 1f)
      when (anim) {
        is MoveAnim.Ball -> {
          if (!anim.soundStarted && p >= 0.82f) {
            anim.soundStarted = true
            audio.playDrop()
          }
          if (p >= 1f) {
            tubes[anim.toIdx].add(anim.colorId)
            if (mode.mystery) revealed[anim.toIdx].add(true)
            tubeLandBounce[anim.toIdx] = 1f
            activeAnim = null
            if (!anim.soundStarted) {
              anim.soundStarted = true
              audio.playDrop()
            }
            checkTubeComplete(anim.toIdx)
            checkBoardOutcome()
          }
        }
        is MoveAnim.Pour -> {
          if (!anim.soundStarted && p >= 0.02f) {
            anim.soundStarted = true
            audio.playPour(anim.dur * 0.72f)
          }
          val dstRect = layout?.rects?.getOrNull(anim.toIdx)
          // Stream touches liquid surface between p = 0.30..0.78
          if (p in 0.30f..0.78f && dstRect != null) {
            tubeWobbles[anim.toIdx] = (tubeWobbles[anim.toIdx] + dt * 4.8f).coerceAtMost(1f)
            if (anim.t - anim.lastSplash > 0.055f) {
              anim.lastSplash = anim.t
              val fillFrac = ((p - 0.30f) / 0.48f).coerceIn(0f, 1f)
              val surfY = if (mode.artMode && anim.toIdx == artTubeIdx) {
                dstRect.y + dstRect.h * 0.88f - ((anim.dstLenBefore + anim.count * fillFrac) / capacity) * (dstRect.h * 0.54f)
              } else {
                val innerH = dstRect.h - max(18f, dstRect.h * 0.14f)
                dstRect.y + dstRect.h - 4f - ((anim.dstLenBefore + anim.count * fillFrac) / capacity) * innerH
              }
              spawnSplash(dstRect.x + dstRect.w / 2f, surfY, GameConfig.colorSpec(anim.colorId).color)
            }
          }
          if (p >= 1f) {
            repeat(anim.count) { tubes[anim.toIdx].add(anim.colorId) }
            tubeWobbles[anim.toIdx] = 0.9f
            activeAnim = null
            checkTubeComplete(anim.toIdx)
            checkBoardOutcome()
          }
        }
      }
    }

    particles.forEach { pt ->
      pt.life += dt
      pt.vy += pt.gravity * dt
      pt.x += pt.vx * dt
      pt.y += pt.vy * dt
    }
    particles.removeAll { it.life >= it.maxLife }

    floatTexts.forEach { ft ->
      ft.life += dt
      ft.y -= dt * 48f
    }
    floatTexts.removeAll { it.life >= it.maxLife }

    frameTick++
  }

  private fun revealScale(tubeIdx: Int, slotIdx: Int): Triple<Float, Float, Boolean>? {
    val a = revealAnims.find { it.tubeIdx == tubeIdx && it.slotIdx == slotIdx } ?: return null
    val p = (a.t / a.dur).coerceIn(0f, 1f)
    return if (p < 0.45f) {
      Triple((1f - p * 1.9f).coerceAtLeast(0.05f), 1f + p * 0.15f, true)
    } else {
      val pop = easeOutBack((p - 0.45f) / 0.55f)
      Triple(pop.coerceAtLeast(0.05f), 0.9f + pop * 0.1f, false)
    }
  }

  fun render(scope: androidx.compose.ui.graphics.drawscope.DrawScope, colorBlind: Boolean) {
    // Reading frameTick drives smooth 60fps redraws
    @Suppress("UNUSED_VARIABLE")
    val tick = frameTick
    with(scope) {
      if (mode.artMode) {
        drawArtBackground(skin.id, GameConfig.colorSpec(artTargetColor).color, simTime)
      } else {
        drawSkinBackground(skin.id, simTime)
      }
      val lay = layout ?: return
      val anim = activeAnim
      val pouringSrc = (anim as? MoveAnim.Pour)?.fromIdx ?: -1
      val activeDrag = dragState?.takeIf { it.active }
      val highlightFrom = activeDrag?.fromIdx ?: selectedIdx

      for (i in tubes.indices) {
        if (i == pouringSrc) continue
        val r = lay.rects[i]
        val shakeX = if (tubeShakes[i] > 0f) sin(tubeShakes[i] * PI * 6).toFloat() * 10f * tubeShakes[i] else 0f
        val isSelected = (selectedIdx == i && activeDrag == null) || (mode.pourMode && activeDrag?.fromIdx == i)
        val bottleLiftY = if (mode.pourMode && isSelected && i != artTubeIdx) {
          -liftOffsetPx(i, r) * easeOutBack(selectLift.coerceAtLeast(if (activeDrag?.fromIdx == i) 1f else 0f))
        } else 0f
        val tx = r.x + shakeX
        val ty = r.y + bottleLiftY
        val isValidTarget = highlightFrom in tubes.indices && i != highlightFrom && canMoveIdx(highlightFrom, i)
        val isHoverTarget = activeDrag?.hoverIdx == i

        if (mode.artMode && i == artTubeIdx) {
          var partialFill: Float? = null
          var activeArtColor = tubes[i].lastOrNull() ?: artSculpture.targetColor
          if (anim is MoveAnim.Pour && i == anim.toIdx) {
            val p = (anim.t / anim.dur).coerceIn(0f, 1f)
            val fillProg = ((p - 0.30f) / 0.48f).coerceIn(0f, 1f)
            if (fillProg > 0f) {
              partialFill = anim.count * fillProg
              activeArtColor = anim.colorId
            }
          }
          drawArtSculpture(
            sculpture = artSculpture,
            rect = TubeRect(tx, ty, r.w, r.h, r.itemR),
            fillUnits = tubes[i].size,
            cap = capacity,
            skinId = skin.id,
            time = simTime,
            wobble = tubeWobbles[i],
            validTarget = isValidTarget,
            hoverTarget = isHoverTarget,
            invalidFlash = tubeInvalidFlash[i],
            partialFillOverride = partialFill,
            liquidColorId = activeArtColor
          )
          continue
        }

        if (mode.artMode) {
          var layers: List<Int> = tubes[i]
          var topOv: Float? = null
          if (anim is MoveAnim.Pour && i == anim.toIdx) {
            val p = (anim.t / anim.dur).coerceIn(0f, 1f)
            val fillProg = ((p - 0.30f) / 0.48f).coerceIn(0f, 1f)
            if (fillProg > 0f) {
              val mList = tubes[i].toMutableList()
              val added = anim.count * fillProg
              val full = floor(added).toInt()
              val part = added - full
              repeat(full) { mList.add(anim.colorId) }
              if (part > 0.02f) {
                mList.add(anim.colorId)
                topOv = part
              }
              layers = mList
            }
          }
          drawPotionVial(
            x = tx,
            y = ty,
            w = r.w,
            h = r.h,
            cap = capacity,
            layers = layers,
            skinId = skin.id,
            time = simTime,
            wobble = tubeWobbles[i],
            selected = isSelected,
            completed = completedFlags[i],
            capProgress = easeOutBack(tubeCaps[i].coerceIn(0f, 1f)),
            validTarget = isValidTarget,
            hoverTarget = isHoverTarget,
            invalidFlash = tubeInvalidFlash[i],
            colorBlind = colorBlind,
            topFillOverride = topOv
          )
          continue
        }

        drawContainerBack(tx, ty, r.w, r.h, skin.id)

        if (mode.pourMode) {
          var layers: List<Int> = tubes[i]
          var topOv: Float? = null
          if (anim is MoveAnim.Pour && i == anim.toIdx) {
            val p = (anim.t / anim.dur).coerceIn(0f, 1f)
            // Liquid starts rising only once falling stream reaches target surface (p = 0.30)
            val fillProg = ((p - 0.30f) / 0.48f).coerceIn(0f, 1f)
            if (fillProg > 0f) {
              val mList = tubes[i].toMutableList()
              val added = anim.count * fillProg
              val full = floor(added).toInt()
              val part = added - full
              repeat(full) { mList.add(anim.colorId) }
              if (part > 0.02f) {
                mList.add(anim.colorId)
                topOv = part
              }
              layers = mList
            }
          }
          drawLiquidLayers(tx, ty, r.w, r.h, capacity, layers, skin.id, simTime, tubeWobbles[i], colorBlind, topOv)
        } else {
          val items = tubes[i]
          val bounceAmt = tubeLandBounce[i]
          for (s in items.indices) {
            val isDraggingBall = activeDrag != null && i == activeDrag.fromIdx && s == items.lastIndex
            if (isDraggingBall) continue
            val pos = GameCanvasRenderer.itemSlotPos(TubeRect(tx, ty, r.w, r.h, r.itemR), s, capacity)
            val lifted = isSelected && s == items.lastIndex
            val landSquash = if (bounceAmt > 0f && s == items.lastIndex) sin(bounceAmt * PI).toFloat() else 0f
            val y = if (lifted) {
              val targetY = ty - r.itemR * 1.15f + sin(simTime * 5f) * 3f
              pos.y + (targetY - pos.y) * easeOutBack(selectLift)
            } else {
              pos.y - landSquash * 4f
            }
            val rev = revealScale(i, s)
            val hidden = rev?.third ?: (mode.mystery && !revealed[i][s])
            drawItem(
              cx = pos.x,
              cy = y,
              r = r.itemR,
              colorId = items[s],
              skinId = skin.id,
              hidden = hidden,
              scaleX = (rev?.first ?: 1f) * (1f + landSquash * 0.10f),
              scaleY = (rev?.second ?: 1f) * (1f - landSquash * 0.10f),
              colorBlind = colorBlind
            )
          }
        }

        drawContainerFront(
          x = tx,
          y = ty,
          w = r.w,
          h = r.h,
          skinId = skin.id,
          selected = isSelected,
          completed = completedFlags[i],
          capProgress = easeOutBack(tubeCaps[i].coerceIn(0f, 1f)),
          time = simTime,
          validTarget = isValidTarget,
          hoverTarget = isHoverTarget,
          invalidFlash = tubeInvalidFlash[i]
        )
      }

      // Live fixed-route preview while dragging a fluid bottle (bottle stays cleanly anchored in its slot)
      if (activeDrag != null && mode.pourMode) {
        val hoverIdx = activeDrag.hoverIdx
        if (hoverIdx in lay.rects.indices && hoverIdx != activeDrag.fromIdx) {
          val canDrop = canMoveIdx(activeDrag.fromIdx, hoverIdx)
          val guideColor = if (canDrop) Color(0xFF2EE59D) else Color(0xFFFF4D6D)
          drawGuideRoute(lay.rects[activeDrag.fromIdx], lay.rects[hoverIdx], guideColor, isPour = true, time = simTime)
        }
      }

      // Live rail-locked dragged ball (never roams off the board — snaps straight above hovered valid tube!)
      if (activeDrag != null && !mode.pourMode) {
        val srcItems = tubes[activeDrag.fromIdx]
        if (srcItems.isNotEmpty()) {
          val srcRect = lay.rects[activeDrag.fromIdx]
          val colorId = srcItems.last()
          val colorSpec = GameConfig.colorSpec(colorId).color
          val hoverIdx = activeDrag.hoverIdx
          val hasValidHover = hoverIdx in lay.rects.indices &&
            hoverIdx != activeDrag.fromIdx &&
            canMoveIdx(activeDrag.fromIdx, hoverIdx)

          val visualPos = computeBallDragPos(activeDrag, lay)
          val bx = visualPos.x
          val by = visualPos.y
          if (hasValidHover) {
            val dstRect = lay.rects[hoverIdx]
            val slotPos = GameCanvasRenderer.itemSlotPos(dstRect, tubes[hoverIdx].size, capacity)
            // Vertical drop guide pointing straight into exact landing slot
            drawLine(
              color = Color(0xFF2EE59D),
              start = Offset(bx, by + dstRect.itemR * 0.6f),
              end = Offset(bx, slotPos.y),
              strokeWidth = 4f,
              cap = StrokeCap.Round,
              pathEffect = PathEffect.dashPathEffect(floatArrayOf(9f, 8f), -simTime * 55f)
            )
            drawCircle(Color(0x552EE59D), dstRect.itemR * 0.65f, slotPos, style = Stroke(3f))
            drawGuideRoute(srcRect, dstRect, Color(0xFF2EE59D), isPour = false, time = simTime)
          }
          drawCircle(Color(0x38000000), srcRect.itemR * 0.88f, Offset(bx, by + 9f))
          drawItem(
            cx = bx,
            cy = by,
            r = srcRect.itemR * 1.08f,
            colorId = colorId,
            skinId = skin.id,
            hidden = false,
            colorBlind = colorBlind
          )
          drawCircle(colorSpec.copy(alpha = 0.25f), srcRect.itemR * 1.22f, Offset(bx, by), style = Stroke(2.2f))
        }
      }

      // Pouring tilted bottle + realistic falling stream locked to a fixed screen-safe dock!
      if (anim is MoveAnim.Pour) {
        val srcRect = lay.rects[anim.fromIdx]
        val dstRect = lay.rects[anim.toIdx]
        val p = (anim.t / anim.dur).coerceIn(0f, 1f)
        val col = GameConfig.colorSpec(anim.colorId).color
        val dstCx = dstRect.x + dstRect.w / 2f
        val dir = pourDirection(srcRect, dstRect)

        val pourAngleBase = 1.02f // ~58.5 deg
        val pourAngle = when {
          p < 0.24f -> dir * pourAngleBase * easeInOutCubic(p / 0.24f)
          p <= 0.78f -> dir * (pourAngleBase + sin(((p - 0.24f) / 0.54f) * PI).toFloat() * 0.22f)
          else -> dir * pourAngleBase * (1f - easeInOutCubic((p - 0.78f) / 0.22f))
        }

        // Exact lower mouth-lip local coordinates in bottle space (relative to bottle center)
        val lipLocalX = dir * srcRect.w * 0.36f
        val lipLocalY = -srcRect.h * 0.50f
        fun lipOffset(angle: Float): Offset {
          val ca = cos(angle)
          val sa = sin(angle)
          return Offset(lipLocalX * ca - lipLocalY * sa, lipLocalX * sa + lipLocalY * ca)
        }

        // Target mouth-lip point aimed straight into the destination tube or sculpture crown neck
        val pouringToArt = mode.artMode && anim.toIdx == artTubeIdx
        val targetLipX = if (pouringToArt) dstCx - dir * 6f else dstCx - dir * dstRect.w * 0.06f
        val targetLipY = if (pouringToArt) {
          max(topReserve + 14f, dstRect.y - max(18f, dstRect.h * 0.08f))
        } else {
          max(topReserve + 20f, dstRect.y - max(22f, dstRect.h * 0.14f))
        }
        val targetLipOffset = lipOffset(pourAngleBase * dir)
        val hoverBx = targetLipX - targetLipOffset.x
        val hoverBy = targetLipY - targetLipOffset.y

        val bx: Float
        val by: Float
        val rotRad: Float
        when {
          p < 0.24f -> {
            val e = easeInOutCubic(p / 0.24f)
            bx = anim.startCenterX + (hoverBx - anim.startCenterX) * e
            by = anim.startCenterY + (hoverBy - anim.startCenterY) * e
            rotRad = anim.startRotRad + (pourAngleBase * dir - anim.startRotRad) * e
          }
          p <= 0.78f -> {
            rotRad = pourAngle
            val curLipOff = lipOffset(rotRad)
            // Keep the pouring lip locked directly over the destination tube mouth!
            bx = targetLipX - curLipOff.x
            by = targetLipY - curLipOff.y
          }
          else -> {
            val e = easeInOutCubic((p - 0.78f) / 0.22f)
            val endCx = srcRect.x + srcRect.w / 2f
            val endCy = srcRect.y + srcRect.h / 2f
            bx = hoverBx + (endCx - hoverBx) * e
            by = hoverBy + (endCy - hoverBy) * e
            rotRad = pourAngle
          }
        }

        // Draw animated pouring stream behind bottle lip so it exits naturally from the rim
        if (p in 0.22f..0.85f) {
          val curLip = lipOffset(rotRad)
          val rimX = bx + curLip.x
          val rimY = by + curLip.y
          val fillProg = ((p - 0.30f) / 0.48f).coerceIn(0f, 1f)
          val surfaceY = if (pouringToArt) {
            dstRect.y + dstRect.h * 0.88f - ((anim.dstLenBefore + anim.count * fillProg) / capacity) * (dstRect.h * 0.54f)
          } else {
            val innerH = dstRect.h - max(18f, dstRect.h * 0.14f)
            dstRect.y + dstRect.h - 4f - ((anim.dstLenBefore + anim.count * fillProg) / capacity) * innerH
          }

          // Head grows down (0.22..0.30); tail drops down after spout stops (0.76..0.85)
          val headFrac = ((p - 0.22f) / 0.08f).coerceIn(0f, 1f)
          val tailFrac = ((p - 0.76f) / 0.09f).coerceIn(0f, 1f)
          val startY = rimY + (surfaceY - rimY) * tailFrac
          val endY = rimY + (surfaceY - rimY) * headFrac
          val streamX = rimX + (dstCx - rimX) * 0.55f
          val sway = sin(simTime * 22f) * 2.2f

          val streamPath = Path().apply {
            moveTo(rimX + (dstCx - rimX) * tailFrac, startY)
            quadraticTo(streamX + sway, startY + (endY - startY) * 0.35f, dstCx, endY)
          }
          val baseThick = min(dstRect.w * 0.15f, 20f)
          val thickness = max(6f, baseThick) * (1f - tailFrac * 0.45f)
          drawPath(streamPath, col, style = Stroke(thickness, cap = StrokeCap.Round))
          drawPath(streamPath, Color(0x88FFFFFF), style = Stroke(max(2f, thickness * 0.30f), cap = StrokeCap.Round))
        }

        val srcFillProg = ((p - 0.24f) / 0.52f).coerceIn(0f, 1f)
        val srcLayers = tubes[anim.fromIdx].toMutableList()
        val rem = anim.count * (1f - srcFillProg)
        val fullRem = floor(rem).toInt()
        val partRem = rem - fullRem
        repeat(fullRem) { srcLayers.add(anim.colorId) }
        var srcOv: Float? = null
        if (partRem > 0.02f) {
          srcLayers.add(anim.colorId)
          srcOv = partRem
        }

        withTransform({
          translate(bx, by)
          rotate((rotRad * 180.0 / PI).toFloat(), Offset.Zero)
        }) {
          if (mode.artMode) {
            drawPotionVial(
              x = -srcRect.w / 2f,
              y = -srcRect.h / 2f,
              w = srcRect.w,
              h = srcRect.h,
              cap = capacity,
              layers = srcLayers,
              skinId = skin.id,
              time = simTime,
              selected = true,
              colorBlind = colorBlind,
              topFillOverride = srcOv
            )
          } else {
            drawContainerBack(-srcRect.w / 2f, -srcRect.h / 2f, srcRect.w, srcRect.h, skin.id)
            drawTiltedBottleLiquid(
              w = srcRect.w,
              h = srcRect.h,
              cap = capacity,
              layers = srcLayers,
              skinId = skin.id,
              time = simTime,
              bottleRotRad = rotRad,
              topFillOverride = srcOv,
              colorBlind = colorBlind
            )
            drawContainerFront(-srcRect.w / 2f, -srcRect.h / 2f, srcRect.w, srcRect.h, skin.id, selected = true, time = simTime)
          }
        }
      }

      // Fixed 3-stage ball route: straight UP to overhead lane -> straight ACROSS -> straight DOWN into slot
      if (anim is MoveAnim.Ball) {
        val srcRect = lay.rects[anim.fromIdx]
        val dstRect = lay.rects[anim.toIdx]
        val endPos = GameCanvasRenderer.itemSlotPos(dstRect, anim.toSlot, capacity)
        val exitY = srcRect.y - srcRect.itemR * 1.05f
        val entryY = dstRect.y - dstRect.itemR * 1.05f
        val laneY = max(topReserve + dstRect.itemR * 1.05f, min(exitY, entryY) - 24f)
        val p = (anim.t / anim.dur).coerceIn(0f, 1f)
        val fx: Float
        val fy: Float
        var sx = 1f
        var sy = 1f
        if (anim.directDrop) {
          val e = p.pow(1.65f)
          fx = anim.startX + (endPos.x - anim.startX) * easeOutCubic(p)
          fy = anim.startY + (endPos.y - anim.startY) * e
          if (e < 0.75f) {
            sx = 0.94f
            sy = 1.07f
          } else {
            sx = 1.10f
            sy = 0.90f
          }
        } else {
          when {
            p < 0.18f -> {
              val e = easeOutCubic(p / 0.18f)
              fx = anim.startX
              fy = anim.startY + (laneY - anim.startY) * e
            }
            p < 0.68f -> {
              val e = easeInOutCubic((p - 0.18f) / 0.50f)
              fx = anim.startX + (endPos.x - anim.startX) * e
              fy = laneY
            }
            else -> {
              val e = ((p - 0.68f) / 0.32f).pow(1.65f)
              fx = endPos.x
              fy = laneY + (endPos.y - laneY) * e
              if (e < 0.75f) {
                sx = 0.94f
                sy = 1.07f
              } else {
                sx = 1.10f
                sy = 0.90f
              }
            }
          }
        }
        drawItem(fx, fy, dstRect.itemR, anim.colorId, skin.id, scaleX = sx, scaleY = sy, colorBlind = colorBlind)
      }

      // Hint arrow
      hintMove?.let { (f, t) ->
        if (f in lay.rects.indices && t in lay.rects.indices) {
          drawHintArrow(lay.rects[f], lay.rects[t], simTime)
        }
      }

      // Particles
      particles.forEach { pt ->
        val a = (1f - pt.life / pt.maxLife).coerceIn(0f, 1f)
        drawCircle(pt.color.copy(alpha = a), pt.size * (0.4f + 0.6f * a), Offset(pt.x, pt.y))
      }

      // Floating world-space texts
      floatTexts.forEach { ft ->
        val p = ft.life / ft.maxLife
        val a = if (p < 0.2f) p / 0.2f else 1f - (p - 0.2f) / 0.8f
        drawFloatText(ft.x, ft.y, ft.text, ft.color, a, 54f)
      }
    }
  }
}

@Composable
fun GameBoardCanvas(
  controller: GameBoardController,
  paused: Boolean,
  colorBlind: Boolean,
  topReservePx: Float,
  bottomReservePx: Float,
  modifier: Modifier = Modifier
) {
  LaunchedEffect(controller, paused) {
    var lastNs = 0L
    while (!paused) {
      withFrameNanos { ns ->
        if (lastNs == 0L) lastNs = ns
        val dt = ((ns - lastNs) / 1_000_000_000f).coerceIn(0f, 0.05f)
        lastNs = ns
        controller.step(dt)
      }
    }
  }

  Canvas(
    modifier = modifier
      .fillMaxSize()
      .pointerInput(controller) {
        val touchSlop = viewConfiguration.touchSlop.coerceAtLeast(24f)
        awaitEachGesture {
          val down = awaitFirstDown(requireUnconsumed = false)
          if (!controller.onPointerDown(down.position, System.nanoTime())) return@awaitEachGesture
          var lastPos = down.position
          while (true) {
            val event = awaitPointerEvent()
            val change = event.changes.firstOrNull { it.id == down.id } ?: break
            lastPos = change.position
            if (change.changedToUpIgnoreConsumed()) {
              change.consume()
              controller.onPointerUp(lastPos, System.nanoTime())
              break
            }
            if (!change.pressed) {
              controller.onPointerCancel()
              break
            }
            if (change.positionChange() != Offset.Zero) {
              controller.onPointerMove(lastPos, touchSlop)
              change.consume()
            }
          }
        }
      }
  ) {
    controller.updateBounds(size.width, size.height, topReservePx, bottomReservePx)
    controller.render(this, colorBlind)
  }
}
