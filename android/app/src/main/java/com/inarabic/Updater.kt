// SPDX-License-Identifier: LicenseRef-AGPL-3.0-only-OpenSSL

package com.inarabic

import android.Manifest
import android.app.Activity
import android.app.AlertDialog
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.pm.PackageInstaller
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import android.os.Handler
import android.os.Looper
import android.provider.Settings
import android.widget.ProgressBar
import android.widget.Toast
import com.metallic.chiaki.BuildConfig
import org.json.JSONObject
import java.net.HttpURLConnection
import java.net.URL

/**
 * When the app opens: a newer phone app on the release page ([PAGE]) is offered; «حدّث» downloads it straight into the
 * phone's installer, and the app opens again once it is in ([Done]).
 *
 * Which is newer: the release's title carries the build's number («(0.1.N)»), the same number the app is built with
 * (versionCode = the build's run number).
 */
object Updater
{
	private const val PAGE = "https://api.github.com/repos/ahmad-ksa/In-Arabic/releases/tags/latest"
	private const val APK = "InArabic-phone.apk"
	private const val RELEASES = "https://github.com/ahmad-ksa/In-Arabic/releases/latest"
	private const val STATUS = "com.inarabic.UPDATE_STATUS"
	private const val CHANNEL = "update"
	private const val DONE_ID = 7

	class Release(val number: Int, val url: String, val size: Long)

	/** asked once each time the app is opened */
	private var asked = false
	/** waiting for «allow from this source» in the phone's settings */
	private var waiting: Release? = null
	/** «يحمّل… / يثبّت…» on screen until the installer answers */
	private var box: AlertDialog? = null

	fun check(a: Activity)
	{
		cancelDone(a)
		if(asked) return
		asked = true
		Safe.thread("update check") {
			val r = latest() ?: return@thread
			if(r.number <= BuildConfig.VERSION_CODE) return@thread
			a.runOnUiThread {
				if(a.isFinishing || a.isDestroyed) return@runOnUiThread
				AlertDialog.Builder(a).setTitle("فيه تحديث جديد")
					.setMessage("الإصدار 0.1.${r.number} (عندك 0.1.${BuildConfig.VERSION_CODE}). تحدّث الحين؟")
					.setPositiveButton("حدّث") { _, _ -> start(a, r) }
					.setNegativeButton("بعدين", null)
					.show()
			}
		}
	}

	/** back from the phone's settings: allowed, so on */
	fun resume(a: Activity)
	{
		val r = waiting ?: return
		if(!a.packageManager.canRequestPackageInstalls()) return
		waiting = null
		download(a, r)
	}

	private fun latest(): Release? = try
	{
		val c = URL(PAGE).openConnection() as HttpURLConnection
		c.connectTimeout = 8000; c.readTimeout = 8000
		c.setRequestProperty("Accept", "application/vnd.github+json")
		val j = c.inputStream.use { JSONObject(it.readBytes().decodeToString()) }
		val number = Regex("""0\.1\.(\d+)""").find(j.optString("name"))?.groupValues?.get(1)?.toInt()
		val assets = j.getJSONArray("assets")
		val apk = (0 until assets.length()).map { assets.getJSONObject(it) }.firstOrNull { it.optString("name") == APK }
		if(number == null || apk == null) null
		else Release(number, apk.getString("browser_download_url"), apk.optLong("size"))
	}
	catch(e: Exception) { Diag.add("update check: $e"); null }

