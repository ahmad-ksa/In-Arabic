package com.inarabic.caption

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/** The dark boxes found on real pictures of the game's map (1280 × 720, as the stream is read; the part above the
 * dialogue: 62 %), by day and by night */
class DarkBoxesTest
{
	private fun boxes(name: String): List<FloatArray>
	{
		// the computer's own JPEG reader (javax.imageio: there when the tests run, not in the phone's library the
		// tests are built against)
		val img = Class.forName("javax.imageio.ImageIO").getMethod("read", java.io.InputStream::class.java)
			.invoke(null, javaClass.getResourceAsStream("/boxes/$name.jpg")!!)!!
		val w = img.javaClass.getMethod("getWidth").invoke(img) as Int
		val h = img.javaClass.getMethod("getHeight").invoke(img) as Int
		val px = IntArray(w * h)
		img.javaClass.getMethod("getRGB", Int::class.java, Int::class.java, Int::class.java, Int::class.java, IntArray::class.java, Int::class.java, Int::class.java)
			.invoke(img, 0, 0, w, h, px, 0, w)
		return DarkBoxes.find(px, w, 720, (0.62f * 720).toInt())
	}

	/** one box, the card (left, top, right, bottom) */
	private fun card(name: String, vararg r: Float)
	{
		val got = boxes(name)
		assertEquals("$name: " + got.joinToString { it.joinToString(",") }, 1, got.size)
		for(i in 0 until 4) assertEquals("$name [$i]", r[i], got[0][i], 0.025f)
	}

	@Test fun byDay()
	{
		card("speak_with_tyrone", 0.537f, 0.389f, 0.819f, 0.611f)
		card("janjaks_garage", 0.537f, 0.356f, 0.819f, 0.611f)
		card("pay_n_spray", 0.537f, 0.367f, 0.825f, 0.611f)
		card("trap_house", 0.537f, 0.356f, 0.812f, 0.611f)
		card("jewelry_pawn", 0.537f, 0.333f, 0.819f, 0.611f)
		card("randy", 0.544f, 0.367f, 0.787f, 0.611f)
	}

	/** our Arabic already over it (the box is still found where it is) */
	@Test fun translated()
	{
		card("gun_range_translated", 0.544f, 0.378f, 0.819f, 0.578f)
		card("randy_translated", 0.537f, 0.367f, 0.812f, 0.611f)
		card("jewelry_pawn_translated", 0.537f, 0.344f, 0.819f, 0.611f)
	}

	/** the night map: the dark sea and shadows by the box nearly its colour */
	@Test fun byNight()
	{
		card("night_real_dimez", 0.537f, 0.411f, 0.812f, 0.578f)
		card("night_vice_city_pawn", 0.537f, 0.344f, 0.812f, 0.611f)
	}

	/** a Tip over a dark painting: found (its text is in a box) */
	@Test fun tip()
	{
		val got = boxes("tip_over_painting")
		assertTrue(got.joinToString { it.joinToString(",") }, got.any { it[0] < 0.06f && it[1] < 0.26f && it[2] > 0.26f && it[3] > 0.36f && it[2] < 0.4f })
	}
}
