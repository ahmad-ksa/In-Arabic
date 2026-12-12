// SPDX-License-Identifier: LicenseRef-AGPL-3.0-only-OpenSSL

package com.metallic.chiaki.stream

import android.content.Intent
import android.animation.Animator
import android.animation.AnimatorListenerAdapter
import android.app.AlertDialog
import android.graphics.Matrix
import android.os.*
import android.view.*
import android.widget.EditText
import androidx.appcompat.app.AppCompatActivity
import androidx.core.content.IntentCompat
import androidx.lifecycle.lifecycleScope
import androidx.core.view.ViewCompat
import androidx.core.view.WindowCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.WindowInsetsControllerCompat
import androidx.core.view.isGone
import androidx.core.view.isVisible
import androidx.fragment.app.Fragment
import androidx.lifecycle.*
import com.google.android.material.dialog.MaterialAlertDialogBuilder
import com.metallic.chiaki.R
import com.metallic.chiaki.common.Preferences
import com.metallic.chiaki.common.ext.viewModelFactory
import com.metallic.chiaki.databinding.ActivityStreamBinding
import com.metallic.chiaki.lib.ConnectInfo
import com.metallic.chiaki.lib.ConnectVideoProfile
import com.metallic.chiaki.session.*
import com.metallic.chiaki.touchcontrols.DefaultTouchControlsFragment
import com.metallic.chiaki.touchcontrols.TouchControlsFragment
import com.metallic.chiaki.touchcontrols.TouchpadOnlyFragment
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.launchIn
import kotlinx.coroutines.launch
import kotlinx.coroutines.flow.onEach
import kotlin.math.min

private sealed class DialogContents
private object StreamQuitDialog: DialogContents()
private object CreateErrorDialog: DialogContents()
private object PinRequestDialog: DialogContents()

class StreamActivity : AppCompatActivity()
{
	companion object
	{
		const val EXTRA_CONNECT_INFO = "connect_info"
		private const val HIDE_UI_TIMEOUT_MS = 4000L
	}

	private lateinit var viewModel: StreamViewModel
	private lateinit var binding: ActivityStreamBinding
	private lateinit var insetsController: WindowInsetsControllerCompat

	private val uiVisibilityHandler = Handler(Looper.getMainLooper())

	// In Arabic: subtitle reading + translation while the stream runs
	private var captionEngine: com.inarabic.caption.CaptionEngine? = null

	private fun startCaptions()
	{
		if(captionEngine != null) return
		val iaPrefs = com.inarabic.InArabicPrefs(this)
		val overlay = binding.iaOverlay
		overlay.fitToTv = false
		overlay.visibility = if(iaPrefs.showOnPhone) View.VISIBLE else View.GONE
		// the phone draws what the TVs draw: every message the TVs get goes to its own caption view too
		com.inarabic.link.LinkServer.local = { msg ->
			overlay.post { try { overlay.handle(org.json.JSONObject(msg)) } catch(e: Exception) { } }
		}
		captionEngine = com.inarabic.caption.CaptionEngine(binding.surfaceView, iaPrefs) { text ->
			binding.iaCaption.visibility = if(text.isNullOrEmpty()) View.GONE else View.VISIBLE
		}.also {
			it.onNotice = { msg -> notice(msg, 8000) }
			it.onSystemUi = { on -> if(on) notice("شاشة البلايستيشن ظاهرة، الترجمة متوقفة مؤقتاً", 0) else binding.iaNotice.visibility = View.GONE }
			it.start()
		}
		// the lens: what is inside it is read and translated (a box already open is taken over)
		binding.iaLens.onChange = { r ->
			// the box replaces the whole-screen translation
			if(r != null && fullScreen) { fullScreen = false; notice("ترجمة الشاشة كاملة: موقفة", 2000) }
			if(!fullScreen) captionEngine?.setLens(r)
		}
		binding.iaLens.rect?.let { captionEngine?.setLens(it) }
		// tap the Arabic line on the phone to correct it: remembered, and replaced on the TV at once
		binding.iaLogUpload.setOnClickListener {
			notice("أرفع السجل…", 2000)
			com.inarabic.DiagUpload.now(this) { msg -> runOnUiThread { notice(msg, 4000) } }
		}
		binding.iaCaption.setOnClickListener {
			val cur = captionEngine?.current ?: return@setOnClickListener
			val edit = EditText(this).apply { setText(cur.arabic); setSelection(text.length) }
			MaterialAlertDialogBuilder(this)
				.setTitle("تصحيح الترجمة")
				.setMessage(cur.english)
				.setView(edit)
				.setPositiveButton("احفظ") { _, _ -> edit.text.toString().trim().takeIf { it.isNotEmpty() }?.let { captionEngine?.correct(it) } }
				.setNegativeButton("إلغاء", null)
				.show()
		}
	}

	private fun stopCaptions()
	{
		fullScreen = false
		captionEngine?.stop()
		captionEngine = null
		com.inarabic.link.LinkServer.local = null
		binding.iaCaption.visibility = View.GONE
		binding.iaLogUpload.visibility = View.GONE
	}

