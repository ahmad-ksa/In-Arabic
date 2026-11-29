// SPDX-License-Identifier: LicenseRef-AGPL-3.0-only-OpenSSL
// Google's Arabic says «you» to a man (and «babe» to a woman). When the line is said to a woman (Talk works out
// whom from who spoke before), what is sure is changed for her, and the rest is left as it is:
//  - you, your: «أنت» → «أنتي», «لك»، «معك»، «حالك» → «لكي»، «معكي»، «حالكي» (not where the «ك» is the word's own:
//    «تلك»، «المحرك»، «تتحرك»);
//  - orders: «تعال»، «اسمع»، «خذه»، «دعني» → «تعالي»، «اسمعي»، «خذيه»، «دعيني»;
//  - a verb said to her after a question or a «not»: «هل تريد» → «هل تريدين»، «لم تكن» → «لم تكوني»، «لا تتحرك»
//    (Don't move) → «لا تتحركي»;
//  - what she is called: «يا حقير»، «أنت مجنون»، «عزيزي»، «أيها» → «يا حقيرة»، «أنتي مجنونة»، «عزيزتي»، «أيتها».
// Said to a man, only the other way round of what Google says to a woman: «عزيزتي»، «حبيبتي»، «أنتي»، «أيتها».
// Measured on the 176 lines of the game file with a man's and a woman's Arabic: 98 % of the words it changes are
// right (GenderTest).

package com.inarabic.translate

object Gender
{
	private val WORD = Regex("[\\u0621-\\u064A\\u064B-\\u0652\\u0670\\u0640]+")
	private val MARKS = Regex("[\\u064B-\\u0652\\u0670\\u0640]")

	private val ORDERS = mapOf("تعال" to "تعالي", "ابق" to "ابقي", "اذهب" to "اذهبي", "اسمع" to "اسمعي", "انظر" to "انظري",
		"اخرج" to "اخرجي", "ادخل" to "ادخلي", "توقف" to "توقفي", "اهدأ" to "اهدئي", "أسرع" to "أسرعي", "اسرع" to "اسرعي",
		"انتظر" to "انتظري", "خذ" to "خذي", "قل" to "قولي", "افعل" to "افعلي", "اركب" to "اركبي", "ارجع" to "ارجعي", "امش" to "امشي",
		"اجلس" to "اجلسي", "اصمت" to "اصمتي", "اخرس" to "اخرسي", "واخرس" to "واخرسي", "ابتعد" to "ابتعدي", "اترك" to "اتركي",
		"أطفئ" to "أطفئي", "اهرب" to "اهربي", "احذر" to "احذري", "انتبه" to "انتبهي", "استمع" to "استمعي", "اغرب" to "اغربي",
		"تحرك" to "تحركي", "ركز" to "ركزي", "اقفز" to "اقفزي", "انزل" to "انزلي", "اتبع" to "اتبعي", "تأكد" to "تأكدي",
		"استمتع" to "استمتعي", "أفرغ" to "أفرغي", "اشتر" to "اشتري", "حاول" to "حاولي", "كف" to "كفي", "ساعد" to "ساعدي",
		"أعط" to "أعطي", "دع" to "دعي", "اقترب" to "اقتربي", "أخبر" to "أخبري", "اختر" to "اختاري", "افتح" to "افتحي",
		"اهتم" to "اهتمي", "ابدأ" to "ابدئي", "فابدأ" to "فابدئي", "عد" to "عودي", "ابحث" to "ابحثي")
	/** an order with «me» on it */
	private val ORDERS_ME = mapOf("دعني" to "دعيني", "أعطني" to "أعطيني", "ساعدني" to "ساعديني", "صدقني" to "صدقيني",
		"اتبعني" to "اتبعيني", "أخبرني" to "أخبريني", "اتركني" to "اتركيني", "انتظرني" to "انتظريني", "اسمعني" to "اسمعيني",
		"كلمني" to "كلميني", "خذني" to "خذيني")
	/** what she is (after «أنت», «يا», «أيها») */
	private val CALLED = mapOf("حقير" to "حقيرة", "لعين" to "لعينة", "اللعين" to "اللعينة", "مجنون" to "مجنونة", "مجنونا" to "مجنونة",
		"محظوظ" to "محظوظة", "جبان" to "جبانة", "غبي" to "غبية", "عنيد" to "عنيدة", "متوتر" to "متوترة", "مسطول" to "مسطولة",
		"ذاهب" to "ذاهبة", "خارج" to "خارجة", "مستعد" to "مستعدة", "متأكد" to "متأكدة", "مفلس" to "مفلسة", "منتش" to "منتشية",
		"مثير" to "مثيرة", "جميل" to "جميلة", "وسيم" to "جميلة", "سارق" to "سارقة", "مستيقظ" to "مستيقظة", "محترف" to "محترفة",
		"متعب" to "متعبة", "جاد" to "جادة", "مألوفا" to "مألوفة", "منخفضا" to "منخفضة", "مرتاحا" to "مرتاحة", "شجاع" to "شجاعة",
		"أحمق" to "حمقاء", "الأحمق" to "الحمقاء", "كالأحمق" to "كالحمقاء")
	private val CALLED_AFTER = setOf("أنت", "أنتي", "وأنت", "وأنتي", "يا", "أيها", "أيتها")
	/** «ك» that is the word's own, not «you» */
	private val OWN_K = setOf("ذلك", "لذلك", "هناك", "كذلك", "تلك", "بتلك", "هنالك", "أولئك", "بذلك")
	private val OWN_K_ROOTS = listOf("حرك", "ملك", "شارك", "ترك", "درك", "ضحك", "سك", "بارك", "شك", "هلك", "فك", "سلك")
	private val WITH_YOU = setOf("لك", "بك", "معك", "عنك", "منك", "إليك", "عليك", "فيك")
	/** a verb after these is said to her: «تريدين» */
	private val ASKING = setOf("هل", "ألا", "لا", "ما", "ماذا", "لماذا", "كيف", "أين", "متى", "أنت", "أنتي", "وأنت", "وأنتي",
		"إذا", "إن", "لو", "عندما", "أما")
	/** a verb after these loses its «ن»: «تكوني», «تتحركي» */
	private val CUT = setOf("لم", "لن", "أن", "كي", "حتى", "لكي", "ألم", "ألن", "ألا")
	private val VERB = Regex("[وف]?ت[\\u0621-\\u064A]{2,5}")
	private val NOT_VERB_END = listOf("ين", "ون", "ة", "ان", "ي", "ت", "ا", "ني", "نا", "ه", "ها", "هم", "كم")
	private val DONT = Regex("(?:^|[.!?,:]\\s*)don'?t\\b", RegexOption.IGNORE_CASE)

