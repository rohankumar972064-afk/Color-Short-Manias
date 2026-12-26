package com.example.game

import android.content.Context
import android.media.AudioAttributes
import android.media.AudioFormat
import android.media.AudioTrack
import android.media.SoundPool
import android.os.Build
import android.os.VibrationEffect
import android.os.Vibrator
import android.os.VibratorManager
import android.util.Log
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.delay
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import java.io.File
import java.io.FileOutputStream
import java.nio.ByteBuffer
import java.nio.ByteOrder
import java.util.concurrent.ConcurrentHashMap
import kotlin.math.PI
import kotlin.math.asin
import kotlin.math.exp
import kotlin.math.sin
import kotlin.random.Random

/**
 * Low-latency, 100% offline procedural game audio engine powered by Android SoundPool.
 * Generates 44.1kHz PCM WAV effects once into app cache so ball drops, liquid pours,
 * and chimes play instantaneously with zero AudioTrack buffer-size failures.
 */
class GameAudio(private val context: Context, private val storage: GameStorage) {
  companion object {
    private const val TAG = "GameAudio"
    private const val SAMPLE_RATE = 44100
    private const val CACHE_VERSION = "v7"
  }

  private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
  private var musicJob: Job? = null
  private var paused = false
  private var released = false

  private val soundIds = ConcurrentHashMap<String, Int>()
  private val loadedIds = ConcurrentHashMap.newKeySet<Int>()
  private val pcmBank = ConcurrentHashMap<String, ShortArray>()
  @Volatile private var activePourStreamId = 0
  @Volatile private var activeUiStreamId = 0
  @Volatile private var activeFallbackTrack: AudioTrack? = null
  @Volatile private var activeFallbackPourJob: Job? = null

