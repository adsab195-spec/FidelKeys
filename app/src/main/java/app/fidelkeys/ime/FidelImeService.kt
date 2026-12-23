package app.fidelkeys.ime

import android.content.ClipDescription
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import android.graphics.BitmapFactory
import android.inputmethodservice.InputMethodService
import android.net.Uri
import android.os.Build
import android.os.Handler
import android.os.Looper
import android.os.SystemClock
import android.os.VibrationEffect
import android.os.Vibrator
import android.text.InputType
import android.view.HapticFeedbackConstants
import android.view.KeyEvent
import android.view.View
import android.view.inputmethod.EditorInfo
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.graphics.toArgb
import androidx.compose.runtime.setValue
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.platform.ComposeView
import androidx.compose.ui.platform.ViewCompositionStrategy
import androidx.core.view.inputmethod.EditorInfoCompat
import androidx.core.view.inputmethod.InputConnectionCompat
import androidx.core.view.inputmethod.InputContentInfoCompat
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleOwner
import androidx.lifecycle.LifecycleRegistry
import androidx.lifecycle.ViewModelStore
import androidx.lifecycle.ViewModelStoreOwner
import androidx.savedstate.SavedStateRegistry
import androidx.savedstate.SavedStateRegistryController
import androidx.savedstate.SavedStateRegistryOwner
import app.fidelkeys.ClipboardHistory
import app.fidelkeys.Engine
import app.fidelkeys.MainActivity
import app.fidelkeys.SettingsStore
import app.fidelkeys.core.EmojiIndex
import app.fidelkeys.core.KeyAction
import app.fidelkeys.core.KeyboardController
import app.fidelkeys.core.KeyboardState
import app.fidelkeys.core.Layer
import app.fidelkeys.core.OneHanded
import app.fidelkeys.core.TextSink
import app.fidelkeys.core.ThemeCatalog
import app.fidelkeys.ui.KeyboardCallbacks
import app.fidelkeys.ui.KeyboardRoot
import app.fidelkeys.ui.PasteOffer
import app.fidelkeys.ui.PanelState
import app.fidelkeys.ui.ResolvedTheme
import kotlin.math.abs

/**
 * Thin Android shell: hosts the Compose keyboard and bridges the InputConnection to the
 * platform-independent [KeyboardController].
 */
class FidelImeService : InputMethodService(), LifecycleOwner, ViewModelStoreOwner, SavedStateRegistryOwner {

    private val registry = LifecycleRegistry(this)
    private val savedStateController = SavedStateRegistryController.create(this)
    private val store = ViewModelStore()
    override val lifecycle: Lifecycle get() = registry
    override val viewModelStore: ViewModelStore get() = store
    override val savedStateRegistry: SavedStateRegistry get() = savedStateController.savedStateRegistry

    private lateinit var controller: KeyboardController
    private lateinit var clipboard: ClipboardHistory
    private var keyboardState by mutableStateOf(KeyboardState())
    private val recents = mutableStateListOf<String>()
    private val prefs by lazy { getSharedPreferences("fidelkeys_ime", Context.MODE_PRIVATE) }
    private val clipManager by lazy { getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager }

    // ---- "Paste" chip: offered right after a copy / screenshot ------------------------------------
    private val main = Handler(Looper.getMainLooper())
    private var paste by mutableStateOf<PasteOffer?>(null)
    private var inPasswordField by mutableStateOf(false)
    private var pasteUri: Uri? = null
    private var pasteMime: String? = null
    private var pasteAt = 0L
    private var pasteSeq = 0L

