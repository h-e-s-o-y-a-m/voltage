package io.github.hesoyam.battery.privileged

import android.content.ComponentName
import android.content.Context
import android.content.ServiceConnection
import android.content.pm.PackageManager
import android.os.IBinder
import dagger.hilt.android.qualifiers.ApplicationContext
import io.github.hesoyam.battery.BuildConfig
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.withContext
import rikka.shizuku.Shizuku
import javax.inject.Inject
import javax.inject.Singleton

/** One power-supply file value read with shell privileges. */
data class PrivilegedValue(val supply: String, val name: String, val raw: String)

/**
 * Optional Shizuku integration. Everything degrades gracefully: without Shizuku the rest of the
 * app is unaffected and the Lab explains how to enable it.
 */
@Singleton
class ShizukuManager @Inject constructor(@param:ApplicationContext private val context: Context) {

    enum class State { UNAVAILABLE, NO_PERMISSION, CONNECTING, READY }

    private val _state = MutableStateFlow(State.UNAVAILABLE)
    val state: StateFlow<State> = _state.asStateFlow()

    private val _values = MutableStateFlow<List<PrivilegedValue>>(emptyList())
    val values: StateFlow<List<PrivilegedValue>> = _values.asStateFlow()

    private var reader: IPrivilegedReader? = null

    private val args = Shizuku.UserServiceArgs(ComponentName(context.packageName, PrivilegedReaderService::class.java.name))
        .daemon(false)
        .processNameSuffix("privileged")
        .debuggable(BuildConfig.DEBUG)
        .version(BuildConfig.VERSION_CODE)

    private val connection = object : ServiceConnection {
        override fun onServiceConnected(name: ComponentName?, binder: IBinder?) {
            reader = binder?.takeIf { it.pingBinder() }?.let { IPrivilegedReader.Stub.asInterface(it) }
            _state.value = if (reader != null) State.READY else State.UNAVAILABLE
        }

        override fun onServiceDisconnected(name: ComponentName?) {
            reader = null
            refreshState()
        }
    }

    private val permissionListener = Shizuku.OnRequestPermissionResultListener { _, result ->
        if (result == PackageManager.PERMISSION_GRANTED) bind() else refreshState()
    }

    init {
        Shizuku.addRequestPermissionResultListener(permissionListener)
        Shizuku.addBinderReceivedListenerSticky { refreshState() }
        Shizuku.addBinderDeadListener {
            reader = null
            _state.value = State.UNAVAILABLE
        }
    }

    fun refreshState() {
        _state.value = when {
            !runCatching { Shizuku.pingBinder() }.getOrDefault(false) || Shizuku.isPreV11() -> State.UNAVAILABLE
            Shizuku.checkSelfPermission() != PackageManager.PERMISSION_GRANTED -> State.NO_PERMISSION
            reader != null -> State.READY
            else -> State.CONNECTING.also { bind() }
        }
    }

    fun requestPermission() {
        if (runCatching { Shizuku.pingBinder() }.getOrDefault(false)) Shizuku.requestPermission(REQUEST_CODE)
    }

    private fun bind() {
        runCatching {
            _state.value = State.CONNECTING
            Shizuku.bindUserService(args, connection)
        }.onFailure { _state.value = State.UNAVAILABLE }
    }

    suspend fun readPowerSupply(): List<PrivilegedValue> = withContext(Dispatchers.IO) {
        val r = reader ?: return@withContext emptyList()
        val text = runCatching { r.readPowerSupply() }.getOrNull() ?: return@withContext emptyList()
        text.lineSequence().mapNotNull { line ->
            val eq = line.indexOf('=')
            val slash = line.indexOf('/')
            if (eq <= 0 || slash <= 0 || slash > eq) null else PrivilegedValue(line.substring(0, slash), line.substring(slash + 1, eq), line.substring(eq + 1))
        }.toList().also { _values.value = it }
    }

    private companion object { const val REQUEST_CODE = 7301 }
}