	override fun onCreate(savedInstanceState: Bundle?)
	{
		super.onCreate(savedInstanceState)

		val connectInfo = IntentCompat.getParcelableExtra(intent, EXTRA_CONNECT_INFO, ConnectInfo::class.java)
		if(connectInfo == null)
		{
			finish()
			return
		}

		viewModel = ViewModelProvider(this, viewModelFactory {
			StreamViewModel(application, connectInfo)
		})[StreamViewModel::class.java]

		viewModel.input.observe(this)

		binding = ActivityStreamBinding.inflate(layoutInflater)
		setContentView(binding.root)

		WindowCompat.setDecorFitsSystemWindows(window, false)
		insetsController = WindowCompat.getInsetsController(window, window.decorView)
		insetsController.systemBarsBehavior = WindowInsetsControllerCompat.BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE

		ViewCompat.setOnApplyWindowInsetsListener(window.decorView) { _, insets ->
			val systemBars = insets.isVisible(WindowInsetsCompat.Type.systemBars())
			if(systemBars)
				showOverlay()
			else
				hideOverlay()
			insets
		}

		viewModel.onScreenControlsEnabled.observe(this, Observer {
			if(binding.onScreenControlsSwitch.isChecked != it)
				binding.onScreenControlsSwitch.isChecked = it
			if(binding.onScreenControlsSwitch.isChecked)
				binding.touchpadOnlySwitch.isChecked = false
		})
		binding.onScreenControlsSwitch.setOnCheckedChangeListener { _, isChecked ->
			viewModel.setOnScreenControlsEnabled(isChecked)
			showOverlay()
		}

		viewModel.touchpadOnlyEnabled.observe(this, Observer {
			if(binding.touchpadOnlySwitch.isChecked != it)
				binding.touchpadOnlySwitch.isChecked = it
			if(binding.touchpadOnlySwitch.isChecked)
				binding.onScreenControlsSwitch.isChecked = false
		})
		binding.touchpadOnlySwitch.setOnCheckedChangeListener { _, isChecked ->
			viewModel.setTouchpadOnlyEnabled(isChecked)
			showOverlay()
		}

		// In Arabic: the game fills the whole phone screen, round corners and camera cut-out included;
		// the picture mode you pick last is kept (stretch by default: nothing of the picture is cut off)
		if(android.os.Build.VERSION.SDK_INT >= 28)
			window.attributes = window.attributes.apply {
				layoutInDisplayCutoutMode = if(android.os.Build.VERSION.SDK_INT >= 30) android.view.WindowManager.LayoutParams.LAYOUT_IN_DISPLAY_CUTOUT_MODE_ALWAYS
					else android.view.WindowManager.LayoutParams.LAYOUT_IN_DISPLAY_CUTOUT_MODE_SHORT_EDGES
			}
		val modePrefs = getSharedPreferences("ia_stream", MODE_PRIVATE)
		binding.displayModeToggle.check(when(modePrefs.getString("mode", "stretch"))
		{
			"fit" -> R.id.display_mode_normal_button
			"zoom" -> R.id.display_mode_zoom_button
			else -> R.id.display_mode_stretch_button
		})
		binding.displayModeToggle.addOnButtonCheckedListener { _, id, checked ->
			if(checked) modePrefs.edit().putString("mode", when(id) { R.id.display_mode_normal_button -> "fit"; R.id.display_mode_zoom_button -> "zoom"; else -> "stretch" }).apply()
			adjustStreamViewAspect()
			showOverlay()
		}

		//viewModel.session.attachToTextureView(textureView)
		// In Arabic: game sound on the phone on/off
		val iaPrefs = com.inarabic.InArabicPrefs(this)
		applyGameSound()
		binding.iaAudioSwitch.setOnCheckedChangeListener { _, on ->
			// set here from the settings (not by you): nothing to save
			if(applyingSound) return@setOnCheckedChangeListener
			iaPrefs.phoneAudio = on
			applyGameSound()
			showOverlay()
		}
		watchNetwork()
		setupZoneEditor(iaPrefs)
		// "start playing": a press on the LG TV at once (out of its screen saver), then every minute as before
		com.inarabic.lg.LgKeepAwake.pressNow(this)
		// and «بالعربي» opened on the LG TV with the phone's address, if it is not linked yet
		com.inarabic.lg.LgKeepAwake.linkScreens(this, foregroundOnly = false)
		// In Arabic: no on-screen game buttons (you play with the controller); one clear menu button instead
		viewModel.setOnScreenControlsEnabled(false)
		viewModel.setTouchpadOnlyEnabled(false)
		binding.iaMenu.setOnClickListener { showIaMenu(iaPrefs) }
		binding.iaRecord.setOnClickListener { if(com.inarabic.record.Recorder.on) stopRecording() else startRecording(); showButtons() }

		viewModel.session.attachToSurfaceView(binding.surfaceView)
		viewModel.session.state.observe(this, Observer { this.stateChanged(it) })
		adjustStreamViewAspect()

		if(Preferences(this).rumbleEnabled)
		{
			val vibrator = getSystemService(VIBRATOR_SERVICE) as Vibrator
			viewModel.session.rumbleState.observe(this, Observer {
				val amplitude = min(255, (it.left.toInt() + it.right.toInt()) / 2)
				vibrator.cancel()
				if(amplitude == 0)
					return@Observer
				if(Build.VERSION.SDK_INT >= Build.VERSION_CODES.O)
					vibrator.vibrate(VibrationEffect.createOneShot(1000, amplitude))
				else
					vibrator.vibrate(1000)
			})
		}
	}

	private var controlsJob: Job? = null