    // Runs inside the keyboard process, so nothing here may throw. Android 10 made clipboard access stricter: the clip can be
    // unreadable (null / empty) when this keyboard is not the focused one, and coerceToText() opens a content:// URI
    // (a copied file, contact ...) which can throw SecurityException / FileNotFoundException.
    private val clipListener = ClipboardManager.OnPrimaryClipChangedListener {
        try {
            val clip = clipManager.primaryClip ?: return@OnPrimaryClipChangedListener
            if (clip.itemCount == 0) return@OnPrimaryClipChangedListener
            val desc = clip.description
            if (desc?.extras?.getBoolean("android.content.extra.IS_SENSITIVE") == true) {
                paste = null
                return@OnPrimaryClipChangedListener
            }
            val item = clip.getItemAt(0) ?: return@OnPrimaryClipChangedListener
            val imageMime = desc?.let { d -> (0 until d.mimeTypeCount).map { d.getMimeType(it) }.firstOrNull { it.startsWith("image/") } }
            val uri = item.uri
            if (imageMime != null && uri != null) {
                offerImage(uri, imageMime)
                return@OnPrimaryClipChangedListener
            }
            val text = (item.text ?: if (uri == null) item.coerceToText(this) else null)?.toString()
            if (!text.isNullOrBlank() && text.length < 2000) {
                if (SettingsStore.settings.clipboard) clipboard.add(text)
                offerText(text)
            }
        } catch (_: Throwable) {
            // an unreadable clip simply isn't offered
        }
    }

    private fun offerText(text: String) {
        pasteUri = null; pasteMime = null
        pasteAt = SystemClock.elapsedRealtime()
        paste = PasteOffer(++pasteSeq, text, null, isImage = false)
    }

    private fun offerImage(uri: Uri, mime: String) {
        pasteUri = uri; pasteMime = mime
        pasteAt = SystemClock.elapsedRealtime()
        val id = ++pasteSeq
        paste = PasteOffer(id, null, null, isImage = true)
        Thread {
            val bmp = runCatching { decodeThumb(uri, 112) }.getOrNull()
            if (bmp != null) main.post {
                if (pasteSeq == id) paste = PasteOffer(id, null, bmp.asImageBitmap(), isImage = true)
            }
        }.start()
    }

    private fun decodeThumb(uri: Uri, targetPx: Int): android.graphics.Bitmap? {
        val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        contentResolver.openInputStream(uri)?.use { BitmapFactory.decodeStream(it, null, bounds) }
        var sample = 1
        while (bounds.outWidth / (sample * 2) >= targetPx && bounds.outHeight / (sample * 2) >= targetPx) sample *= 2
        val opts = BitmapFactory.Options().apply { inSampleSize = sample }
        return contentResolver.openInputStream(uri)?.use { BitmapFactory.decodeStream(it, null, opts) }
    }

    private fun doPaste() {
        val offer = paste ?: return
        val ic = currentInputConnection
        val uri = pasteUri
        val mime = pasteMime
        paste = null
        if (ic == null) return
        if (uri != null && mime != null) {
            val info = currentInputEditorInfo
            val accepted = info != null && EditorInfoCompat.getContentMimeTypes(info)
                .any { ClipDescription.compareMimeTypes(mime, it) }
            val ok = accepted && InputConnectionCompat.commitContent(
                ic, info!!,
                InputContentInfoCompat(uri, ClipDescription("image", arrayOf(mime)), null),
                if (Build.VERSION.SDK_INT >= 25) InputConnectionCompat.INPUT_CONTENT_GRANT_READ_URI_PERMISSION else 0,
                null,
            )
            // Editors without image support (plain EditText etc.) get the platform paste instead.
            if (!ok) ic.performContextMenuAction(android.R.id.paste)
        } else offer.text?.let { controller.commitText(it) }
    }

    override fun onCreate() {
        super.onCreate()
        app.fidelkeys.CrashReport.install(this)
        Thread { runCatching { app.fidelkeys.voice.LegacyVoiceCleanup.run(applicationContext) } }.start()
        savedStateController.performAttach()
        savedStateController.performRestore(null)
        registry.handleLifecycleEvent(Lifecycle.Event.ON_CREATE)
        registry.handleLifecycleEvent(Lifecycle.Event.ON_START)
        registry.handleLifecycleEvent(Lifecycle.Event.ON_RESUME)

        SettingsStore.init(this)
        clipboard = ClipboardHistory(this)
        controller = KeyboardController(ImeSink(), Engine.predictor(this)).also {
            // remembers which Amharic word you picked for a Latin spelling
            val sp = getSharedPreferences("phonetic", MODE_PRIVATE)
            sp.getStringSet("m", emptySet())?.forEach { e -> e.split('\t').let { p -> if (p.size == 2) it.phoneticMemory[p[0]] = p[1] } }
            it.onPhoneticLearned = { sp.edit().putStringSet("m", it.phoneticMemory.map { (k, v) -> "$k\t$v" }.toSet()).apply() }
            it.onStateChanged = { s -> keyboardState = s }
            it.emojis = Engine.emojiIndex(this)
        }
        keyboardState = controller.state
        recents += (prefs.getString("recents", "") ?: "").split(" ").filter { it.isNotEmpty() }
        if (recents.isEmpty()) recents += listOf("😊", "👏", "🙌", "😭", "😅", "🙏", "😂")
        clipManager.addPrimaryClipChangedListener(clipListener)
    }

