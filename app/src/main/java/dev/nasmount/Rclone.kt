package dev.nasmount

import android.content.Context
import java.io.File
import java.util.concurrent.TimeUnit

/** Executa o rclone embutido (librclone.so) sem root, para obscurecer senha e listar pastas. */
class Rclone(private val ctx: Context) {
    val bin = File(ctx.applicationInfo.nativeLibraryDir, "librclone.so")
    val fuse = File(ctx.applicationInfo.nativeLibraryDir, "libfusermount3.so")
    private val emptyConf = File(ctx.filesDir, "empty.conf")

    class Result(val code: Int, val out: String, val err: String)

    private fun exec(args: List<String>, env: Map<String, String> = emptyMap(), stdin: String? = null, timeoutSec: Long = 40): Result {
        if (!emptyConf.exists()) emptyConf.writeText("")
        val errFile = File(ctx.cacheDir, "rclone_err.txt")
        val pb = ProcessBuilder(listOf(bin.absolutePath) + args + listOf("--config", emptyConf.absolutePath))
            .redirectError(errFile)
        pb.environment().apply {
            put("HOME", ctx.filesDir.absolutePath)
            put("TMPDIR", ctx.cacheDir.absolutePath)
            putAll(env)
        }
        val p = pb.start()
        if (stdin != null) p.outputStream.use { it.write(stdin.toByteArray()) } else p.outputStream.close()
        val out = p.inputStream.bufferedReader().readText()
        if (!p.waitFor(timeoutSec, TimeUnit.SECONDS)) {
            p.destroyForcibly()
            return Result(-1, out, "tempo esgotado")
        }
        val err = errFile.takeIf { it.exists() }?.readText().orEmpty()
            .lines().filter { it.isNotBlank() && !it.contains("Config file") }.joinToString("\n")
        return Result(p.exitValue(), out, err)
    }

    fun obscure(plain: String): String {
        val r = exec(listOf("obscure", "-"), stdin = plain)
        if (r.code != 0 || r.out.isBlank()) throw IllegalStateException(ctx.getString(R.string.e_obscure, r.err))
        return r.out.trim()
    }

    /** Lista subpastas. path vazio = lista as shares do servidor. */
    fun listDirs(host: String, user: String, obscuredPass: String, path: String): List<String> {
        val env = mapOf(
            "RCLONE_SMB_HOST" to host,
            "RCLONE_SMB_USER" to user,
            "RCLONE_SMB_PASS" to obscuredPass,
        )
        val r = exec(listOf("lsf", "--dirs-only", "--contimeout", "8s", "--timeout", "20s", ":smb:$path"), env)
        if (r.code != 0) throw IllegalStateException(friendlyError(r.err))
        return r.out.lines().map { it.trim().trimEnd('/') }.filter { it.isNotEmpty() }.sortedBy { it.lowercase() }
    }

    /** rclone.conf so deste bloco, com o remote "m_<id>" */
    fun writeConf(m: MountCfg): File {
        val f = File(ctx.filesDir, "m_${m.id}.conf")
        // idle_timeout curto devolve conexoes ociosas ao servidor (Windows cliente aceita no maximo 20).
        // Fica no arquivo, e nao na linha de comando, para o rclone nao renomear o remote para "m_<id>{hash}".
        f.writeText(
            "[m_${m.id}]\ntype = smb\nhost = ${m.host}\nuser = ${m.user}\npass = ${m.obscuredPass}\nidle_timeout = 10s\n"
        )
        return f
    }

    private fun friendlyError(err: String): String = when {
        err.contains("logon is invalid", true) || err.contains("LOGON_FAILURE", true) -> ctx.getString(R.string.e_login)
        err.contains("connection refused", true) -> ctx.getString(R.string.e_refused)
        err.contains("timeout", true) || err.contains("i/o timeout", true) -> ctx.getString(R.string.e_timeout)
        err.contains("no route", true) || err.contains("unreachable", true) -> ctx.getString(R.string.e_unreachable)
        err.contains("not found", true) || err.contains("BAD_NETWORK_NAME", true) -> ctx.getString(R.string.e_notfound)
        else -> err.lines().lastOrNull { it.isNotBlank() } ?: ctx.getString(R.string.e_unknown)
    }
}
