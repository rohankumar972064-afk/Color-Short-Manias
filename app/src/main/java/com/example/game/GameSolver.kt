package com.example.game

import java.util.Arrays
import kotlin.math.ceil
import kotlin.math.floor
import kotlin.math.max

data class SolverMove(val from: Int, val to: Int, val count: Int, val score: Int = 0)

data class GeneratedLevel(
  val modeId: String,
  val level: Int,
  val colors: Int,
  val empty: Int,
  val capacity: Int,
  val tubes: List<List<Int>>,
  val parMoves: Int,
  val solverMoves: Int
)

data class BoardAnalysis(
  val isWon: Boolean,
  val hasMoves: Boolean
)

object GameSolver {
  private const val NODE_LIMIT = 150_000
  private val cache = LinkedHashMap<String, GeneratedLevel>()

  class Mulberry32(seed: Long) {
    private var a: Long = seed and 0xFFFFFFFFL

    fun nextDouble(): Double {
      a = (a + 0x6D2B79F5L) and 0xFFFFFFFFL
      var t = (((a xor (a ushr 15)) * (1L or a)) and 0xFFFFFFFFL)
      t = (((t + (((t xor (t ushr 7)) * (61L or t)) and 0xFFFFFFFFL)) and 0xFFFFFFFFL) xor t) and 0xFFFFFFFFL
      return ((t xor (t ushr 14)) and 0xFFFFFFFFL).toDouble() / 4294967296.0
    }

    fun nextInt(bound: Int): Int = floor(nextDouble() * bound).toInt().coerceIn(0, (bound - 1).coerceAtLeast(0))
  }

  fun isTubeUniform(tube: List<Int>): Boolean {
    if (tube.size <= 1) return true
    val c = tube[0]
    for (i in 1 until tube.size) if (tube[i] != c) return false
    return true
  }

  fun isTubeComplete(tube: List<Int>, cap: Int): Boolean =
    tube.size == cap && isTubeUniform(tube)

  fun isSolved(tubes: List<List<Int>>, cap: Int): Boolean =
    tubes.all { it.isEmpty() || isTubeComplete(it, cap) }

  private fun countComplete(tubes: List<List<Int>>, cap: Int): Int =
    tubes.count { isTubeComplete(it, cap) }

  fun topRunLength(tube: List<Int>): Int {
    if (tube.isEmpty()) return 0
    val c = tube.last()
    var run = 1
    for (i in tube.size - 2 downTo 0) {
      if (tube[i] == c) run++ else break
    }
    return run
  }

  fun canMove(
    tubes: List<List<Int>>,
    from: Int,
    to: Int,
    cap: Int,
    artTubeIdx: Int = -1,
    artTargetColor: Int = -1
  ): Boolean {
    if (from == to || from !in tubes.indices || to !in tubes.indices) return false
    val src = tubes[from]
    val dst = tubes[to]
    if (src.isEmpty() || dst.size >= cap) return false
    // Lock the centerpiece only once it is completely full (4/4)
    if (artTubeIdx >= 0 && from == artTubeIdx && isTubeComplete(src, cap)) return false
    if (artTubeIdx >= 0 && to == artTubeIdx) {
      return if (dst.isEmpty()) true else src.last() == dst.last()
    }
    return dst.isEmpty() || src.last() == dst.last()
  }

  fun getMoveCount(
    tubes: List<List<Int>>,
    from: Int,
    to: Int,
    cap: Int,
    pourMode: Boolean,
    artTubeIdx: Int = -1,
    artTargetColor: Int = -1
  ): Int {
    if (!canMove(tubes, from, to, cap, artTubeIdx, artTargetColor)) return 0
    val space = cap - tubes[to].size
    return if (pourMode) minOf(space, topRunLength(tubes[from])) else 1
  }

  private fun hashState(tubes: Array<MutableList<Int>>): String {
    val parts = Array(tubes.size) { i ->
      val t = tubes[i]
      if (t.isEmpty()) "" else buildString(t.size) {
        for (c in t) append(('A'.code + c).toChar())
      }
    }
    Arrays.sort(parts)
    return parts.joinToString("|")
  }