	override fun onAttachFragment(fragment: Fragment)
	{
		super.onAttachFragment(fragment)
		if(fragment is TouchControlsFragment)
		{
			controlsJob?.cancel()
			controlsJob = fragment.controllerState
				.onEach { viewModel.input.touchControllerState = it }
				.launchIn(lifecycleScope)
			fragment.onScreenControlsEnabled = viewModel.onScreenControlsEnabled
			if(fragment is TouchpadOnlyFragment)
				fragment.touchpadOnlyEnabled = viewModel.touchpadOnlyEnabled
		}
	}

	/**
	 * The game's sound on the phone, from the settings (InArabicPrefs.gameSoundOnPhone): again each time you come
	 * back (the settings may have changed meanwhile). With the dubbing from the phone it is off and its switch hidden.
	 */
	private var applyingSound = false
	private fun applyGameSound()
	{
		val p = com.inarabic.InArabicPrefs(this)
		com.metallic.chiaki.lib.Session.setAudioMuted(!p.gameSoundOnPhone)
		applyingSound = true
		binding.iaAudioSwitch.isEnabled = !(p.voiceOn && p.voiceOut == "phone")
		binding.iaAudioSwitch.isChecked = p.gameSoundOnPhone
		applyingSound = false
	}

	override fun onResume()
	{
		super.onResume()
		leftPip = false // back on screen full size
		applyGameSound()
		hideSystemUI()
		viewModel.session.resume()
		listenForCommands()
	}

	override fun onPause()
	{
		super.onPause()
		voiceCommands?.stop()
	}

	// the stream stops only when the app can't be seen: a window over it (the phone's volume warning, the
	// notifications pulled down) or the small floating window leave it going
	// the small window: shown now; left it (closed or opened back) and not yet back on screen
	private var inPipWindow = false
	private var leftPip = false

	override fun onStop()
	{
		super.onStop()
		// the stream stops: so does the recording (saved as it is)
		stopRecording()
		viewModel.session.pause()
		// the small window closed: some phones stop the screen before saying the window is gone, some after (that
		// case: onPictureInPictureModeChanged). Either way it ends here, its task too
		if(inPipWindow || leftPip) finishAndRemoveTask()
	}

	// ---- leaving the app (home, another app): the stream becomes a small floating window, like a video, and the
	// translation goes on on the TV; tap the window to come back full screen ----
	private fun pipParams(): android.app.PictureInPictureParams?
	{
		if(Build.VERSION.SDK_INT < Build.VERSION_CODES.O) return null
		val b = android.app.PictureInPictureParams.Builder().setAspectRatio(android.util.Rational(16, 9))
		if(Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) b.setAutoEnterEnabled(viewModel.session.state.value == StreamStateConnected).setSeamlessResizeEnabled(false)
		return b.build()
	}

	override fun onUserLeaveHint()
	{
		super.onUserLeaveHint()
		if(Build.VERSION.SDK_INT >= Build.VERSION_CODES.O && Build.VERSION.SDK_INT < Build.VERSION_CODES.S && viewModel.session.state.value == StreamStateConnected)
			try { pipParams()?.let { enterPictureInPictureMode(it) } } catch(e: Exception) { }
	}

	override fun onPictureInPictureModeChanged(inPip: Boolean, newConfig: android.content.res.Configuration)
	{
		super.onPictureInPictureModeChanged(inPip, newConfig)
		inPipWindow = inPip
		if(!inPip) leftPip = true
		// the small window was closed (not opened back to full screen): the stream screen and its own task go with it.
		// Left stopped, its empty task was what came back when you opened the app again (a blank screen)
		if(!inPip && lifecycle.currentState == androidx.lifecycle.Lifecycle.State.CREATED) { finishAndRemoveTask(); return }
		// the small window shows only the game: our buttons and the phone's own translations are hidden
		val v = if(inPip) View.GONE else View.VISIBLE
		if(inPip) setButtons(false, now = true)
		binding.iaLens.visibility = v
		binding.iaOverlay.visibility = if(inPip || !com.inarabic.InArabicPrefs(this).showOnPhone) View.GONE else View.VISIBLE
		if(inPip) { binding.iaCaption.visibility = View.GONE; binding.iaNotice.visibility = View.GONE; binding.overlay.isVisible = false }
		else { hideSystemUI(); viewModel.session.resume() }
	}

	override fun onDestroy()
	{
		stopRecording()
		voiceCommands?.stop()
		stopCaptions()
		super.onDestroy()
		controlsJob?.cancel()
	}

	// ---- In Arabic: a clean screen; a tap shows our buttons (menu, record, «ارفع السجل»), gone 2 s later ----
	private val hideButtons = Runnable { setButtons(false) }
	private fun buttons() = listOfNotNull(binding.iaMenu, binding.iaRecord, binding.iaLogUpload.takeIf { captionEngine != null })

	private fun setButtons(show: Boolean, now: Boolean = false)
	{
		if(!show) uiVisibilityHandler.removeCallbacks(hideButtons)
		for(v in listOf(binding.iaMenu, binding.iaRecord, binding.iaLogUpload))
		{
			v.animate().cancel()
			if(show && v in buttons()) { if(v.visibility != View.VISIBLE) { v.alpha = 0f; v.visibility = View.VISIBLE }; v.animate().alpha(if(v === binding.iaMenu) 0.85f else 1f).setDuration(150).start() }
			else if(now || v.visibility != View.VISIBLE) { v.visibility = View.GONE }
			else v.animate().alpha(0f).setDuration(200).withEndAction { v.visibility = View.GONE }.start()
		}
	}

