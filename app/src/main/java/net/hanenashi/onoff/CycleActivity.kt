package net.hanenashi.onoff

import android.app.Activity
import android.content.Context
import android.content.Intent
import android.os.Bundle

class CycleActivity : Activity() {
    private var cycled = false
    private var finishingAfterToast = false

    override fun attachBaseContext(newBase: Context) {
        super.attachBaseContext(LocaleController.localizedContext(newBase))
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        overridePendingTransition(0, 0)
    }

    override fun onResume() {
        super.onResume()
        if (cycled) {
            return
        }
        cycled = true

        val feedback = TapFeedback(this)
        val result = SoundCycleController(this).cycle("launcher", feedback::buzzBeforeDnd)
        feedback.buzzAfter(result)
        window.decorView.postDelayed({
            // Let onResume return before publishing so Android can observe our
            // foreground state. Read again in case the sound transition settled late.
            LauncherShortcutController(this).updateForCurrentMode(SoundCycleController(this).snapshot())
            ModeWidgetProvider.refresh(this)
            ModeToast.show(this, result)
            finishCycleActivity()
        }, TOAST_DELAY_MS)
        if (result.outcome == CycleOutcome.MissingPolicyAccess) {
            startActivity(Intent(this, MainActivity::class.java).apply {
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            })
        }
    }

    private fun finishCycleActivity() {
        if (finishingAfterToast) {
            return
        }
        finishingAfterToast = true
        finishAndRemoveTask()
        overridePendingTransition(0, 0)
    }

    override fun finish() {
        super.finish()
        overridePendingTransition(0, 0)
    }

    companion object {
        private const val TOAST_DELAY_MS = 260L
    }
}
