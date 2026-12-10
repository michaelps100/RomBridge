package dev.nasmount

import android.content.Context
import java.io.File

/**
 * Gera scripts por bloco no diretorio privado do app e pede ao PServer (root do firmware)
 * para executa-los: "sh <script> > <log> 2>&1 &" (comando curto, limite de 255 bytes).
 * Cada bloco tem seu proprio rclone (remote "m_<id>"), ponto /mnt/nasmount/<id> e bind no destino.
 */
class MountManager(private val ctx: Context) {
    private val rclone = Rclone(ctx)
    private val files: File = ctx.filesDir

    companion object {
        private val DEST_RE = Regex("^[A-Za-z0-9 _.\\-]+(/[A-Za-z0-9 _.\\-]+)*$")
        private val HOST_RE = Regex("^[A-Za-z0-9.\\-]+$")

        fun validDest(d: String) = DEST_RE.matches(d) && d.split("/").none { it == "." || it == ".." || it.isBlank() }
        fun validHost(h: String) = HOST_RE.matches(h)

        /** pastas padrao do Android na raiz do armazenamento: montar por cima esconderia dados do sistema/apps */
        private val SYSTEM_DIRS = setOf(
            "android", "dcim", "download", "downloads", "documents", "pictures", "movies", "music",
            "alarms", "notifications", "ringtones", "podcasts", "audiobooks", "recordings", "screenshots",
        )

        fun isSystemFolder(d: String) = d.trim('/').substringBefore('/').lowercase() in SYSTEM_DIRS

        /** aspas simples seguras para shell */
        fun q(s: String) = "'" + s.replace("'", "'\\''") + "'"

        private const val W = "/data/local/nasmount"
        private const val S = "$" // cifrao literal do shell dentro dos templates Kotlin
    }

    fun log(id: String) = File(files, "log_$id.txt")
    private fun mountScript(id: String) = File(files, "mount_$id.sh")
    private fun umountScript(id: String) = File(files, "umount_$id.sh")

    /**
     * Desmonta o que tiver origem com o prefixo dado e encerra o rclone correspondente.
     * srcPrefix e o nome do remote sem ":" (o rclone pode mostrar "m_<id>:" ou "m_<id>{hash}:").
     */
    private fun unmountBlock(srcPrefix: String, killPattern: String) = """
        for M in ${S}(grep ' fuse.rclone ' /proc/mounts | awk -v a=${q("$srcPrefix:")} -v b=${q("$srcPrefix{")} 'index(${S}1,a)==1 || index(${S}1,b)==1 {print ${S}2}' | sort -r); do
          P=${S}(printf '%b' "${S}M")
          case "${S}P" in /mnt/nasmount*|/data/media/*) umount -l "${S}P" && echo "desmontado: ${S}P" ;; esac
          # a pasta no armazenamento so existe enquanto montado; rmdir nunca apaga pasta com arquivos
          case "${S}P" in /data/media/*) rmdir "${S}P" 2>/dev/null && echo "pasta removida: ${S}P" ;; esac
        done
        pkill -f ${q(killPattern)}
        n=0
        while pgrep -f ${q(killPattern)} >/dev/null && [ ${S}n -lt 30 ]; do sleep 1; n=${S}((n+1)); done
    """.trimIndent()

    private fun blockUnmount(id: String) = unmountBlock("m_$id", "librclone.so mount m_$id:")

    // montagem da versao 1.0 (origem "nas:" direto em /mnt/nasmount)
    private val legacyUnmount = unmountBlock("nas", "$W/rclone mount nas:")