	private fun showButtons()
	{
		if(inPipWindow) return
		setButtons(true)
		uiVisibilityHandler.removeCallbacks(hideButtons)
		uiVisibilityHandler.postDelayed(hideButtons, 2000)
	}

	// ---- In Arabic: recording the stream (the game only, as it comes: com.inarabic.record.Recorder) ----
	private var voiceCommands: com.inarabic.record.VoiceCommands? = null
	private var askedMic = false

	private fun startRecording()
	{
		if(com.inarabic.record.Recorder.on) return
		if(viewModel.session.state.value != StreamStateConnected) { notice("البث مو شغال", 2000); return }
		if(!com.inarabic.record.Recorder.start(this, viewModel.session.session)) { notice("ما قدرت أبدأ التسجيل", 3000); return }
		notice("بدأ التسجيل", 1500)
		binding.iaRecord.setBackgroundResource(R.drawable.ia_rec_stop)
		recTick.run()
	}

	private fun stopRecording()
	{
		uiVisibilityHandler.removeCallbacks(recTick)
		binding.iaRecTime.visibility = View.GONE
		binding.iaRecord.setBackgroundResource(R.drawable.ia_rec_button)
		val msg = com.inarabic.record.Recorder.stop(this) ?: return
		notice(msg, 5000)
	}

	/** the time while recording; the first key frame asked for again until it comes */
	private val recTick = object : Runnable
	{
		override fun run()
		{
			if(!com.inarabic.record.Recorder.on) return
			val sec = (System.currentTimeMillis() - com.inarabic.record.Recorder.startedAt) / 1000
			binding.iaRecTime.text = "● " + "%d:%02d".format(sec / 60, sec % 60)
			binding.iaRecTime.visibility = if(inPipWindow) View.GONE else View.VISIBLE
			if(sec % 2 == 1L) com.inarabic.record.Recorder.nudge(viewModel.session.session)
			uiVisibilityHandler.postDelayed(this, 1000)
		}
	}

	/** «ابدأ التسجيل» / «وقف التسجيل» said aloud (الإعدادات ← تسجيل البث) */
	private fun listenForCommands()
	{
		if(!com.inarabic.InArabicPrefs(this).recVoice) { voiceCommands?.stop(); return }
		if(checkSelfPermission(android.Manifest.permission.RECORD_AUDIO) != android.content.pm.PackageManager.PERMISSION_GRANTED)
		{
			if(!askedMic) { askedMic = true; requestPermissions(arrayOf(android.Manifest.permission.RECORD_AUDIO), 31) }
			return
		}
		val v = voiceCommands ?: com.inarabic.record.VoiceCommands(this, onStart = { startRecording() }, onStop = { stopRecording() }).also { voiceCommands = it }
		v.start()
	}

	override fun onRequestPermissionsResult(requestCode: Int, permissions: Array<out String>, grantResults: IntArray)
	{
		super.onRequestPermissionsResult(requestCode, permissions, grantResults)
		if(requestCode == 31) listenForCommands()
	}

	// ---- In Arabic: notices, network watch, reconnecting by itself ----
	private val noticeHide = Runnable { binding.iaNotice.visibility = View.GONE }
	private fun notice(text: String, ms: Long = 4000)
	{
		binding.iaNotice.text = text
		binding.iaNotice.visibility = View.VISIBLE
		uiVisibilityHandler.removeCallbacks(noticeHide)
		if(ms > 0) uiVisibilityHandler.postDelayed(noticeHide, ms)
	}

	private var weakCount = 0
	private var weakShownAt = 0L
	private fun watchNetwork()
	{
		lifecycleScope.launch {
			while(true)
			{
				kotlinx.coroutines.delay(2000)
				val s = viewModel.session.session ?: continue
				if(viewModel.session.state.value != StreamStateConnected) { weakCount = 0; continue }
				val loss = try { s.stats()[1] } catch(e: Throwable) { 0.0 }
				weakCount = if(loss > 0.06) weakCount + 1 else 0
				if(weakCount >= 3 && System.currentTimeMillis() - weakShownAt > 60000)
				{
					weakShownAt = System.currentTimeMillis()
					weakCount = 0
					showWeakNetwork()
				}
			}
		}
	}

	private fun showWeakNetwork()
	{
		val prefs = Preferences(this)
		val lower = Preferences.resolutionAll.toList().let { all -> all.getOrNull(all.indexOf(prefs.resolution) - 1) }
		val snack = com.google.android.material.snackbar.Snackbar.make(binding.root, "الشبكة ضعيفة والصورة تتقطع. قرّب الجوال من الراوتر", 8000)
		if(lower != null)
			snack.setAction("خفّض الجودة") {
				prefs.resolution = lower
				val info = viewModel.session.connectInfo.copy(videoProfile = prefs.videoProfile)
				startActivity(Intent(this, StreamActivity::class.java).putExtra(EXTRA_CONNECT_INFO, info))
				finish()
			}
		snack.show()
	}

