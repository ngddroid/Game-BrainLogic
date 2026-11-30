package com.ngstudio.brainlogic.audio

import android.annotation.SuppressLint
import android.content.Context
import android.media.AudioAttributes
import android.media.AudioFormat
import android.media.AudioTrack
import android.media.MediaCodec
import android.media.MediaExtractor
import android.media.MediaFormat
import android.media.SoundPool
import android.os.Build
import android.os.VibrationEffect
import android.os.Vibrator
import android.os.VibratorManager
import android.util.Log
import com.ngstudio.brainlogic.data.Save
import java.nio.ByteOrder
import java.util.concurrent.Executors
import kotlin.concurrent.thread
import kotlin.math.abs

/**
 * All audio (sound/vaultsynth.py makes every file; nothing is licensed from anyone).
 * SFX play through a SoundPool. Music is decoded once to PCM and mixed live on an AudioTrack, so the three
 * gameplay layers stay sample-locked and fade in as your combo grows (adaptive music).
 */
object Sound {
    private const val TAG = "VaultSound"
    private lateinit var app: Context
    private var pool: SoundPool? = null
    private val ids = HashMap<String, Int>()
    private val loader = Executors.newSingleThreadExecutor()
    private var vibrator: Vibrator? = null

    val sfxNames = listOf(
        "sfx_tap", "sfx_button", "sfx_seal", "sfx_reveal", "sfx_cue",
        "sfx_hit_0", "sfx_hit_1", "sfx_hit_2", "sfx_hit_3", "sfx_hit_4", "sfx_hit_5", "sfx_hit_6", "sfx_hit_7",
        "sfx_miss", "sfx_slow", "sfx_swap", "sfx_spin", "sfx_ring_crack", "sfx_door_spin", "sfx_door_bolts", "sfx_door_open",
        "sfx_coin", "sfx_star_1", "sfx_star_2", "sfx_star_3", "sfx_lose", "sfx_shield", "sfx_freeze", "sfx_peek", "sfx_hold",
        "sfx_chest", "sfx_spin_tick", "sfx_reward", "sfx_unlock", "sfx_purchase", "sfx_level_start", "sfx_countdown",
        "stinger_win", "stinger_lose",
    )

    fun init(ctx: Context) {
        app = ctx.applicationContext
        vibrator = if (Build.VERSION.SDK_INT >= 31) (app.getSystemService(VibratorManager::class.java))?.defaultVibrator
        else @Suppress("DEPRECATION") app.getSystemService(Vibrator::class.java)
        val p = SoundPool.Builder().setMaxStreams(12).setAudioAttributes(
            AudioAttributes.Builder().setUsage(AudioAttributes.USAGE_GAME).setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION).build()
        ).build()
        pool = p
        loader.execute {
            for (n in sfxNames) {
                val res = resId(n)
                if (res != 0) ids[n] = p.load(app, res, 1)
            }
        }
        Music.init(app)
    }

    @SuppressLint("DiscouragedApi")
    internal fun resId(name: String): Int = app.resources.getIdentifier(name, "raw", app.packageName)

    /** Plays [name]; [rate] 0.5..2 shifts pitch. Safe from any thread. */
    fun play(name: String, volume: Float = 1f, rate: Float = 1f) {
        if (!Save.sfx) return
        val id = ids[name] ?: return
        pool?.play(id, volume, volume, 1, 0, rate.coerceIn(0.5f, 2f))
    }

    fun hitNote(combo: Int) = play("sfx_hit_${(combo.coerceAtLeast(1) - 1) % 8}", 0.9f, if (combo > 8) 1.0f + ((combo - 1) / 8 % 2) * 0.5f else 1f)

    fun click() = play("sfx_button", 0.7f)

    enum class Buzz { TICK, CLICK, HEAVY, DOUBLE, SUCCESS }

    fun haptic(kind: Buzz) {
        if (!Save.vibration) return
        val v = vibrator ?: return
        try {
            val e = when (kind) {
                Buzz.TICK -> VibrationEffect.createPredefined(VibrationEffect.EFFECT_TICK)
                Buzz.CLICK -> VibrationEffect.createPredefined(VibrationEffect.EFFECT_CLICK)
                Buzz.HEAVY -> VibrationEffect.createPredefined(VibrationEffect.EFFECT_HEAVY_CLICK)
                Buzz.DOUBLE -> VibrationEffect.createPredefined(VibrationEffect.EFFECT_DOUBLE_CLICK)
                Buzz.SUCCESS -> VibrationEffect.createWaveform(longArrayOf(0, 30, 60, 40), intArrayOf(0, 160, 0, 220), -1)
            }
            v.vibrate(e)
        } catch (_: Exception) {}
    }

    fun onPause() = Music.pause()
    fun onResume() = Music.resume()
}

