package io.github.shanki200801.uncooked.service

import android.accessibilityservice.AccessibilityService
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.content.res.Configuration
import android.graphics.Rect
import android.os.Handler
import android.os.Looper
import android.os.PowerManager
import android.os.SystemClock
import android.provider.Settings
import android.view.accessibility.AccessibilityEvent
import android.view.accessibility.AccessibilityWindowInfo
import io.github.shanki200801.uncooked.data.Store
import io.github.shanki200801.uncooked.ui.MainActivity

/** Wires Android to the [Enforcer]: which events to ask for, and which app is in front. */
class GuardService : AccessibilityService() {
    private class Session(val store: Store, val overlay: OverlayHost, val enforcer: Enforcer) {
        var launchers: Set<String> = emptySet()
        var watched: Set<String> = emptySet()
        var current: String? = null
        var scope: Scope? = null
        var stopListening: () -> Unit = {}
    }

    private var session: Session? = null

    /** What the debug build's tests may see: no screen content. Null until connected. */
    internal fun inspect(): Inspection? = session?.let {
        Inspection(it.current, it.scope?.packages, it.overlay, it.enforcer.looks)
    }

    internal class Inspection(
        val current: String?,
        val packages: Set<String>?,
        val overlay: OverlayHost,
        val looks: Int,
    )

    // Apart from the second look, every message means the same: look again.
    private val handler = Handler(Looper.getMainLooper()) { message ->
        if (message.what == Enforcer.MSG_LOOK_AGAIN) lookAgain() else check()
        true
    }

    private val screenOff = object : BroadcastReceiver() {
        override fun onReceive(context: Context, intent: Intent) {
            session?.let(::leave)
        }
    }

    override fun onServiceConnected() {
        stop()
        val store = Store.get(this)
        val overlay = OverlayHost(this, ::windowsBeforePanel)
        val s = Session(store, overlay, Enforcer(this, store, overlay, handler) { screenOf(overlay, it) })
        s.stopListening = store.onConfigChange {
            leave(s)
            configure(s)
        }
        session = s
        live = this
        registerReceiver(screenOff, IntentFilter(Intent.ACTION_SCREEN_OFF))
        configure(s)
    }

    override fun onAccessibilityEvent(event: AccessibilityEvent) {
        val s = session ?: return
        if (s.overlay.isPanel) return watchUnderPanel(s, event)
        val windowChange = event.eventType == AccessibilityEvent.TYPE_WINDOW_STATE_CHANGED ||
            event.eventType == AccessibilityEvent.TYPE_WINDOWS_CHANGED
        if (isIdleNoise(s.current, event.packageName?.toString(), windowChange, s.launchers)) return
        // Our cover repainting says nothing about the app under it.
        if (!windowChange && event.packageName?.toString() == packageName) return
        when {
            windowChange -> {
                handler.removeMessages(Enforcer.MSG_EVALUATE)
                check()
            }
            else -> {
                val current = s.current
                if (event.eventType == AccessibilityEvent.TYPE_VIEW_SCROLLED && current != null &&
                    current == event.packageName?.toString()
                ) {
                    s.enforcer.onScroll(current)
                    applyScope(s)
                }
                // One pending look covers any number of events.
                if (!handler.hasMessages(Enforcer.MSG_EVALUATE)) {
                    val calm = s.enforcer.calm && !s.overlay.isUp && !s.enforcer.obscured
                    val since = SystemClock.elapsedRealtime() - s.enforcer.lookedAtMs
                    handler.sendEmptyMessageDelayed(Enforcer.MSG_EVALUATE, lookDelayMs(calm, since))
                }
            }
        }
    }

    override fun onInterrupt() = Unit

    override fun onConfigurationChanged(newConfig: Configuration) {
        super.onConfigurationChanged(newConfig)
        val s = session ?: return
        s.overlay.relayout()
        if (!s.overlay.isCover && !s.overlay.isPage) return
        // The box was for the old screen shape.
        s.overlay.clear()
        handler.sendEmptyMessageDelayed(Enforcer.MSG_SETTLE, ROTATE_MS)
    }

