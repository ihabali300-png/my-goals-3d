package com.ihab.goals3d

import android.app.Application
import android.content.Context
import android.util.Base64
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import org.json.JSONArray
import org.json.JSONObject

enum class SyncState { IDLE, OK, WAIT, OFF }

class AppViewModel(app: Application) : AndroidViewModel(app) {
    private val prefs = app.getSharedPreferences("store", Context.MODE_PRIVATE)

    private val _state = MutableStateFlow(load())
    val state: StateFlow<AppState> = _state.asStateFlow()

    private val _sync = MutableStateFlow(SyncState.IDLE)
    val sync: StateFlow<SyncState> = _sync.asStateFlow()

    private val _syncErr = MutableStateFlow("")
    val syncErr: StateFlow<String> = _syncErr.asStateFlow()

    private fun failed(e: Exception) {
        _syncErr.value = when (e) {
            is SheetException -> e.message ?: "خطأ في الشيت"
            is java.net.UnknownHostException -> "مفيش نت"
            is java.net.SocketTimeoutException -> "الشيت اتأخر في الرد"
            else -> (e.javaClass.simpleName + ": " + (e.message ?: ""))
        }
    }

    private val _update = MutableStateFlow<Release?>(null)
    val update: StateFlow<Release?> = _update.asStateFlow()

    private val _toasts = MutableSharedFlow<String>(extraBufferCapacity = 4)
    val toasts = _toasts.asSharedFlow()

    var migrated: Boolean
        get() = prefs.getBoolean("migrated", false)
        set(v) { prefs.edit().putBoolean("migrated", v).apply() }

    private fun load(): AppState = try {
        prefs.getString("state", null)?.let { AppState.from(JSONObject(it)) } ?: AppState()
    } catch (e: Exception) {
        AppState()
    }

    private fun persist() {
        prefs.edit().putString("state", _state.value.toJson().toString()).apply()
    }

    fun toast(msg: String) { _toasts.tryEmit(msg) }

    val api: String get() = _state.value.set.api.ifBlank { API_DEFAULT }

    // ---------------- entries ----------------

    /** Saves a new or edited entry, returns the message to show. */
    fun saveEntry(editId: String?, amount: Double, date: String, note: String): String {
        val before = _state.value
        val c = Calc.costs(before.set)
        val fb = Calc.alloc(before)
        val entry: Entry
        if (editId != null) {
            entry = Entry(editId, date, amount, note)
            _state.update { s -> s.copy(entries = s.entries.map { if (it.id == editId) entry else it }) }
            enqueue("update", entry)
        } else {
            entry = Entry(java.lang.Long.toString(System.currentTimeMillis(), 36), date, amount, note)
            _state.update { s -> s.copy(entries = s.entries + entry) }
            enqueue("save", entry)
        }
        val fa = Calc.alloc(_state.value)
        var msg = if (editId != null) "✅ اتعدّل" else "✅ اتسجّل، برافو عليك 👏"
        for (i in 0 until 3) if (fb[i] < c[i] && fa[i] >= c[i]) msg = "🎉 مبروك! هدف ${GOALS[i].name} اكتمل"
        return msg
    }

    fun deleteEntry(e: Entry) {
        _state.update { s -> s.copy(entries = s.entries.filter { it.id != e.id }) }
        enqueue("delete", e)
    }

    fun restoreEntry(e: Entry) {
        _state.update { s -> s.copy(entries = s.entries + e) }
        enqueue("save", e)
    }

    // ---------------- settings ----------------

    fun updateSettings(block: (Settings) -> Settings) {
        _state.update { it.copy(set = block(it.set)) }
        persist()
        pushSettings()
    }

    private var settingsJob: Job? = null
    private fun pushSettings() {
        settingsJob?.cancel()
        settingsJob = viewModelScope.launch {
            delay(900)
            try { Net.sheet(api, JSONObject().put("action", "settings").put("settings", _state.value.set.sharedJson())) } catch (_: Exception) { }
        }
    }

    // ---------------- sync ----------------

    private fun enqueue(action: String, e: Entry) {
        _state.update { it.copy(queue = it.queue + Pending(action, e)) }
        persist()
        flush()
    }

