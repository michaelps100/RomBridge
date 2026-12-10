package dev.nasmount

import android.app.Activity
import android.content.Intent
import android.graphics.Typeface
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.text.TextUtils
import android.view.Gravity
import android.view.KeyEvent
import android.view.View
import android.view.ViewGroup
import android.widget.HorizontalScrollView
import android.widget.LinearLayout
import android.widget.TextView
import java.util.concurrent.Executors

/** Tela inicial: carrossel horizontal de blocos (um por montagem) + bloco "+". */
class MainActivity : FullscreenActivity() {
    companion object {
        private var cleanedThisProcess = false
    }

    private val pool = Executors.newCachedThreadPool()
    private val ui = Handler(Looper.getMainLooper())
    private lateinit var store: Store
    private lateinit var mm: MountManager

    private lateinit var scroller: HorizontalScrollView
    private lateinit var cards: LinearLayout
    private lateinit var serverPills: LinearLayout
    private lateinit var tvCount: TextView
    private lateinit var tvInfo: TextView

    private var mounts: List<MountCfg> = emptyList()
    private var mounted: Set<String> = emptySet()
    private val busy = mutableMapOf<String, Boolean>() // id -> true montando / false desmontando
    private val hostOnline = mutableMapOf<String, Boolean>()
    private val statePills = mutableMapOf<String, TextView>()
    private val modePills = mutableMapOf<String, TextView>()
    private var focusedId: String? = null
    private val pserverOk by lazy { PServer.available() }

    private val ticker = object : Runnable {
        override fun run() {
            refreshStatus()
            ui.postDelayed(this, 2000)
        }
    }
    private val netTicker = object : Runnable {
        override fun run() {
            checkServers()
            ui.postDelayed(this, 10_000)
        }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_main)
        store = Store(this)
        mm = MountManager(this)
        scroller = findViewById(R.id.scroller)
        cards = findViewById(R.id.cards)
        serverPills = findViewById(R.id.serverPills)
        tvCount = findViewById(R.id.tvCount)
        tvInfo = findViewById(R.id.tvInfo)
        val hints = findViewById<LinearLayout>(R.id.hints)
        hints.addView(Ui.keyHint(this, "A", getString(R.string.hint_open)) { openFocused() })
        hints.addView(Ui.keyHint(this, "Y", getString(R.string.hint_toggle)) { focusedMount()?.let { toggle(it) } })
        hints.addView(Ui.keyHint(this, "X", getString(R.string.hint_edit)) { editFocused() })
        hints.addView(Ui.keyHint(this, "☰", getString(R.string.hint_mount_all)) { all(true) })
        hints.addView(Ui.keyHint(this, "⧉", getString(R.string.hint_unmount_all)) { all(false) })

        // 🌐 PT / EN: alterna o idioma e redesenha a tela
        findViewById<android.widget.Button>(R.id.btnLang).setOnClickListener {
            Lang.toggle(this)
            recreate()
        }