	/** [arabic] (Google's, for [english]) as said to [to]: 'f' a woman, 'm' a man, null not known (left as it is) */
	fun fit(english: String, arabic: String, to: Char?): String = when(to)
	{
		'f' -> toWoman(english, arabic)
		'm' -> toMan(arabic)
		else -> arabic
	}

	/** lines under each other, each said to its own one ([to]: one for each line, as Talk plans them) */
	fun fitLines(english: String, arabic: String, to: List<Char?>): String
	{
		val en = english.split('\n'); val ar = arabic.split('\n')
		return if(en.size == ar.size) ar.indices.joinToString("\n") { fit(en[it], ar[it], to.getOrNull(it)) }
			else fit(english, arabic, to.firstOrNull())
	}

	private inline fun words(arabic: String, change: (bare: String, prev: String, prev2: String) -> String?): String
	{
		val out = StringBuilder()
		var pos = 0
		var prev = ""; var prev2 = ""
		for(m in WORD.findAll(arabic))
		{
			out.append(arabic, pos, m.range.first)
			val bare = MARKS.replace(m.value, "")
			out.append(change(bare, prev, prev2) ?: m.value)
			prev2 = prev; prev = bare
			pos = m.range.last + 1
		}
		out.append(arabic, pos, arabic.length)
		return out.toString()
	}

	fun toWoman(english: String, arabic: String): String = words(arabic) { b, prev, prev2 ->
		when
		{
			b == "أنت" || b == "وأنت" || b == "فأنت" -> b + "ي"
			b in ORDERS_ME -> ORDERS_ME[b]
			b in ORDERS -> ORDERS[b]
			b.endsWith("ها") && b.dropLast(2) in ORDERS -> ORDERS[b.dropLast(2)] + "ها"
			b.endsWith("ه") && b.dropLast(1) in ORDERS -> ORDERS[b.dropLast(1)] + "ه"
			b == "عزيزي" -> "عزيزتي"
			b == "حبيبي" -> "حبيبتي"
			b == "أيها" -> "أيتها"
			b in CALLED && (prev in CALLED_AFTER || prev2 == "أنت" || prev2 == "أنتي") -> CALLED[b]
			b in WITH_YOU -> b + "ي"
			b.endsWith("ك") && b.length >= 3 && b !in OWN_K && !b.startsWith("ال") && OWN_K_ROOTS.none { it in b } -> b + "ي"
			b == "تكن" && prev in CUT -> "تكوني"
			VERB.matches(b) && NOT_VERB_END.none { b.endsWith(it) } && (prev in ASKING || prev in CUT) ->
				b + if(prev in CUT || (prev == "لا" && DONT.containsMatchIn(english))) "ي" else "ين"
			else -> null
		}
	}

	fun toMan(arabic: String): String = words(arabic) { b, _, _ ->
		when(b)
		{
			"أنتي", "وأنتي" -> b.dropLast(1)
			"أنت", "وأنت" -> b // «أنتِ»: its mark taken off
			"عزيزتي" -> "عزيزي"
			"حبيبتي" -> "حبيبي"
			"أيتها" -> "أيها"
			else -> null
		}
	}
}