    override fun onCreateInputView(): View {
        // Owners go on the window's decor view (the IME has no Activity); the keyboard view below is attached inside it.
        window?.window?.decorView?.let { ViewTreeOwners.install(it, this, this, this) }
        return ComposeView(this).apply {
            // Also on the view itself: the lookup walks up from the ComposeView, so it is found however the window is wrapped.
            ViewTreeOwners.install(this, this@FidelImeService, this@FidelImeService, this@FidelImeService)
            setViewCompositionStrategy(ViewCompositionStrategy.DisposeOnDetachedFromWindow)
            setContent {
                val settings = SettingsStore.settings
                val theme = remember(settings.themeId, settings.customThemes) { ResolvedTheme(ThemeCatalog.byId(settings.themeId)) }
                val offer = if (settings.pasteSuggestion && !inPasswordField) paste else null
                androidx.compose.runtime.LaunchedEffect(settings) { applySettings(settings) }
                androidx.compose.runtime.LaunchedEffect(theme) { lastTheme = theme; tintNavigationBar(theme) }
                KeyboardRoot(keyboardState, settings, theme, clipboard.items, recents, offer, callbacks)
            }
        }
    }

    override fun onEvaluateFullscreenMode(): Boolean = false

    override fun onStartInputView(info: EditorInfo, restarting: Boolean) {
        cancelVoice()
        PanelState.token++ // always show the keys, not a panel that was left open
        super.onStartInputView(info, restarting)
        val s = SettingsStore.settings
        val cls = info.inputType and InputType.TYPE_MASK_CLASS
        val variation = info.inputType and InputType.TYPE_MASK_VARIATION
        val isPassword = cls == InputType.TYPE_CLASS_TEXT && variation in setOf(
            InputType.TYPE_TEXT_VARIATION_PASSWORD, InputType.TYPE_TEXT_VARIATION_VISIBLE_PASSWORD,
            InputType.TYPE_TEXT_VARIATION_WEB_PASSWORD,
        ) || cls == InputType.TYPE_CLASS_NUMBER && variation == InputType.TYPE_NUMBER_VARIATION_PASSWORD
        val codeLike = cls == InputType.TYPE_CLASS_TEXT && variation in setOf(
            InputType.TYPE_TEXT_VARIATION_EMAIL_ADDRESS, InputType.TYPE_TEXT_VARIATION_URI,
            InputType.TYPE_TEXT_VARIATION_WEB_EMAIL_ADDRESS,
        )
        inPasswordField = isPassword
        SettingsStore.urlField = cls == InputType.TYPE_CLASS_TEXT && variation == InputType.TYPE_TEXT_VARIATION_URI
        // A copied item is only offered for a couple of minutes.
        if (SystemClock.elapsedRealtime() - pasteAt > 120_000L) paste = null
        val noPersonalization = (info.imeOptions and EditorInfo.IME_FLAG_NO_PERSONALIZED_LEARNING) != 0

        fieldPassword = isPassword
        fieldCodeLike = codeLike
        fieldNoSuggest = (info.inputType and InputType.TYPE_TEXT_FLAG_NO_SUGGESTIONS) != 0
        applySettings(s)
        controller.learningEnabled = !isPassword && !noPersonalization
        controller.setEthiopicDigits(s.ethiopicDigits)

        when {
            cls == InputType.TYPE_CLASS_NUMBER || cls == InputType.TYPE_CLASS_PHONE ->
                controller.onKey(KeyAction.ToLayer(Layer.SYMBOLS))
            isPassword || codeLike -> controller.onKey(KeyAction.ToLayer(Layer.ENGLISH))
            keyboardState.layer == Layer.SYMBOLS || keyboardState.layer == Layer.EMOJI ||
                keyboardState.layer == Layer.CLIPBOARD -> controller.onKey(KeyAction.BackToLetters)
        }
        controller.onStartInput()
        if (pendingVoicePermission) {
            pendingVoicePermission = false
            if (checkSelfPermission(android.Manifest.permission.RECORD_AUDIO) == android.content.pm.PackageManager.PERMISSION_GRANTED) {
                Handler(Looper.getMainLooper()).post { if (isInputViewShown && voice == null) toggleVoice() }
            }
        }
    }

