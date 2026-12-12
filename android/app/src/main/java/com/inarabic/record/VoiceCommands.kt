// SPDX-License-Identifier: LicenseRef-AGPL-3.0-only-OpenSSL

package com.inarabic.record

import android.Manifest
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.speech.RecognitionListener
import android.speech.RecognizerIntent
import android.speech.SpeechRecognizer

/**
 * «ابدأ التسجيل» / «وقف التسجيل» said aloud while streaming: the phone's speech recognition (on the phone itself where
 * it can) listens to the microphone, over and over, for those words only.
 */
class VoiceCommands(private val c: Context, private val onStart: () -> Unit, private val onStop: () -> Unit)
{
	private val main = Handler(Looper.getMainLooper())
	private var rec: SpeechRecognizer? = null
	private var running = false
	/** the phone's own recognition failed for Arabic: the usual one */
	private var onDeviceFailed = false
	/** one command said is heard in pieces and whole: acted on once */
	private var lastAt = 0L

	fun start()
	{
		if(running) return
		if(c.checkSelfPermission(Manifest.permission.RECORD_AUDIO) != PackageManager.PERMISSION_GRANTED) return
		if(!SpeechRecognizer.isRecognitionAvailable(c)) return
		running = true
		listen()
	}

	fun stop()
	{
		running = false
		main.removeCallbacksAndMessages(null)
		try { rec?.destroy() } catch(_: Exception) { }
		rec = null
	}

	private fun recognizer(): SpeechRecognizer
	{
		rec?.let { return it }
		val onDevice = !onDeviceFailed && Build.VERSION.SDK_INT >= 31 && SpeechRecognizer.isOnDeviceRecognitionAvailable(c)
		val r = if(onDevice && Build.VERSION.SDK_INT >= 31) SpeechRecognizer.createOnDeviceSpeechRecognizer(c) else SpeechRecognizer.createSpeechRecognizer(c)
		r.setRecognitionListener(listener)
		rec = r
		return r
	}

	private fun listen()
	{
		if(!running) return
		val i = Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH)
			.putExtra(RecognizerIntent.EXTRA_LANGUAGE_MODEL, RecognizerIntent.LANGUAGE_MODEL_FREE_FORM)
			.putExtra(RecognizerIntent.EXTRA_LANGUAGE, "ar-SA")
			.putExtra(RecognizerIntent.EXTRA_PARTIAL_RESULTS, true)
			.putExtra(RecognizerIntent.EXTRA_PREFER_OFFLINE, true)
			.putExtra(RecognizerIntent.EXTRA_MAX_RESULTS, 5)
		try { recognizer().startListening(i) }
		catch(e: Exception) { again(1500) }
	}

	private fun again(ms: Long)
	{
		main.removeCallbacksAndMessages(null)
		if(running) main.postDelayed({ listen() }, ms)
	}

	private fun heard(b: Bundle?)
	{
		val texts = b?.getStringArrayList(SpeechRecognizer.RESULTS_RECOGNITION) ?: return
		for(t in texts)
		{
			val cmd = command(t) ?: continue
			val now = System.currentTimeMillis()
			if(now - lastAt < 3000) return
			lastAt = now
			if(cmd) onStart() else onStop()
			return
		}
	}

	private val listener = object : RecognitionListener
	{
		override fun onResults(results: Bundle?) { heard(results); again(150) }
		override fun onPartialResults(partialResults: Bundle?) = heard(partialResults)
		override fun onError(error: Int)
		{
			when(error)
			{
				SpeechRecognizer.ERROR_INSUFFICIENT_PERMISSIONS -> stop()
				// Arabic not on the phone's own recognition: the usual one
				12 /* ERROR_LANGUAGE_NOT_SUPPORTED */, 13 /* ERROR_LANGUAGE_UNAVAILABLE */ ->
				{
					onDeviceFailed = true
					try { rec?.destroy() } catch(_: Exception) { }
					rec = null
					again(300)
				}
				SpeechRecognizer.ERROR_RECOGNIZER_BUSY, SpeechRecognizer.ERROR_CLIENT ->
				{
					try { rec?.destroy() } catch(_: Exception) { }
					rec = null
					again(1000)
				}
				SpeechRecognizer.ERROR_NETWORK, SpeechRecognizer.ERROR_NETWORK_TIMEOUT, SpeechRecognizer.ERROR_SERVER -> again(5000)
				else -> again(200) // nothing said, not understood: listen again
			}
		}
		override fun onReadyForSpeech(params: Bundle?) {}
		override fun onBeginningOfSpeech() {}
		override fun onRmsChanged(rmsdB: Float) {}
		override fun onBufferReceived(buffer: ByteArray?) {}
		override fun onEndOfSpeech() {}
		override fun onEvent(eventType: Int, params: Bundle?) {}
	}

	companion object
	{
		/** true: start, false: stop, null: neither («ابدأ التسجيل», «وقف التسجيل», «أوقف التسجيل», «start recording»…) */
		fun command(said: String): Boolean?
		{
			val t = said.lowercase()
				.replace(Regex("[\\u064B-\\u0652\\u0640]"), "")
				.replace(Regex("[أإآ]"), "ا").replace('ى', 'ي').replace('ة', 'ه')
			val rec = "تسجيل" in t || "سجيل" in t || "record" in t
			if(!rec) return null
			if(Regex("وقف|اوقف|ايقاف|قف |انه|stop|end").containsMatchIn(t)) return false
			if(Regex("ابد|بدا|ابتد|شغل|start|begin").containsMatchIn(t)) return true
			return null
		}
	}
}
