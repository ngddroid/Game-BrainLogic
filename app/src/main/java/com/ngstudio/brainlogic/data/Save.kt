package com.ngstudio.brainlogic.data

import android.content.Context
import android.util.Base64
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import com.ngstudio.brainlogic.core.Achievements
import com.ngstudio.brainlogic.core.Catalog
import com.ngstudio.brainlogic.core.Difficulty
import com.ngstudio.brainlogic.core.ItemType
import com.ngstudio.brainlogic.core.LevelKind
import com.ngstudio.brainlogic.core.Metric
import com.ngstudio.brainlogic.core.Mode
import com.ngstudio.brainlogic.core.Rewards
import org.json.JSONArray
import org.json.JSONObject
import java.io.File
import java.time.LocalDate

/**
 * Everything the player owns and has done, stored offline in files/save.json.
 * Compose reads the mutable states directly; [rev] bumps on any change so derived UI refreshes.
 */
object Save {
    private lateinit var file: File

    var rev by mutableIntStateOf(0); private set
    var onboarded by mutableStateOf(false); private set
    var coins by mutableIntStateOf(0); private set
    var coinsEarned = 0L; private set
    /** Stars per level (index = level), 0..3. */
    private var stars = ByteArray(Difficulty.MAX_LEVEL + 1)
    /** Highest level unlocked by playing (level 1 at the start). */
    var maxUnlocked by mutableIntStateOf(1); private set
    /** Levels unlocked by a (debug) rewarded ad. */
    private val adUnlocked = HashSet<Int>()
    val owned = HashSet<String>()
    var skin by mutableStateOf("tactical"); private set
    var theme by mutableStateOf("cyber"); private set
    var fx by mutableStateOf("sparks"); private set
    val powers = HashMap<String, Int>()

    // Settings
    var music by mutableStateOf(true)
    var sfx by mutableStateOf(true)
    var vibration by mutableStateOf(true)
    var effects by mutableStateOf(true)
    /** 1 = high, 0 = battery saver. */
    var quality by mutableIntStateOf(1)

    // Stats
    var hits = 0L; private set
    var misses = 0L; private set
    var bestCombo = 0; private set
    var perfects = 0; private set
    var bosses = 0; private set
    var reactionSum = 0L; private set
    var reactionCount = 0L; private set
    var fastestMs = 0; private set
    var blitzBest = 0; private set
    var runs = 0; private set
    val modeHits = IntArray(Mode.entries.size)
    val modeTrials = IntArray(Mode.entries.size)
    val modeCleared = BooleanArray(Mode.entries.size)

    // Daily systems (epoch days)
    var dailyStreak = 0; private set
    var dailyLastDay = -1L; private set
    var dailyTotal = 0; private set
    var shields = 1; private set
    var loginIndex = 0; private set
    var loginLastDay = -1L; private set
    var spinLastDay = -1L; private set
    var chestsOpened = 0; private set
    /** Day the Daily Gift popped up by itself (so it shows at most once a day). */
    var giftShownDay = -1L
    val claimed = HashSet<String>()

    fun init(ctx: Context) {
        file = File(ctx.filesDir, "save.json")
        owned += Catalog.freeIds
        powers.putAll(mapOf("peek" to 2, "freeze" to 2, "shield" to 1, "heart" to 1))
        if (file.exists()) try { load(JSONObject(file.readText())) } catch (_: Exception) {}
        bump()
    }

    private fun bump() { rev++ }

    // ------------------------------------------------------------------ persistence

