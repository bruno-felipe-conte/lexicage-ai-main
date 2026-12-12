package com.example.core.tts

import android.content.Context
import android.net.ConnectivityManager
import android.net.NetworkCapabilities

fun interface NetworkConnectivityChecker {
    fun hasValidatedInternet(): Boolean
}

class AndroidNetworkValidator(private val context: Context) : NetworkConnectivityChecker {
    override fun hasValidatedInternet(): Boolean {
        return hasValidatedInternet(context)
    }

    companion object {
        fun hasValidatedInternet(context: Context): Boolean {
            return runCatching {
                val cm = context.applicationContext
                    .getSystemService(Context.CONNECTIVITY_SERVICE) as? ConnectivityManager
                    ?: return false
                val caps = cm.getNetworkCapabilities(cm.activeNetwork ?: return false) ?: return false
                caps.hasCapability(NetworkCapabilities.NET_CAPABILITY_INTERNET) &&
                    caps.hasCapability(NetworkCapabilities.NET_CAPABILITY_VALIDATED)
            }.getOrDefault(false)
        }
    }
}
