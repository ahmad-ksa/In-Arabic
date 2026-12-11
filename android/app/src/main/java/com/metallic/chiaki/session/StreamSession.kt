// SPDX-License-Identifier: LicenseRef-AGPL-3.0-only-OpenSSL

package com.metallic.chiaki.session

import android.graphics.SurfaceTexture
import android.util.Log
import android.view.*
import androidx.lifecycle.LiveData
import androidx.lifecycle.MutableLiveData
import com.metallic.chiaki.common.LogManager
import com.metallic.chiaki.lib.*

sealed class StreamState
object StreamStateIdle: StreamState()
object StreamStateConnecting: StreamState()
object StreamStateConnected: StreamState()
data class StreamStateCreateError(val error: CreateError): StreamState()
data class StreamStateQuit(val reason: QuitReason, val reasonString: String?): StreamState()
data class StreamStateLoginPinRequest(val pinIncorrect: Boolean): StreamState()

class StreamSession(val connectInfo: ConnectInfo, val logManager: LogManager, val logVerbose: Boolean, val input: StreamInput)
{
	var session: Session? = null
		private set

	private val _state = MutableLiveData<StreamState>(StreamStateIdle)
	val state: LiveData<StreamState> get() = _state
	private val _rumbleState = MutableLiveData<RumbleEvent>(RumbleEvent(0U, 0U))
	val rumbleState: LiveData<RumbleEvent> get() = _rumbleState

	private var surfaceTexture: SurfaceTexture? = null
	private var surface: Surface? = null

	init
	{
		input.controllerStateChangedCallback = {
			session?.setControllerState(it)
		}
	}

	// ---- the native session is opened and closed on its own thread, one after another: closing waits for its
	// threads (seconds when the network is slow), which on the screen's thread froze the app («لا يستجيب») ----
	private val worker = java.util.concurrent.Executors.newSingleThreadExecutor()
	private val main = android.os.Handler(android.os.Looper.getMainLooper())
	/** a session being opened on [worker] (not yet in [session]) */
	private var opening = false
	/** it was stopped while being opened: closed as soon as it is open */
	private var stopWhenOpen = false

	fun shutdown()
	{
		_state.value = StreamStateIdle
		if(opening) { stopWhenOpen = true; return }
		val s = session ?: return
		session = null
		// a stop asked for here is not the console ending the stream: its quit, coming later, would close the
		// stream screen (or end the new connection a reconnect just made)
		s.eventCallback = null
		close(s)
	}

	private fun close(s: Session) = worker.execute { s.stop(); s.dispose() }

	fun pause()
	{
		shutdown()
	}

	fun resume()
	{
		stopWhenOpen = false
		if(session != null || opening)
			return
		opening = true
		_state.value = StreamStateConnecting
		// after the one before is closed (the console takes one connection at a time)
		worker.execute {
			val opened: Any = try
			{
				Session(connectInfo, logManager.createNewFile().file.absolutePath, logVerbose).also {
					it.eventCallback = this::eventCallback
					it.start()
				}
			}
			catch(e: CreateError) { e }
			main.post {
				opening = false
				when
				{
					opened is CreateError -> _state.value = StreamStateCreateError(opened)
					stopWhenOpen -> { stopWhenOpen = false; (opened as Session).eventCallback = null; close(opened) }
					else ->
					{
						val session = opened as Session
						surface?.let { session.setSurface(it) }
						this.session = session
					}
				}
			}
		}
	}

	private fun eventCallback(event: Event)
	{
		when(event)
		{
			is ConnectedEvent -> _state.postValue(StreamStateConnected)
			is QuitEvent -> _state.postValue(
				StreamStateQuit(
					event.reason,
					event.reasonString
				)
			)
			is LoginPinRequestEvent -> _state.postValue(
				StreamStateLoginPinRequest(
					event.pinIncorrect
				)
			)
			is RumbleEvent -> _rumbleState.postValue(event)
		}
	}

	fun attachToSurfaceView(surfaceView: SurfaceView)
	{
		surfaceView.holder.addCallback(object: SurfaceHolder.Callback {
			override fun surfaceCreated(holder: SurfaceHolder) { }

			override fun surfaceChanged(holder: SurfaceHolder, format: Int, width: Int, height: Int)
			{
				val surface = holder.surface
				this@StreamSession.surface = surface
				session?.setSurface(surface)
			}

			override fun surfaceDestroyed(holder: SurfaceHolder)
			{
				this@StreamSession.surface = null
				session?.setSurface(null)
			}
		})
	}

	fun attachToTextureView(textureView: TextureView)
	{
		textureView.surfaceTextureListener = object: TextureView.SurfaceTextureListener {
			override fun onSurfaceTextureAvailable(surface: SurfaceTexture, width: Int, height: Int)
			{
				if(surfaceTexture != null)
					return
				surfaceTexture = surface
				this@StreamSession.surface = Surface(surfaceTexture)
				session?.setSurface(Surface(surface))
			}

			override fun onSurfaceTextureDestroyed(surface: SurfaceTexture): Boolean
			{
				// return false if we want to keep the surface texture
				return surfaceTexture == null
			}

			override fun onSurfaceTextureSizeChanged(surface: SurfaceTexture, width: Int, height: Int) { }
			override fun onSurfaceTextureUpdated(surface: SurfaceTexture) {}
		}

		val surfaceTexture = surfaceTexture
		if(surfaceTexture != null)
			textureView.setSurfaceTexture(surfaceTexture)
	}

	fun setLoginPin(pin: String)
	{
		session?.setLoginPin(pin)
	}
}