	/** In Arabic: the reading frames on the live picture (dialogue / side text); the TVs show them while they move */
	/** the menus' text: its size and its height, apart from the dialogue's; every change shown at once on the TV and here */
	private fun menuLookDialog(prefs: com.inarabic.InArabicPrefs)
	{
		val d = resources.displayMetrics.density
		val box = android.widget.LinearLayout(this).apply { orientation = android.widget.LinearLayout.VERTICAL; setPadding((24 * d).toInt(), (12 * d).toInt(), (24 * d).toInt(), 0) }
		var scale = (prefs.menuScale * 100).toInt(); var shift = (prefs.menuShift * 100).toInt()
		fun row(title: () -> String, max: Int, value: Int, set: (Int) -> Unit)
		{
			val label = android.widget.TextView(this).apply { text = title(); textSize = 16f; setPadding(0, (10 * d).toInt(), 0, 0) }
			val bar = android.widget.SeekBar(this).apply {
				this.max = max; progress = value
				setOnSeekBarChangeListener(object : android.widget.SeekBar.OnSeekBarChangeListener {
					override fun onProgressChanged(sb: android.widget.SeekBar, p: Int, fromUser: Boolean)
					{
						set(p); label.text = title()
						prefs.setMenuLook(scale, shift)
						com.inarabic.link.LinkServer.sendStyle(prefs)
					}
					override fun onStartTrackingTouch(sb: android.widget.SeekBar) {}
					override fun onStopTrackingTouch(sb: android.widget.SeekBar) {}
				})
			}
			box.addView(label); box.addView(bar)
		}
		// size 50..200 %, height -10..+10 % (up is minus)
		row({ "حجم خط القوائم: $scale٪" }, 150, scale - 50) { scale = it + 50 }
		row({ "ارتفاع القوائم: " + when { shift < 0 -> "أعلى ${-shift}٪"; shift > 0 -> "أنزل ${shift}٪"; else -> "مكانها" } }, 20, shift + 10) { shift = it - 10 }
		MaterialAlertDialogBuilder(this)
			.setTitle("خط القوائم")
			.setMessage("للقوائم والنصوص الجانبية بس، الحوار له إعداده الخاص")
			.setView(box)
			.setPositiveButton("تم", null)
			.setNeutralButton("الأصل") { _, _ -> prefs.setMenuLook(100, 0); com.inarabic.link.LinkServer.sendStyle(prefs) }
			.show()
	}

	private fun setupZoneEditor(prefs: com.inarabic.InArabicPrefs)
	{
		val z = binding.iaZone
		fun close() { z.visibility = View.GONE; binding.iaZoneBar.visibility = View.GONE; com.inarabic.link.LinkServer.sendZones(emptyList()) }
		binding.iaModeButton.setOnClickListener {
			val values = resources.getStringArray(R.array.ia_mode_values)
			val names = resources.getStringArray(R.array.ia_mode_names)
			MaterialAlertDialogBuilder(this).setTitle("وش أترجم؟")
				.setSingleChoiceItems(names, values.indexOf(prefs.mode).coerceAtLeast(0)) { d, i ->
					prefs.mode = values[i]; d.dismiss(); notice("الترجمة: " + names[i], 2500)
				}.show()
		}
		binding.iaZoneButton.setOnClickListener {
			z.set(prefs.zones)
			z.visibility = View.VISIBLE; binding.iaZoneBar.visibility = View.VISIBLE
			com.inarabic.link.LinkServer.sendZones(z.zones)
			notice("المس مربع عشان تختاره، واسحبه أو كبّره من زواياه", 4000)
			hideOverlay()
		}
		z.onChange = { com.inarabic.link.LinkServer.sendZones(it) }
		// one dialogue frame only; the menus' text has its own size and height, set here and seen at once
		binding.iaZoneMenuFont.setOnClickListener { menuLookDialog(prefs) }
		// the frames' buttons only add or remove frames: what is translated is chosen in «وش أترجم؟» alone
		binding.iaZoneAddSide.setOnClickListener {
			z.add(false)
			if(prefs.dialogOnly) notice("ترى الحين «الحوار بس»: اختر «الحوار + القوائم» من «وش أترجم؟» عشان تشتغل القوائم", 4500)
		}
		binding.iaZoneDelete.setOnClickListener { z.removeSelected() }
		binding.iaZoneReset.setOnClickListener { z.removeMenus(); notice("انمسحت مربعات القوائم. اضغط «احفظ»", 3000) }
		binding.iaZoneSave.setOnClickListener {
			if(z.zones.none { it.dialog }) { notice("لازم يكون فيه مربع حوار واحد على الأقل", 3000); return@setOnClickListener }
			prefs.zones = z.zones.toList()
			captionEngine?.setZones(z.zones.toList())
			close(); notice("تم حفظ مربعات القراءة ✓", 2500)
		}
		binding.iaZoneCancel.setOnClickListener { close() }
		binding.iaZoneAuto.setOnClickListener {
			val engine = captionEngine
			if(engine == null) { notice("ابدأ البث أول", 2500); return@setOnClickListener }
			notice("أدوّر على الحوار… خلّ مشهد فيه كلام على الشاشة", 0)
			engine.autoZone { found ->
				if(found == null) notice("ما لقينا حوار. شغّل مشهد فيه ترجمة وجرّب مرة ثانية", 4000)
				else { z.setSelectedRect(found); notice("لقيناه ✓ اضغط «احفظ»", 3000) }
			}
		}
	}

	private fun hideGameButtons()
	{
		supportFragmentManager.findFragmentById(R.id.controlsFragment)?.view?.visibility = View.GONE
		supportFragmentManager.findFragmentById(R.id.touchpadOnlyFragment)?.view?.visibility = View.GONE
	}