  private fun getOrderedMoves(tubes: Array<MutableList<Int>>, cap: Int, pourMode: Boolean): List<SolverMove> {
    val moves = ArrayList<SolverMove>(16)
    val firstEmpty = tubes.indexOfFirst { it.isEmpty() }

    for (i in tubes.indices) {
      val src = tubes[i]
      if (src.isEmpty()) continue
      val srcUniform = isTubeUniform(src)
      if (src.size == cap && srcUniform) continue
      val srcTop = src.last()
      val srcRun = topRunLength(src)

      for (j in tubes.indices) {
        if (i == j) continue
        val dst = tubes[j]
        if (dst.size >= cap) continue

        if (dst.isEmpty()) {
          if (j != firstEmpty || srcUniform) continue
          moves.add(SolverMove(i, j, if (pourMode) srcRun else 1, 1))
          continue
        }

        if (dst.last() != srcTop) continue
        val mvCount = if (pourMode) minOf(cap - dst.size, srcRun) else 1
        val dstUniform = isTubeUniform(dst)

        var score = 20
        if (dstUniform) score += 25
        if (dst.size + mvCount == cap && dstUniform) score += 60
        if (mvCount == srcRun && !srcUniform) score += 18
        if (mvCount == src.size && !srcUniform) score += 12
        if (srcUniform && dstUniform && src.size <= dst.size) score += 15
        if (srcUniform && dstUniform && src.size > dst.size) score -= 18
        if (pourMode) score += mvCount * 4
        moves.add(SolverMove(i, j, mvCount, score))
      }
    }

    moves.sortByDescending { it.score }
    return moves
  }

  private class Frame(val moves: List<SolverMove>, var idx: Int = 0)

  fun solve(startTubes: List<List<Int>>, cap: Int, pourMode: Boolean, nodeLimit: Int = NODE_LIMIT): List<SolverMove>? {
    val work = Array(startTubes.size) { startTubes[it].toMutableList() }
    if (isSolved(work.toList(), cap)) return emptyList()

    val visited = HashSet<String>(1024)
    visited.add(hashState(work))
    var nodes = 0

    val path = ArrayList<SolverMove>(64)
    val stack = ArrayList<Frame>(64)
    stack.add(Frame(getOrderedMoves(work, cap, pourMode)))

    while (stack.isNotEmpty()) {
      val frame = stack.last()
      if (frame.idx >= frame.moves.size) {
        stack.removeAt(stack.size - 1)
        if (path.isNotEmpty()) {
          val prev = path.removeAt(path.size - 1)
          repeat(prev.count) { work[prev.from].add(work[prev.to].removeAt(work[prev.to].size - 1)) }
        }
        continue
      }

      val mv = frame.moves[frame.idx++]
      repeat(mv.count) { work[mv.to].add(work[mv.from].removeAt(work[mv.from].size - 1)) }
      nodes++

      if (work.all { it.isEmpty() || isTubeComplete(it, cap) }) {
        path.add(mv)
        return path.toList()
      }
      if (nodes >= nodeLimit) return null

      val h = hashState(work)
      if (!visited.add(h) || path.size >= 150) {
        repeat(mv.count) { work[mv.from].add(work[mv.to].removeAt(work[mv.to].size - 1)) }
        continue
      }

      path.add(mv)
      stack.add(Frame(getOrderedMoves(work, cap, pourMode)))
    }
    return null
  }

  private fun buildRandomBoard(colors: Int, empty: Int, cap: Int, rng: Mulberry32): List<List<Int>> {
    val pool = MutableList(colors * cap) { it / cap }
    for (i in pool.size - 1 downTo 1) {
      val j = rng.nextInt(i + 1)
      val tmp = pool[i]
      pool[i] = pool[j]
      pool[j] = tmp
    }
    val tubes = MutableList(colors) { idx -> pool.subList(idx * cap, (idx + 1) * cap).toList() }
    repeat(empty) { tubes.add(emptyList()) }
    return tubes
  }