    /** Paint the system navigation bar in the keyboard's own background color instead of black. */
    private fun tintNavigationBar(theme: ResolvedTheme) {
        val w = window?.window ?: return
        val argb: Int = theme.spec.background.last().toInt()
        runCatching {
            w.navigationBarColor = argb
            if (android.os.Build.VERSION.SDK_INT >= 29) w.isNavigationBarContrastEnforced = false
            val lum = androidx.compose.ui.graphics.Color(argb).luminance()
            androidx.core.view.WindowCompat.getInsetsController(w, w.decorView).isAppearanceLightNavigationBars = lum > 0.5f
        }
    }

    private var lastTheme: ResolvedTheme? = null

    // English style and Amharic font go back to Normal after 60 s without typing or changing it.
    private val styleHandler = android.os.Handler(android.os.Looper.getMainLooper())
    private fun fontsActive() = SettingsStore.settings.englishStyle != 0
    private val styleReset = Runnable { if (fontsActive()) SettingsStore.update { copy(englishStyle = 0) } }
    private fun bumpStyleTimer() {
        styleHandler.removeCallbacks(styleReset)
        if (fontsActive()) styleHandler.postDelayed(styleReset, 60_000L)
    }


    private var fieldPassword = false
    private var fieldCodeLike = false
    private var fieldNoSuggest = false

    /** Applies toggles live (also while the keyboard is open), respecting password / email / URL fields. */
    private fun applySettings(s: app.fidelkeys.core.KeyboardSettings) {
        if (!::controller.isInitialized) return
        controller.autocorrect = s.autocorrect && !fieldPassword && !fieldCodeLike && !fieldNoSuggest
        controller.suggestionsEnabled = s.suggestions && !fieldPassword
        controller.phoneticEnabled = s.phonetic && !fieldPassword && !fieldCodeLike
        controller.smartPunctuation = s.smartPunctuation
        controller.emojiSuggestions = s.emojiSuggestions && !fieldPassword && !fieldCodeLike
        controller.englishStyle = s.englishStyle
        bumpStyleTimer() // a style was picked or changed
        controller.refreshSuggestions()
    }

    override fun onUpdateSelection(
        oldSelStart: Int, oldSelEnd: Int, newSelStart: Int, newSelEnd: Int,
        candidatesStart: Int, candidatesEnd: Int,
    ) {
        super.onUpdateSelection(oldSelStart, oldSelEnd, newSelStart, newSelEnd, candidatesStart, candidatesEnd)
        if (voice != null && (oldSelStart != newSelStart || oldSelEnd != newSelEnd)) {
            // These reports arrive late: one may describe an earlier partial than the newest one we wrote.
            val collapsed = newSelStart == newSelEnd
            val ownComposition = voiceComposing && collapsed && candidatesEnd >= 0 && newSelStart == candidatesEnd
            val ownInsert = collapsed && newSelStart in voiceOwnEnds
            if (ownComposition && voiceComposeStart < 0) voiceComposeStart = candidatesStart
            if (!ownInsert) {
                if (!ownComposition) retargetVoice()
                voiceSelectionStart = newSelStart
                voiceSelectionEnd = newSelEnd
            }
        }
        controller.onSelectionChanged()
    }