    @Synchronized fun persist() {
        if (!::file.isInitialized) return
        val o = JSONObject()
        o.put("v", 2)
        o.put("onboarded", onboarded)
        o.put("coins", coins); o.put("coinsEarned", coinsEarned)
        o.put("stars", Base64.encodeToString(stars, Base64.NO_WRAP))
        o.put("maxUnlocked", maxUnlocked)
        o.put("adUnlocked", JSONArray(adUnlocked.toList()))
        o.put("owned", JSONArray(owned.toList()))
        o.put("skin", skin); o.put("theme", theme); o.put("fx", fx)
        o.put("powers", JSONObject(powers as Map<*, *>))
        o.put("music", music); o.put("sfx", sfx); o.put("vibration", vibration); o.put("effects", effects); o.put("quality", quality)
        o.put("hits", hits); o.put("misses", misses); o.put("bestCombo", bestCombo); o.put("perfects", perfects); o.put("bosses", bosses)
        o.put("reactionSum", reactionSum); o.put("reactionCount", reactionCount); o.put("fastestMs", fastestMs)
        o.put("blitzBest", blitzBest); o.put("runs", runs)
        o.put("modeHits", JSONArray(modeHits.toList())); o.put("modeTrials", JSONArray(modeTrials.toList()))
        o.put("modeCleared", JSONArray(modeCleared.toList()))
        o.put("dailyStreak", dailyStreak); o.put("dailyLastDay", dailyLastDay); o.put("dailyTotal", dailyTotal); o.put("shields", shields)
        o.put("loginIndex", loginIndex); o.put("loginLastDay", loginLastDay); o.put("spinLastDay", spinLastDay); o.put("chestsOpened", chestsOpened)
        o.put("claimed", JSONArray(claimed.toList()))
        o.put("giftShownDay", giftShownDay)
        val tmp = File(file.parentFile, "save.json.tmp")
        tmp.writeText(o.toString())
        tmp.renameTo(file)
    }

    private fun load(o: JSONObject) {
        onboarded = o.optBoolean("onboarded")
        coins = o.optInt("coins"); coinsEarned = o.optLong("coinsEarned")
        o.optString("stars").takeIf { it.isNotEmpty() }?.let { s ->
            val b = Base64.decode(s, Base64.NO_WRAP); b.copyInto(stars, 0, 0, minOf(b.size, stars.size))
        }
        maxUnlocked = o.optInt("maxUnlocked", 1).coerceIn(1, Difficulty.MAX_LEVEL)
        o.optJSONArray("adUnlocked")?.let { a -> for (i in 0 until a.length()) adUnlocked += a.getInt(i) }
        o.optJSONArray("owned")?.let { a -> for (i in 0 until a.length()) owned += a.getString(i) }
        skin = o.optString("skin", "tactical"); theme = o.optString("theme", "cyber"); fx = o.optString("fx", "sparks")
        // v2: the professional "Tactical" tiles replace Neon Glass as the default look (Neon stays owned).
        if (o.optInt("v", 1) < 2 && skin == "neon") skin = "tactical"
        giftShownDay = o.optLong("giftShownDay", -1)
        o.optJSONObject("powers")?.let { p -> p.keys().forEach { k -> powers[k] = p.optInt(k) } }
        music = o.optBoolean("music", true); sfx = o.optBoolean("sfx", true); vibration = o.optBoolean("vibration", true)
        effects = o.optBoolean("effects", true); quality = o.optInt("quality", 1)
        hits = o.optLong("hits"); misses = o.optLong("misses"); bestCombo = o.optInt("bestCombo"); perfects = o.optInt("perfects"); bosses = o.optInt("bosses")
        reactionSum = o.optLong("reactionSum"); reactionCount = o.optLong("reactionCount"); fastestMs = o.optInt("fastestMs")
        blitzBest = o.optInt("blitzBest"); runs = o.optInt("runs")
        o.optJSONArray("modeHits")?.let { a -> for (i in 0 until minOf(a.length(), modeHits.size)) modeHits[i] = a.getInt(i) }
        o.optJSONArray("modeTrials")?.let { a -> for (i in 0 until minOf(a.length(), modeTrials.size)) modeTrials[i] = a.getInt(i) }
        o.optJSONArray("modeCleared")?.let { a -> for (i in 0 until minOf(a.length(), modeCleared.size)) modeCleared[i] = a.getBoolean(i) }
        dailyStreak = o.optInt("dailyStreak"); dailyLastDay = o.optLong("dailyLastDay", -1); dailyTotal = o.optInt("dailyTotal"); shields = o.optInt("shields", 1)
        loginIndex = o.optInt("loginIndex"); loginLastDay = o.optLong("loginLastDay", -1); spinLastDay = o.optLong("spinLastDay", -1)
        chestsOpened = o.optInt("chestsOpened")
        o.optJSONArray("claimed")?.let { a -> for (i in 0 until a.length()) claimed += a.getString(i) }
    }

