package com.inarabic

import com.inarabic.record.VoiceCommands
import org.junit.Assert.assertEquals
import org.junit.Test

class VoiceCommandsTest
{
	@Test fun commands()
	{
		assertEquals(true, VoiceCommands.command("ابدأ التسجيل"))
		assertEquals(true, VoiceCommands.command("ابدا التسجيل"))
		assertEquals(true, VoiceCommands.command("Start recording"))
		assertEquals(false, VoiceCommands.command("وقف التسجيل"))
		assertEquals(false, VoiceCommands.command("أوقف التسجيل"))
		assertEquals(false, VoiceCommands.command("stop recording"))
		assertEquals(null, VoiceCommands.command("ابدأ"))
		assertEquals(null, VoiceCommands.command("وين التسجيل"))
	}
}
