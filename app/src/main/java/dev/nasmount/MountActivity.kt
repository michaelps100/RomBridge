package dev.nasmount

import android.app.Activity
import android.app.AlertDialog
import android.content.Intent
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.view.KeyEvent
import android.widget.Button
import android.widget.FrameLayout
import android.widget.LinearLayout
import android.widget.ScrollView
import android.widget.TableLayout
import android.widget.TableRow
import android.widget.TextView
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.concurrent.Executors

/** Tela de um bloco em dois paineis: acoes a esquerda, detalhes e log a direita. */
class MountActivity : FullscreenActivity() {
    companion object {
        const val EXTRA_ID = "id"
        const val EXTRA_MOUNT_NOW = "mount_now"
    }

    private val bg = Executors.newSingleThreadExecutor()
    private val ui = Handler(Looper.getMainLooper())
    private lateinit var store: Store
    private lateinit var mm: MountManager
    private lateinit var cfg: MountCfg
    private var busy: Boolean? = null // true montando / false desmontando

    private lateinit var badgeBox: FrameLayout
    private lateinit var tvName: TextView
    private lateinit var pillRow: LinearLayout
    private lateinit var btnToggle: Button
    private lateinit var btnEdit: Button
    private lateinit var btnDelete: Button
    private lateinit var lastButton: Button
    private lateinit var details: TableLayout
    private lateinit var tvLog: TextView
    private lateinit var logScroll: ScrollView

    private val ticker = object : Runnable {
        override fun run() {
            if (busy == null) refreshState()
            ui.postDelayed(this, 3000)
        }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_mount)
        store = Store(this)
        mm = MountManager(this)

        badgeBox = findViewById(R.id.badgeBox)
        tvName = findViewById(R.id.tvName)
        pillRow = findViewById(R.id.pillRow)
        btnToggle = findViewById(R.id.btnToggle)
        btnEdit = findViewById(R.id.btnEdit)
        btnDelete = findViewById(R.id.btnDelete)
        lastButton = btnToggle
        details = findViewById(R.id.details)
        tvLog = findViewById(R.id.tvLog)
        logScroll = findViewById(R.id.logScroll)

        val hints = findViewById<LinearLayout>(R.id.hints)
        hints.addView(Ui.keyHint(this, "A", "Selecionar") { lastButton.performClick() })
        hints.addView(Ui.keyHint(this, "B", "Voltar") { finish() })
        hints.addView(Ui.keyHint(this, "Y", "Montar / desmontar") { toggle() })
        hints.addView(Ui.keyHint(this, "X", "Editar") { if (busy == null) edit() })
        // lembra o ultimo botao de acao focado, para o "A" da barra inferior
        listOf(btnToggle, btnEdit, btnDelete).forEach { b ->
            b.setOnFocusChangeListener { v, has -> if (has) lastButton = v as Button }
        }

        btnToggle.setOnClickListener { toggle() }
        btnEdit.setOnClickListener { edit() }
        btnDelete.setOnClickListener { confirmDelete() }
        val btnRcloneLog = findViewById<Button>(R.id.btnRcloneLog)
        btnRcloneLog.setOnFocusChangeListener { v, has -> if (has) lastButton = v as Button }
        btnRcloneLog.setOnClickListener {
            setLog("Lendo o log do rclone…")
            bg.execute {
                val t = mm.fetchRcloneLog(cfg.id)
                ui.post { setLog("── log do rclone ──\n$t") }
            }
        }