    override fun onUnbind(intent: Intent?): Boolean {
        stop()
        return super.onUnbind(intent)
    }

    override fun onDestroy() {
        stop()
        super.onDestroy()
    }

    private fun stop() {
        val s = session ?: return
        session = null
        live = null
        s.stopListening()
        unregisterReceiver(screenOff)
        s.current?.let(s.enforcer::leave)
        handler.removeCallbacksAndMessages(null)
        s.overlay.clear()
    }

    private fun configure(s: Session) {
        val home = Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_HOME)
        @Suppress("DEPRECATION")
        val homes = packageManager.queryIntentActivities(home, 0)
        s.launchers = launchersAmong(homes.map { it.activityInfo.packageName })
        s.watched = watched(s.store.config, BrowserBar.ids.keys)
        applyScope(s)
    }

    private fun applyScope(s: Session) {
        val coverUp = s.overlay.isUp || s.enforcer.obscured
        val scope = scopeFor(s.store.config, s.launchers, BrowserBar.ids.keys, packageName, coverUp)
        if (scope == s.scope) return
        val info = serviceInfo ?: return
        info.packageNames = scope.packages?.toTypedArray()
        info.eventTypes = scope.eventTypes
        info.notificationTimeout = scope.timeoutMs
        serviceInfo = info
        s.scope = scope
    }

    /**
     * Follows the user to the app in front and has it evaluated. [again] marks the second look, which never
     * asks for another.
     */
    private fun check(again: Boolean = false) {
        val s = session ?: return
        // Under a panel only [watchUnderPanel] can tell that the user left.
        if (s.overlay.isPanel) return applyScope(s)
        // An app playing behind the lock screen must not count as the user being back in it.
        if (!getSystemService(PowerManager::class.java).isInteractive) return
        when (val front = frontOf(activeWindow(s.overlay), ignoredPackages())) {
            is Front.App -> if (front.pkg != s.current) {
                leave(s)
                if (front.pkg in s.watched) s.current = front.pkg
            }
            Front.Shade -> {
                s.enforcer.onShade()
                applyScope(s)
                return
            }
            Front.Unknown -> {
                s.enforcer.onUnknownFront()
                if (s.overlay.isCover || s.overlay.isPage) {
                    if (again) leaveIfBehind(s) else lookAgainSoon()
                }
                return
            }
            Front.Unchanged -> Unit
        }
        s.current?.let {
            s.enforcer.evaluate(it, again)
            if (s.enforcer.unsettled && !again) lookAgainSoon()
        }
        applyScope(s)
    }

    private fun watchUnderPanel(s: Session, event: AccessibilityEvent) {
        val guarded = s.current ?: return
        val stateChanged = event.eventType == AccessibilityEvent.TYPE_WINDOW_STATE_CHANGED
        // Spares reading the windows for the many events that cannot mean leaving.
        if (!stateChanged && event.eventType != AccessibilityEvent.TYPE_WINDOWS_CHANGED) return
        if (stateChanged) {
            val change = WindowChange(
                pkg = event.packageName?.toString(),
                stateChanged = true,
                ourActivity = event.className?.toString() == MainActivity::class.java.name,
            )
            val left = leftUnderPanel(
                change, guarded, packageName, s.launchers, ignoredPackages(), appWindows(), s.overlay.behindPanel,
            )
            if (left) return leaveAndSettle(s)
        }
        // The windows may not show the change yet.
        lookAgainSoon()
    }

    /** At most one second look is pending, however many events ask for it. */
    private fun lookAgainSoon() {
        if (!handler.hasMessages(Enforcer.MSG_LOOK_AGAIN)) {
            handler.sendEmptyMessageDelayed(Enforcer.MSG_LOOK_AGAIN, SETTLE_MS)
        }
    }

    private fun lookAgain() {
        val s = session ?: return
        if (s.overlay.isPanel) leaveIfBehind(s) else check(again = true)
    }

    private fun leaveIfBehind(s: Session) {
        val guarded = s.current ?: return
        // The snapshot is empty under a cover or site panel.
        if (leftBehindPanel(guarded, ignoredPackages(), appWindows(), s.overlay.behindPanel)) leaveAndSettle(s)
    }

    /** The tile started or ended a pause, perhaps with a panel up or a blocked screen in front. */
    internal fun pauseChanged() {
        session?.let(::leaveAndSettle)
    }

    private fun leaveAndSettle(s: Session) {
        leave(s)
        // Look again once the windows have settled: the new app may be a guarded one.
        handler.sendEmptyMessageDelayed(Enforcer.MSG_SETTLE, SETTLE_MS)
    }

    private fun windowsBeforePanel(): Set<Int> {
        val guarded = session?.current ?: return emptySet()
        return panelSnapshot(guarded, ignoredPackages(), appWindows())
    }

    /** Picture-in-picture windows float over the app in use, so they say nothing about where the user is. */
    private fun appWindows(): List<AppWindow> = windows
        .filter { it.type == AccessibilityWindowInfo.TYPE_APPLICATION && !it.isInPictureInPictureMode }
        .map { AppWindow(it.root?.packageName?.toString(), it.layer, it.id) }

    private fun leave(s: Session) {
        s.current?.let(s.enforcer::leave)
        s.current = null
        applyScope(s)
    }

    private fun activeWindow(overlay: OverlayHost): ActiveWindow? {
        val window = windows.firstOrNull { it.isActive } ?: return null
        val type = when (window.type) {
            AccessibilityWindowInfo.TYPE_APPLICATION -> WindowType.APP
            AccessibilityWindowInfo.TYPE_SYSTEM -> WindowType.SYSTEM
            else -> WindowType.OTHER
        }
        val pkg = if (type == WindowType.APP) window.root?.packageName?.toString() else null
        val bounds = Rect().also(window::getBoundsInScreen)
        return ActiveWindow(type, pkg, tall = bounds.height() * 2 > overlay.screenBox().height)
    }

    private fun ignoredPackages(): Set<String> {
        val keyboard = Settings.Secure.getString(contentResolver, Settings.Secure.DEFAULT_INPUT_METHOD)
        return setOfNotNull(keyboard?.substringBefore('/'), SYSTEM_UI)
    }

    /** The window of [pkg], preferring the active one. Null when it is not listed, or is a dialog not to be judged. */
    private fun screenOf(overlay: OverlayHost, pkg: String): NodeScreen? {
        val (window, root) = windows.filter { it.type == AccessibilityWindowInfo.TYPE_APPLICATION }
            .filterNot { it.isInPictureInPictureMode }
            .sortedByDescending { it.isActive }
            .firstNotNullOfOrNull { window ->
                window.root?.takeIf { it.packageName?.toString() == pkg }?.let { window to it }
            } ?: return null
        val bounds = Rect().also(window::getBoundsInScreen).toBox()
        val rootBounds = Rect().also(root::getBoundsInScreen).toBox()
        return when (val area = overlay.appArea(bounds, rootBounds, titled = !window.title.isNullOrEmpty())) {
            is AppArea.Of -> NodeScreen(pkg, root, area.box, area.part, overlay.coverBox)
            AppArea.Dialog -> null
            AppArea.Unsettled -> NodeScreen(pkg, root, bounds, true, overlay.coverBox, settled = false)
        }
    }

    companion object {
        /** The connected service. */
        internal var live: GuardService? = null
            private set(value) {
                field = value
                onLiveChange?.invoke()
            }

        /** Told, on the main thread, when the service connects or stops. */
        internal var onLiveChange: (() -> Unit)? = null

        /** Switched on in system settings, whether or not it is connected yet. */
        internal fun isOn(context: Context): Boolean {
            val own = "${context.packageName}/${GuardService::class.java.name}"
            val short = "${context.packageName}/.service.GuardService"
            return Settings.Secure.getString(context.contentResolver, Settings.Secure.ENABLED_ACCESSIBILITY_SERVICES)
                .orEmpty().split(':').any { it == own || it == short }
        }

        private const val ROTATE_MS = 300L
        private const val SETTLE_MS = 300L
    }
}