        if (!pserverOk) {
            tvInfo.setText(R.string.pserver_missing)
            tvInfo.setTextColor(Ui.DANGER.second)
        } else if (!cleanedThisProcess) {
            // uma vez por execucao: remove montagens e caches que nao pertencem a nenhum bloco
            cleanedThisProcess = true
            val ids = store.all().map { it.id }.toSet()
            pool.execute { mm.cleanupOrphans(ids) }
        }
    }

    override fun onResume() {
        super.onResume()
        mounts = store.all()
        mounted = mm.mountedIds()
        buildCards()
        ui.post(ticker)
        ui.post(netTicker)
    }

    override fun onPause() {
        super.onPause()
        ui.removeCallbacks(ticker)
        ui.removeCallbacks(netTicker)
    }

    // ---------------- cartoes ----------------

    private fun buildCards() {
        cards.removeAllViews()
        statePills.clear()
        modePills.clear()
        mounts.forEach { cards.addView(mountCard(it)) }
        cards.addView(addCard())
        updatePills()
        val target = (0 until cards.childCount).map { cards.getChildAt(it) }
            .firstOrNull { it.tag == focusedId } ?: cards.getChildAt(0)
        target.post { target.requestFocus() }
    }

    private fun baseCard(dashed: Boolean): LinearLayout = LinearLayout(this).apply {
        orientation = LinearLayout.VERTICAL
        isFocusable = true
        isClickable = true
        background = Ui.cardBg(this@MainActivity, if (dashed) Ui.BG else Ui.SURFACE, dashed)
        val p = Ui.dp(this@MainActivity, 20)
        setPadding(p, p, p, p)
        layoutParams = LinearLayout.LayoutParams(Ui.dp(this@MainActivity, 220), Ui.dp(this@MainActivity, 250)).apply {
            marginEnd = Ui.dp(this@MainActivity, 20)
        }
        setOnFocusChangeListener { v, has ->
            v.animate().scaleX(if (has) 1.07f else 1f).scaleY(if (has) 1.07f else 1f).setDuration(140).start()
            if (has) {
                focusedId = v.tag as String?
                val x = v.left - (scroller.width - v.width) / 2
                scroller.smoothScrollTo(maxOf(0, x), 0)
            }
        }
    }

    private fun mountCard(m: MountCfg): View = baseCard(false).apply {
        tag = m.id
        addView(Ui.badge(this@MainActivity, m.dest, 64))
        addView(View(this@MainActivity), LinearLayout.LayoutParams(1, 0, 1f))
        addView(TextView(this@MainActivity).apply {
            text = m.dest.ifEmpty { getString(R.string.no_name) }
            textSize = 20f
            typeface = Typeface.DEFAULT_BOLD
            setTextColor(Ui.TEXT)
            isSingleLine = true
            ellipsize = TextUtils.TruncateAt.END
        })
        addView(TextView(this@MainActivity).apply {
            text = m.remotePath.ifEmpty { getString(R.string.no_folder) }
            textSize = 12f
            setTextColor(Ui.TEXT2)
            isSingleLine = true
            ellipsize = TextUtils.TruncateAt.START
            setPadding(0, Ui.dp(this@MainActivity, 2), 0, Ui.dp(this@MainActivity, 12))
        })
        val row = LinearLayout(this@MainActivity).apply { orientation = LinearLayout.HORIZONTAL }
        val st = Ui.pill(this@MainActivity, "", Ui.NEUTRAL)
        val md = Ui.pill(this@MainActivity, getString(if (m.writable) R.string.mode_rw else R.string.mode_ro), Ui.NEUTRAL)
        row.addView(st)
        row.addView(md)
        if (m.cacheFull) row.addView(Ui.pill(this@MainActivity, getString(R.string.pill_cache), Ui.INFO))
        addView(row)
        statePills[m.id] = st
        modePills[m.id] = md
        setOnClickListener { open(m.id) }
    }

    private fun addCard(): View = baseCard(true).apply {
        tag = "+"
        gravity = Gravity.CENTER
        addView(TextView(this@MainActivity).apply {
            text = "+"
            textSize = 56f
            gravity = Gravity.CENTER
            setTextColor(Ui.TEXT2)
        })
        addView(TextView(this@MainActivity).apply {
            setText(R.string.new_mount)
            textSize = 15f
            gravity = Gravity.CENTER
            setTextColor(Ui.TEXT2)
        })
        setOnClickListener { startActivity(Intent(this@MainActivity, WizardActivity::class.java)) }
    }

    private fun updatePills() {
        for (m in mounts) {
            val st = statePills[m.id] ?: continue
            val b = busy[m.id]
            when {
                b == true -> Ui.setPill(st, getString(R.string.st_mounting), Ui.WARNING)
                b == false -> Ui.setPill(st, getString(R.string.st_unmounting), Ui.WARNING)
                m.id in mounted -> Ui.setPill(st, getString(R.string.st_mounted), Ui.SUCCESS)
                !m.isComplete() -> Ui.setPill(st, getString(R.string.st_incomplete), Ui.WARNING)
                mm.readLog(m.id).contains("FALHOU") -> Ui.setPill(st, getString(R.string.st_failed), Ui.DANGER)
                else -> Ui.setPill(st, getString(R.string.st_unmounted), Ui.NEUTRAL)
            }
        }
        val n = mounts.count { it.id in mounted }
        tvCount.text = if (mounts.isEmpty()) "" else getString(R.string.count_mounted, n, mounts.size)
        if (pserverOk) tvInfo.text = if (mounts.isEmpty()) getString(R.string.empty_hint) else ""
    }

    private fun refreshStatus() {
        mounted = mm.mountedIds()
        updatePills()
    }

    // ---------------- servidores ----------------

    private fun checkServers() {
        val hosts = mounts.map { it.host }.filter { it.isNotEmpty() }.distinct()
        pool.execute {
            val res = hosts.associateWith { Discovery.port445Open(it, 1500) }
            ui.post {
                hostOnline.clear()
                hostOnline.putAll(res)
                serverPills.removeAllViews()
                res.entries.take(3).forEach { (h, on) ->
                    serverPills.addView(Ui.pill(this, getString(if (on) R.string.server_online else R.string.server_offline, h),
                        if (on) Ui.SUCCESS else Ui.DANGER))
                }
            }
        }
    }

    // ---------------- acoes ----------------

    private fun open(id: String) {
        startActivity(Intent(this, MountActivity::class.java).putExtra(MountActivity.EXTRA_ID, id))
    }

    private fun toggle(m: MountCfg) {
        if (!pserverOk || busy.containsKey(m.id)) return
        val mount = m.id !in mounted
        if (mount && !m.isComplete()) return open(m.id)
        busy[m.id] = mount
        updatePills()
        pool.execute {
            val sent = try { if (mount) mm.mount(m) else mm.unmount(m) } catch (_: Exception) { false }
            if (sent) mm.waitResult(m.id)
            ui.post {
                busy.remove(m.id)
                refreshStatus()
            }
        }
    }

    private fun all(mount: Boolean) {
        mounts.filter { if (mount) it.isComplete() && it.id !in mounted else it.id in mounted }.forEach { toggle(it) }
    }

    /** ultimo bloco que teve foco (vale tambem quando a acao vem do toque na barra inferior) */
    private fun focusedMount(): MountCfg? {
        val id = (currentFocus?.tag as? String) ?: focusedId ?: mounts.firstOrNull()?.id
        return mounts.firstOrNull { it.id == id }
    }

    private fun openFocused() {
        val m = focusedMount()
        if (m != null) open(m.id) else startActivity(Intent(this, WizardActivity::class.java))
    }

    private fun editFocused() {
        focusedMount()?.let {
            startActivity(Intent(this, WizardActivity::class.java).putExtra(WizardActivity.EXTRA_ID, it.id))
        }
    }

    override fun dispatchKeyEvent(event: KeyEvent): Boolean {
        if (event.action == KeyEvent.ACTION_DOWN && event.repeatCount == 0) {
            when (event.keyCode) {
                KeyEvent.KEYCODE_BUTTON_A -> {
                    currentFocus?.performClick(); return true
                }
                KeyEvent.KEYCODE_BUTTON_Y -> {
                    focusedMount()?.let { toggle(it) }; return true
                }
                KeyEvent.KEYCODE_BUTTON_X -> {
                    editFocused(); return true
                }
                KeyEvent.KEYCODE_BUTTON_START, KeyEvent.KEYCODE_MENU -> {
                    all(true); return true
                }
                KeyEvent.KEYCODE_BUTTON_SELECT -> {
                    all(false); return true
                }
            }
        }
        return super.dispatchKeyEvent(event)
    }

    @Suppress("unused")
    private fun ViewGroup.children() = (0 until childCount).map { getChildAt(it) }
}