    private var flushing = false
    fun flush() {
        if (flushing) return
        if (_state.value.queue.isEmpty()) { _sync.value = SyncState.OK; return }
        flushing = true
        _sync.value = SyncState.WAIT
        viewModelScope.launch {
            try {
                while (_state.value.queue.isNotEmpty()) {
                    val p = _state.value.queue.first()
                    Net.sheet(api, JSONObject().put("action", p.action).put("entry", p.entry.toJson()))
                    _state.update { it.copy(queue = it.queue.drop(1)) }
                    persist()
                }
                _sync.value = SyncState.OK
                _syncErr.value = ""
            } catch (e: SheetException) {
                failed(e)
                _sync.value = SyncState.OFF
                toast("⚠️ الشيت: ${e.message}")
            } catch (e: Exception) {
                failed(e)
                _sync.value = SyncState.WAIT // offline: retry later
            } finally {
                flushing = false
            }
        }
    }

    fun pull(silent: Boolean) {
        viewModelScope.launch {
            try {
                val j = Net.sheet(api, JSONObject().put("action", "list"))
                val arr = j.optJSONArray("entries") ?: JSONArray()
                val remote = (0 until arr.length()).mapNotNull { arr.optJSONObject(it) }.map {
                    Entry(it.optString("id"), it.optString("date"), it.optDouble("amount", 0.0).let { a -> if (a.isNaN()) 0.0 else a }, it.optString("note", ""))
                }.filter { it.id.isNotEmpty() }
                val cur = _state.value
                val pending = cur.queue.map { it.entry.id }.toSet()
                val local = cur.entries.filter { it.id in pending }
                var next = cur
                if (remote.isEmpty() && cur.entries.isNotEmpty() && cur.queue.isEmpty()) {
                    // Sheet is empty but we have data: upload everything.
                    next = cur.copy(queue = cur.entries.map { Pending("save", it) })
                } else {
                    next = next.copy(entries = remote.filter { it.id !in pending } + local)
                }
                val rs = j.optJSONObject("settings")
                if (rs != null && rs.length() > 0) next = next.copy(set = next.set.merge(rs, keepLocal = true)) else pushSettings()
                _state.value = next
                persist()
                if (next.queue.isNotEmpty()) flush() else _sync.value = SyncState.OK
                _syncErr.value = ""
                if (!silent) toast("✅ اتسحبت البيانات من الشيت")
            } catch (e: Exception) {
                failed(e)
                _sync.value = if (e is SheetException) SyncState.OFF else SyncState.WAIT
                if (!silent) toast("⚠️ ${_syncErr.value}")
            }
        }
    }

    fun setApi(url: String) {
        _state.update { it.copy(set = it.set.copy(api = url)) }
        persist()
        pull(false)
    }

    // ---------------- backup / migration ----------------

    fun backupCode(): String {
        val s = _state.value
        val o = JSONObject().put("set", s.set.toJson()).put("entries", JSONArray().apply { s.entries.forEach { put(it.toJson()) } })
        return Base64.encodeToString(o.toString().toByteArray(Charsets.UTF_8), Base64.NO_WRAP)
    }

    fun restoreBackup(code: String): Boolean = try {
        val o = JSONObject(String(Base64.decode(code.trim(), Base64.DEFAULT), Charsets.UTF_8))
        val imported = AppState.from(o)
        if (o.optJSONArray("entries") == null) throw IllegalArgumentException()
        _state.value = AppState(imported.set.copy(remOn = _state.value.set.remOn), imported.entries, imported.entries.map { Pending("save", it) })
        persist()
        flush()
        true
    } catch (e: Exception) {
        false
    }

    /** Imports data that the old WebView app kept in localStorage. */
    fun importLegacy(json: String) {
        try {
            val old = AppState.from(JSONObject(json))
            val cur = _state.value
            if (cur.entries.isEmpty() && (old.entries.isNotEmpty() || old.queue.isNotEmpty())) {
                _state.value = old
                persist()
            } else if (cur.entries.isEmpty()) {
                _state.value = cur.copy(set = old.set)
                persist()
            }
        } catch (_: Exception) { }
    }

    fun checkUpdate(manual: Boolean) {
        viewModelScope.launch {
            val r = Net.latestRelease()
            if (r != null && r.run > BuildConfig.RUN_NO && r.apkUrl.isNotEmpty()) _update.value = r
            else if (manual) toast(if (r == null) "⚠️ مقدرتش أوصل لـ GitHub" else "✅ عندك آخر إصدار")
        }
    }
}