	override fun onPostResume() { super.onPostResume(); hideGameButtons() }

	/** In Arabic: everything for the translation in one list */
	private fun showIaMenu(prefs: com.inarabic.InArabicPrefs)
	{
		val modeNames = resources.getStringArray(R.array.ia_mode_values).zip(resources.getStringArray(R.array.ia_mode_names).map { it.substringBefore(" (") }).toMap()
		val items = arrayOf(
			"📐  مربعات القراءة (وين أقرأ الترجمة)",
			"🔤  وش أترجم: " + (modeNames[prefs.mode] ?: ""),
			when
			{
				prefs.voiceOn && prefs.voiceOut == "phone" -> "🔇  صوت اللعبة في الجوال: مطفي (الجوال للدبلجة)"
				prefs.phoneAudio -> "🔊  صوت اللعبة في الجوال: شغال"
				else -> "🔇  صوت اللعبة في الجوال: مطفي"
			},
			"✎  صحّح الترجمة اللي على الشاشة",
			"⚙  إعدادات الترجمة",
			"⏹  أوقف البث واطلع")
		MaterialAlertDialogBuilder(this).setTitle("بالعربي")
			.setItems(items) { _, i ->
				when(i)
				{
					0 -> binding.iaZoneButton.performClick()
					1 -> binding.iaModeButton.performClick()
					2 -> if(binding.iaAudioSwitch.isEnabled) binding.iaAudioSwitch.isChecked = !binding.iaAudioSwitch.isChecked
						else notice("الدبلجة من الجوال: صوت اللعبة يطلع من التلفزيون. غيّرها من «وين تسمع الصوت»", 4000)
					3 -> if(captionEngine?.current == null) notice("ما فيه ترجمة على الشاشة الحين", 2500) else binding.iaCaption.performClick()
					4 -> startActivity(Intent(this, com.inarabic.InArabicSettingsActivity::class.java))
					5 -> finish()
				}
			}.show()
	}

	private var autoTries = 0
	/** quit reasons worth trying again by itself: the network, not a setting */
	private fun reconnectable(r: Int) = r in setOf(2, 3, 7, 8, 9, 10, 11)

	private fun reconnect()
	{
		viewModel.session.shutdown()
		viewModel.session.resume()
	}

	// the switches go away by themselves a while after the last touch on them (a swipe in from the edge may not
	// report the system bars as shown: the overlay does not wait for them to hide)
	private val hideSystemUIRunnable = Runnable { hideSystemUI(); hideOverlay() }

	private fun showOverlay()
	{
		binding.overlay.isVisible = true
		binding.overlay.animate()
			.alpha(1.0f)
			.setListener(object: AnimatorListenerAdapter()
			{
				override fun onAnimationEnd(animation: Animator)
				{
					binding.overlay.alpha = 1.0f
				}
			})
		uiVisibilityHandler.removeCallbacks(hideSystemUIRunnable)
		uiVisibilityHandler.postDelayed(hideSystemUIRunnable, HIDE_UI_TIMEOUT_MS)
	}

	private fun hideOverlay()
	{
		binding.overlay.animate()
			.alpha(0.0f)
			.setListener(object: AnimatorListenerAdapter()
			{
				override fun onAnimationEnd(animation: Animator)
				{
					binding.overlay.isGone = true
				}
			})
	}

	override fun onWindowFocusChanged(hasFocus: Boolean)
	{
		super.onWindowFocusChanged(hasFocus)
		if(hasFocus)
			hideSystemUI()
	}

	private fun hideSystemUI()
	{
		insetsController.hide(WindowInsetsCompat.Type.systemBars())
	}

	private var dialogContents: DialogContents? = null
	private var dialog: AlertDialog? = null
		set(value)
		{
			field = value
			if(value == null)
				dialogContents = null
		}