/** Looping music with live layer mixing (see [Sound]). */
object Music {
    private const val TAG = "VaultMusic"
    private const val RATE = 44100
    private const val PRIMING = 2112
    /** Exact loop lengths from sound/vaultsynth.py (the three game layers must stay sample-locked). */
    private val LOOP_FRAMES = mapOf("mus_menu" to 1_322_976, "mus_game_a" to 1_435_136, "mus_game_b" to 1_435_136,
        "mus_game_c" to 1_435_136, "mus_boss" to 1_344_000)
    enum class Track { NONE, MENU, GAME, BOSS }

    private lateinit var ctx: Context
    private val pcm = HashMap<String, ShortArray>()
    @Volatile private var track = Track.NONE
    @Volatile private var paused = false
    @Volatile private var duck = 1f
    /** Target gains of the gameplay layers b and c (layer a always plays). */
    @Volatile var intensity = 0f
    private var thread: Thread? = null
    private var at: AudioTrack? = null
    private var pos = 0
    private val gains = FloatArray(4)
    private var master = 0f
    private val decodeLock = Object()

    fun init(c: Context) {
        ctx = c
        thread(name = "music-decode", isDaemon = true) {
            for (n in listOf("mus_menu", "mus_game_a", "mus_game_b", "mus_game_c")) decode(n)
        }
    }

    private fun decode(name: String) {
        val res = Sound.resId(name)
        if (res == 0) return
        try {
            val afd = ctx.resources.openRawResourceFd(res)
            val ex = MediaExtractor()
            ex.setDataSource(afd.fileDescriptor, afd.startOffset, afd.length)
            afd.close()
            ex.selectTrack(0)
            val fmt = ex.getTrackFormat(0)
            val channels = fmt.getInteger(MediaFormat.KEY_CHANNEL_COUNT)
            val codec = MediaCodec.createDecoderByType(fmt.getString(MediaFormat.KEY_MIME)!!)
            codec.configure(fmt, null, null, 0)
            codec.start()
            val out = java.io.ByteArrayOutputStream(4 * 1024 * 1024)
            val info = MediaCodec.BufferInfo()
            var inDone = false; var outDone = false
            while (!outDone) {
                if (!inDone) {
                    val i = codec.dequeueInputBuffer(5000)
                    if (i >= 0) {
                        val buf = codec.getInputBuffer(i)!!
                        val n = ex.readSampleData(buf, 0)
                        if (n < 0) { codec.queueInputBuffer(i, 0, 0, 0, MediaCodec.BUFFER_FLAG_END_OF_STREAM); inDone = true }
                        else { codec.queueInputBuffer(i, 0, n, ex.sampleTime, 0); ex.advance() }
                    }
                }
                val o = codec.dequeueOutputBuffer(info, 5000)
                if (o >= 0) {
                    val b = codec.getOutputBuffer(o)!!
                    val arr = ByteArray(info.size); b.position(info.offset); b.get(arr)
                    out.write(arr)
                    codec.releaseOutputBuffer(o, false)
                    if (info.flags and MediaCodec.BUFFER_FLAG_END_OF_STREAM != 0) outDone = true
                }
            }
            codec.stop(); codec.release(); ex.release()
            val bytes = out.toByteArray()
            val sb = java.nio.ByteBuffer.wrap(bytes).order(ByteOrder.LITTLE_ENDIAN).asShortBuffer()
            val all = ShortArray(sb.remaining()); sb.get(all)
            // Store as interleaved stereo, trimmed to the exact loop (AAC adds 2,112 priming frames at the start
            // and padding at the end; some decoders already drop the priming, so check the length).
            val full = if (channels == 2) all else ShortArray(all.size * 2) { all[it / 2] }
            val frames = full.size / 2
            val valid = LOOP_FRAMES[name] ?: frames
            val start = if (frames - valid >= PRIMING) PRIMING else 0
            val take = valid.coerceAtMost(frames - start)
            val stereo = full.copyOfRange(start * 2, (start + take) * 2)
            synchronized(decodeLock) { pcm[name] = stereo }
            Log.i(TAG, "$name decoded: ${stereo.size / 2} frames")
        } catch (e: Exception) {
            Log.w(TAG, "decode $name failed: $e")
        }
    }