    private fun writeScripts(m: MountCfg, waitNetworkSec: Int) {
        val id = m.id
        val dest = "/data/media/0/" + m.dest.trim('/')
        val mnt = "/mnt/nasmount/$id"
        val conf = rclone.writeConf(m)
        val perms = if (m.writable)
            "--uid 1023 --gid 1023 --dir-perms 0777 --file-perms 0666 --umask 000 --vfs-write-back 5s"
        else
            "--uid 0 --gid 1015 --dir-perms 0775 --file-perms 0644 --umask 002 --read-only"
        val cache = when {
            // cache completo: leituras vao para o disco local em pedacos; a conexao SMB so fica
            // aberta enquanto baixa, nao enquanto o arquivo esta aberto pelo app
            m.cacheFull -> "--vfs-cache-mode full --vfs-cache-max-size ${m.cacheSizeGb.coerceIn(1, 200)}G " +
                "--vfs-cache-min-free-space 2G --vfs-cache-max-age 720h " +
                "--vfs-read-ahead 32M --buffer-size 8M --vfs-read-chunk-size 16M"
            m.writable -> "--vfs-cache-mode writes --vfs-cache-max-size 2G"
            else -> "--vfs-cache-mode off"
        }
        val limit = if (m.maxConnections > 0) " --max-connections ${m.maxConnections}" else ""
        val modeFlags = "$perms $cache$limit"

        mountScript(id).writeText(
            """
            |#!/system/bin/sh
            |echo "== montar ${S}(date)"
            |if [ "${S}(readlink /proc/self/ns/mnt)" != "${S}(readlink /proc/1/ns/mnt)" ]; then
            |  echo "ERRO: fora do namespace global"; echo "== FALHOU"; exit 1
            |fi
            |HOST=${q(m.host)}
            |DEST=${q(dest)}
            |MNT=${q(mnt)}
            |case "${S}DEST" in /data/media/0/?*) ;; *) echo "ERRO: destino invalido"; echo "== FALHOU"; exit 1 ;; esac
            |i=0
            |while [ ${S}i -lt $waitNetworkSec ]; do
            |  toybox nc -z -w 2 "${S}HOST" 445 2>/dev/null && break
            |  i=${S}((i+3)); sleep 1
            |done
            |if grep -q '^nas:' /proc/mounts; then
            |$legacyUnmount
            |fi
            |${blockUnmount(id)}
            |mkdir -p $W/cache/$id
            |ln -sf ${q(rclone.fuse.absolutePath)} $W/fusermount3
            |cp -f ${q(conf.absolutePath)} $W/m_$id.conf
            |chmod 600 $W/m_$id.conf
            |export PATH=$W:/system/bin HOME=$W TMPDIR=$W
            |if grep -q " ${S}DEST " /proc/mounts; then
            |  echo "ERRO: ${S}DEST ja esta montado por outro bloco"; echo "== FALHOU"; exit 1
            |fi
            |if [ -e "${S}DEST" ] && [ ! -d "${S}DEST" ]; then
            |  echo "ERRO: ${S}DEST existe e nao e uma pasta; nada foi montado"; echo "== FALHOU"; exit 1
            |fi
            |if [ -d "${S}DEST" ] && [ -n "${S}(ls -A "${S}DEST" 2>/dev/null)" ]; then
            |  echo "ERRO: ${S}DEST ja existe e tem arquivos; nada foi montado para nao esconde-los"; echo "== FALHOU"; exit 1
            |fi
            |mkdir -p "${S}MNT"
            |mkdir -p "${S}DEST"
            |chown 1023:1023 "${S}DEST"
            |[ -f $W/m_$id.log ] && mv -f $W/m_$id.log $W/m_$id.log.1
            |${q(rclone.bin.absolutePath)} mount ${q("m_$id:" + m.remotePath)} "${S}MNT" \
            |  --config $W/m_$id.conf --cache-dir $W/cache/$id \
            |  --allow-other $modeFlags \
            |  --dir-cache-time 30m --attr-timeout 30s --contimeout 10s --timeout 20s \
            |  --log-file $W/m_$id.log --log-level NOTICE --daemon --daemon-wait 30s
            |if ! grep -q " ${S}MNT " /proc/mounts; then
            |  echo "ERRO: rclone nao montou"; tail -n 15 $W/m_$id.log
            |  rmdir "${S}DEST" "${S}MNT" 2>/dev/null; echo "== FALHOU"; exit 1
            |fi
            |if ! mount --bind "${S}MNT" "${S}DEST"; then
            |  echo "ERRO: nao foi possivel ligar ${S}MNT em ${S}DEST"
            |  umount -l "${S}MNT"; pkill -f "librclone.so mount m_$id:"; rmdir "${S}DEST" "${S}MNT" 2>/dev/null
            |  echo "== FALHOU"; exit 1
            |fi
            |echo "montado: ${S}DEST"
            |echo "== OK"
            |""".trimMargin()
        )
        umountScript(id).writeText(
            """
            |#!/system/bin/sh
            |echo "== desmontar ${S}(date)"
            |${blockUnmount(id)}
            |rmdir /mnt/nasmount/$id 2>/dev/null
            |rmdir ${q(dest)} 2>/dev/null
            |grep -qE '^m_$id[:{]' /proc/mounts && echo "== AINDA MONTADO" || echo "== DESMONTADO"
            |""".trimMargin()
        )
        // o log e criado pelo app (rotulo SELinux do app); o root so sobrescreve o conteudo
        log(id).writeText("")
        log(id).setReadable(true, false)
        log(id).setWritable(true, false)
    }