	private fun stateChanged(state: StreamState)
	{
		binding.progressBar.visibility = if(state == StreamStateConnecting) View.VISIBLE else View.GONE
		if(state == StreamStateConnected) startCaptions() else if(state is StreamStateQuit) stopCaptions()
		if(Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) try { pipParams()?.let { setPictureInPictureParams(it) } } catch(e: Exception) { }
		if(state == StreamStateConnected && autoTries > 0) { autoTries = 0; notice("رجع البث ✓", 2500) }

		when(state)
		{
			is StreamStateQuit ->
			{
				if(state.reason.isError && com.inarabic.InArabicPrefs(this).autoReconnect && reconnectable(state.reason.value) && autoTries < 4)
				{
					autoTries++
					notice("انقطع البث. نرجع نتصل… (محاولة $autoTries)", 0)
					uiVisibilityHandler.postDelayed({ reconnect() }, 2500L * autoTries)
					return
				}
				if(dialogContents != StreamQuitDialog)
				{
					if(state.reason.isError)
					{
						dialog?.dismiss()
						val reasonStr = state.reasonString
						val dialog = MaterialAlertDialogBuilder(this)
							.setMessage(getString(R.string.alert_message_session_quit, state.reason.toString())
									+ (if(reasonStr != null) "\n$reasonStr" else ""))
							.setPositiveButton(R.string.action_reconnect) { _, _ ->
								dialog = null
								reconnect()
							}
							.setOnCancelListener {
								dialog = null
								finish()
							}
							.setNegativeButton(R.string.action_quit_session) { _, _ ->
								dialog = null
								finish()
							}
							.create()
						dialogContents = StreamQuitDialog
						dialog.show()
					}
					else
						finish()
				}
			}

			is StreamStateCreateError ->
			{
				if(dialogContents != CreateErrorDialog)
				{
					dialog?.dismiss()
					val dialog = MaterialAlertDialogBuilder(this)
						.setMessage(getString(R.string.alert_message_session_create_error, state.error.errorCode.toString()))
						.setOnDismissListener {
							dialog = null
							finish()
						}
						.setNegativeButton(R.string.action_quit_session) { _, _ -> }
						.create()
					dialogContents = CreateErrorDialog
					dialog.show()
				}
			}

			is StreamStateLoginPinRequest ->
			{
				if(dialogContents != PinRequestDialog)
				{
					dialog?.dismiss()

					val view = layoutInflater.inflate(R.layout.dialog_login_pin, null)
					val pinEditText = view.findViewById<EditText>(R.id.pinEditText)

					val dialog = MaterialAlertDialogBuilder(this)
						.setMessage(
							if(state.pinIncorrect)
								R.string.alert_message_login_pin_request_incorrect
							else
								R.string.alert_message_login_pin_request)
						.setView(view)
						.setPositiveButton(R.string.action_login_pin_connect) { _, _ ->
							dialog = null
							viewModel.session.setLoginPin(pinEditText.text.toString())
						}
						.setOnCancelListener {
							dialog = null
							finish()
						}
						.setNegativeButton(R.string.action_quit_session) { _, _ ->
							dialog = null
							finish()
						}
						.create()
					dialogContents = PinRequestDialog
					dialog.show()
				}
			}
			else ->{}
		}
	}

	private fun adjustTextureViewAspect(textureView: TextureView)
	{
		val trans = TextureViewTransform(viewModel.session.connectInfo.videoProfile, textureView)
		val resolution = trans.resolutionFor(TransformMode.fromButton(binding.displayModeToggle.checkedButtonId))
		Matrix().also {
			textureView.getTransform(it)
			it.setScale(resolution.width / trans.viewWidth, resolution.height / trans.viewHeight)
			it.postTranslate((trans.viewWidth - resolution.width) * 0.5f, (trans.viewHeight - resolution.height) * 0.5f)
			textureView.setTransform(it)
		}
	}

	private fun adjustSurfaceViewAspect()
	{
		val videoProfile = viewModel.session.connectInfo.videoProfile
		binding.aspectRatioLayout.aspectRatio = videoProfile.width.toFloat() / videoProfile.height.toFloat()
		binding.aspectRatioLayout.mode = TransformMode.fromButton(binding.displayModeToggle.checkedButtonId)
	}

	private fun adjustStreamViewAspect() = adjustSurfaceViewAspect()

	// ---- a double tap (one finger) translates the whole screen; another double tap stops it ----
	private var fullScreen = false
	private var lastTapUpAt = 0L
	private val lastTapAt = FloatArray(2)
	private var tapSingle = false

	private fun toggleFullScreen()
	{
		val engine = captionEngine ?: return
		fullScreen = !fullScreen
		if(fullScreen)
		{
			if(binding.iaLens.rect != null) binding.iaLens.close() // the box gives way to the whole screen
			engine.setLens(android.graphics.RectF(0f, 0f, 1f, 1f), full = true)
			notice("ترجمة الشاشة كاملة: شغّالة (نقرتين توقفها)", 2500)
		}
		else
		{
			engine.setLens(null)
			notice("ترجمة الشاشة كاملة: موقفة", 2000)
		}
	}

	/** a tap on one of our buttons (menu, correction, frames bar, the box) is not a tap on the game */
	private fun onOurButton(x: Float, y: Float): Boolean
	{
		if(binding.iaZone.visibility == View.VISIBLE) return true
		// (the overlay itself fills the screen: only its bar of switches counts)
		for(v in listOf<View>(binding.iaMenu, binding.iaRecord, binding.iaCaption, binding.iaLogUpload, binding.iaZoneBar, binding.iaNotice, binding.iaAudioSwitch.parent as View))
		{
			if(v.visibility != View.VISIBLE || !v.isShown) continue
			val at = IntArray(2); v.getLocationOnScreen(at)
			if(x >= at[0] && x <= at[0] + v.width && y >= at[1] && y <= at[1] + v.height) return true
		}
		binding.iaLens.rect?.let { r ->
			val at = IntArray(2); binding.iaLens.getLocationOnScreen(at)
			val lx = (x - at[0]) / binding.iaLens.width; val ly = (y - at[1]) / binding.iaLens.height
			if(lx >= r.left - 0.05f && lx <= r.right + 0.05f && ly >= r.top - 0.08f && ly <= r.bottom + 0.05f) return true
		}
		return false
	}

