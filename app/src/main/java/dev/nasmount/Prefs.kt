package dev.nasmount

import android.content.Context
import org.json.JSONArray
import org.json.JSONObject
import java.util.UUID

/** Uma montagem (um bloco). O nome do bloco e a pasta de destino no armazenamento interno. */
data class MountCfg(
    val id: String = UUID.randomUUID().toString().replace("-", "").take(8),
    var host: String = "",
    var user: String = "",
    var obscuredPass: String = "",
    var remotePath: String = "",
    var dest: String = "",
    var writable: Boolean = true,
    var autoMount: Boolean = false,
    /** cache local completo (le em pedacos para o armazenamento do aparelho; libera conexoes) */
    var cacheFull: Boolean = false,
    var cacheSizeGb: Int = 10,
    /** maximo de conexoes simultaneas com o servidor (0 = sem limite). Windows cliente aceita ate 20. */
    var maxConnections: Int = 0,
) {
    fun isComplete() = host.isNotEmpty() && user.isNotEmpty() && obscuredPass.isNotEmpty() &&
        remotePath.isNotEmpty() && dest.isNotEmpty()

    fun toJson() = JSONObject()
        .put("id", id).put("host", host).put("user", user).put("pass", obscuredPass)
        .put("remote", remotePath).put("dest", dest).put("writable", writable).put("auto", autoMount)
        .put("cache_full", cacheFull).put("cache_gb", cacheSizeGb).put("max_conn", maxConnections)

    companion object {
        fun fromJson(o: JSONObject) = MountCfg(
            id = o.getString("id"),
            host = o.optString("host"),
            user = o.optString("user"),
            obscuredPass = o.optString("pass"),
            remotePath = o.optString("remote"),
            dest = o.optString("dest"),
            writable = o.optBoolean("writable", true),
            autoMount = o.optBoolean("auto", false),
            cacheFull = o.optBoolean("cache_full", false),
            cacheSizeGb = o.optInt("cache_gb", 10),
            maxConnections = o.optInt("max_conn", 0),
        )
    }
}

data class SavedServer(val host: String, val user: String, val obscuredPass: String) {
    override fun toString() = "$user @ $host"
}

/** Lista de blocos salva no armazenamento privado do app (senhas so obscurecidas, formato rclone). */
class Store(ctx: Context) {
    private val sp = ctx.getSharedPreferences("nasmount", Context.MODE_PRIVATE)

    init {
        migrateLegacy()
    }

    fun all(): List<MountCfg> {
        val arr = JSONArray(sp.getString("mounts", "[]"))
        return (0 until arr.length()).map { MountCfg.fromJson(arr.getJSONObject(it)) }
    }

    fun get(id: String): MountCfg? = all().firstOrNull { it.id == id }

    fun save(m: MountCfg) {
        val list = all().toMutableList()
        val i = list.indexOfFirst { it.id == m.id }
        if (i >= 0) list[i] = m else list.add(m)
        write(list)
    }

    fun delete(id: String) = write(all().filter { it.id != id })

    /** servidores ja usados (host+usuario), para reaproveitar ao criar um bloco */
    fun servers(): List<SavedServer> =
        all().filter { it.host.isNotEmpty() && it.user.isNotEmpty() && it.obscuredPass.isNotEmpty() }
            .map { SavedServer(it.host, it.user, it.obscuredPass) }
            .distinctBy { it.host + "\u0000" + it.user }

    /** destino ja usado (igual ou aninhado) por outro bloco */
    fun destConflict(id: String, dest: String): MountCfg? {
        val d = dest.trim('/').lowercase()
        return all().firstOrNull {
            val o = it.dest.trim('/').lowercase()
            it.id != id && o.isNotEmpty() && (o == d || d.startsWith("$o/") || o.startsWith("$d/"))
        }
    }

    private fun write(list: List<MountCfg>) {
        val arr = JSONArray()
        list.forEach { arr.put(it.toJson()) }
        sp.edit().putString("mounts", arr.toString()).apply()
    }

    /** versao 1.0 tinha uma unica configuracao em chaves soltas */
    private fun migrateLegacy() {
        if (sp.contains("mounts") || !sp.contains("host")) return
        val m = MountCfg(
            host = sp.getString("host", "") ?: "",
            user = sp.getString("user", "") ?: "",
            obscuredPass = sp.getString("pass_obscured", "") ?: "",
            remotePath = sp.getString("remote_path", "") ?: "",
            dest = sp.getString("dest", "ROMs_NAS") ?: "ROMs_NAS",
            writable = sp.getBoolean("writable", true),
            autoMount = sp.getBoolean("auto_mount", false),
        )
        write(listOf(m))
        sp.edit().remove("host").remove("user").remove("pass_obscured").remove("remote_path")
            .remove("dest").remove("writable").remove("auto_mount").apply()
    }
}