    fun play(t: Track) {
        if (t == Track.BOSS && !synchronized(decodeLock) { pcm.containsKey("mus_boss") }) thread(name = "music-boss", isDaemon = true) { decode("mus_boss") }
        if (track == t) return
        track = t
        pos = 0
        intensity = 0f
        ensureThread()
    }

    fun stop() { track = Track.NONE }
    fun pause() { paused = true }
    fun resume() { paused = false; ensureThread() }
    fun duck(on: Boolean) { duck = if (on) 0.35f else 1f }

    private fun ensureThread() {
        if (thread?.isAlive == true) return
        thread = thread(name = "music", isDaemon = true) { loop() }
    }

    private fun loop() {
        val minBuf = AudioTrack.getMinBufferSize(RATE, AudioFormat.CHANNEL_OUT_STEREO, AudioFormat.ENCODING_PCM_16BIT)
        val track0 = AudioTrack.Builder()
            .setAudioAttributes(AudioAttributes.Builder().setUsage(AudioAttributes.USAGE_GAME).setContentType(AudioAttributes.CONTENT_TYPE_MUSIC).build())
            .setAudioFormat(AudioFormat.Builder().setSampleRate(RATE).setEncoding(AudioFormat.ENCODING_PCM_16BIT).setChannelMask(AudioFormat.CHANNEL_OUT_STEREO).build())
            .setBufferSizeInBytes(maxOf(minBuf, 8192) * 2)
            .setTransferMode(AudioTrack.MODE_STREAM)
            .build()
        at = track0
        track0.play()
        val frames = 1024
        val buf = ShortArray(frames * 2)
        var idle = 0
        while (true) {
            val want = if (paused || !Save.music) Track.NONE else track
            val target = if (want == Track.NONE) 0f else 0.85f * duck
            val sources: List<Pair<ShortArray?, Int>> = synchronized(decodeLock) {
                when (track) {
                    Track.MENU -> listOf(pcm["mus_menu"] to 0)
                    Track.GAME -> listOf(pcm["mus_game_a"] to 0, pcm["mus_game_b"] to 1, pcm["mus_game_c"] to 2)
                    Track.BOSS -> listOf(pcm["mus_boss"] to 0)
                    Track.NONE -> emptyList()
                }
            }
            val wantGain = floatArrayOf(1f, if (track == Track.GAME) (intensity * 2f).coerceIn(0f, 1f) else 0f,
                if (track == Track.GAME) ((intensity - 0.45f) * 2f).coerceIn(0f, 1f) else 0f, 0f)
            for (i in 0 until frames) {
                master += (target - master) * 0.0008f
                var l = 0f; var r = 0f
                for ((src, layer) in sources) {
                    if (src == null || src.isEmpty()) continue
                    gains[layer] += (wantGain[layer] - gains[layer]) * 0.00005f
                    val g = gains[layer]
                    if (g < 0.0005f && layer > 0) continue
                    val p = (pos % (src.size / 2)) * 2
                    l += src[p] * g; r += src[p + 1] * g
                }
                buf[i * 2] = (l * master).toInt().coerceIn(-32768, 32767).toShort()
                buf[i * 2 + 1] = (r * master).toInt().coerceIn(-32768, 32767).toShort()
                pos++
            }
            track0.write(buf, 0, buf.size)
            if (abs(master) < 0.0005f && want == Track.NONE) {
                idle++
                if (idle > 200) break
            } else idle = 0
        }
        track0.stop(); track0.release(); at = null
    }
}
