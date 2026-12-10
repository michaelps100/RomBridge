package dev.nasmount

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.provider.Settings

/** Monta apos o boot os blocos com "montar ao ligar". Cada script espera ate 120s pela rede. */
class BootReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        if (intent.action != Intent.ACTION_BOOT_COMPLETED) return

        // No Android 15 o BOOT_COMPLETED tambem chega quando o app sai do estado "parado" (forcar parada,
        // reinstalacao) sem o aparelho ter reiniciado. So age uma vez por boot real, pelo contador do sistema.
        val bootCount = Settings.Global.getInt(context.contentResolver, Settings.Global.BOOT_COUNT, -1)
        val sp = context.getSharedPreferences("nasmount", Context.MODE_PRIVATE)
        if (bootCount >= 0 && sp.getInt("last_boot_count", -1) == bootCount) return
        sp.edit().putInt("last_boot_count", bootCount).commit()

        // nunca remonta o que ja esta montado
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