    // ------------------------------------------------------------------ progress

    fun today(): Long = LocalDate.now().toEpochDay()

    fun starsOf(level: Int): Int = if (level in 1..Difficulty.MAX_LEVEL) stars[level].toInt() else 0
    fun cleared(level: Int): Boolean = starsOf(level) > 0
    fun isUnlocked(level: Int): Boolean = level <= maxUnlocked || level in adUnlocked
    val totalStars: Int get() { var s = 0; for (i in 1..maxUnlocked.coerceAtMost(Difficulty.MAX_LEVEL)) s += stars[i]; for (l in adUnlocked) if (l > maxUnlocked) s += stars[l]; return s }
    val highestCleared: Int get() = (maxUnlocked - 1).coerceAtLeast(0)
    /** The level the PLAY button opens. */
    val nextLevel: Int get() = maxUnlocked.coerceAtMost(Difficulty.MAX_LEVEL)

    fun completeOnboarding() { onboarded = true; bump(); persist() }
    fun replayOnboarding() { onboarded = false; bump() }

    fun unlockByAd(level: Int) { adUnlocked += level; bump(); persist() }

    data class ClearResult(val coins: Int, val firstClear: Boolean, val newStars: Int, val chest: Boolean)

    /** Records a cleared level and pays coins. Returns what the player got. */
    fun recordClear(level: Int, kind: LevelKind, starsWon: Int, modes: List<Mode>): ClearResult {
        val prev = starsOf(level)
        val first = prev == 0
        val pay = Rewards.levelCoins(level, kind, starsWon, first, prev)
        val starsBefore = totalStars
        if (starsWon > prev) stars[level] = starsWon.toByte()
        if (level >= maxUnlocked && level < Difficulty.MAX_LEVEL) maxUnlocked = level + 1
        if (first && starsWon == 3) perfects++ else if (starsWon == 3 && prev < 3) perfects++
        if (first && kind != LevelKind.NORMAL) bosses++
        modes.forEach { modeCleared[it.ordinal] = true }
        addCoins(pay)
        val chest = totalStars / Rewards.STARS_PER_CHEST > starsBefore / Rewards.STARS_PER_CHEST
        bump(); persist()
        return ClearResult(pay, first, (starsWon - prev).coerceAtLeast(0), chest)
    }

    fun recordRun(hitsN: Int, missesN: Int, combo: Int, reactionSumMs: Long, reactionN: Int, fastest: Int, perMode: Map<Mode, IntArray>) {
        runs++
        hits += hitsN; misses += missesN
        bestCombo = maxOf(bestCombo, combo)
        reactionSum += reactionSumMs; reactionCount += reactionN
        if (fastest in 1 until Int.MAX_VALUE && (fastestMs == 0 || fastest < fastestMs)) fastestMs = fastest
        perMode.forEach { (m, a) -> modeHits[m.ordinal] += a[0]; modeTrials[m.ordinal] += a[1] }
        bump(); persist()
    }

    fun recordBlitz(score: Int): Int {
        if (score > blitzBest) blitzBest = score
        val pay = Rewards.blitz(score)
        addCoins(pay); bump(); persist()
        return pay
    }

    // ------------------------------------------------------------------ economy

    fun addCoins(n: Int) {
        if (n <= 0) return
        coins += n; coinsEarned += n; bump()
    }