  private fun buildReverseShuffled(colors: Int, empty: Int, cap: Int, rng: Mulberry32, steps: Int): List<List<Int>> {
    val tubes = MutableList(colors) { c -> MutableList(cap) { c } }
    repeat(empty) { tubes.add(mutableListOf()) }
    var lastFrom = -1
    var lastTo = -1
    repeat(steps) {
      val cands = ArrayList<Pair<Int, Int>>()
      for (i in tubes.indices) {
        if (tubes[i].isEmpty()) continue
        for (j in tubes.indices) {
          if (i == j || tubes[j].size >= cap) continue
          if (i == lastTo && j == lastFrom) continue
          cands.add(i to j)
        }
      }
      if (cands.isEmpty()) return@repeat
      val (f, t) = cands[rng.nextInt(cands.size)]
      tubes[t].add(tubes[f].removeAt(tubes[f].size - 1))
      lastFrom = f
      lastTo = t
    }
    return tubes.map { it.toList() }
  }

  fun generateLevel(modeId: String, level: Int): GeneratedLevel {
    val mode = GameConfig.getMode(modeId)
    val key = "${mode.id}:$level"
    cache[key]?.let { return it }

    val diff = GameConfig.getDifficulty(level)
    val artColors = when {
      level <= 2 -> 4
      level <= 5 -> 5
      level <= 10 -> 6
      level <= 18 -> 7
      else -> 8
    }
    val colorsCount = if (mode.artMode) artColors else diff.colors
    val emptyCount = if (mode.artMode) 2 else diff.empty
    val cap = GameConfig.TUBE_CAPACITY
    val baseSeed = mode.index * 100_000L + level.toLong()
    val maxPreSorted = if (colorsCount <= 4) 0 else 1
    val minMoves = max(3, (colorsCount * 1.5).toInt())
    val attempts = if (colorsCount <= 7) 30 else 14
    val limit = when {
      colorsCount <= 6 -> NODE_LIMIT
      colorsCount <= 8 -> 45_000
      else -> 18_000
    }

    var generated: GeneratedLevel? = null
    for (a in 0 until attempts) {
      val rng = Mulberry32(baseSeed + a * 7919L)
      val board = buildRandomBoard(colorsCount, emptyCount, cap, rng)
      if (isSolved(board, cap) || countComplete(board, cap) > maxPreSorted) continue
      val sol = solve(board, cap, mode.pourMode, limit)
      if (sol != null && sol.size >= minMoves) {
        generated = GeneratedLevel(
          modeId = mode.id,
          level = level,
          colors = colorsCount,
          empty = emptyCount,
          capacity = cap,
          tubes = board,
          parMoves = max(sol.size + 1, ceil(sol.size * 1.3).toInt()),
          solverMoves = sol.size
        )
        break
      }
    }

    if (generated == null) {
      val rng = Mulberry32(baseSeed + 50_021L)
      val steps = 26 + colorsCount * 8
      val board = buildReverseShuffled(colorsCount, emptyCount, cap, rng, steps)
      val sol = solve(board, cap, mode.pourMode, 30_000)
      val mvCount = sol?.size ?: max(colorsCount * 3, (steps * 0.6).toInt())
      generated = GeneratedLevel(
        modeId = mode.id,
        level = level,
        colors = colorsCount,
        empty = emptyCount,
        capacity = cap,
        tubes = board,
        parMoves = max(mvCount + 1, ceil(mvCount * 1.3).toInt()),
        solverMoves = mvCount
      )
    }

    if (mode.artMode) {
      val sculpture = GameConfig.getArtSculpture(level)
      val target = sculpture.targetColor
      // Guarantee target color appears inside the vials by remapping ID 0 <-> target
      val remapped = generated.tubes.map { tube ->
        tube.map { c ->
          when (c) {
            0 -> target
            target -> 0
            else -> c
          }
        }
      }.toMutableList()
      // Make sure color IDs don't clash if target >= colorsCount (swapping 0 -> target leaves unused slot 0, zero collisions!)
      remapped.add(emptyList()) // Giant Center Art Sculpture slot (always last index)
      generated = generated.copy(
        tubes = remapped,
        empty = emptyCount + 1
      )
    }

    if (cache.size > 100) {
      val first = cache.keys.first()
      cache.remove(first)
    }
    cache[key] = generated
    return generated
  }

