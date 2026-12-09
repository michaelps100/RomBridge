package dev.nasmount

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent

/** Monta apos o boot os blocos com "montar ao ligar". Cada script espera ate 120s pela rede. */
class BootReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        if (intent.action != Intent.ACTION_BOOT_COMPLETED) return
        val list = Store(context).all().filter { it.autoMount && it.isComplete() }
        if (list.isEmpty()) return
        val pending = goAsync()
        Thread {
            try {
                val mm = MountManager(context)
                list.forEach { mm.mount(it, waitNetworkSec = 120) }
            } finally {
                pending.finish()
            }
        }.start()
    }
}
