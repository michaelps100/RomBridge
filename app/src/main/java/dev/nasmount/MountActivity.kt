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
        hints.addView(Ui.keyHint(this, "A", getString(R.string.hint_select)) { lastButton.performClick() })
        hints.addView(Ui.keyHint(this, "B", getString(R.string.hint_back)) { finish() })
        hints.addView(Ui.keyHint(this, "Y", getString(R.string.hint_toggle)) { toggle() })
        hints.addView(Ui.keyHint(this, "X", getString(R.string.hint_edit)) { if (busy == null) edit() })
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
            setLog(getString(R.string.log_reading))
            bg.execute {
                val t = mm.fetchRcloneLog(cfg.id)
                ui.post { setLog(getString(R.string.log_header) + "\n" + t) }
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
        row(R.string.d_server, "//${cfg.host}")
        row(R.string.d_folder, cfg.remotePath)
        row(R.string.d_user, cfg.user)
        row(R.string.d_device, "/sdcard/${cfg.dest}")
        row(R.string.d_mode, getString(if (cfg.writable) R.string.v_rw else R.string.mode_ro))
        row(R.string.d_boot, getString(if (cfg.autoMount) R.string.v_boot_auto else R.string.v_boot_manual))
        row(R.string.d_cache, if (cfg.cacheFull) getString(R.string.v_cache_on, cfg.cacheSizeGb) else getString(R.string.v_off))
        row(R.string.d_conn, if (cfg.maxConnections > 0) getString(R.string.v_conn_limit, cfg.maxConnections) else getString(R.string.v_no_limit))
        setLog(mm.readLog(cfg.id))
        refreshState()
    }

    private fun row(labelRes: Int, value: String) {
        val label = getString(labelRes)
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
        tvLog.text = s.trimEnd().ifBlank { getString(R.string.log_empty) }
        logScroll.post { logScroll.fullScroll(ScrollView.FOCUS_DOWN) }
    }

    private fun refreshState() {
        val on = mm.isMounted(cfg.id)
        pillRow.removeAllViews()
        when {
            busy == true -> pillRow.addView(Ui.pill(this, getString(R.string.st_mounting), Ui.WARNING))
            busy == false -> pillRow.addView(Ui.pill(this, getString(R.string.st_unmounting), Ui.WARNING))
            on -> {
                val since = mm.mountedSince(cfg.id)
                val label = since?.let { getString(R.string.st_mounted_since, SimpleDateFormat("HH:mm", Locale.getDefault()).format(Date(it))) }
                    ?: getString(R.string.st_mounted)
                pillRow.addView(Ui.pill(this, label, Ui.SUCCESS))
            }
            mm.readLog(cfg.id).contains("FALHOU") -> pillRow.addView(Ui.pill(this, getString(R.string.st_failed), Ui.DANGER))
            else -> pillRow.addView(Ui.pill(this, getString(R.string.st_unmounted), Ui.NEUTRAL))
        }
        pillRow.addView(Ui.pill(this, getString(if (cfg.writable) R.string.mode_rw else R.string.mode_ro), Ui.NEUTRAL))

        val ok = PServer.available()
        btnToggle.setText(if (on) R.string.btn_unmount else R.string.btn_mount)
        btnToggle.isEnabled = busy == null && ok
        btnEdit.isEnabled = busy == null
        btnDelete.isEnabled = busy == null
        if (!ok) setLog(getString(R.string.pserver_missing_short))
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
                if (!sent) setLog(getString(R.string.pserver_refused))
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
            .setTitle(getString(R.string.del_title, cfg.dest))
            .setMessage(R.string.del_msg)
            .setPositiveButton(R.string.del_ok) { _, _ ->
                val done = {
                    mm.deleteFiles(cfg.id, cfg.dest)
                    store.delete(cfg.id)
                    finish()
                }
                if (mm.isMounted(cfg.id)) run(false) { done() } else done()
            }
            .setNegativeButton(R.string.cancel, null)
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
