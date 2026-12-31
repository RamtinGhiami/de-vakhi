package com.devakhi.app.missions

/** Sentences of the typing mission and the forgiving comparison with what was typed. */
object TypingText {
    val sentences get() = if (com.devakhi.app.core.Store.state.value.settings.english) listOf(
        "Today starts with one step", "I am ready for a new morning", "Open the window and let in the light",
        "Every day is a fresh start", "Time to get moving", "I keep the promises I make to myself",
    ) else persian
    private val persian = listOf(
        "امروز روز خوبیه، پاشو بسازش",
        "خورشید دراومده، نوبت منه",
        "پنج دقیقه خواب دیگه دردی دوا نمی‌کنه",
        "یه لیوان آب و بعدش یه شروع تازه",
        "من بیدارم و حالم خوبه",
        "رختخواب رو ول کن، دنیا منتظره",
        "هر صبح یه فرصت تازه‌ست",
        "کارهای بزرگ از همین صبح شروع می‌شن",
        "چایی تازه‌دم از خواب شیرین‌تره",
        "امروز از دیروز یه قدم جلوترم",
        "پرده رو بزن کنار، نور بیاد تو",
        "صبح زود مال آدم‌های زرنگه",
        "خواب بسه، زندگی صدام می‌زنه",
        "با یه لبخند روزم رو شروع می‌کنم",
        "نون تازه منتظر آدم سحرخیزه",
        "قول دیشبم رو یادم نرفته",
        "پتو رو کنار زدم و برنده شدم",
        "اول صورتم رو می‌شورم، بعد دنیا رو می‌گیرم",
        "تنبلی رو زیر بالش جا گذاشتم",
        "یه نفس عمیق می‌کشم و بلند می‌شم",
        "امروز کار نیمه‌تموم رو تموم می‌کنم",
        "گنجشک‌ها بیدارن، منم بیدارم",
        "هوای صبح رو نباید از دست داد",
        "از جام پا شدم و پشیمون نیستم",
        "آروم آروم ولی مطمئن راه می‌افتم",
        "امشب زودتر می‌خوابم، الان وقت کاره",
        "آدم بیدار به آرزوهاش می‌رسه",
        "سخت‌ترین کار امروز رو همین الان انجام دادم",
        "صبحونه‌ی خوب حق آدم بیداره",
        "د وخی که روز داره می‌ره",
    )

    fun normalise(text: String): String = Normal(text).text

    fun matches(target: String, typed: String): Boolean {
        val walk = Walk(target, typed)
        return walk.wantedDone && walk.typedDone
    }

    /** How much of [target], in characters of the original text, has been typed correctly. */
    fun matchedLength(target: String, typed: String): Int {
        val walk = Walk(target, typed)
        return if (walk.wantedDone) target.length else walk.wanted.origin[walk.reached]
    }

    /** True if something in [typed] does not belong to [target]. */
    fun hasMistake(target: String, typed: String): Boolean = !Walk(target, typed).typedDone

    /**
     * True if more text appeared at once than a keyboard's word suggestion can insert. Compares the
     * contents, because pasting over selected text may hardly change the length.
     */
    fun isPaste(target: String, before: String, after: String): Boolean {
        val prefix = before.commonPrefixWith(after).length
        val suffix = before.drop(prefix).commonSuffixWith(after.drop(prefix)).length
        val inserted = after.length - prefix - suffix
        // Keyboards may suggest a longer word than the wanted one, hence the lower bound.
        val longestWord = target.split(' ').maxOf { it.length }.coerceAtLeast(8)
        return inserted > longestWord + 1
    }

    /** How far [typed] follows [target]. A half-space may be typed, typed as a space, or left out. */
    private class Walk(target: String, typed: String) {
        val wanted = Normal(target)
        val reached: Int
        val wantedDone: Boolean
        val typedDone: Boolean

        init {
            val given = normalise(typed)
            var i = 0
            var j = 0
            while (i < wanted.text.length && j < given.length) {
                if (wanted.text[i] == given[j]) j++ else if (target[wanted.origin[i]] != '\u200C') break
                i++
            }
            reached = i
            wantedDone = i == wanted.text.length
            typedDone = j == given.length
        }
    }

    /** The simplified text, and for each of its characters the position it came from. */
    private class Normal(source: String) {
        val origin = mutableListOf<Int>()
        val text: String

        init {
            val out = StringBuilder()
            source.forEachIndexed { i, char ->
                val simple = simplify(char) ?: return@forEachIndexed
                if (simple == ' ' && (out.isEmpty() || out.last() == ' ')) return@forEachIndexed
                out.append(simple)
                origin += i
            }
            text = out.toString().trimEnd()
        }
    }

    // Escapes, because these letters look the same as the ones they are replaced with.
    private fun simplify(char: Char): Char? = when (char) {
        '\u064A', '\u0649' -> '\u06CC' // Arabic yeh, alef maksura
        '\u0643' -> '\u06A9' // Arabic kaf
        '\u0629', '\u06C0' -> '\u0647' // teh marbuta, heh with yeh above
        '\u0622', '\u0623', '\u0625' -> '\u0627' // alef with madda or hamza
        in '\u064B'..'\u065F', '\u0670', '\u0640', '\u200D', '\u200E', '\u200F' -> null
        else -> if (char.isLetterOrDigit()) char else ' '
    }
}
