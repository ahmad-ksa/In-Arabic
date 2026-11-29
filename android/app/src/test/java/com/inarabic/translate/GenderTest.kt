package com.inarabic.translate

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class GenderTest
{
	@Test fun saidToAWoman()
	{
		assertEquals("كيف حالكي؟", Gender.toWoman("How you feeling?", "كيف حالك؟"))
		assertEquals("أنتي. ابقي مكانكي. لا تتحركي.", Gender.toWoman("You. Stay. Don't move.", "أنت. ابق مكانك. لا تتحرك."))
		assertEquals("هل تريدين أن نرى من يصل أولًا؟", Gender.toWoman("Wanna see who gets there first?", "هل تريد أن نرى من يصل أولًا؟"))
		assertEquals("لماذا أنتي متوترة هكذا؟", Gender.toWoman("Why are you so uptight?", "لماذا أنت متوتر هكذا؟"))
		assertEquals("خذيه يا عزيزتي", Gender.toWoman("Take it, honey", "خذه يا عزيزي"))
		// the «ك» of the word itself stays (the order is said to her)
		assertEquals("أطفئي المحرك، تلك سيارة", Gender.toWoman("Cut the engine, that's a car", "أطفئ المحرك، تلك سيارة"))
		// «لا تعرف» (you don't know) is not «don't»: «لا تعرفين»
		assertEquals("لا تعرفين", Gender.toWoman("You don't know", "لا تعرف"))
	}

	@Test fun saidToAMan()
	{
		assertEquals("شكرًا يا عزيزي.", Gender.fit("Thanks, babe.", "شكرًا يا عزيزتي.", 'm'))
		assertEquals("أنت مجنون", Gender.fit("You're crazy", "أنتِ مجنون", 'm'))
		assertEquals("كما هي", Gender.fit("As it is", "كما هي", null))
	}

	/** on the game file's lines with a man's and a woman's Arabic: what it changes is right almost always */
	@Test fun rightOnTheGameFile()
	{
		Games.select("Grand Theft Auto VI")
		val src = java.io.File("src/main/java/com/inarabic/translate/Games.kt").readText()
		val pairs = Regex("Fix\\(\"([^\"]+)\", \"([^\"]+)\"").findAll(src).map { it.groupValues[1] to it.groupValues[2] }.toList()
		val word = Regex("[\\u0621-\\u064A\\u064B-\\u0652]+")
		fun bare(t: String) = t.replace(Regex("[\\u064B-\\u0652]"), "").replace("أنتِ", "أنتي")
		var right = 0; var wrong = 0
		for((man, woman) in pairs)
		{
			val got = word.findAll(bare(Gender.toWoman("", man))).map { it.value }.toList()
			val want = word.findAll(bare(woman.replace("أنتِ", "أنتي"))).map { it.value }.toList()
			val was = word.findAll(bare(man)).map { it.value }.toList()
			if(got.size != want.size || got.size != was.size) continue
			for(i in got.indices) if(got[i] != was[i]) { if(got[i] == want[i]) right++ else wrong++ }
		}
		assertTrue("right $right, wrong $wrong", right > 150 && wrong * 100 <= (right + wrong) * 5)
	}
}