    fun spend(n: Int): Boolean {
        if (n > coins) return false
        coins -= n; bump(); persist(); return true
    }

    fun owns(id: String) = id in owned

    /** Debug and QA builds: every store item is free and boosts are unlimited, so testers can try everything. */
    val freeShop: Boolean get() = com.ngstudio.brainlogic.BuildConfig.DEBUG_TOOLS

    fun buy(id: String): Boolean {
        val item = Catalog.byId(id) ?: return false
        if (item.type == ItemType.POWER) {
            if (!freeShop && !spend(item.price)) return false
            powers[id] = (powers[id] ?: 0) + 1
            bump(); persist(); return true
        }
        if (owns(id)) return false
        if (!freeShop && !spend(item.price)) return false
        owned += id
        equip(id)
        return true
    }

    fun equip(id: String) {
        val item = Catalog.byId(id) ?: return
        if (!owns(id)) return
        when (item.type) {
            ItemType.SKIN -> skin = id
            ItemType.THEME -> theme = id
            ItemType.FX -> fx = id
            else -> {}
        }
        bump(); persist()
    }

    fun powerCount(id: String) = powers[id] ?: 0
    fun usePower(id: String): Boolean {
        val n = powerCount(id); if (n <= 0) return false
        powers[id] = n - 1; bump(); persist(); return true
    }
    fun grantPower(id: String, n: Int = 1) { powers[id] = powerCount(id) + n; bump(); persist() }

    // ------------------------------------------------------------------ daily

    /** Daily login: returns the reward index to show today, or -1 if already claimed. */
    fun loginRewardAvailable(): Int {
        val d = today()
        if (loginLastDay == d) return -1
        val idx = if (loginLastDay == d - 1) loginIndex % Rewards.dailyLogin.size else 0
        return idx
    }

    fun claimLogin(): Int {
        val idx = loginRewardAvailable(); if (idx < 0) return 0
        val pay = Rewards.dailyLogin[idx]
        loginIndex = idx + 1; loginLastDay = today()
        addCoins(pay)
        if (idx == Rewards.dailyLogin.size - 1) grantPower("shield")
        bump(); persist()
        return pay
    }

    fun spinAvailable(): Boolean = spinLastDay != today()
    fun markSpin() { spinLastDay = today(); bump(); persist() }
    fun spinBonus() { spinLastDay = today() - 1; bump() }

    fun dailyDone(): Boolean = dailyLastDay == today()

    /** Current streak as the player would see it today (a missed day breaks it unless a shield saves it). */
    fun streakNow(): Int {
        val d = today()
        return when {
            dailyLastDay == d || dailyLastDay == d - 1 -> dailyStreak
            dailyLastDay == d - 2 && shields > 0 -> dailyStreak
            else -> 0
        }
    }

    data class DailyResult(val coins: Int, val streak: Int, val shieldUsed: Boolean)

    fun recordDaily(): DailyResult {
        val d = today()
        var shieldUsed = false
        dailyStreak = when {
            dailyLastDay == d -> dailyStreak
            dailyLastDay == d - 1 -> dailyStreak + 1
            dailyLastDay == d - 2 && shields > 0 -> { shields--; shieldUsed = true; dailyStreak + 1 }
            else -> 1
        }
        if (dailyLastDay != d) dailyTotal++
        dailyLastDay = d
        val pay = Rewards.dailyVault(dailyStreak)
        addCoins(pay)
        if (dailyStreak % 7 == 0) shields++
        bump(); persist()
        return DailyResult(pay, dailyStreak, shieldUsed)
    }

    fun openChest(): Int {
        chestsOpened++
        addCoins(Rewards.CHEST_COINS)
        grantPower(listOf("peek", "freeze", "shield", "heart")[chestsOpened % 4])
        bump(); persist()
        return Rewards.CHEST_COINS
    }

    // ------------------------------------------------------------------ achievements

