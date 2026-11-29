package com.travelgo.app.ui.common

import android.content.Context
import android.net.ConnectivityManager
import android.net.Network
import android.net.NetworkCapabilities
import android.net.NetworkRequest
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.State
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.ui.platform.LocalContext

/** Máy đang có mạng dùng được (Wi-Fi hoặc 4G đã kết nối Internet) hay không. */
fun Context.isOnline(): Boolean {
    val cm = getSystemService(ConnectivityManager::class.java) ?: return true
    val caps = cm.getNetworkCapabilities(cm.activeNetwork) ?: return false
    return caps.hasCapability(NetworkCapabilities.NET_CAPABILITY_INTERNET)
}

/**
 * Trạng thái có mạng, tự đổi khi người dùng bật / tắt Wi-Fi, 4G.
 * Dùng để báo "Không có kết nối mạng" thay cho câu lỗi chung, và tự tải lại khi có mạng trở lại.
 */
@Composable
fun rememberOnlineState(): State<Boolean> {
    val context = LocalContext.current.applicationContext
    val online = remember { mutableStateOf(context.isOnline()) }
    DisposableEffect(context) {
        val cm = context.getSystemService(ConnectivityManager::class.java)
        val callback = object : ConnectivityManager.NetworkCallback() {
            override fun onAvailable(network: Network) {
                online.value = true
            }

            override fun onLost(network: Network) {
                online.value = context.isOnline()
            }
        }
        val request = NetworkRequest.Builder().addCapability(NetworkCapabilities.NET_CAPABILITY_INTERNET).build()
        val registered = runCatching { cm?.registerNetworkCallback(request, callback) }.isSuccess && cm != null
        onDispose { if (registered) runCatching { cm?.unregisterNetworkCallback(callback) } }
    }
    return online
}

/** Câu báo lỗi tải dữ liệu theo tình trạng mạng (tiêu đề, nội dung). */
fun loadErrorText(online: Boolean): Pair<String, String> =
    if (online) {
        "Máy chủ đang bận" to "Nguồn dữ liệu (OpenStreetMap, Wikipedia) chưa trả lời. Đợi một chút rồi bấm Thử lại."
    } else {
        "Không có kết nối mạng" to "Bật Wi-Fi hoặc dữ liệu di động. Có mạng lại, app sẽ tự tải lại."
    }
