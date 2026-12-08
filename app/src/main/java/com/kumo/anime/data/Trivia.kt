package com.kumo.anime.data

import android.content.Context
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json
import java.io.File
import java.time.LocalDate

/** The day's trivia question: four choices, one of them right. */
@Serializable
data class Question(
    /** The day it belongs to, as yyyymmdd. */
    val day: Int,
    val text: String,
    val options: List<String>,
    /** Which of [options] is right. */
    val answer: Int,
    /** The show the question is about, for opening its page afterwards. */
    val showId: Int,
)

/** A person's trivia record, saved on their profile where friends can see it. */
data class TriviaScore(
    /** The last day they answered, as yyyymmdd; 0 if never. */
    val day: Int = 0,
    /** Which choice they picked that day. */
    val pick: Int = -1,
    /** Questions answered correctly: this is the score. */
    val right: Int = 0,
    val played: Int = 0,
    /** Days in a row answered correctly, up to [day]. */
    val streak: Int = 0,
    val best: Int = 0,
) {
    /** The record after answering [today]'s question. A wrong answer or a missed day starts the run again. */
    fun answered(today: Int, pick: Int, correct: Boolean): TriviaScore {
        if (today == day) return this
        val run = when {
            !correct -> 0
            day == dayBefore(today) -> streak + 1
            else -> 1
        }
        return TriviaScore(today, pick, right + if (correct) 1 else 0, played + 1, run, maxOf(best, run))
    }

    /** The run still standing on [today]: it lapses once a day goes by unanswered. */
    fun runOn(today: Int): Int = if (day == today || day == dayBefore(today)) streak else 0
}

fun dayOf(date: LocalDate): Int = date.year * 10000 + date.monthValue * 100 + date.dayOfMonth

fun dayBefore(day: Int): Int = dayOf(LocalDate.of(day / 10000, day / 100 % 100, day % 100).minusDays(1))

private enum class Ask { CHARACTER, STUDIO, YEAR, FIRST }

/** A number that depends on the day and the show but looks random, so each day's picks differ. */
private fun mix(day: Int, id: Int, salt: Int): Long {
    var z = day * 1_000_003L + id * 7_919L + salt * 104_729L + 0x9E3779B97F4A7C15uL.toLong()
    z = (z xor (z ushr 30)) * -0x40a7b892e31b1a47L
    z = (z xor (z ushr 27)) * -0x6b2fb644ecceee15L
    return z xor (z ushr 31)
}

/**
 * Builds the question for [day] from a page of well-known shows. The same day and the same shows
 * always give the same question, so friends are asked the same thing. Null if the shows don't
 * have enough to go on.
 */
fun buildQuestion(day: Int, facts: List<TriviaFact>): Question? {
    val shows = facts.distinctBy { it.title }
    if (shows.size < 4) return null
    val kinds = Ask.entries
    val first = Math.floorMod(mix(day, 0, 0), kinds.size.toLong()).toInt()
    for (step in kinds.indices) {
        val made = when (kinds[(first + step) % kinds.size]) {
            Ask.CHARACTER -> aboutCharacter(day, shows)
            Ask.STUDIO -> aboutStudio(day, shows)
            Ask.YEAR -> aboutYear(day, shows)
            Ask.FIRST -> aboutFirst(day, shows)
        }
        if (made != null) return made
    }
    return null
}

private fun List<TriviaFact>.shuffled(day: Int, salt: Int) = sortedBy { mix(day, it.id, salt) }

private fun aboutCharacter(day: Int, shows: List<TriviaFact>): Question? {
    // A character named in the title would give the answer away.
    val subject = shows.filter { s ->
        val lead = s.lead ?: return@filter false
        val inTitle = titleWords(s.title).toSet()
        titleWords(lead).none { it in inTitle }
    }.shuffled(day, 1).firstOrNull() ?: return null
    val others = shows.filter { it.id != subject.id }.shuffled(day, 2).take(3)
    if (others.size < 3) return null
    val options = (others + subject).shuffled(day, 3)
    return Question(day, "Which anime is ${subject.lead} from?", options.map { it.title }, options.indexOf(subject), subject.id)
}

private fun aboutStudio(day: Int, shows: List<TriviaFact>): Question? {
    // Shows made by two studios together are skipped, so there's exactly one right answer.
    val subject = shows.filter { it.studios.size == 1 }.shuffled(day, 4).firstOrNull() ?: return null
    val right = subject.studios.single()
    val wrong = shows.shuffled(day, 5).flatMap { it.studios }.distinctBy { it.lowercase() }
        .filter { !it.equals(right, ignoreCase = true) }.take(3)
    if (wrong.size < 3) return null
    val options = (wrong + right).sortedBy { mix(day, it.lowercase().hashCode(), 6) }
    return Question(day, "Which studio made ${subject.title}?", options, options.indexOf(right), subject.id)
}

private fun aboutYear(day: Int, shows: List<TriviaFact>): Question? {
    val subject = shows.filter { it.year != null }.shuffled(day, 7).firstOrNull() ?: return null
    val year = subject.year!!
    val wrong = (year - 4..year + 4).filter { it != year && it <= day / 10000 }.sortedBy { mix(day, it, 8) }.take(3)
    if (wrong.size < 3) return null
    val options = (wrong + year).sorted()
    val verb = if (subject.film) "come out" else "first air"
    return Question(day, "What year did ${subject.title} $verb?", options.map { it.toString() }, options.indexOf(year), subject.id)
}

private fun aboutFirst(day: Int, shows: List<TriviaFact>): Question? {
    // Four shows from four different years, so one is plainly the earliest.
    val options = shows.filter { it.year != null }.shuffled(day, 9).distinctBy { it.year }.take(4)
    if (options.size < 4) return null
    val oldest = options.minBy { it.year!! }
    return Question(day, "Which of these came out first?", options.map { it.title }, options.indexOf(oldest), oldest.id)
}

/**
 * The trivia question of the day. It's made on the phone from AniList's best-known shows, picked
 * by the date, so everyone gets the same one without anything being sent out to them.
 */
object Trivia {
    /** How many pages of AniList's most popular shows questions are drawn from: about the top 300. */
    private const val PAGES = 6
    private val json = Json { ignoreUnknownKeys = true }
    private var file: File? = null
    @Volatile private var loaded: Question? = null

    fun init(ctx: Context) {
        file = File(ctx.filesDir, "trivia.json")
    }

    fun today(): Int = dayOf(LocalDate.now())

    /** Today's question. Kept on the phone once made, so it stays the same all day and opens without a wait. */
    suspend fun question(day: Int = today()): Question {
        loaded?.takeIf { it.day == day }?.let { return it }
        val saved = withContext(Dispatchers.IO) {
            runCatching { file?.takeIf { it.exists() }?.readText()?.let { json.decodeFromString<Question>(it) } }.getOrNull()
        }
        if (saved != null && saved.day == day) return saved.also { loaded = it }
        val page = 1 + Math.floorMod(mix(day, 0, 10), PAGES.toLong()).toInt()
        val made = buildQuestion(day, AniList.triviaFacts(page))
            ?: throw AniListException("Today's question couldn't be put together. Try again later.")
        loaded = made
        withContext(Dispatchers.IO) { runCatching { file?.writeText(json.encodeToString(Question.serializer(), made)) } }
        return made
    }
}