    fun mount(m: MountCfg, waitNetworkSec: Int = 0): Boolean {
        writeScripts(m, waitNetworkSec)
        return PServer.run("sh ${mountScript(m.id).absolutePath} > ${log(m.id).absolutePath} 2>&1 &")
    }

    fun unmount(m: MountCfg): Boolean {
        writeScripts(m, 0)
        return PServer.run("sh ${umountScript(m.id).absolutePath} > ${log(m.id).absolutePath} 2>&1 &")
    }

    fun readLog(id: String): String = try { log(id).readText() } catch (_: Exception) { "" }

    /**
     * Copia (como root) o final do log do rclone deste bloco para um arquivo do app e devolve o texto.
     * Tambem deixa uma copia em /data/local/tmp/nasmount_<id>.log para diagnostico via ADB.
     */
    fun fetchRcloneLog(id: String, lines: Int = 200): String {
        val f = File(files, "rlog_$id.txt")
        f.writeText("")
        f.setReadable(true, false)
        f.setWritable(true, false)
        val src = "$W/m_$id.log"
        val old = "$W/m_$id.log.1"
        // log atual + log da montagem anterior (guardado ao remontar). Vai em script: o PServer corta em 255 bytes.
        val script = File(files, "rlog_$id.sh")
        script.writeText(
            """
            |#!/system/bin/sh
            |echo ${q(ctx.getString(R.string.log_current))}
            |tail -n $lines $src
            |echo
            |echo ${q(ctx.getString(R.string.log_previous))}
            |tail -n ${lines / 2} $old
            |cat $old $src > /data/local/tmp/nasmount_$id.log 2>/dev/null
            |chmod 644 /data/local/tmp/nasmount_$id.log
            |""".trimMargin()
        )
        if (!PServer.run("sh ${script.absolutePath} > ${f.absolutePath} 2>&1")) return ctx.getString(R.string.pserver_refused)
        val end = System.currentTimeMillis() + 5000
        while (System.currentTimeMillis() < end) {
            Thread.sleep(300)
            val t = try { f.readText() } catch (_: Exception) { "" }
            if (t.isNotEmpty()) return t
        }
        return ctx.getString(R.string.log_rclone_empty)
    }

    /**
     * Desmonta e apaga montagens/caches deste app que nao pertencem a nenhum bloco existente
     * (ex.: app desinstalado sem excluir os blocos, ou bloco apagado com a montagem ativa).
     * So toca em origens "m_<id>" do rclone, em /mnt/nasmount, /data/media e /data/local/nasmount.
     */
    fun cleanupOrphans(knownIds: Set<String>): Boolean {
        val keep = " " + knownIds.joinToString(" ") + " "
        val script = File(files, "cleanup.sh")
        val out = File(files, "cleanup.txt")
        script.writeText(
            """
            |#!/system/bin/sh
            |echo "== limpeza ${S}(date)"
            |KEEP=${q(keep)}
            |# awk separa "id caminho" (no mksh, "|" dentro de ${S}{...} vira alternancia, entao nada de separador "|")
            |grep ' fuse.rclone ' /proc/mounts | awk '${S}1 ~ /^m_/ {s=${S}1; sub(/^m_/,"",s); sub(/[:{].*/,"",s); print s" "${S}2}' | sort -r -k2 | while read ID MP; do
            |  P=${S}(printf '%b' "${S}MP")
            |  case "${S}KEEP" in *" ${S}ID "*) continue ;; esac
            |  case "${S}P" in /mnt/nasmount*|/data/media/*) umount -l "${S}P" && echo "desmontado: ${S}P" ;; esac
            |  case "${S}P" in /data/media/*) rmdir "${S}P" 2>/dev/null && echo "pasta removida: ${S}P" ;; esac
            |  pkill -f "librclone.so mount m_${S}ID:"
            |done
            |for D in $W/cache/*; do
            |  [ -d "${S}D" ] || continue
            |  ID=${S}{D##*/}
            |  case "${S}KEEP" in *" ${S}ID "*) ;; *) rm -rf "${S}D" $W/m_${S}ID.conf $W/m_${S}ID.log $W/m_${S}ID.log.1; echo "cache apagado: ${S}ID" ;; esac
            |done
            |for D in /mnt/nasmount/*; do
            |  [ -d "${S}D" ] || continue
            |  ID=${S}{D##*/}
            |  case "${S}KEEP" in *" ${S}ID "*) ;; *) rmdir "${S}D" 2>/dev/null ;; esac
            |done
            |echo "== fim"
            |""".trimMargin()
        )
        out.writeText("")
        out.setReadable(true, false)
        out.setWritable(true, false)
        return PServer.run("sh ${script.absolutePath} > ${out.absolutePath} 2>&1 &")
    }