  private val soundPool: SoundPool = SoundPool.Builder()
    .setMaxStreams(8)
    .setAudioAttributes(
      AudioAttributes.Builder()
        .setUsage(AudioAttributes.USAGE_GAME)
        .setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION)
        .build()
    )
    .build()
    .apply {
      setOnLoadCompleteListener { _, sampleId, status ->
        if (status == 0) {
          loadedIds.add(sampleId)
        } else {
          Log.w(TAG, "SoundPool failed to load sample $sampleId (status=$status)")
        }
      }
    }

  private val pentatonic = floatArrayOf(261.63f, 293.66f, 329.63f, 392.0f, 440.0f, 523.25f, 587.33f, 659.25f)
  private val melody = intArrayOf(0, 2, 4, 2, 5, 4, 3, 1, 0, 3, 4, 6, 5, 4, 2, 0)
  private var musicStep = 0

  init {
    preloadAllEffects()
  }

  private fun preloadAllEffects() {
    scope.launch {
      // Clean up older cached SFX versions so fresh flowing sounds always load
      runCatching {
        context.cacheDir.listFiles()?.forEach { f ->
          if (f.name.startsWith("csm_sfx_") && !f.name.endsWith("_${CACHE_VERSION}.wav")) {
            f.delete()
          }
        }
      }
      val bank = linkedMapOf<String, () -> ShortArray>(
        "drop" to ::synthBallDrop,
        "pick" to ::synthPick,
        "tap" to ::synthTap,
        "water_drop" to ::synthSingleWaterDrop,
        "pour_short" to { synthLiquidPour(0.28f) },
        "pour_med" to { synthLiquidPour(0.38f) },
        "pour_long" to { synthLiquidPour(0.50f) },
        "invalid" to ::synthInvalid,
        "complete" to ::synthTubeComplete,
        "reveal" to ::synthReveal,
        "combo" to ::synthCombo,
        "win" to ::synthLevelWin,
        "coin" to ::synthCoin,
        "star" to ::synthStar,
        "tick" to ::synthTick
      )
      for ((name, generator) in bank) {
        if (released) break
        runCatching {
          val samples = generator()
          pcmBank[name] = samples
          val expectedSize = 44L + samples.size * 2L
          val wavFile = File(context.cacheDir, "csm_sfx_${name}_${CACHE_VERSION}.wav")
          if (!wavFile.exists() || wavFile.length() != expectedSize) {
            val tmp = File(context.cacheDir, "csm_sfx_${name}_${CACHE_VERSION}.tmp")
            writeWav(tmp, samples)
            if (wavFile.exists()) wavFile.delete()
            tmp.renameTo(wavFile)
          }
          if (wavFile.exists() && wavFile.length() == expectedSize) {
            val id = soundPool.load(wavFile.absolutePath, 1)
            if (id > 0) soundIds[name] = id
          }
        }.onFailure { err ->
          Log.w(TAG, "Failed generating/loading sfx '$name': ${err.message}")
        }
      }
    }
  }

  private fun writeWav(file: File, samples: ShortArray) {
    val dataBytes = samples.size * 2
    val header = ByteBuffer.allocate(44).order(ByteOrder.LITTLE_ENDIAN).apply {
      put("RIFF".toByteArray(Charsets.US_ASCII))
      putInt(36 + dataBytes)
      put("WAVE".toByteArray(Charsets.US_ASCII))
      put("fmt ".toByteArray(Charsets.US_ASCII))
      putInt(16) // PCM chunk size
      putShort(1) // AudioFormat PCM
      putShort(1) // Mono
      putInt(SAMPLE_RATE)
      putInt(SAMPLE_RATE * 2) // ByteRate
      putShort(2) // BlockAlign
      putShort(16) // BitsPerSample
      put("data".toByteArray(Charsets.US_ASCII))
      putInt(dataBytes)
    }
    val pcm = ByteBuffer.allocate(dataBytes).order(ByteOrder.LITTLE_ENDIAN)
    for (s in samples) pcm.putShort(s)
    FileOutputStream(file).use { out ->
      out.write(header.array())
      out.write(pcm.array())
    }
  }

  private fun mixInto(dst: FloatArray, startSec: Float, src: FloatArray, gain: Float = 1f) {
    val offset = (startSec * SAMPLE_RATE).toInt().coerceAtLeast(0)
    for (i in src.indices) {
      val idx = offset + i
      if (idx >= dst.size) break
      dst[idx] += src[i] * gain
    }
  }

  private fun makeTone(
    freqStart: Float,
    freqEnd: Float,
    durSec: Float,
    volume: Float,
    wave: Int = 0,
    attackFrac: Float = 0.04f,
    decayRate: Float = 4.2f
  ): FloatArray {
    val count = (SAMPLE_RATE * durSec).toInt().coerceAtLeast(1)
    val out = FloatArray(count)
    var phase = 0.0
    for (i in 0 until count) {
      val p = i.toFloat() / count
      val freq = freqStart + (freqEnd - freqStart) * p
      phase += 2.0 * PI * freq / SAMPLE_RATE
      val raw = when (wave) {
        1 -> (2.0 / PI) * asin(sin(phase)) // triangle
        2 -> if (sin(phase) >= 0.0) 0.55 else -0.55 // soft square
        else -> sin(phase)
      }
      val attack = (p / attackFrac.coerceAtLeast(0.005f)).coerceAtMost(1f)
      val tail = ((1f - p) / 0.08f).coerceAtMost(1f)
      val env = attack * exp(-p * decayRate) * tail
      out[i] = (raw * env * volume).toFloat()
    }
    return out
  }

  private fun normalizeAndQuantize(buf: FloatArray, peakTarget: Float = 0.88f): ShortArray {
    var peak = 0.0001f
    for (v in buf) {
      val av = if (v < 0f) -v else v
      if (av > peak) peak = av
    }
    val scale = if (peak > peakTarget) peakTarget / peak else 1f
    val out = ShortArray(buf.size)
    for (i in buf.indices) {
      val s = (buf[i] * scale * Short.MAX_VALUE).toInt().coerceIn(Short.MIN_VALUE.toInt(), Short.MAX_VALUE.toInt())
      out[i] = s.toShort()
    }
    return out
  }

  private fun synthTap(): ShortArray {
    val buf = makeTone(680f, 400f, 0.038f, 0.68f, wave = 0, attackFrac = 0.01f, decayRate = 6.8f)
    return normalizeAndQuantize(buf, 0.78f)
  }

  private fun synthPick(): ShortArray {
    val total = FloatArray((SAMPLE_RATE * 0.072f).toInt())
    mixInto(total, 0f, makeTone(490f, 920f, 0.060f, 0.80f, wave = 0, attackFrac = 0.012f, decayRate = 4.2f))
    mixInto(total, 0.002f, makeTone(1040f, 1420f, 0.034f, 0.36f, wave = 1, attackFrac = 0.02f, decayRate = 5.8f))
    return normalizeAndQuantize(total, 0.84f)
  }

  /**
   * Rich marble/glass ball drop sound: warm resonant body thud + crisp glassy click + harmonic ping.
   */
  private fun synthBallDrop(): ShortArray {
    val total = FloatArray((SAMPLE_RATE * 0.17f).toInt())
    // Hollow glass thump
    mixInto(total, 0f, makeTone(460f, 185f, 0.12f, 0.92f, wave = 0, attackFrac = 0.02f, decayRate = 4.5f))
    // Crisp marble-on-glass clink
    mixInto(total, 0f, makeTone(1720f, 980f, 0.06f, 0.58f, wave = 1, attackFrac = 0.015f, decayRate = 6.8f))
    // Soft secondary settle tick
    mixInto(total, 0.048f, makeTone(1140f, 690f, 0.048f, 0.34f, wave = 0, attackFrac = 0.02f, decayRate = 6.2f))
    return normalizeAndQuantize(total, 0.94f)
  }

  /**
   * Synthesizes a single physically modeled Minnaert air bubble rising and bursting in water:
   * crisp fast attack, natural exponential upward pitch glide, glossy 2nd harmonic whisper,
   * and clean exponential decay inside a glass vessel.
   */
  private fun addMinnaertBubble(
    dst: FloatArray,
    startSec: Float,
    f0: Float,
    glideRatio: Float,
    durSec: Float,
    gain: Float,
    damping: Float,
    glassShimmer: Float = 0.06f
  ) {
    val startIdx = (startSec * SAMPLE_RATE).toInt().coerceAtLeast(0)
    val len = (durSec * SAMPLE_RATE).toInt().coerceAtLeast(1)
    var phase = 0.0
    for (i in 0 until len) {
      val idx = startIdx + i
      if (idx >= dst.size) break
      val u = i.toFloat() / len
      val t = i.toFloat() / SAMPLE_RATE
      // Exponential upward chirp matches real bubble oscillation compressing under surface tension
      val freq = f0 * exp(glideRatio * u * u)
      phase += 2.0 * PI * freq / SAMPLE_RATE
      val attack = (t / 0.0016f).coerceAtMost(1f)
      val tail = ((1f - u) / 0.16f).coerceAtMost(1f)
      val env = attack * exp(-u * damping) * tail
      val tone = sin(phase) + sin(phase * 2.0) * glassShimmer
      dst[idx] += (tone * env * gain).toFloat()
    }
  }

  /**
   * Adds a tiny wet contact click (sub-2ms droplet surface impact) for true water-drop realism.
   */
  private fun addWetImpact(dst: FloatArray, startSec: Float, gain: Float = 0.16f) {
    val startIdx = (startSec * SAMPLE_RATE).toInt().coerceAtLeast(0)
    val len = (SAMPLE_RATE * 0.0045f).toInt().coerceAtLeast(1)
    var phase = 0.0
    for (i in 0 until len) {
      val idx = startIdx + i
      if (idx >= dst.size) break
      val u = i.toFloat() / len
      val freq = 1850f + u * 1100f
      phase += 2.0 * PI * freq / SAMPLE_RATE
      val env = (1f - u) * (1f - u)
      dst[idx] += (sin(phase) * env * gain).toFloat()
    }
  }

  /**
   * Pure single realistic water drop ("plip... bloop") into a glass bottle:
   * wet surface impact + Minnaert exponential bubble + soft concentric ripple echo.
   */
  private fun synthSingleWaterDrop(): ShortArray {
    val total = FloatArray((SAMPLE_RATE * 0.14f).toInt())
    addWetImpact(total, 0.001f, gain = 0.22f)
    addMinnaertBubble(total, 0.002f, f0 = 430f, glideRatio = 0.86f, durSec = 0.056f, gain = 0.92f, damping = 4.6f, glassShimmer = 0.09f)
    // Soft ripple resonance inside glass wall
    addMinnaertBubble(total, 0.032f, f0 = 760f, glideRatio = 0.54f, durSec = 0.042f, gain = 0.26f, damping = 5.8f, glassShimmer = 0.05f)
    for (i in total.indices) {
      val v = total[i]
      val av = if (v < 0f) -v else v
      total[i] = v / (1f + 0.25f * av)
    }
    return normalizeAndQuantize(total, 0.95f)
  }

  /**
   * Ultra-realistic liquid pouring into a glass bottle:
   * crystal-clear rising Minnaert water droplets ("plip-bloop-glug-plink")
   * over a very soft, non-hissy velvet liquid body with zero static noise.
   */
  private fun synthLiquidPour(durSec: Float): ShortArray {
    val count = (SAMPLE_RATE * durSec).toInt().coerceAtLeast(1)
    val total = FloatArray(count)
    val rng = Random(409 + (durSec * 1000).toInt())

    // Paul Kellet pink-noise state for gentle velvety water bed
    var b0 = 0f
    var b1 = 0f
    var b2 = 0f
    var low1 = 0f
    var band1 = 0f
    var low2 = 0f
    var band2 = 0f
    var lpState = 0f

    val streamEnd = (durSec - 0.045f).coerceAtLeast(durSec * 0.78f)
    for (i in 0 until count) {
      val t = i.toFloat() / SAMPLE_RATE
      val p = (t / streamEnd).coerceIn(0f, 1f)
      val white = rng.nextFloat() * 2f - 1f

      b0 = 0.99765f * b0 + white * 0.0990460f
      b1 = 0.96300f * b1 + white * 0.2965164f
      b2 = 0.57000f * b2 + white * 1.0526913f
      val pink = (b0 + b1 + b2 + white * 0.1848f) * 0.20f

      // Warm glass-bottle fill resonance climbing smoothly upward
      val cavityFreq = (360f + p * p * 560f + p * 180f + sin(t * 17f) * 28f).coerceIn(260f, 1550f)
      val f1 = (2.0 * sin(PI * cavityFreq / SAMPLE_RATE)).toFloat()
      val high1 = pink - low1 - 0.24f * band1
      band1 = (band1 + f1 * high1).coerceIn(-3f, 3f)
      low1 = (low1 + f1 * band1).coerceIn(-3f, 3f)

      // Very gentle liquid sheen band (low level so ZERO hiss/static)
      val sheenFreq = (1080f + p * 680f).coerceIn(800f, 2400f)
      val f2 = (2.0 * sin(PI * sheenFreq / SAMPLE_RATE)).toFloat()
      val high2 = pink - low2 - 0.45f * band2
      band2 = (band2 + f2 * high2).coerceIn(-3f, 3f)
      low2 = (low2 + f2 * band2).coerceIn(-3f, 3f)

      val wetBed = band1 * 0.46f + band2 * 0.13f
      // Smooth low-pass makes it sound genuinely glossy & watery
      lpState += 0.24f * (wetBed - lpState)

      val swellIn = ((t / 0.014f).coerceIn(0f, 1f)).let { it * it * (3f - 2f * it) }
      val fadeOut = (((streamEnd + 0.008f - t) / 0.055f).coerceIn(0f, 1f)).let { it * it * (3f - 2f * it) }
      val glugMod = 0.72f + 0.18f * sin(t * 18.2f) + 0.10f * sin(t * 31.4f + 0.7f)
      total[i] = lpState * glugMod * swellIn * fadeOut
    }

    // 1. Instant glossy water drop impact at t = 1ms (zero perceived touch latency)
    addWetImpact(total, 0.001f, gain = 0.20f)
    addMinnaertBubble(total, 0.002f, f0 = 360f, glideRatio = 0.84f, durSec = 0.048f, gain = 0.86f, damping = 4.9f, glassShimmer = 0.09f)

    // 2. Real liquid "bloop - glug - plip" bubbles climbing cleanly up as the bottle fills
    var cursor = 0.036f
    while (cursor < streamEnd - 0.018f) {
      val fillFrac = (cursor / streamEnd).coerceIn(0f, 1f)
      val baseFreq = 330f + fillFrac * 560f + rng.nextFloat() * 140f
      val dur = 0.028f + rng.nextFloat() * 0.022f
      val glide = 0.56f + rng.nextFloat() * 0.36f
      val gain = (0.48f + rng.nextFloat() * 0.30f) * (0.88f + 0.18f * sin(fillFrac * PI).toFloat())
      if (rng.nextFloat() < 0.42f) addWetImpact(total, cursor, gain = 0.09f)
      addMinnaertBubble(total, cursor, baseFreq, glide, dur, gain, damping = 4.8f + rng.nextFloat() * 1.8f, glassShimmer = 0.08f)
      cursor += 0.032f + rng.nextFloat() * 0.032f
    }

    // 3. Delicate sparkling water droplets rising inside the neck
    val microDrops = (durSec * 14f).toInt().coerceAtLeast(3)
    for (d in 0 until microDrops) {
      val start = 0.016f + rng.nextFloat() * (streamEnd - 0.026f).coerceAtLeast(0.026f)
      val fillFrac = (start / streamEnd).coerceIn(0f, 1f)
      val freq = 920f + fillFrac * 780f + rng.nextFloat() * 380f
      val dur = 0.016f + rng.nextFloat() * 0.015f
      addMinnaertBubble(total, start, freq, glideRatio = 0.42f + rng.nextFloat() * 0.28f, durSec = dur, gain = 0.18f + rng.nextFloat() * 0.14f, damping = 6.8f, glassShimmer = 0.04f)
    }

    // 4. Crisp natural closing water drop right as the stream finishes
    val tail = (streamEnd + 0.004f).coerceAtMost(durSec - 0.038f)
    if (tail > 0.05f) {
      addWetImpact(total, tail, gain = 0.10f)
      addMinnaertBubble(total, tail + 0.001f, f0 = 820f + rng.nextFloat() * 140f, glideRatio = 0.72f, durSec = 0.035f, gain = 0.46f, damping = 5.4f, glassShimmer = 0.09f)
    }

    // Warm soft saturation keeps drops crisp & glassy without clipping
    for (i in total.indices) {
      val v = total[i]
      val av = if (v < 0f) -v else v
      total[i] = v / (1f + 0.28f * av)
    }
    return normalizeAndQuantize(total, 0.96f)
  }

  private fun synthInvalid(): ShortArray {
    val total = FloatArray((SAMPLE_RATE * 0.25f).toInt())
    mixInto(total, 0f, makeTone(195f, 145f, 0.11f, 0.62f, wave = 2, attackFrac = 0.04f, decayRate = 4.0f))
    mixInto(total, 0.10f, makeTone(155f, 120f, 0.13f, 0.60f, wave = 2, attackFrac = 0.04f, decayRate = 3.8f))
    return normalizeAndQuantize(total, 0.78f)
  }

  private fun synthReveal(): ShortArray {
    val total = FloatArray((SAMPLE_RATE * 0.24f).toInt())
    mixInto(total, 0f, makeTone(620f, 980f, 0.10f, 0.60f, wave = 0, attackFrac = 0.05f, decayRate = 3.5f))
    mixInto(total, 0.065f, makeTone(980f, 1340f, 0.14f, 0.55f, wave = 1, attackFrac = 0.05f, decayRate = 3.2f))
    return normalizeAndQuantize(total, 0.80f)
  }

  private fun synthTubeComplete(): ShortArray {
    val total = FloatArray((SAMPLE_RATE * 0.56f).toInt())
    val notes = floatArrayOf(523.25f, 659.25f, 783.99f, 1046.5f)
    notes.forEachIndexed { idx, f ->
      mixInto(total, idx * 0.072f, makeTone(f, f, if (idx == 3) 0.30f else 0.17f, 0.62f, wave = if (idx < 3) 1 else 0, attackFrac = 0.05f, decayRate = 3.2f))
    }
    return normalizeAndQuantize(total, 0.86f)
  }

  private fun synthCombo(): ShortArray {
    val total = FloatArray((SAMPLE_RATE * 0.30f).toInt())
    mixInto(total, 0f, makeTone(660f, 880f, 0.12f, 0.62f, wave = 0, attackFrac = 0.04f, decayRate = 3.6f))
    mixInto(total, 0.075f, makeTone(880f, 1244f, 0.20f, 0.66f, wave = 1, attackFrac = 0.05f, decayRate = 3.0f))
    return normalizeAndQuantize(total, 0.86f)
  }

  private fun synthLevelWin(): ShortArray {
    val total = FloatArray((SAMPLE_RATE * 0.84f).toInt())
    val notes = floatArrayOf(523.25f, 659.25f, 783.99f, 1046.5f, 1318.5f)
    notes.forEachIndexed { idx, f ->
      mixInto(
        total,
        idx * 0.085f,
        makeTone(f, f, if (idx == notes.lastIndex) 0.46f else 0.22f, 0.65f, wave = if (idx < 3) 1 else 0, attackFrac = 0.04f, decayRate = 2.6f)
      )
    }
    return normalizeAndQuantize(total, 0.90f)
  }

  private fun synthCoin(): ShortArray {
    val total = FloatArray((SAMPLE_RATE * 0.30f).toInt())
    mixInto(total, 0f, makeTone(987.77f, 987.77f, 0.10f, 0.64f, wave = 0, attackFrac = 0.03f, decayRate = 4.0f))
    mixInto(total, 0.068f, makeTone(1318.5f, 1318.5f, 0.22f, 0.68f, wave = 0, attackFrac = 0.03f, decayRate = 3.2f))
    return normalizeAndQuantize(total, 0.84f)
  }

  private fun synthStar(): ShortArray {
    val total = FloatArray((SAMPLE_RATE * 0.28f).toInt())
    mixInto(total, 0f, makeTone(880f, 880f, 0.22f, 0.60f, wave = 1, attackFrac = 0.04f, decayRate = 3.4f))
    mixInto(total, 0.03f, makeTone(1318.5f, 1318.5f, 0.22f, 0.36f, wave = 0, attackFrac = 0.04f, decayRate = 3.2f))
    return normalizeAndQuantize(total, 0.82f)
  }

  private fun synthTick(): ShortArray {
    val buf = makeTone(980f, 760f, 0.045f, 0.48f, wave = 2, attackFrac = 0.04f, decayRate = 6.0f)
    return normalizeAndQuantize(buf, 0.60f)
  }

  private fun playPcmFallback(name: String, volume: Float, isPour: Boolean = false) {
    val pcm = pcmBank[name] ?: return
    val job = scope.launch {
      if (released || paused || !storage.get().settings.sound) return@launch
      val byteCount = pcm.size * 2
      val track = runCatching {
        AudioTrack.Builder()
          .setAudioAttributes(
            AudioAttributes.Builder()
              .setUsage(AudioAttributes.USAGE_GAME)
              .setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION)
              .build()
          )
          .setAudioFormat(
            AudioFormat.Builder()
              .setEncoding(AudioFormat.ENCODING_PCM_16BIT)
              .setSampleRate(SAMPLE_RATE)
              .setChannelMask(AudioFormat.CHANNEL_OUT_MONO)
              .build()
          )
          .setTransferMode(AudioTrack.MODE_STATIC)
          .setBufferSizeInBytes(byteCount.coerceAtLeast(2048))
          .build()
      }.getOrNull() ?: return@launch

      if (isPour) {
        activeFallbackTrack = track
      }

      try {
        track.write(pcm, 0, pcm.size)
        track.setVolume(volume.coerceIn(0.05f, 1f))
        track.play()
        val durMs = ((pcm.size * 1000L) / SAMPLE_RATE) + 25L
        delay(durMs)
      } finally {
        runCatching {
          if (activeFallbackTrack === track) activeFallbackTrack = null
          track.stop()
          track.release()
        }
      }
    }
    if (isPour) {
      activeFallbackPourJob = job
    }
  }

  /**
   * Immediately stops any active liquid pour sound so subsequent taps, picks, drops,
   * or chimes sound crisp and never muddy into the previous pour.
   */
  fun stopPour() {
    if (activePourStreamId != 0) {
      runCatching { soundPool.stop(activePourStreamId) }
      activePourStreamId = 0
    }
    activeFallbackPourJob?.cancel()
    activeFallbackPourJob = null
    activeFallbackTrack?.let { prev ->
      runCatching {
        prev.stop()
        prev.release()
      }
      activeFallbackTrack = null
    }
  }

  private fun stopUiStream() {
    if (activeUiStreamId != 0) {
      runCatching { soundPool.stop(activeUiStreamId) }
      activeUiStreamId = 0
    }
  }

  private fun playSfx(name: String, volume: Float = 1f, rate: Float = 1f, priority: Int = 1, isPour: Boolean = false): Int {
    if (released || paused || !storage.get().settings.sound) return 0
    val v = volume.coerceIn(0.05f, 1f)
    val r = rate.coerceIn(0.5f, 2f)
    val id = soundIds[name]
    if (id != null && loadedIds.contains(id)) {
      val streamId = runCatching {
        soundPool.play(id, v, v, priority, 0, r)
      }.getOrDefault(0)
      if (streamId != 0) return streamId
    }
    // Bulletproof fallback if SoundPool is still loading or stalled on device
    playPcmFallback(name, v, isPour = isPour)
    return 0
  }

  fun stopAllSfx() {
    stopPour()
    stopUiStream()
  }

  fun setPaused(isPaused: Boolean) {
    paused = isPaused
    if (paused) {
      stopMusic()
      stopAllSfx()
      runCatching { soundPool.autoPause() }
    } else {
      runCatching { soundPool.autoResume() }
      syncMusic()
    }
  }

  fun syncMusic() {
    stopMusic()
  }

  private fun stopMusic() {
    musicJob?.cancel()
    musicJob = null
  }

  fun release() {
    released = true
    stopMusic()
    stopAllSfx()
    runCatching { soundPool.release() }
  }

  fun vibrate(ms: Int) {
    if (!storage.get().settings.vibration) return
    val dur = ms.coerceIn(8, 40).toLong()
    runCatching {
      val vibrator = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
        val mgr = context.getSystemService(Context.VIBRATOR_MANAGER_SERVICE) as? VibratorManager
        mgr?.defaultVibrator
      } else {
        @Suppress("DEPRECATION")
        context.getSystemService(Context.VIBRATOR_SERVICE) as? Vibrator
      }
      vibrator?.let {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
          it.vibrate(VibrationEffect.createOneShot(dur, VibrationEffect.DEFAULT_AMPLITUDE))
        } else {
          @Suppress("DEPRECATION")
          it.vibrate(dur)
        }
      }
    }
  }

  fun playTap() {
    stopUiStream()
    activeUiStreamId = playSfx("tap", 0.68f, priority = 0)
  }

  fun playPick() {
    stopPour()
    stopUiStream()
    activeUiStreamId = playSfx("pick", 0.88f, priority = 2)
    vibrate(12)
  }

  fun playDrop() {
    stopPour()
    stopUiStream()
    playSfx("drop", 1.0f, rate = 0.96f + Random.nextFloat() * 0.08f, priority = 3)
    vibrate(18)
  }

  fun playWaterDrop() {
    stopPour()
    stopUiStream()
    playSfx("water_drop", 1.0f, rate = 0.96f + Random.nextFloat() * 0.08f, priority = 3)
    vibrate(12)
  }

  fun playPour(streamDurationSec: Float = 0.36f) {
    stopPour()
    stopUiStream()
    val clip = when {
      streamDurationSec <= 0.31f -> "pour_short"
      streamDurationSec <= 0.43f -> "pour_med"
      else -> "pour_long"
    }
    activePourStreamId = playSfx(clip, 1.0f, priority = 3, isPour = true)
    vibrate(14)
  }

  fun playInvalid() {
    stopPour()
    stopUiStream()
    activeUiStreamId = playSfx("invalid", 0.90f, priority = 2)
    vibrate(22)
  }

  fun playReveal() {
    playSfx("reveal", 0.92f, priority = 2)
  }

  fun playTubeComplete() {
    stopPour()
    playSfx("complete", 1.0f, priority = 3)
    vibrate(24)
  }

  fun playCombo(mult: Int) {
    val pitch = (1f + (mult - 2).coerceIn(0, 4) * 0.08f).coerceAtMost(1.35f)
    playSfx("combo", 0.95f, rate = pitch, priority = 2)
  }

  fun playLevelWin() {
    stopPour()
    playSfx("win", 1.0f, priority = 3)
    vibrate(30)
  }

  fun playCoin() {
    playSfx("coin", 0.95f)
  }

  fun playStar(index: Int) {
    val rate = when (index.coerceIn(0, 2)) {
      0 -> 0.88f
      1 -> 1.0f
      else -> 1.16f
    }
    playSfx("star", 0.95f, rate = rate)
  }

  fun playTick() {
    playSfx("tick", 0.72f)
  }
}
