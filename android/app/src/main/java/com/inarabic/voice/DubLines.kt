// SPDX-License-Identifier: LicenseRef-AGPL-3.0-only-OpenSSL
// What is spoken of a dialogue line, and by whom: «Lucia: Let's go.» is Lucia saying «هيا بنا». The name is
// not spoken (it is on screen); a line with no name has no known speaker.

package com.inarabic.voice

object DubLines
{
	class Part(val speaker: String?, val arabic: String, val end: Int)

	// one to three capitalised words («Kolt & Associates» too), then a colon: the speaker
	private val NAME = Regex("^\\s*([A-Z][A-Za-z'.\\-]*(?:\\s(?:&\\s)?[A-Z][A-Za-z'.\\-]*){0,2})\\s*:\\s*(.*)$")
	// labels that are not people
	private val NOT_PEOPLE = setOf("tip", "hint", "note", "objective", "mission", "goal", "task", "warning", "new", "info", "help")

	fun speaker(english: String): String?
	{
		// as read right («PTT Youngin$:» is «PTT Youngins:»)
		val m = NAME.find(com.inarabic.translate.Games.ocr(english)) ?: return null
		val n = com.inarabic.translate.Games.speakerName(m.groupValues[1].trim())
		return n.takeUnless { it.lowercase() in NOT_PEOPLE || m.groupValues[2].isBlank() }
	}

	// a sentence: it ends as said words do (a task or a button, «Go to Vicki», «VATRA SMG», does not)
	private val SENTENCE = Regex("[.!?…,][\"'”)]*\\s*$")

	/** what of the lines is dubbed: everything (the game's sound), what is said (a line with a speaker's name, or a
	 * sentence when the game shows no names; a task, «Return to Jason with the pills», is not), or only named lines */
	enum class Speech { ALL, SAID, NAMED }

	/** [english] is dubbed under [only] */
	fun said(english: String, only: Speech) = when(only)
	{
		Speech.ALL -> true
		Speech.NAMED -> speaker(english) != null
		Speech.SAID -> speaker(english) != null || SENTENCE.containsMatchIn(english)
	}

	/** the Arabic without the speaker's name in front of it */
	private fun withoutName(arabic: String): String
	{
		val i = arabic.indexOfFirst { it == ':' || it == '：' }
		return if(i in 1..24) arabic.substring(i + 1).trim() else arabic.trim()
	}

	// the language a line is said in, before it («Lucia: In Spanish: …», «Unknown Language: …»): shown, not said,
	// as a speaker's name is not
	private val LANGUAGE = Regex("^(?:[^:]{1,40}:\\s*)?(?:Unknown Language|In [A-Z][a-z]+)\\s*:")

	/** what is said of the Arabic [ar] of the English [en]: without its speaker's name ([named]) nor its language */
	private fun spoken(en: String, ar: String, named: Boolean): String
	{
		var a = if(named) withoutName(ar) else ar.trim()
		if(LANGUAGE.containsMatchIn(en)) a = withoutName(a)
		// what the game says is done, not said («[laughs]», «(sighs)»): shown, not read out
		if(CUE.containsMatchIn(en)) a = a.replace(Regex("\\s*[\\[(（][^\\])）]{1,30}[\\])）]\\s*"), " ").trim()
		return a
	}

	private val CUE = Regex("[\\[(][A-Za-z ]{2,30}[\\])]")

	fun lines(text: String) = text.split('\n').map { it.trim() }.filter { it.isNotEmpty() }

	/**
	 * The parts to speak of the lines [en] with their translations [ar] (a line of its own may be another
	 * person). Lines of the same speaker one after the other are said together; [Part.end] is how many of the
	 * lines are said once that part is; only the lines [said] under [only] are.
	 */
	fun parts(en: List<String>, ar: List<String>, only: Speech): List<Part>
	{
		if(en.isEmpty() || ar.isEmpty()) return emptyList()
		if(en.size != ar.size)
		{
			// the lines do not match one to one: said as one (by the first line's speaker)
			val s = speaker(en[0])
			if(!said(en.joinToString(" "), only)) return emptyList()
			val a = ar.joinToString(" ")
			return listOf(Part(s, spoken(en[0], a, s != null), en.size))
		}
		val out = ArrayList<Part>()
		for(i in en.indices)
		{
			val s = speaker(en[i])
			if(!said(en[i], only)) continue
			val a = spoken(en[i], ar[i], s != null)
			if(a.isBlank()) continue
			val last = out.lastOrNull()
			// lines of the same speaker one after the other (or, in a game without names, the person going on)
			if(last != null && last.end == i && s == last.speaker) out[out.size - 1] = Part(last.speaker, last.arabic + " " + a, i + 1)
			else out += Part(s, a, i + 1)
		}
		return out
	}
}