    private var pendingVoicePermission = false
    private var installingVoice = false
    private var voiceRequest = 0L
    private var voice: app.fidelkeys.voice.VoiceSession? = null
    private var voiceStatus by mutableStateOf<String?>(null)
    private var voiceComposing = false
    private var voiceMinimized by mutableStateOf(false)
    private var voiceSelectionStart = -1
    private var voiceSelectionEnd = -1
    private var voiceExpectedEnd = -1
    private var voiceComposeStart = -1
    /** Cursor positions our recent dictation writes should produce. */
    private val voiceOwnEnds = ArrayDeque<Int>()
    private fun retargetVoice() {
        if (voice == null) return
        if (voiceComposing) currentInputConnection?.finishComposingText()
        voiceComposing = false
        voiceComposeStart = -1
        voiceExpectedEnd = -1
        voiceOwnEnds.clear()
        voice?.retarget()
    }
    private fun voiceInsert(text: String, composing: Boolean): Boolean {
        val ic = currentInputConnection ?: return false
        val start = if (voiceComposing) voiceComposeStart else minOf(voiceSelectionStart, voiceSelectionEnd)
        voiceComposeStart = start
        voiceExpectedEnd = if (start >= 0) start + text.length else -1
        if (voiceExpectedEnd >= 0) { voiceOwnEnds.addLast(voiceExpectedEnd); while (voiceOwnEnds.size > 32) voiceOwnEnds.removeFirst() }
        val ok = if (composing) ic.setComposingText(text, 1) else ic.commitText(text, 1)
        if (ok && voiceExpectedEnd >= 0) { voiceSelectionStart = voiceExpectedEnd; voiceSelectionEnd = voiceExpectedEnd }
        return ok
    }
    private var voiceLevels by mutableStateOf(List(24) { 0f })
    private fun keepVoiceScreenOn(enabled: Boolean) {
        val w = window?.window ?: return
        if (enabled) w.addFlags(android.view.WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
        else w.clearFlags(android.view.WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
    }
    override fun onWindowHidden() {
        cancelVoice()
        super.onWindowHidden()
    }
    private fun cancelVoice() {
        voiceRequest++
        keepVoiceScreenOn(false)
        voiceMinimized = false; voice?.cancel(); voice = null; voiceStatus = null; voiceLevels = List(24) { 0f }
        if (voiceComposing) currentInputConnection?.finishComposingText()
        voiceComposing = false
    }
    private fun toggleVoice() {
        if (inPasswordField || fieldCodeLike) return
        if (installingVoice) { cancelVoice(); return }
        if (voice != null) { voice?.stop(); voiceStatus = "Processing…"; return }
        app.fidelkeys.CrashReport.stage(this, "mic tapped, checking permission")
        if (checkSelfPermission(android.Manifest.permission.RECORD_AUDIO) != android.content.pm.PackageManager.PERMISSION_GRANTED) {
            pendingVoicePermission = true
            runCatching { startActivity(Intent(this, app.fidelkeys.voice.VoicePermissionActivity::class.java).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)) }
                .onFailure { pendingVoicePermission = false; voiceStatus = "Voice failed: cannot request microphone" }
            return
        }
        val model = runCatching { app.fidelkeys.voice.VoicePack.current(filesDir) }.getOrNull()
        if (model == null) {
            if (app.fidelkeys.BuildConfig.FLAVOR == "offline") {
                if (installingVoice) return
                installingVoice = true
                voiceStatus = "Preparing offline voice…"
                val request = ++voiceRequest
                Thread {
                    val result = runCatching { assets.open("amharic-voice.zip").use { app.fidelkeys.voice.VoicePack.install(filesDir, it) } }
                    Handler(Looper.getMainLooper()).post {
                        installingVoice = false
                        if (request == voiceRequest && isInputViewShown) {
                            if (result.isSuccess) toggleVoice() else voiceStatus = "Voice failed: offline model installation"
                        }
                    }
                }.start()
            } else runCatching { startActivity(Intent(this, app.fidelkeys.voice.VoiceSetupActivity::class.java).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)) }
                .onFailure { voiceStatus = "Voice failed: cannot open setup" }
            return
        }
        app.fidelkeys.CrashReport.stage(this, "model ready, starting voice")
        keepVoiceScreenOn(true)
        voiceSelectionStart = currentInputEditorInfo?.initialSelStart ?: -1
        voiceSelectionEnd = currentInputEditorInfo?.initialSelEnd ?: -1
        currentInputConnection?.getExtractedText(android.view.inputmethod.ExtractedTextRequest(), 0)?.let { voiceSelectionStart = it.startOffset + it.selectionStart; voiceSelectionEnd = it.startOffset + it.selectionEnd }
        voiceStatus = "Loading voice model…"
        voiceOwnEnds.clear()
        voiceComposeStart = -1
        val request = ++voiceRequest
        voice = app.fidelkeys.voice.VoiceSession(model, { step -> app.fidelkeys.CrashReport.stage(applicationContext, step) }, { value -> if (request == voiceRequest) voiceLevels = value }) { status, text ->
            if (request != voiceRequest) Unit
            else if (inPasswordField || !isInputViewShown) { cancelVoice() }
            else when (status) {
                "Partial" -> {
                    if (!text.isNullOrBlank() || voiceComposing) {
                        voiceComposing = voiceInsert(app.fidelkeys.core.VoiceFormatting.format(text.orEmpty()), true)
                    }
                    voiceStatus = "Listening… tap to stop"
                }
                "Segment", "Done" -> {
                    if (!text.isNullOrBlank()) {
                        val committed = voiceInsert(app.fidelkeys.core.VoiceFormatting.format(text, final = status == "Done") + if (status == "Segment") " " else "", false)
                        if (!committed) voiceStatus = "Voice failed: text field rejected input"
                    }
                    else if (voiceComposing) currentInputConnection?.finishComposingText()
                    voiceComposing = false
                    if (status == "Done") { keepVoiceScreenOn(false); voice = null; voiceMinimized = false; if (voiceStatus?.startsWith("Voice failed") != true) voiceStatus = null }
                }
                else -> {
                    voiceStatus = status
                    if (status.startsWith("Voice failed")) { keepVoiceScreenOn(false); voice = null; voiceMinimized = false; if (voiceComposing) currentInputConnection?.finishComposingText(); voiceComposing = false }
                }
            }
        }.also { it.start() }
    }
    override fun onFinishInputView(finishingInput: Boolean) {
        cancelVoice()
        super.onFinishInputView(finishingInput)
    }
    override fun onFinishInput() {
        cancelVoice()
        super.onFinishInput()
        Engine.predictor(this).flush()
    }