	private fun start(a: Activity, r: Release)
	{
		// to say «opened again» after the update (Android 13+ asks)
		if(Build.VERSION.SDK_INT >= 33 && a.checkSelfPermission(Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED)
			a.requestPermissions(arrayOf(Manifest.permission.POST_NOTIFICATIONS), 0)
		// the phone installs apps from this app only once allowed (asked once)
		if(!a.packageManager.canRequestPackageInstalls())
		{
			waiting = r
			Toast.makeText(a, "فعّل «السماح من هذا المصدر» وارجع", Toast.LENGTH_LONG).show()
			a.startActivity(Intent(Settings.ACTION_MANAGE_UNKNOWN_APP_SOURCES, Uri.parse("package:" + a.packageName)))
			return
		}
		download(a, r)
	}

	/** the app straight into the phone's installer, with how far it has got */
	private fun download(a: Activity, r: Release)
	{
		val bar = ProgressBar(a, null, android.R.attr.progressBarStyleHorizontal).apply { max = 100; setPadding(60, 30, 60, 30) }
		val box = AlertDialog.Builder(a).setTitle("يحمّل التحديث…").setView(bar).setCancelable(false).show()
		this.box = box
		val main = Handler(Looper.getMainLooper())
		Safe.thread("update download") {
			val installer = a.packageManager.packageInstaller
			var id = -1
			try
			{
				// an earlier try left unfinished
				for(old in installer.mySessions) try { installer.abandonSession(old.sessionId) } catch(_: Exception) { }
				val params = PackageInstaller.SessionParams(PackageInstaller.SessionParams.MODE_FULL_INSTALL)
				params.setAppPackageName(a.packageName)
				// once this app installed itself, the next updates need no more taps (Android 12+)
				if(Build.VERSION.SDK_INT >= 31) params.setRequireUserAction(PackageInstaller.SessionParams.USER_ACTION_NOT_REQUIRED)
				id = installer.createSession(params)
				installer.openSession(id).use { s ->
					val c = URL(r.url).openConnection() as HttpURLConnection
					c.connectTimeout = 10000; c.readTimeout = 20000
					val total = c.contentLengthLong.takeIf { it > 0 } ?: r.size
					c.inputStream.use { input ->
						s.openWrite(APK, 0, total).use { out ->
							val buf = ByteArray(64 * 1024)
							var got = 0L; var shown = -1
							while(true)
							{
								val n = input.read(buf); if(n < 0) break
								out.write(buf, 0, n); got += n
								val pct = if(total > 0) (got * 100 / total).toInt() else 0
								if(pct != shown) { shown = pct; main.post { bar.progress = pct } }
							}
							s.fsync(out)
						}
					}
					// the installer's answer comes back to this screen (on screen, it may open the installer's «تثبيت»; a
					// receiver in the back may not: the phone closed the installer, «INSTALL_FAILED_ABORTED: Permission denied»)
					val flags = PendingIntent.FLAG_UPDATE_CURRENT or (if(Build.VERSION.SDK_INT >= 31) PendingIntent.FLAG_MUTABLE else 0)
					val again = Intent(a, a.javaClass).setAction(STATUS).addFlags(Intent.FLAG_ACTIVITY_SINGLE_TOP)
					val opts = if(Build.VERSION.SDK_INT >= 34) android.app.ActivityOptions.makeBasic()
						.setPendingIntentCreatorBackgroundActivityStartMode(android.app.ActivityOptions.MODE_BACKGROUND_ACTIVITY_START_ALLOWED).toBundle() else null
					val back = PendingIntent.getActivity(a, id, again, flags, opts)
					main.post { box.setTitle("يثبّت…") }
					s.commit(back.intentSender)
				}
			}
			catch(e: Exception)
			{
				if(id >= 0) try { installer.abandonSession(id) } catch(_: Exception) { }
				Diag.add("update: $e")
				main.post { closeBox(); Toast.makeText(a, "ما قدرت أحمّل التحديث، جرّب بعدين", Toast.LENGTH_LONG).show() }
			}
		}
	}

	private fun closeBox() { try { box?.dismiss() } catch(_: Exception) { }; box = null }

	/** what the installer says, back on the screen that asked ([a]'s new intent): it needs your «تثبيت» (the first
	 * time), or it failed; true when [i] was that */
	fun onStatus(a: Activity, i: Intent?): Boolean
	{
		if(i?.action != STATUS) return false
		closeBox()
		when(i.getIntExtra(PackageInstaller.EXTRA_STATUS, PackageInstaller.STATUS_FAILURE))
		{
			PackageInstaller.STATUS_PENDING_USER_ACTION ->
			{
				@Suppress("DEPRECATION") val ask = i.getParcelableExtra<Intent>(Intent.EXTRA_INTENT) ?: return true
				a.startActivity(ask)
			}
			PackageInstaller.STATUS_SUCCESS -> { }
			else ->
			{
				val why = i.getStringExtra(PackageInstaller.EXTRA_STATUS_MESSAGE).orEmpty()
				Diag.add("update failed: $why")
				AlertDialog.Builder(a).setTitle("ما تم التحديث").setMessage(why)
					.setPositiveButton("نزّله من الصفحة") { _, _ -> a.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(RELEASES))) }
					.setNegativeButton("بعدين", null).show()
			}
		}
		return true
	}

	/** the new version is in: open it again (and, where Android stops an app opening itself from the back, a
	 * notification that opens it with one tap) */
	class Done : BroadcastReceiver()
	{
		override fun onReceive(c: Context, i: Intent)
		{
			if(i.action != Intent.ACTION_MY_PACKAGE_REPLACED) return
			val open = c.packageManager.getLaunchIntentForPackage(c.packageName)?.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK) ?: return
			try { c.startActivity(open) } catch(_: Exception) { }
			try
			{
				val nm = c.getSystemService(NotificationManager::class.java)
				nm.createNotificationChannel(NotificationChannel(CHANNEL, "التحديث", NotificationManager.IMPORTANCE_HIGH))
				val tap = PendingIntent.getActivity(c, 0, open, PendingIntent.FLAG_IMMUTABLE)
				nm.notify(DONE_ID, android.app.Notification.Builder(c, CHANNEL)
					.setSmallIcon(android.R.drawable.stat_sys_download_done)
					.setContentTitle("تم التحديث")
					.setContentText("اضغط لفتح التطبيق")
					.setContentIntent(tap).setAutoCancel(true).build())
			}
			catch(_: Exception) { }
		}
	}

	private fun cancelDone(c: Context) = try { c.getSystemService(NotificationManager::class.java).cancel(DONE_ID) } catch(_: Exception) { }
}
