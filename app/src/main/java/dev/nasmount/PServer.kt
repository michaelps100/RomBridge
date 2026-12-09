package dev.nasmount

import android.os.IBinder
import android.os.Parcel

/**
 * Servico root "PServerBinder" do firmware Retroid/AYN.
 * Protocolo (de AurelioB/ClusterTune, MIT): transacao 0, sem interface token,
 * int32 com a quantidade de strings, o comando e "0" (sem captura de saida).
 * O firmware executa o comando com popen como root e corta em 255 bytes.
 */
object PServer {
    private fun binder(): IBinder? = try {
        Class.forName("android.os.ServiceManager")
            .getMethod("checkService", String::class.java)
            .invoke(null, "PServerBinder") as? IBinder
    } catch (t: Throwable) {
        null
    }

    fun available(): Boolean = binder()?.isBinderAlive == true

    fun run(command: String): Boolean {
        require(command.isNotBlank() && command.toByteArray(Charsets.UTF_8).size <= 255) {
            "comando vazio ou maior que 255 bytes"
        }
        val b = binder() ?: return false
        val data = Parcel.obtain()
        val reply = Parcel.obtain()
        return try {
            data.writeInt(2)
            data.writeString(command)
            data.writeString("0")
            b.transact(0, data, reply, 0)
        } catch (t: Throwable) {
            false
        } finally {
            data.recycle()
            reply.recycle()
        }
    }
}