    override fun onDestroy() {
        app.fidelkeys.voice.VoiceSession.releaseModel()
        cancelVoice()
        styleHandler.removeCallbacks(styleReset)
        clipManager.removePrimaryClipChangedListener(clipListener)
        Engine.predictor(this).flush()
        registry.handleLifecycleEvent(Lifecycle.Event.ON_PAUSE)
        registry.handleLifecycleEvent(Lifecycle.Event.ON_STOP)
        registry.handleLifecycleEvent(Lifecycle.Event.ON_DESTROY)
        store.clear()
        super.onDestroy()
    }

    // ------------------------------------------------------------ callbacks

    private val callbacks by lazy {
        KeyboardCallbacks(
            searchEmoji = { q -> controller.emojis?.search(q, 150, true).orEmpty() },
            isPinned = { it in clipboard.pinned },
            onPin = { clipboard.togglePin(it) },
            shortcuts = { clipboard.shortcuts.toMap() },
            onShortcut = { k, v -> clipboard.setShortcut(k, v) },
            onVoice = { toggleVoice() },
            onVoiceCancel = { cancelVoice() },
            voiceStatus = { voiceStatus },
            voiceLevels = { voiceLevels },
            voiceAllowed = { !inPasswordField && !fieldCodeLike },
            voiceMinimized = { voiceMinimized },
            onVoiceMinimize = { voiceMinimized = !voiceMinimized },
            onKey = { action ->
                retargetVoice()
                controller.shortcutLookup = { word -> if (inPasswordField || fieldCodeLike) null else clipboard.shortcuts[word] }
                controller.onKey(action)
            },
            onSuggestion = { w ->
                controller.onSuggestionPicked(w)
                if (EmojiIndex.isEmoji(w)) recordEmoji(w) // an emoji picked from the bar joins the recent list too
            },
            onVowel = { retargetVoice(); controller.onVowelPicked(it) },
            onToggleLabiovelars = { controller.toggleLabiovelars() },
            onText = { retargetVoice(); controller.commitText(it) },
            onEmoji = { e -> controller.commitText(e); recordEmoji(e) },
            onMoveCursor = { retargetVoice(); controller.moveCursor(it) },
            onOpenApp = { tab ->
                startActivity(
                    Intent(this, MainActivity::class.java)
                        .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_SINGLE_TOP)
                        .putExtra("tab", tab)
                )
            },
            onKeyFeedback = { feedback() },
            onCycleOneHanded = {
                SettingsStore.update {
                    copy(oneHanded = when (oneHanded) {
                        OneHanded.OFF -> OneHanded.RIGHT
                        OneHanded.RIGHT -> OneHanded.LEFT
                        OneHanded.LEFT -> OneHanded.OFF
                    })
                }
            },
            onSetOneHanded = { m -> SettingsStore.update { copy(oneHanded = m) } },
            onDeleteClip = { clipboard.remove(it) },
            onClearClips = { clipboard.clear() },
            onPaste = { doPaste() },
            onDismissPaste = { paste = null },
        )
    }

    private fun recordEmoji(e: String) {
        recents.remove(e)
        recents.add(0, e)
        while (recents.size > 12) recents.removeAt(recents.lastIndex)
        prefs.edit().putString("recents", recents.joinToString(" ")).apply()
    }

    private val clickSound by lazy { KeyClick() }

    private fun feedback() = runCatching { feedbackNow() }

    private fun feedbackNow() {
        val st = SettingsStore.settings
        bumpStyleTimer() // typing keeps the style alive
        if (st.keySound) clickSound.play()
        if (st.haptic > 0) {
            // Direct vibrator: works even when the system "touch feedback" switch is off.
            val v = getSystemService(Vibrator::class.java) ?: return
            if (!v.hasVibrator()) return
            val fx = if (st.haptic == 1) {
                if (android.os.Build.VERSION.SDK_INT >= 29) VibrationEffect.createPredefined(VibrationEffect.EFFECT_TICK)
                else VibrationEffect.createOneShot(12, 120)
            } else VibrationEffect.createOneShot(30, 255)
            v.vibrate(fx)
        }
    }

    // ------------------------------------------------------------ editor bridge

    private inner class ImeSink : TextSink {
        private val ic get() = currentInputConnection

        override fun commit(text: String) { ic?.commitText(text, 1) }

        override fun deleteBefore(count: Int) { ic?.deleteSurroundingText(count, 0) }

        override fun backspace() {
            val c = ic ?: return
            if (!c.getSelectedText(0).isNullOrEmpty()) c.commitText("", 1)
            else if (!c.deleteSurroundingTextInCodePoints(1, 0)) sendDownUpKeyEvents(KeyEvent.KEYCODE_DEL)
        }

        override fun textBefore(max: Int): String = ic?.getTextBeforeCursor(max, 0)?.toString().orEmpty()

        override fun sendEnter() {
            val info = currentInputEditorInfo
            val opts = info?.imeOptions ?: 0
            val action = opts and EditorInfo.IME_MASK_ACTION
            val noEnterAction = (opts and EditorInfo.IME_FLAG_NO_ENTER_ACTION) != 0
            if (info == null || noEnterAction || action == EditorInfo.IME_ACTION_NONE ||
                action == EditorInfo.IME_ACTION_UNSPECIFIED
            ) sendDownUpKeyEvents(KeyEvent.KEYCODE_ENTER)
            else ic?.performEditorAction(action)
        }

        override fun moveCursor(delta: Int) {
            val key = if (delta < 0) KeyEvent.KEYCODE_DPAD_LEFT else KeyEvent.KEYCODE_DPAD_RIGHT
            repeat(abs(delta)) { sendDownUpKeyEvents(key) }
        }
    }
}
