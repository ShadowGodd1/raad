package com.adnan.akos

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.net.Uri
import android.os.Build
import android.os.Bundle
import androidx.fragment.app.FragmentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.viewModels
import androidx.compose.runtime.Composable
import com.adnan.akos.core.AppViewModel
import com.adnan.akos.ui.AKOSRoot
import com.adnan.akos.ui.PendingNav
import com.adnan.akos.ui.SharedItem
import com.adnan.akos.ui.ShareBus

class MainActivity : FragmentActivity() {
    private val vm: AppViewModel by viewModels()
    private val screenOffReceiver = object : BroadcastReceiver() {
        override fun onReceive(context: Context?, intent: Intent?) {
            when (intent?.action) {
                Intent.ACTION_SCREEN_OFF -> vm.onScreenOff()
                Intent.ACTION_TIMEZONE_CHANGED -> vm.onTimezoneChanged()
            }
        }
    }
    private var receiverRegistered = false

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        if (savedInstanceState == null) handleIntent(intent)
        setContent { AKOSRoot(vm) }
        try {
            val filter = IntentFilter().apply { addAction(Intent.ACTION_SCREEN_OFF); addAction(Intent.ACTION_TIMEZONE_CHANGED) }
            if (Build.VERSION.SDK_INT >= 33) registerReceiver(screenOffReceiver, filter, Context.RECEIVER_NOT_EXPORTED) else registerReceiver(screenOffReceiver, filter)
            receiverRegistered = true
        } catch (_: Exception) {}
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        handleIntent(intent)
    }

    override fun onStart() { super.onStart(); vm.onAppForeground() }
    override fun onStop() { vm.onAppBackground(); super.onStop() }
    override fun onDestroy() {
        if (receiverRegistered) { try { unregisterReceiver(screenOffReceiver) } catch (_: Exception) {} }
        super.onDestroy()
    }

    /** All entry points (launcher, notification, shortcut, widget, tile, deep link, share) pass through the single lock gate. */
    private fun handleIntent(intent: Intent?) {
        if (intent == null) return
        when (intent.action) {
            "com.adnan.akos.OPEN_ROUTE" -> intent.getStringExtra("route")?.takeIf { it.isNotBlank() }?.let { PendingNav.add(it) }
            "com.adnan.akos.NEW_FRAGMENT" -> PendingNav.add("journal/fragment")
            "com.adnan.akos.NEW_TASK" -> PendingNav.add("tasks/detail")
            "com.adnan.akos.TODAY_JOURNAL" -> PendingNav.add("journal/edit?type=type_daily")
            Intent.ACTION_SEND -> {
                val text = intent.getCharSequenceExtra(Intent.EXTRA_TEXT)?.toString()
                if (!text.isNullOrBlank()) ShareBus.pending.add(SharedItem("text", text = text.take(1_200_000)))
                val stream = streamUri(intent)
                if (stream != null) ShareBus.pending.add(SharedItem("uri", uri = stream, mime = intent.type ?: runCatching { contentResolver.getType(stream) }.getOrNull() ?: ""))
                trimShare()
                if (ShareBus.pending.isNotEmpty()) PendingNav.add("intake")
            }
            Intent.ACTION_SEND_MULTIPLE -> {
                val text = intent.getCharSequenceExtra(Intent.EXTRA_TEXT)?.toString()
                if (!text.isNullOrBlank()) ShareBus.pending.add(SharedItem("text", text = text.take(1_200_000)))
                streamList(intent).forEach { uri -> ShareBus.pending.add(SharedItem("uri", uri = uri, mime = runCatching { contentResolver.getType(uri) }.getOrNull() ?: intent.type ?: "")) }
                trimShare()
                if (ShareBus.pending.isNotEmpty()) PendingNav.add("intake")
            }
            else -> {}
        }
    }

    private fun trimShare() { while (ShareBus.pending.size > 12) ShareBus.pending.removeAt(ShareBus.pending.size - 1) }

    @Suppress("DEPRECATION")
    private fun streamUri(intent: Intent): Uri? = try { intent.getParcelableExtra(Intent.EXTRA_STREAM) as? Uri } catch (_: Exception) { null }

    @Suppress("DEPRECATION")
    private fun streamList(intent: Intent): List<Uri> = try { intent.getParcelableArrayListExtra<Uri>(Intent.EXTRA_STREAM) ?: emptyList() } catch (_: Exception) { emptyList() }
}