    fun metric(m: Metric): Int = when (m) {
        Metric.LEVELS -> highestCleared
        Metric.STARS -> totalStars
        Metric.PERFECTS -> perfects
        Metric.COMBO -> bestCombo
        Metric.BOSSES -> bosses
        Metric.DAILY_STREAK -> dailyStreak
        Metric.DAILY_TOTAL -> dailyTotal
        Metric.BLITZ_SCORE -> blitzBest
        Metric.COINS_EARNED -> coinsEarned.coerceAtMost(Int.MAX_VALUE.toLong()).toInt()
        Metric.MODE_CLEARED -> 0
        Metric.SKINS_OWNED -> Catalog.skins.count { it.id in owned }
        Metric.THEMES_OWNED -> Catalog.themes.count { it.id in owned }
        Metric.FAST_TAP -> fastestMs
        Metric.HITS -> hits.coerceAtMost(Int.MAX_VALUE.toLong()).toInt()
    }

    fun achieved(id: String): Boolean {
        val a = Achievements.all.firstOrNull { it.id == id } ?: return false
        return when (a.metric) {
            Metric.MODE_CLEARED -> modeCleared[a.target]
            Metric.FAST_TAP -> fastestMs in 1..a.target
            else -> metric(a.metric) >= a.target
        }
    }

    fun progress(id: String): Float {
        val a = Achievements.all.firstOrNull { it.id == id } ?: return 0f
        return when (a.metric) {
            Metric.MODE_CLEARED -> if (modeCleared[a.target]) 1f else 0f
            Metric.FAST_TAP -> if (fastestMs == 0) 0f else (a.target.toFloat() / fastestMs).coerceIn(0f, 1f)
            else -> (metric(a.metric).toFloat() / a.target).coerceIn(0f, 1f)
        }
    }

    fun claim(id: String): Int {
        val a = Achievements.all.firstOrNull { it.id == id } ?: return 0
        if (id in claimed || !achieved(id)) return 0
        claimed += id
        addCoins(a.coins)
        bump(); persist()
        return a.coins
    }

    val claimableCount: Int get() = Achievements.all.count { it.id !in claimed && achieved(it.id) }

    // ------------------------------------------------------------------ settings / debug

    fun saveSettings() { bump(); persist() }

    fun resetProgress() {
        stars = ByteArray(Difficulty.MAX_LEVEL + 1)
        maxUnlocked = 1; adUnlocked.clear()
        coins = 0; coinsEarned = 0
        owned.clear(); owned += Catalog.freeIds
        skin = "tactical"; theme = "cyber"; fx = "sparks"; giftShownDay = -1
        powers.clear(); powers.putAll(mapOf("peek" to 2, "freeze" to 2, "shield" to 1, "heart" to 1))
        hits = 0; misses = 0; bestCombo = 0; perfects = 0; bosses = 0; reactionSum = 0; reactionCount = 0; fastestMs = 0
        blitzBest = 0; runs = 0; modeHits.fill(0); modeTrials.fill(0); modeCleared.fill(false)
        dailyStreak = 0; dailyLastDay = -1; dailyTotal = 0; shields = 1; loginIndex = 0; loginLastDay = -1; spinLastDay = -1; chestsOpened = 0
        claimed.clear()
        bump(); persist()
    }

    fun debugClearTo(level: Int) {
        val l = level.coerceIn(1, Difficulty.MAX_LEVEL)
        for (i in 1..l) if (stars[i] == 0.toByte()) stars[i] = 3
        maxUnlocked = (l + 1).coerceAtMost(Difficulty.MAX_LEVEL)
        onboarded = true
        bump(); persist()
    }

    fun debugAddCoins(n: Int) { addCoins(n); persist() }

    @Volatile var debugAutopilot = false
    /** QA: the autopilot answers wrong on purpose (tests losing, continue and retry). */
    @Volatile var debugBadPilot = false
}
