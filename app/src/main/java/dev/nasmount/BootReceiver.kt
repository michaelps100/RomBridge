package dev.nasmount

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent

/** Monta apos o boot os blocos com "montar ao ligar". Cada script espera ate 120s pela rede. */
class BootReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        if (intent.action != Intent.ACTION_BOOT_COMPLETED) return
        // No Android 15 o BOOT_COMPLETED tambem chega quando o app sai do estado "parado" (forcar parada,
        // reinstalacao) sem o aparelho ter reiniciado. Nunca remonta o que ja esta montado.
        val mm = MountManager(context)
        val mounted = mm.mountedIds()
        val list = Store(context).all().filter { it.autoMount && it.isComplete() && it.id !in mounted }
        if (list.isEmpty()) return
        val pending = goAsync()
        Thread {
            try {
                list.forEach { mm.mount(it, waitNetworkSec = 120) }
            } finally {
                pending.finish()
            }
        }.start()
    }
}
