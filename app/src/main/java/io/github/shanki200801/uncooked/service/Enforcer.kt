package io.github.shanki200801.uncooked.service

import android.accessibilityservice.AccessibilityService
import android.accessibilityservice.AccessibilityService.GLOBAL_ACTION_BACK
import android.accessibilityservice.AccessibilityService.GLOBAL_ACTION_HOME
import android.content.pm.PackageManager
import android.os.Handler
import android.os.SystemClock
import android.view.accessibility.AccessibilityNodeInfo
import io.github.shanki200801.uncooked.core.AppConfig
import io.github.shanki200801.uncooked.core.BackStep
import io.github.shanki200801.uncooked.core.BackThrottle
import io.github.shanki200801.uncooked.core.Guarded
import io.github.shanki200801.uncooked.core.Kind
import io.github.shanki200801.uncooked.core.OpenGate
import io.github.shanki200801.uncooked.core.ScrollMeter
import io.github.shanki200801.uncooked.core.ScrollMode
import io.github.shanki200801.uncooked.core.Verdict
import io.github.shanki200801.uncooked.core.addBlocked
import io.github.shanki200801.uncooked.core.addResisted
import io.github.shanki200801.uncooked.core.addScrollAlert
import io.github.shanki200801.uncooked.core.isActive
import io.github.shanki200801.uncooked.core.isOnBreak
import io.github.shanki200801.uncooked.core.matchUrl
import io.github.shanki200801.uncooked.core.rules.ruleFor
import io.github.shanki200801.uncooked.data.Store
import java.time.LocalDate
import java.time.LocalDateTime

/**
 * Decides and carries out what happens to the app in front. All its delayed work goes through [handler],
 * which [leave] empties. Its messages lead back to [evaluate] by way of the presence check.
 */
