// SPDX-License-Identifier: LicenseRef-AGPL-3.0-only-OpenSSL

package com.inarabic

import android.util.Log

/**
 * Work off the screen's thread. A fault in it is written to the log and ends that work only: an exception out of a
 * bare thread closes the whole app.
 */
object Safe
{
	/** [body] on a thread of its own, named [name] */
	fun thread(name: String, daemon: Boolean = true, body: () -> Unit): Thread =
		Thread({ run(name, body) }, name).also { it.isDaemon = daemon; it.start() }

	/** [body], its fault written to the log ([name] says what it was doing) */
	fun run(name: String, body: () -> Unit)
	{
		try { body() }
		catch(e: InterruptedException) { }
		catch(e: Throwable) { Log.w("InArabic", name, e); try { Diag.add("error in $name: $e") } catch(_: Throwable) { } }
	}
}