    enum class DestState { MISSING, EMPTY, HAS_FILES, NOT_DIR, MOUNTED, UNKNOWN }

    /**
     * Confere (como root) como esta a pasta de destino no armazenamento interno.
     * Sem root o Android nao deixa o app ver as pastas de outros apps.
     */
    fun checkDest(dest: String): DestState {
        val d = "/data/media/0/" + dest.trim('/')
        val script = File(files, "check.sh")
        val out = File(files, "check.txt")
        script.writeText(
            """
            |#!/system/bin/sh
            |D=${q(d)}
            |if [ ! -e "${S}D" ]; then echo MISSING
            |elif grep -q " ${S}D " /proc/mounts; then echo MOUNTED
            |elif [ ! -d "${S}D" ]; then echo NOT_DIR
            |elif [ -z "${S}(ls -A "${S}D" 2>/dev/null)" ]; then echo EMPTY
            |else echo HAS_FILES
            |fi
            |""".trimMargin()
        )
        out.writeText("")
        out.setReadable(true, false)
        out.setWritable(true, false)
        if (!PServer.run("sh ${script.absolutePath} > ${out.absolutePath} 2>&1")) return DestState.UNKNOWN
        val end = System.currentTimeMillis() + 5000
        while (System.currentTimeMillis() < end) {
            Thread.sleep(200)
            val t = try { out.readText().trim() } catch (_: Exception) { "" }
            if (t.isNotEmpty()) return runCatching { DestState.valueOf(t.lines().first().trim()) }.getOrDefault(DestState.UNKNOWN)
        }
        return DestState.UNKNOWN
    }

    /** apaga os arquivos do bloco (apos desmontar) */
    fun deleteFiles(id: String, dest: String) {
        // apaga tambem o cache local do bloco (root), ja desmontado, e a pasta de destino se ficou vazia
        val d = "/data/media/0/" + dest.trim('/')
        // em script: o PServer corta comandos com mais de 255 bytes (nomes de pasta longos)
        val script = File(files, "delete_$id.sh")
        script.writeText(
            "#!/system/bin/sh\n" +
                "rm -rf $W/cache/$id $W/m_$id.conf $W/m_$id.log $W/m_$id.log.1\n" +
                "rmdir ${q(d)} 2>/dev/null\n"
        )
        PServer.run("sh ${script.absolutePath}")
        listOf(mountScript(id), umountScript(id), log(id), File(files, "m_$id.conf"), File(files, "rlog_$id.txt"), File(files, "rlog_$id.sh"))
            .forEach { it.delete() }
    }

    /** ids de blocos montados, vistos pelo app em /proc/self/mounts */
    fun mountedIds(): Set<String> = try {
        File("/proc/self/mounts").readLines()
            .filter { it.startsWith("m_") && it.contains(" fuse.rclone ") }
            // "m_<id>:pasta" ou "m_<id>{hash}:pasta"
            .map { it.substringBefore(":").substringBefore("{").removePrefix("m_") }
            .toSet()
    } catch (_: Exception) {
        emptySet()
    }

    fun isMounted(id: String) = id in mountedIds()

    /** espera o script do bloco terminar (marcadores "== ...") e devolve o log */
    fun waitResult(id: String, timeoutMs: Long = 60_000, onProgress: ((String) -> Unit)? = null): String {
        val end = System.currentTimeMillis() + timeoutMs
        var log = ""
        while (System.currentTimeMillis() < end) {
            Thread.sleep(1000)
            log = readLog(id)
            onProgress?.invoke(log)
            if (log.contains("== OK") || log.contains("== FALHOU") ||
                log.contains("== DESMONTADO") || log.contains("== AINDA MONTADO")) break
        }
        return log
    }

    /** horario da ultima montagem bem-sucedida (data do log), se estiver montado */
    fun mountedSince(id: String): Long? {
        val f = log(id)
        return if (isMounted(id) && f.exists() && readLog(id).contains("== OK")) f.lastModified() else null
    }
}