class Enforcer(
    private val service: AccessibilityService,
    private val store: Store,
    private val overlay: OverlayHost,
    private val handler: Handler,
    private val screenOf: (String) -> NodeScreen?,
) {
    private val meter = ScrollMeter()
    private val gate = OpenGate()
    private val throttle = BackThrottle()
    private val confirm = ConfirmStep()
    private val taps = TapLimit()
    private val once = OncePerAppearance()
    private val alerted = mutableSetOf<String>()

    /** No evaluation before this, while an action of a panel button takes effect. */
    private var quietUntilMs = 0L

    /** True while a cover is only hidden for the notification shade. */
    var obscured = false
        private set

    /** How many looks at an app there have been, for measure.sh. */
    var looks = 0
        private set

    /** True when the last evaluation could not judge the screen, as the window was changing its size. */
    var unsettled = false
        private set

    /**
     * True when the last look found nothing to act on and left nothing of ours up, so the next one may wait
     * a little longer.
     */
    var calm = false
        private set

    /** When the last look was, on the clock of [SystemClock.elapsedRealtime]. */
    var lookedAtMs = 0L
        private set

    /** [again] marks the second look at a window. */
    fun evaluate(pkg: String, again: Boolean = false) {
        calm = false
        confirm.look { examine(pkg, again) }
    }

    private fun examine(pkg: String, again: Boolean) {
        looks++
        lookedAtMs = now()
        val wasHidden = obscured
        obscured = false
        unsettled = false
        if (isBusy()) return
        val app = store.config.apps[pkg]
        // Asked on every visit, also during a break, so that the gate knows the user was here.
        val ask = app?.mindfulOpen == true && gate.onSeen(pkg, now())
        if (isPaused() || isOnBreak(app)) {
            overlay.clear()
            confirm.cancel()
            return
        }
        if (app?.fullBlock == true) return fullBlock(pkg)
        if (ask) return mindfulOpen(pkg)
        val rule = ruleFor(pkg)
        if (rule == null && pkg !in BrowserBar.ids) {
            calm = !overlay.isUp
            return
        }
        // Without its window there is nothing to lie over. The wide scope stays, to hear it come back.
        val screen = screenOf(pkg) ?: return hide(wasHidden)
        if (!screen.settled) {
            unsettled = true
            // Still so on the second look: a cover or site panel must not stay over what may be another screen.
            if (again) hide(wasHidden) else obscured = wasHidden
            return
        }
        if (pkg in BrowserBar.ids) checkSite(pkg, screen)
        val verdict = if (app != null && rule != null) rule.evaluate(screen, app) else Verdict.None
        if (app != null && rule != null) act(pkg, verdict)
        calm = verdict == Verdict.None && !overlay.isUp
    }

    fun onScroll(pkg: String) {
        if (isBusy()) return
        val app = store.config.apps[pkg] ?: return
        val minutes = if (app.scroll == ScrollMode.CUSTOM) app.customScrollMin else app.scroll.minutes ?: return
        if (isPaused() || isOnBreak(app)) return
        if (meter.onScroll(pkg, now()) < minutes * MINUTE_MS) {
            alerted -= pkg
            return
        }
        scrollBreak(pkg)
    }

    /** Which window is in front cannot be told, so a Back being waited for starts over. */
    fun onUnknownFront() {
        calm = false
        confirm.cancel()
    }

    /** The shade is over the app: a cover would be on top of it, and Back would close it. */
    fun onShade() {
        confirm.cancel()
        hide(wasHidden = obscured)
    }

    /** Takes a cover or site panel down, remembering that it may be wanted again. */
    private fun hide(wasHidden: Boolean) {
        obscured = wasHidden || overlay.isCover || overlay.isPage
        if (!overlay.isPanel) overlay.clear()
    }

    fun leave(pkg: String) {
        handler.removeCallbacksAndMessages(null)
        obscured = false
        quietUntilMs = 0
        overlay.clear()
        gate.onLeft(pkg, now())
        confirm.cancel()
        throttle.onClear()
        taps.reset()
        calm = false
    }

    private fun act(pkg: String, verdict: Verdict) {
        // A tap that falls back on Back is the same blocked screen, so the count of Backs goes on.
        if (verdict !is Verdict.Back && !(verdict is Verdict.Tap && verdict.orBack)) {
            confirm.cancel()
            throttle.onClear()
        }
        if (verdict !is Verdict.Tap) taps.reset()
        when (verdict) {
            Verdict.None -> overlay.clear()
            is Verdict.Back -> {
                overlay.clear()
                back(pkg, verdict)
            }
            is Verdict.Cover -> {
                val appears = !overlay.isCover
                // A Reel is one post among others, so the feed around it must still scroll.
                overlay.cover(verdict.box, letTouchesThrough = verdict.kind == Kind.HOME_REELS)
                if (appears && overlay.isCover) countBlock(pkg, verdict.kind)
            }
            is Verdict.Tap -> {
                overlay.clear()
                tap(pkg, verdict)
            }
        }
    }

    private fun back(pkg: String, verdict: Verdict.Back) {
        val wait = confirm.remaining(verdict.kind, verdict.confirmMs, now())
        if (wait > 0) {
            // Replaced on each event, but always for the same deadline.
            handler.removeMessages(MSG_CONFIRM)
            handler.sendEmptyMessageDelayed(MSG_CONFIRM, wait)
            return
        }
        val action = when (throttle.next(now())) {
            BackStep.BACK -> GLOBAL_ACTION_BACK
            BackStep.HOME -> GLOBAL_ACTION_HOME
            BackStep.WAIT -> return retryLater()
        }
        if (!service.performGlobalAction(action)) return
        countBlock(pkg, verdict.kind)
        if (action == GLOBAL_ACTION_HOME) {
            // Nothing more to try. The quiet time keeps the app's last events from starting again.
            handler.removeMessages(MSG_RETRY)
            quietUntilMs = now() + HOME_MS
        } else {
            // The app may send no more events, even if Back did not leave the screen.
            retryLater()
        }
    }

    /** One pending retry at a time. It asks for nothing more once the screen is gone. */
    private fun retryLater() {
        if (!handler.hasMessages(MSG_RETRY)) handler.sendEmptyMessageDelayed(MSG_RETRY, RETRY_MS)
    }

    private fun tap(pkg: String, verdict: Verdict.Tap) {
        var target: AccessibilityNodeInfo? = (verdict.node as NodeScreen.Node).info
        var levels = 0
        while (target != null && !target.isClickable && levels < CLICK_PARENTS) {
            target = target.parent
            levels++
        }
        if (target != null && target.isClickable) {
            if (taps.allow(now())) {
                if (target.performAction(AccessibilityNodeInfo.ACTION_CLICK)) {
                    countBlock(pkg, verdict.kind)
                    if (verdict.orBack) {
                        throttle.onClear()
                        // The app may send no more events, even if the tap changed nothing.
                        retryLater()
                    }
                    return
                }
            } else if (!taps.isSpent || verdict.orBack && !taps.hasFailed(now())) {
                return retryLater()
            }
        }
        if (verdict.orBack) back(pkg, Verdict.Back(verdict.kind))
    }

    private fun mindfulOpen(pkg: String) {
        overlay.panel(
            Panel.MindfulOpen(
                seconds = store.config.mindfulSeconds,
                onLeave = {
                    store.stats = store.stats.addResisted(today())
                    goHome()
                },
                onContinue = {
                    gate.onContinue(pkg)
                    dismiss()
                },
            ),
        )
    }

    private fun scrollBreak(pkg: String) {
        overlay.panel(
            Panel.ScrollBreak(
                message = store.config.popupMessage,
                seconds = store.config.popupSeconds,
                onLeave = {
                    meter.reset(pkg)
                    alerted -= pkg
                    goHome()
                },
                onContinue = {
                    meter.reset(pkg)
                    alerted -= pkg
                    dismiss()
                },
            ),
        )
        // The panel comes back if the user leaves it without pressing a button; that is the same alert.
        if (overlay.isPanel && alerted.add(pkg)) store.stats = store.stats.addScrollAlert(today())
    }

    private fun fullBlock(pkg: String) {
        overlay.panel(Panel.FullBlock(label(pkg), onLeave = ::goHome))
        if (overlay.isPanel) countBlock(pkg, FULL_BLOCK)
    }

    /** Puts the site panel over a blocked page, or takes it away. */
    private fun checkSite(browser: String, screen: NodeScreen) {
        // No bar means no match: the page cannot be scrolled under the panel, so this is the tab switcher, a
        // menu or another screen of the browser.
        val bar = BrowserBar.read(screen)
        val site = bar?.let(::blockedSite)
        val box = site?.let { pageBox(bar.box, overlay.pageArea(), screen.window) }
        if (site == null || box == null) {
            overlay.removePage()
            return
        }
        val appears = !overlay.isPage
        overlay.page(Panel.SiteBlock(site.hosts.first(), onLeave = { leaveSite(browser) }), box)
        if (appears && overlay.isPage) countBlock(site.pkg, SITE_BLOCK)
    }

    /** The guarded site the bar shows and should not, or null. */
    private fun blockedSite(bar: AddressBar): Guarded? {
        val config = store.config
        return matchUrl(bar.text, bar.focused, config.apps.values)?.takeUnless { isOnBreak(config.apps[it.pkg]) }
    }

    /** Presses Back, and goes Home if the page is still blocked after that. */
    private fun leaveSite(browser: String) {
        overlay.clear()
        quietUntilMs = now() + SITE_CHECK_MS
        service.performGlobalAction(GLOBAL_ACTION_BACK)
        handler.postDelayed({
            val bar = screenOf(browser)?.let(BrowserBar::read)
            if (bar != null && blockedSite(bar) != null) goHome() else dismiss()
        }, SITE_CHECK_MS)
    }

    private fun goHome() {
        quietUntilMs = now() + HOME_MS
        overlay.clear()
        service.performGlobalAction(GLOBAL_ACTION_HOME)
    }

    /** Takes the panel down and looks at the app again. */
    private fun dismiss() {
        quietUntilMs = 0
        overlay.clear()
        handler.sendEmptyMessage(MSG_EVALUATE)
    }

    private fun countBlock(pkg: String, what: Any) {
        if (once.isNew(pkg to what, now())) store.stats = store.stats.addBlocked(pkg, today())
    }

    private fun label(pkg: String): String {
        val packages = service.packageManager
        return try {
            @Suppress("DEPRECATION")
            val info = packages.getApplicationInfo(pkg, 0)
            packages.getApplicationLabel(info).toString()
        } catch (e: PackageManager.NameNotFoundException) {
            pkg
        }
    }

    private fun isBusy() = overlay.isPanel || now() < quietUntilMs

    private fun isPaused() = store.pauses.isActive(System.currentTimeMillis())

    private fun isOnBreak(app: AppConfig?) = app != null && isOnBreak(app.breaks, LocalDateTime.now())

    private fun now() = SystemClock.elapsedRealtime()

    private fun today() = LocalDate.now().toEpochDay()

    companion object {
        /** [handler] messages, all of which ask for another look at the app in front. */
        const val MSG_EVALUATE = 1
        private const val MSG_CONFIRM = 2
        private const val MSG_RETRY = 3
        const val MSG_SETTLE = 4
        const val MSG_LOOK_AGAIN = 5

        private const val MINUTE_MS = 60_000L
        private const val RETRY_MS = 700L
        private const val SITE_CHECK_MS = 600L
        private const val HOME_MS = 1_000L
        private const val CLICK_PARENTS = 4
        private const val FULL_BLOCK = "full"
        private const val SITE_BLOCK = "site"
    }
}
