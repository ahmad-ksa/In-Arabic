package com.inarabic.voice

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class DubLinesTest
{
	@Test fun nameInFront()
	{
		assertEquals("Lucia", DubLines.speaker("Lucia: Let's go."))
		assertEquals("Uncle Raul", DubLines.speaker("Uncle Raul: Not now."))
		assertEquals("Kolt & Associates", DubLines.speaker("Kolt & Associates: Ayo, wait!"))
		assertNull(DubLines.speaker("Let's go."))
		assertNull(DubLines.speaker("Objective: Leave the trailer"))
	}

	@Test fun nameNotSpoken()
	{
		val p = DubLines.parts(listOf("Lucia: Let's go."), listOf("لوسيا: هيا بنا."), DubLines.Speech.SAID)
		assertEquals(1, p.size); assertEquals("Lucia", p[0].speaker); assertEquals("هيا بنا.", p[0].arabic)
	}

	@Test fun twoPeople()
	{
		val p = DubLines.parts(listOf("Jason: Ready?", "Lucia: Always."), listOf("جيسون: جاهزة؟", "لوسيا: دائمًا."), DubLines.Speech.SAID)
		assertEquals(listOf("Jason", "Lucia"), p.map { it.speaker }); assertEquals(listOf(1, 2), p.map { it.end })
	}

	@Test fun taskLineNotSaid()
	{
		// the game writes who speaks: the line with no name is a task, not speech
		val p = DubLines.parts(listOf("Vicki: C'mon.", "Take the pills from Vicki"), listOf("فيكي: هيا.", "خذي الحبوب من فيكي"), DubLines.Speech.SAID)
		assertEquals(1, p.size); assertEquals("هيا.", p[0].arabic); assertEquals(1, p[0].end)
		assertEquals(0, DubLines.parts(listOf("Return to Jason"), listOf("العودة إلى جيسون"), DubLines.Speech.SAID).size)
		// the game showing no names: a sentence is said (by whoever is heard), a task or a weapon's name is not
		val q = DubLines.parts(listOf("No, no, that's too sad.", "Go to Vicki"), listOf("لا، لا، هذا محزن.", "اذهب إلى فيكي"), DubLines.Speech.SAID)
		assertEquals(1, q.size); assertEquals(null, q[0].speaker); assertEquals("لا، لا، هذا محزن.", q[0].arabic)
		assertEquals(0, DubLines.parts(listOf("VATRA SMG"), listOf("فاترا SMG"), DubLines.Speech.SAID).size)
		// only named lines: a sentence with no name is not dubbed
		assertEquals(0, DubLines.parts(listOf("No, no, that's too sad."), listOf("لا، لا، هذا محزن."), DubLines.Speech.NAMED).size)
		assertEquals(1, DubLines.parts(listOf("Lucia: Let's go."), listOf("لوسيا: هيا بنا."), DubLines.Speech.NAMED).size)
	}

	@Test fun sameSpeakerTogether()
	{
		val p = DubLines.parts(listOf("Jason: Ready?", "Jason: Let's move."), listOf("جيسون: جاهز؟", "جيسون: لنتحرك."), DubLines.Speech.SAID)
		assertEquals(1, p.size); assertEquals("جاهز؟ لنتحرك.", p[0].arabic); assertEquals(2, p[0].end)
	}

	@Test fun fromTheGameSound()
	{
		val p = DubLines.parts(listOf("Ready?", "Let's move."), listOf("جاهز؟", "لنتحرك."), DubLines.Speech.ALL)
		assertEquals(1, p.size); assertEquals("جاهز؟ لنتحرك.", p[0].arabic)
	}

	@Test fun linesNotMatching()
	{
		val p = DubLines.parts(listOf("Lucia: one", "two"), listOf("لوسيا: واحد اثنان"), DubLines.Speech.SAID)
		assertEquals(1, p.size); assertEquals("واحد اثنان", p[0].arabic); assertEquals(2, p[0].end)

		// the language a line is said in is shown, not said
		val lang = DubLines.parts(listOf("Lucia: In Spanish: Let's go."), listOf("لوسيا: بالإسبانية: هيا بنا."), DubLines.Speech.SAID)
		assertEquals("هيا بنا.", lang[0].arabic)
		assertEquals("ماذا؟", DubLines.parts(listOf("Unknown Language: What?"), listOf("لغة غير معروفة: ماذا؟"), DubLines.Speech.SAID)[0].arabic)
		// what is done, not said
		assertEquals("كل ما تحتاجه هو أن تنجو.", DubLines.parts(listOf("Man: All you need... is to survive. [laughs]"), listOf("رجل: كل ما تحتاجه هو أن تنجو. [يضحك]"), DubLines.Speech.SAID)[0].arabic)
	}
}
