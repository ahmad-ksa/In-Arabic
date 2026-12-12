// SPDX-License-Identifier: LicenseRef-AGPL-3.0-only-OpenSSL

package com.inarabic

import android.content.Context
import android.os.Handler
import android.os.Looper
import android.util.Log
import android.widget.Toast

/**
 * Work off the screen's thread. A fault in it is written to the log, shown on the screen as it is (what was being
 * done and the error itself: no guessing what went wrong), and ends that work only: an exception out of a bare thread
 * closes the whole app.
 */
object Safe
{
	/** the app (InArabicApp), to show a fault */
	var app: Context? = null

	/** a fault shown on the screen, word for word */
	fun show(what: String)
	{
		val c = app ?: return
		Handler(Looper.getMainLooper()).post { try { Toast.makeText(c, what, Toast.LENGTH_LONG).show() } catch(_: Throwable) { } }
	}

	/** [body] on a thread of its own, named [name] */
	fun thread(name: String, daemon: Boolean = true, body: () -> Unit): Thread =
		Thread({ run(name, body) }, name).also { it.isDaemon = daemon; it.start() }

	/** [body], its fault written to the log ([name] says what it was doing) */
	fun run(name: String, body: () -> Unit)
	{
		try { body() }
		catch(e: InterruptedException) { }
		catch(e: Throwable)
		{
			Log.w("InArabic", name, e)
			try { Diag.add("error in $name: $e") } catch(_: Throwable) { }
			show("خطأ ($name): $e")
		}
	}
}
