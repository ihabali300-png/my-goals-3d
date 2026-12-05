package com.ihab.goals3d

import android.Manifest
import android.content.pm.PackageManager
import android.os.Build
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.webkit.WebView
import android.webkit.WebViewClient
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.activity.viewModels
import org.json.JSONArray

class MainActivity : ComponentActivity() {
    private val vm: AppViewModel by viewModels()

    private val askNotif = registerForActivityResult(ActivityResultContracts.RequestPermission()) { ok ->
        if (!ok) vm.toast("⚠️ فعّل الإشعارات للتطبيق عشان التذكير يوصلك")
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        val bg = 0xFF0B1410.toInt()
        enableEdgeToEdge(SystemBarStyle.dark(bg), SystemBarStyle.dark(bg))
        super.onCreate(savedInstanceState)
        Reminder.ensureChannel(this)
        setContent { GoalsTheme { App(vm, ::applyReminder) } }

        if (savedInstanceState == null) {
            if (!vm.migrated) migrateFromWebApp() else vm.pull(true)
            vm.checkUpdate(false)
        }
    }

    override fun onResume() {
        super.onResume()
        vm.flush()
    }

    private fun applyReminder(s: Settings) {
        if (s.remOn) {
            if (Build.VERSION.SDK_INT >= 33 && checkSelfPermission(Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED) {
                askNotif.launch(Manifest.permission.POST_NOTIFICATIONS)
            }
            Reminder.save(this, true, s.day, s.hr)
            Reminder.schedule(this)
        } else {
            Reminder.save(this, false, s.day, s.hr)
            Reminder.cancel(this)
        }
    }

    /**
     * The old version of this app was a WebView around the GitHub Pages site and kept its data in
     * localStorage for that origin. That storage survives the update, so read it once and import it.
     */
    private fun migrateFromWebApp() {
        val main = Handler(Looper.getMainLooper())
        var done = false
        val web = WebView(this)
        fun finish(json: String?) {
            if (done) return
            done = true
            if (!json.isNullOrBlank()) vm.importLegacy(json)
            vm.migrated = true
            applyReminder(vm.state.value.set)
            vm.pull(true)
            main.post { web.destroy() }
        }
        web.settings.javaScriptEnabled = true
        web.settings.domStorageEnabled = true
        web.webViewClient = object : WebViewClient() {
            override fun onPageFinished(view: WebView, url: String) {
                view.evaluateJavascript("(function(){try{return localStorage.getItem('goals3d')}catch(e){return null}})()") { raw ->
                    val json = try {
                        if (raw == null || raw == "null") null else JSONArray("[$raw]").getString(0)
                    } catch (e: Exception) { null }
                    finish(json)
                }
            }
        }
        web.loadDataWithBaseURL("https://ihabali300-png.github.io/my-goals-3d/", "<html><body></body></html>", "text/html", "utf-8", null)
        main.postDelayed({ finish(null) }, 8000)
    }
}