  fun findHintMove(
    tubes: List<List<Int>>,
    pourMode: Boolean,
    cap: Int,
    artTubeIdx: Int = -1,
    artTargetColor: Int = -1
  ): Pair<Int, Int>? {
    if (artTubeIdx >= 0) {
      val artTube = tubes[artTubeIdx]
      // Prefer pouring matching color (or sculpture's signature color when empty) into the centerpiece
      val desiredColor = artTube.lastOrNull() ?: artTargetColor
      if (artTube.size < cap) {
        for (i in tubes.indices) {
          if (i != artTubeIdx && tubes[i].isNotEmpty() && tubes[i].last() == desiredColor &&
            canMove(tubes, i, artTubeIdx, cap, artTubeIdx, artTargetColor)
          ) {
            return i to artTubeIdx
          }
        }
      }
      // Otherwise run solver on regular outer vials
      val regularOnly = tubes.filterIndexed { idx, _ -> idx != artTubeIdx }
      val sol = solve(regularOnly, cap, pourMode, 40_000)
      if (!sol.isNullOrEmpty()) {
        val m = sol.first()
        val f = if (m.from >= artTubeIdx) m.from + 1 else m.from
        val t = if (m.to >= artTubeIdx) m.to + 1 else m.to
        if (canMove(tubes, f, t, cap, artTubeIdx, artTargetColor)) return f to t
      }
      for (i in tubes.indices) {
        for (j in tubes.indices) {
          if (canMove(tubes, i, j, cap, artTubeIdx, artTargetColor)) {
            if (j != artTubeIdx && tubes[j].isEmpty() && isTubeUniform(tubes[i])) continue
            return i to j
          }
        }
      }
      return null
    }
    val sol = solve(tubes, cap, pourMode, 60_000)
    if (!sol.isNullOrEmpty()) return sol.first().from to sol.first().to
    val arr = Array(tubes.size) { tubes[it].toMutableList() }
    val ordered = getOrderedMoves(arr, cap, pourMode)
    return ordered.firstOrNull()?.let { it.from to it.to }
  }

  fun analyzeBoard(
    tubes: List<List<Int>>,
    pourMode: Boolean,
    cap: Int,
    artTubeIdx: Int = -1,
    artTargetColor: Int = -1
  ): BoardAnalysis {
    if (isSolved(tubes, cap)) return BoardAnalysis(isWon = true, hasMoves = false)
    if (artTubeIdx >= 0) {
      for (i in tubes.indices) {
        for (j in tubes.indices) {
          if (canMove(tubes, i, j, cap, artTubeIdx, artTargetColor)) {
            if (j != artTubeIdx && tubes[j].isEmpty() && isTubeUniform(tubes[i])) continue
            return BoardAnalysis(isWon = false, hasMoves = true)
          }
        }
      }
      return BoardAnalysis(isWon = false, hasMoves = false)
    }
    val arr = Array(tubes.size) { tubes[it].toMutableList() }
    if (getOrderedMoves(arr, cap, pourMode).isNotEmpty()) {
      return BoardAnalysis(isWon = false, hasMoves = true)
    }
    for (i in tubes.indices) {
      for (j in tubes.indices) {
        if (canMove(tubes, i, j, cap)) {
          if (tubes[j].isEmpty() && isTubeUniform(tubes[i])) continue
          return BoardAnalysis(isWon = false, hasMoves = true)
        }
      }
    }
    return BoardAnalysis(isWon = false, hasMoves = false)
  }
}
