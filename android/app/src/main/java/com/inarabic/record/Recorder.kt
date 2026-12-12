// SPDX-License-Identifier: LicenseRef-AGPL-3.0-only-OpenSSL

package com.inarabic.record

import android.content.ContentValues
import android.content.Context
import android.net.Uri
import android.os.Build
import android.os.Environment
import android.os.ParcelFileDescriptor
import android.provider.MediaStore
import com.inarabic.Diag
import com.inarabic.InArabicPrefs
import com.metallic.chiaki.lib.Session
import java.io.File
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

/**
 * Recording the stream: the game's picture as the console sends it (no re-encoding: its own quality, nothing on the
 * phone's processor) and its sound, into an MP4 in the phone's gallery (Movies/InArabic). Our Arabic is not in it.
 * The picture starts at a key frame: one is asked of the console at once.
 */
object Recorder
{
	private const val FOLDER = "InArabic"

	private var uri: Uri? = null
	private var file: File? = null
	private var fd: ParcelFileDescriptor? = null
	var startedAt = 0L
		private set

	val on get() = fd != null

	/** false when it could not begin (no file) */
	fun start(c: Context, session: Session?): Boolean
	{
		if(on) return true
		val name = "InArabic " + SimpleDateFormat("yyyy-MM-dd HH.mm.ss", Locale.US).format(Date()) + ".mp4"
		try
		{
			fd = if(Build.VERSION.SDK_INT >= 29)
			{
				val v = ContentValues().apply {
					put(MediaStore.Video.Media.DISPLAY_NAME, name)
					put(MediaStore.Video.Media.MIME_TYPE, "video/mp4")
					put(MediaStore.Video.Media.RELATIVE_PATH, Environment.DIRECTORY_MOVIES + "/" + FOLDER)
					put(MediaStore.Video.Media.IS_PENDING, 1)
				}
				val u = c.contentResolver.insert(MediaStore.Video.Media.getContentUri(MediaStore.VOLUME_EXTERNAL_PRIMARY), v) ?: return false
				uri = u
				c.contentResolver.openFileDescriptor(u, "rw")
			}
			else
			{
				// older phones: the app's own Movies folder (no permission needed)
				val f = File(c.getExternalFilesDir(Environment.DIRECTORY_MOVIES), name)
				file = f
				ParcelFileDescriptor.open(f, ParcelFileDescriptor.MODE_READ_WRITE or ParcelFileDescriptor.MODE_CREATE or ParcelFileDescriptor.MODE_TRUNCATE)
			}
			val d = fd ?: return fail(c)
			if(!Session.recordStart(d.fd, InArabicPrefs(c).recAudio)) return fail(c)
			startedAt = System.currentTimeMillis()
			session?.requestKeyFrame()
			return true
		}
		catch(e: Exception)
		{
			Diag.add("record start: $e")
			return fail(c)
		}
	}

	/** still waiting for the first key frame: ask again */
	fun nudge(session: Session?) { if(on && Session.recordState() == 1) session?.requestKeyFrame() }

	/** what was recorded, for you: where it is, or that nothing was */
	fun stop(c: Context): String?
	{
		if(!on) return null
		val ms = try { Session.recordStop() } catch(e: Throwable) { 0L }
		try { fd?.close() } catch(_: Exception) { }
		fd = null
		val u = uri; val f = file
		uri = null; file = null
		if(ms <= 0)
		{
			try { u?.let { c.contentResolver.delete(it, null, null) }; f?.delete() } catch(_: Exception) { }
			return "ما انحفظ شي (ما وصلت صورة من البلايستيشن)"
		}
		if(u != null) try { c.contentResolver.update(u, ContentValues().apply { put(MediaStore.Video.Media.IS_PENDING, 0) }, null, null) } catch(_: Exception) { }
		val sec = ms / 1000
		return "انحفظ التسجيل (" + "%d:%02d".format(sec / 60, sec % 60) + ") في الاستوديو: Movies/$FOLDER"
	}

	private fun fail(c: Context): Boolean
	{
		try { fd?.close() } catch(_: Exception) { }
		fd = null
		try { uri?.let { c.contentResolver.delete(it, null, null) }; file?.delete() } catch(_: Exception) { }
		uri = null; file = null
		return false
	}
}