	// ---- a quick tap with two fingers opens the lens there (the touches go on to the stream as before);
	// one finger held still for two seconds shows the switches (display size, controls, sound), or hides them ----
	private var tapDownAt = 0L
	private var tapTwo = false
	private var held = false
	private val holdToggle = Runnable {
		held = true
		if(binding.overlay.isVisible && binding.overlay.alpha > 0.5f) hideOverlay() else showOverlay()
	}
	private var tapMoved = false
	private val tapStart = FloatArray(4)
	override fun dispatchTouchEvent(e: MotionEvent): Boolean
	{
		// a quick tap anywhere off our buttons: they show for a moment
		if(e.actionMasked == MotionEvent.ACTION_UP && !held && !tapTwo && tapSingle && !tapMoved && e.eventTime - tapDownAt < 250) showButtons()
		when(e.actionMasked)
		{
			MotionEvent.ACTION_DOWN ->
			{
				tapDownAt = e.eventTime; tapTwo = false; held = false; tapMoved = false; tapStart[0] = e.rawX; tapStart[1] = e.rawY; tapSingle = !onOurButton(e.rawX, e.rawY)
				uiVisibilityHandler.removeCallbacks(holdToggle)
				if(tapSingle) uiVisibilityHandler.postDelayed(holdToggle, 2000)
			}
			MotionEvent.ACTION_POINTER_DOWN ->
			{
				uiVisibilityHandler.removeCallbacks(holdToggle) // a second finger: not a hold
				if(e.pointerCount == 2 && e.eventTime - tapDownAt < 300) { tapTwo = true; lastTapUpAt = 0L; tapStart[2] = e.getX(1); tapStart[3] = e.getY(1) }
				else tapTwo = false
			}
			MotionEvent.ACTION_MOVE ->
			{
				val slop = 24 * resources.displayMetrics.density
				if(kotlin.math.hypot(e.rawX - tapStart[0], e.rawY - tapStart[1]) > slop) { tapMoved = true; uiVisibilityHandler.removeCallbacks(holdToggle) }
			}
			MotionEvent.ACTION_CANCEL -> uiVisibilityHandler.removeCallbacks(holdToggle)
			MotionEvent.ACTION_UP ->
			{
				uiVisibilityHandler.removeCallbacks(holdToggle)
				if(held)
				{
					// the hold was ours: the views below saw the finger go down, tell them the touch is over
					held = false
					val c = MotionEvent.obtain(e); c.action = MotionEvent.ACTION_CANCEL
					super.dispatchTouchEvent(c); c.recycle()
					return true
				}
				else if(!tapTwo && tapSingle && !tapMoved && e.pointerCount == 1 && e.eventTime - tapDownAt < 250 && captionEngine != null)
				{
					// one quick tap: a second one soon after, close by, is a double tap
					val near = 60 * resources.displayMetrics.density
					if(e.eventTime - lastTapUpAt < 350 && kotlin.math.hypot(e.rawX - lastTapAt[0], e.rawY - lastTapAt[1]) < near)
					{
						lastTapUpAt = 0L
						toggleFullScreen()
					}
					else { lastTapUpAt = e.eventTime; lastTapAt[0] = e.rawX; lastTapAt[1] = e.rawY }
				}
				else if(tapTwo && !tapMoved && e.eventTime - tapDownAt < 450 && captionEngine != null)
				{
					tapTwo = false
					val lens = binding.iaLens
					val at = IntArray(2); lens.getLocationOnScreen(at)
					val x0 = tapStart[0] - at[0]; val y0 = tapStart[1] - at[1]
					lens.open(x0, y0)
					// the views below saw the fingers go down: tell them the touch is over (not a tap for them)
					val c = MotionEvent.obtain(e); c.action = MotionEvent.ACTION_CANCEL
					super.dispatchTouchEvent(c); c.recycle()
					return true
				}
			}
		}
		return super.dispatchTouchEvent(e)
	}

	override fun dispatchKeyEvent(event: KeyEvent) = viewModel.input.dispatchKeyEvent(event) || super.dispatchKeyEvent(event)
	override fun onGenericMotionEvent(event: MotionEvent) = viewModel.input.onGenericMotionEvent(event) || super.onGenericMotionEvent(event)
}

enum class TransformMode
{
	FIT,
	STRETCH,
	ZOOM;

	companion object
	{
		fun fromButton(displayModeButtonId: Int)
			= when (displayModeButtonId)
			{
				R.id.display_mode_stretch_button -> STRETCH
				R.id.display_mode_zoom_button -> ZOOM
				else -> FIT
			}
	}
}

class TextureViewTransform(private val videoProfile: ConnectVideoProfile, private val textureView: TextureView)
{
	private val contentWidth : Float get() = videoProfile.width.toFloat()
	private val contentHeight : Float get() = videoProfile.height.toFloat()
	val viewWidth : Float get() = textureView.width.toFloat()
	val viewHeight : Float get() = textureView.height.toFloat()
	private val contentAspect : Float get() =  contentHeight / contentWidth

	fun resolutionFor(mode: TransformMode): Resolution
		= when(mode)
		{
			TransformMode.STRETCH -> strechedResolution
			TransformMode.ZOOM -> zoomedResolution
			TransformMode.FIT -> normalResolution
		}

	private val strechedResolution get() = Resolution(viewWidth, viewHeight)

	private val zoomedResolution get() =
		if(viewHeight > viewWidth * contentAspect)
		{
			val zoomFactor = viewHeight / contentHeight
			Resolution(contentWidth * zoomFactor, viewHeight)
		}
		else
		{
			val zoomFactor = viewWidth / contentWidth
			Resolution(viewWidth, contentHeight * zoomFactor)
		}

	private val normalResolution get() =
		if(viewHeight > viewWidth * contentAspect)
			Resolution(viewWidth, viewWidth * contentAspect)
		else
			Resolution(viewHeight / contentAspect, viewHeight)
}


data class Resolution(val width: Float, val height: Float)
