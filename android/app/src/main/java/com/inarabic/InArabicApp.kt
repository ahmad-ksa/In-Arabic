// SPDX-License-Identifier: LicenseRef-AGPL-3.0-only-OpenSSL

package com.inarabic

import android.app.AlertDialog
import android.app.Application
import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import java.io.File

/**
 * The app. When it closes on an error, the error itself (where in the code) is kept and shown the next time it opens
 * ([lastCrash]): what went wrong, word for word, not a guess.
 */
class InArabicApp : Application()
{
	override fun onCreate()
	{
		super.onCreate()
		Safe.app = this
		val before = Thread.getDefaultUncaughtExceptionHandler()
		Thread.setDefaultUncaughtExceptionHandler { t, e ->
			try
			{
				val where = e.stackTrace.take(12).joinToString("\n") { "  at $it" }
				var cause = e.cause; var causes = ""
				while(cause != null) { causes += "\nسببه: $cause\n" + cause.stackTrace.take(6).joinToString("\n") { "  at $it" }; cause = cause.cause }
				File(filesDir, CRASH).writeText("${t.name}: $e\n$where$causes")
				Diag.add("crash in ${t.name}: $e")
			}
			catch(_: Throwable) { }
			before?.uncaughtException(t, e)
		}
	}

	companion object
	{
		private const val CRASH = "last_crash.txt"

		/** the app closed on an error last time: shown once (with a button to copy it) */
		fun lastCrash(c: android.app.Activity)
		{
			val f = File(c.filesDir, CRASH)
			if(!f.exists()) return
			val text = try { f.readText() } catch(_: Throwable) { "" }
			f.delete()
			if(text.isBlank()) return
			AlertDialog.Builder(c).setTitle("التطبيق قفل آخر مرة بسبب هذا الخطأ").setMessage(text)
				.setPositiveButton("انسخه") { _, _ ->
					c.getSystemService(ClipboardManager::class.java).setPrimaryClip(ClipData.newPlainText("خطأ", text))
				}
				.setNegativeButton("تمام", null).show()
		}
	}
}
