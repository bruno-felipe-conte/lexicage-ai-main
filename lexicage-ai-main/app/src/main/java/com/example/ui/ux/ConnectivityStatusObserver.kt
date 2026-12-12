package com.example.ui.ux

import android.content.Context
import android.net.ConnectivityManager
import android.net.Network
import android.net.NetworkCapabilities
import android.os.Build
import com.example.data.diagnostics.AppErrorReporter
import com.example.data.diagnostics.ErrorDomain
import com.example.data.diagnostics.ErrorSeverity
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

internal fun isRobolectricRuntime(): Boolean =
    Build.FINGERPRINT.equals("robolectric", ignoreCase = true)

/**
 * Observador reativo de conectividade de rede via `registerDefaultNetworkCallback` (RF-95 / E43 + RF-97 / E43.1).
 * Em runtime Robolectric assume `true` quando não há `activeNetwork` simulado; em dispositivo físico
 * reporta `false` quando não existe rede ativa ao abrir o app (ex.: Modo Avião).
 */
class ConnectivityStatusObserver(
    context: Context,
    private val assumeOnlineWhenNoActiveNetwork: Boolean = isRobolectricRuntime()
) {

    private val connectivityManager = AppErrorReporter.runCatchingReported(
        domain = ErrorDomain.STORAGE_SECURITY,
        code = "ERR-CONNECTIVITY-SERVICE",
        operation = "ConnectivityStatusObserver.init",
        userMessage = "Não foi possível obter o serviço de conectividade do sistema.",
        severity = ErrorSeverity.WARN
    ) {
        context.applicationContext.getSystemService(Context.CONNECTIVITY_SERVICE) as? ConnectivityManager
    }.getOrNull()

    private val _isOnline = MutableStateFlow(computeInitialOnline())
    val isOnline: StateFlow<Boolean> = _isOnline.asStateFlow()

    private var registeredCallback: ConnectivityManager.NetworkCallback? = null

    init {
        register()
    }

    internal fun computeInitialOnline(): Boolean {
        val cm = connectivityManager ?: return assumeOnlineWhenNoActiveNetwork
        return AppErrorReporter.runCatchingReported(
            domain = ErrorDomain.STORAGE_SECURITY,
            code = "ERR-CONNECTIVITY-INIT-STATE",
            operation = "ConnectivityStatusObserver.computeInitialOnline",
            severity = ErrorSeverity.WARN
        ) {
            val active = cm.activeNetwork ?: return@runCatchingReported assumeOnlineWhenNoActiveNetwork
            val caps = cm.getNetworkCapabilities(active) ?: return@runCatchingReported assumeOnlineWhenNoActiveNetwork
            caps.hasCapability(NetworkCapabilities.NET_CAPABILITY_INTERNET)
        }.getOrDefault(assumeOnlineWhenNoActiveNetwork)
    }

    private fun register() {
        val cm = connectivityManager ?: return
        val callback = object : ConnectivityManager.NetworkCallback() {
            override fun onAvailable(network: Network) {
                _isOnline.value = true
            }

            override fun onLost(network: Network) {
                val stillOnline = runCatching {
                    val active = cm.activeNetwork
                    val caps = active?.let { cm.getNetworkCapabilities(it) }
                    caps?.hasCapability(NetworkCapabilities.NET_CAPABILITY_INTERNET) == true
                }.getOrDefault(false)
                _isOnline.value = stillOnline
            }

            override fun onCapabilitiesChanged(
                network: Network,
                networkCapabilities: NetworkCapabilities
            ) {
                _isOnline.value =
                    networkCapabilities.hasCapability(NetworkCapabilities.NET_CAPABILITY_INTERNET)
            }
        }
        AppErrorReporter.runCatchingReported(
            domain = ErrorDomain.STORAGE_SECURITY,
            code = "ERR-CONNECTIVITY-CALLBACK",
            operation = "ConnectivityStatusObserver.register",
            severity = ErrorSeverity.WARN
        ) {
            cm.registerDefaultNetworkCallback(callback)
            registeredCallback = callback
        }
    }

    fun stop() {
        val cb = registeredCallback ?: return
        registeredCallback = null
        AppErrorReporter.runCatchingReported(
            domain = ErrorDomain.STORAGE_SECURITY,
            code = "ERR-CONNECTIVITY-CALLBACK",
            operation = "ConnectivityStatusObserver.stop",
            severity = ErrorSeverity.WARN
        ) {
            connectivityManager?.unregisterNetworkCallback(cb)
        }
    }
}