        if (savedInstanceState == null && intent.getBooleanExtra(EXTRA_MOUNT_NOW, false)) {
            ui.post { if (store.get(cfg.id) != null) run(true) }
        }
    }

    override fun onResume() {
        super.onResume()
        val id = intent.getStringExtra(EXTRA_ID)
        cfg = id?.let { store.get(it) } ?: return finish()
        bind()
        ui.post(ticker)
        btnToggle.requestFocus()
    }

    override fun onPause() {
        super.onPause()
        ui.removeCallbacks(ticker)
    }

    private fun bind() {
        badgeBox.removeAllViews()
        badgeBox.addView(Ui.badge(this, cfg.dest, 84))
        tvName.text = cfg.dest
        details.removeAllViews()
        row("Servidor", "//${cfg.host}")
        row("Pasta", cfg.remotePath)
        row("Usuário", cfg.user)
        row("No Retroid", "/sdcard/${cfg.dest}")
        row("Modo", if (cfg.writable) "Leitura e gravação" else "Só leitura")
        row("Ao ligar", if (cfg.autoMount) "Monta sozinho" else "Manual")
        row("Cache", if (cfg.cacheFull) "Local, até ${cfg.cacheSizeGb} GB" else "Desligado")
        row("Conexões", if (cfg.maxConnections > 0) "Até ${cfg.maxConnections} simultâneas" else "Sem limite")
        setLog(mm.readLog(cfg.id))
        refreshState()
    }

    private fun row(label: String, value: String) {
        val r = TableRow(this)
        r.addView(TextView(this).apply {
            text = label
            textSize = 13f
            setTextColor(Ui.TEXT2)
            setPadding(0, Ui.dp(this@MountActivity, 2), Ui.dp(this@MountActivity, 18), Ui.dp(this@MountActivity, 2))
        })
        r.addView(TextView(this).apply {
            text = value
            textSize = 13f
            setTextColor(Ui.TEXT)
            setPadding(0, Ui.dp(this@MountActivity, 2), 0, Ui.dp(this@MountActivity, 2))
        })
        details.addView(r)
    }

    private fun setLog(s: String) {
        // sem linhas vazias no fim: senao a rolagem para o fim mostra um quadro "vazio"
        tvLog.text = s.trimEnd().ifBlank { "(sem registros ainda)" }
        logScroll.post { logScroll.fullScroll(ScrollView.FOCUS_DOWN) }
    }

    private fun refreshState() {
        val on = mm.isMounted(cfg.id)
        pillRow.removeAllViews()
        when {
            busy == true -> pillRow.addView(Ui.pill(this, "Montando…", Ui.WARNING))
            busy == false -> pillRow.addView(Ui.pill(this, "Desmontando…", Ui.WARNING))
            on -> {
                val since = mm.mountedSince(cfg.id)
                val t = since?.let { " desde " + SimpleDateFormat("HH:mm", Locale.getDefault()).format(Date(it)) } ?: ""
                pillRow.addView(Ui.pill(this, "Montado$t", Ui.SUCCESS))
            }
            mm.readLog(cfg.id).contains("FALHOU") -> pillRow.addView(Ui.pill(this, "Falhou", Ui.DANGER))
            else -> pillRow.addView(Ui.pill(this, "Desmontado", Ui.NEUTRAL))
        }
        pillRow.addView(Ui.pill(this, if (cfg.writable) "R/W" else "Só leitura", Ui.NEUTRAL))

        val ok = PServer.available()
        btnToggle.text = if (on) "⏏  Desmontar" else "▶  Montar"
        btnToggle.isEnabled = busy == null && ok
        btnEdit.isEnabled = busy == null
        btnDelete.isEnabled = busy == null
        if (!ok) setLog("Serviço root (PServer) não encontrado.")
    }

    private fun toggle() = run(!mm.isMounted(cfg.id))

    private fun run(mount: Boolean, after: (() -> Unit)? = null) {
        if (busy != null) return
        if (mount && !cfg.isComplete()) return edit()
        busy = mount
        refreshState()
        setLog("")
        val target = cfg.copy()
        bg.execute {
            val sent = try { if (mount) mm.mount(target) else mm.unmount(target) } catch (_: Exception) { false }
            if (sent) mm.waitResult(target.id) { log -> ui.post { setLog(log) } }
            ui.post {
                busy = null
                refreshState()
                if (!sent) setLog("O PServer recusou o comando.")
                else btnToggle.requestFocus()
                after?.invoke()
            }
        }
    }

    private fun edit() {
        startActivity(Intent(this, WizardActivity::class.java).putExtra(WizardActivity.EXTRA_ID, cfg.id))
    }

    private fun confirmDelete() {
        AlertDialog.Builder(this)
            .setTitle("Excluir \"${cfg.dest}\"?")
            .setMessage("O bloco será desmontado e a configuração apagada. Os arquivos no servidor não são afetados.")
            .setPositiveButton("Excluir") { _, _ ->
                val done = {
                    mm.deleteFiles(cfg.id)
                    store.delete(cfg.id)
                    finish()
                }
                if (mm.isMounted(cfg.id)) run(false) { done() } else done()
            }
            .setNegativeButton("Cancelar", null)
            .show()
    }

    override fun dispatchKeyEvent(event: KeyEvent): Boolean {
        if (event.action == KeyEvent.ACTION_DOWN && event.repeatCount == 0) {
            when (event.keyCode) {
                KeyEvent.KEYCODE_BUTTON_A -> { currentFocus?.performClick(); return true }
                KeyEvent.KEYCODE_BUTTON_Y -> { toggle(); return true }
                KeyEvent.KEYCODE_BUTTON_X -> { if (busy == null) edit(); return true }
            }
        }
        return super.dispatchKeyEvent(event)
    }
}
