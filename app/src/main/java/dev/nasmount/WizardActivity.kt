package dev.nasmount

import android.app.Activity
import android.content.Intent
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.text.Editable
import android.text.TextWatcher
import android.view.Gravity
import android.view.KeyEvent
import android.view.View
import android.view.inputmethod.InputMethodManager
import android.widget.Button
import android.widget.CheckBox
import android.widget.EditText
import android.widget.FrameLayout
import android.widget.GridLayout
import android.widget.LinearLayout
import android.widget.ScrollView
import android.widget.TextView
import android.widget.Toast
import java.util.concurrent.Executors

/** Assistente em 4 etapas para criar/editar um bloco: Servidor -> Acesso -> Pasta -> Destino. */
class WizardActivity : FullscreenActivity() {
    companion object {
        const val EXTRA_ID = "id"
        private val STEP_NAMES = listOf("Servidor", "Acesso", "Pasta", "Destino")
        private val STEP_HINTS = listOf(
            "Escolha um servidor salvo, procure na rede ou digite o endereço.",
            "Entre com o usuário e a senha do compartilhamento.",
            "Navegue até a pasta que você quer montar e toque em \"Usar esta pasta\".",
            "Dê um nome ao bloco. Ele vira a pasta no armazenamento interno.",
        )
    }

    private val bg = Executors.newSingleThreadExecutor()
    private val ui = Handler(Looper.getMainLooper())
    private lateinit var store: Store
    private lateinit var rclone: Rclone
    private lateinit var mm: MountManager

    private lateinit var cfg: MountCfg
    private var isNew = true
    private var step = 1
    private var maxStep = 1
    private var currentPath = ""
    private var connHost = ""
    private var connUser = ""
    private var connObscured = ""
    private var working = false

    private lateinit var tvTitle: TextView
    private lateinit var steps: LinearLayout
    private lateinit var tvStepHint: TextView
    private lateinit var scroll: ScrollView
    private lateinit var stepViews: List<View>
    private lateinit var lblSaved: TextView
    private lateinit var layoutSaved: LinearLayout
    private lateinit var btnScan: Button
    private lateinit var layoutFound: LinearLayout
    private lateinit var etHost: EditText
    private lateinit var tvServerChosen: TextView
    private lateinit var etUser: EditText
    private lateinit var etPass: EditText
    private lateinit var tvConnect: TextView
    private lateinit var btnUp: Button
    private lateinit var tvCrumb: TextView
    private lateinit var gridFolders: GridLayout
    private lateinit var badgePreview: FrameLayout
    private lateinit var etDest: EditText
    private lateinit var tvDestPreview: TextView
    private lateinit var cbWritable: CheckBox
    private lateinit var cbAuto: CheckBox
    private lateinit var cbCache: CheckBox
    private lateinit var tvCacheSize: TextView
    private var cacheGb = 10
    private var maxConn = 0
    private lateinit var btnBack: Button
    private lateinit var btnSaveOnly: Button
    private lateinit var btnNext: Button

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_wizard)
        store = Store(this)
        rclone = Rclone(this)
        mm = MountManager(this)

        tvTitle = findViewById(R.id.tvTitle)
        steps = findViewById(R.id.steps)
        tvStepHint = findViewById(R.id.tvStepHint)
        scroll = findViewById(R.id.scroll)
        stepViews = listOf(findViewById(R.id.step1), findViewById(R.id.step2), findViewById(R.id.step3), findViewById(R.id.step4))
        lblSaved = findViewById(R.id.lblSaved)
        layoutSaved = findViewById(R.id.layoutSaved)
        btnScan = findViewById(R.id.btnScan)
        layoutFound = findViewById(R.id.layoutFound)
        etHost = findViewById(R.id.etHost)
        tvServerChosen = findViewById(R.id.tvServerChosen)
        etUser = findViewById(R.id.etUser)
        etPass = findViewById(R.id.etPass)
        tvConnect = findViewById(R.id.tvConnect)
        btnUp = findViewById(R.id.btnUp)
        tvCrumb = findViewById(R.id.tvCrumb)
        gridFolders = findViewById(R.id.gridFolders)
        badgePreview = findViewById(R.id.badgePreview)
        etDest = findViewById(R.id.etDest)
        tvDestPreview = findViewById(R.id.tvDestPreview)
        cbWritable = findViewById(R.id.cbWritable)
        cbAuto = findViewById(R.id.cbAuto)
        btnBack = findViewById(R.id.btnBack)
        btnSaveOnly = findViewById(R.id.btnSaveOnly)
        btnNext = findViewById(R.id.btnNext)

        val loaded = intent.getStringExtra(EXTRA_ID)?.let { store.get(it) }
        cfg = loaded ?: MountCfg()
        isNew = loaded == null
        tvTitle.text = if (isNew) "Nova montagem" else "Editar ${cfg.dest}"

        etHost.setText(cfg.host)
        etUser.setText(cfg.user)
        etDest.setText(cfg.dest)
        cbWritable.isChecked = cfg.writable
        cbAuto.isChecked = cfg.autoMount
        cbCache = findViewById(R.id.cbCache)
        tvCacheSize = findViewById(R.id.tvCacheSize)
        val rowCacheSize = findViewById<View>(R.id.rowCacheSize)
        cbCache.isChecked = cfg.cacheFull
        cacheGb = cfg.cacheSizeGb
        fun refreshCache() {
            tvCacheSize.text = "$cacheGb GB"
            rowCacheSize.alpha = if (cbCache.isChecked) 1f else 0.4f
            findViewById<View>(R.id.btnCacheMinus).isEnabled = cbCache.isChecked
            findViewById<View>(R.id.btnCachePlus).isEnabled = cbCache.isChecked
        }
        cbCache.setOnCheckedChangeListener { _, _ -> refreshCache() }
        findViewById<View>(R.id.btnCacheMinus).setOnClickListener { cacheGb = (cacheGb - 5).coerceAtLeast(5); refreshCache() }
        findViewById<View>(R.id.btnCachePlus).setOnClickListener { cacheGb = (cacheGb + 5).coerceAtMost(100); refreshCache() }
        refreshCache()
        maxConn = cfg.maxConnections
        val tvConn = findViewById<TextView>(R.id.tvConn)
        fun refreshConn() { tvConn.text = if (maxConn == 0) "Sem limite" else "$maxConn" }
        // 0 (sem limite) -> 4 -> 6 -> ... -> 16
        findViewById<View>(R.id.btnConnMinus).setOnClickListener {
            maxConn = when { maxConn == 0 -> 16; maxConn <= 4 -> 0; else -> maxConn - 2 }; refreshConn()
        }
        findViewById<View>(R.id.btnConnPlus).setOnClickListener {
            maxConn = when { maxConn == 0 -> 4; maxConn >= 16 -> 0; else -> maxConn + 2 }; refreshConn()
        }
        refreshConn()
        currentPath = cfg.remotePath
        maxStep = if (!isNew && cfg.isComplete()) 4 else 1

        buildSaved()
        btnScan.setOnClickListener { scan() }
        btnUp.setOnClickListener {
            if (currentPath.isNotEmpty()) {
                currentPath = currentPath.substringBeforeLast("/", "")
                listFolders()
            }
        }
        etDest.addTextChangedListener(object : TextWatcher {
            override fun beforeTextChanged(s: CharSequence?, a: Int, b: Int, c: Int) {}
            override fun onTextChanged(s: CharSequence?, a: Int, b: Int, c: Int) {}
            override fun afterTextChanged(s: Editable?) = updateDestPreview()
        })
        btnBack.setOnClickListener { onBackPressed() }
        btnNext.setOnClickListener { next() }
        btnSaveOnly.setOnClickListener { save(false) }

        goTo(1)
    }

    // ---------------- navegacao ----------------

    private fun goTo(s: Int) {
        step = s
        maxStep = maxOf(maxStep, s)
        stepViews.forEachIndexed { i, v -> v.visibility = if (i == s - 1) View.VISIBLE else View.GONE }
        tvStepHint.text = STEP_HINTS[s - 1]
        buildStepPills()
        btnBack.text = if (s == 1) "Cancelar" else "‹  Voltar"
        btnSaveOnly.visibility = if (s == 4) View.VISIBLE else View.GONE
        btnNext.text = when (s) {
            2 -> "Conectar  ›"
            3 -> "Usar esta pasta  ›"
            4 -> "Salvar e montar"
            else -> "Próximo  ›"
        }
        scroll.scrollTo(0, 0)
        when (s) {
            1 -> (if (layoutSaved.childCount > 0 && isNew) layoutSaved.getChildAt(0) else btnScan).requestFocus()
            2 -> {
                tvServerChosen.text = "Servidor: //${etHost.text.toString().trim()}"
                tvServerChosen.setTextColor(Ui.TEXT)
                val known = knownObscured(etHost.text.toString().trim(), etUser.text.toString().trim())
                etPass.hint = if (known.isNotEmpty()) "Senha salva — deixe vazio para manter" else "Senha"
                tvConnect.text = ""
                (if (etUser.text.isEmpty()) etUser else btnNext).requestFocus()
            }
            3 -> listFolders()
            4 -> {
                updateDestPreview()
                btnNext.requestFocus()
            }
        }
    }

    private fun buildStepPills() {
        steps.removeAllViews()
        STEP_NAMES.forEachIndexed { i, name ->
            val n = i + 1
            val colors = when {
                n == step -> Ui.INFO
                n <= maxStep -> Ui.SUCCESS
                else -> Ui.NEUTRAL
            }
            val p = Ui.pill(this, "$n  $name", colors)
            p.textSize = 13f
            if (n != step && n <= maxStep) {
                p.isFocusable = true
                p.isClickable = true
                p.setOnClickListener { jump(n) }
            }
            steps.addView(p)
        }
    }

    private fun jump(n: Int) {
        if (working) return
        // so a etapa 3 (navegar nas pastas) precisa de conexao; a 4 usa a pasta e a senha ja salvas
        val canSkipConnect = n == 4 && currentPath.isNotEmpty() &&
            knownObscured(etHost.text.toString().trim(), etUser.text.toString().trim()).isNotEmpty()
        if (n >= 3 && connObscured.isEmpty() && !canSkipConnect) connect { goTo(n) } else goTo(n)
    }

    private fun next() {
        if (working) return
        when (step) {
            1 -> {
                val host = etHost.text.toString().trim()
                if (!MountManager.validHost(host)) return toast("Digite um endereço válido, como 192.168.1.10")
                goTo(2)
            }
            2 -> connect { goTo(3) }
            3 -> {
                if (currentPath.isEmpty()) return toast("Abra uma share primeiro")
                if (isNew || etDest.text.isBlank()) etDest.setText(currentPath.substringAfterLast("/"))
                goTo(4)
            }
            4 -> save(true)
        }
    }

    @Deprecated("Deprecated in Java")
    override fun onBackPressed() {
        if (working) return
        if (step > 1) goTo(step - 1) else super.onBackPressed()
    }

    // ---------------- etapa 1: servidor ----------------

    private fun buildSaved() {
        layoutSaved.removeAllViews()
        val saved = store.servers()
        lblSaved.visibility = if (saved.isEmpty()) View.GONE else View.VISIBLE
        for (s in saved) {
            layoutSaved.addView(bigButton("💾  ${s.user} @ ${s.host}") {
                etHost.setText(s.host)
                etUser.setText(s.user)
                etPass.setText("")
                goTo(2)
                connect { goTo(3) } // senha ja salva: vai direto para as pastas
            })
        }
    }

    private fun scan() {
        btnScan.isEnabled = false
        btnScan.text = "Procurando… (até 15 s)"
        layoutFound.removeAllViews()
        bg.execute {
            val list = try { Discovery(this).find() } catch (_: Exception) { emptyList() }
            ui.post {
                btnScan.isEnabled = true
                btnScan.text = "⌕  Procurar servidores na rede"
                if (list.isEmpty()) {
                    layoutFound.addView(info("Nenhum servidor encontrado. Digite o endereço abaixo."))
                    etHost.requestFocus()
                } else {
                    list.forEach { s ->
                        layoutFound.addView(bigButton("🖧  $s") {
                            etHost.setText(s.ip)
                            goTo(2)
                        })
                    }
                    layoutFound.getChildAt(0).requestFocus()
                }
            }
        }
    }

    // ---------------- etapa 2: acesso ----------------

    private fun knownObscured(host: String, user: String): String {
        if (connObscured.isNotEmpty() && host == connHost && user == connUser) return connObscured
        if (host == cfg.host && user == cfg.user && cfg.obscuredPass.isNotEmpty()) return cfg.obscuredPass
        return store.servers().firstOrNull { it.host == host && it.user == user }?.obscuredPass.orEmpty()
    }

    private fun connect(onOk: () -> Unit) {
        val host = etHost.text.toString().trim()
        val user = etUser.text.toString().trim()
        val pass = etPass.text.toString()
        if (!MountManager.validHost(host)) { goTo(1); return toast("Digite um endereço válido") }
        if (user.isEmpty()) { if (step != 2) goTo(2); return toast("Digite o usuário") }
        val known = knownObscured(host, user)
        if (pass.isEmpty() && known.isEmpty()) { if (step != 2) goTo(2); etPass.requestFocus(); return toast("Digite a senha") }

        working = true
        btnNext.isEnabled = false
        Ui.setPill(tvConnect, "Conectando em //$host…", Ui.WARNING)
        bg.execute {
            val r = runCatching {
                if (!Discovery.port445Open(host)) throw IllegalStateException("O servidor não responde na porta 445 (SMB)")
                val obscured = if (pass.isNotEmpty()) rclone.obscure(pass) else known
                rclone.listDirs(host, user, obscured, "")
                obscured
            }
            ui.post {
                working = false
                btnNext.isEnabled = true
                r.onSuccess {
                    if (host != connHost && host != cfg.host) currentPath = ""
                    connHost = host
                    connUser = user
                    connObscured = it
                    etPass.setText("")
                    Ui.setPill(tvConnect, "Conectado", Ui.SUCCESS)
                    onOk()
                }.onFailure {
                    if (step != 2) goTo(2)
                    Ui.setPill(tvConnect, it.message ?: "Falha ao conectar", Ui.DANGER)
                }
            }
        }
    }

    // ---------------- etapa 3: pasta ----------------

    private fun listFolders() {
        tvCrumb.text = if (currentPath.isEmpty()) "Shares em //$connHost"
        else "//$connHost  ›  " + currentPath.replace("/", "  ›  ")
        btnUp.isEnabled = currentPath.isNotEmpty()
        gridFolders.removeAllViews()
        gridFolders.addView(info("Carregando…"))
        val path = currentPath
        working = true
        bg.execute {
            val r = runCatching { rclone.listDirs(connHost, connUser, connObscured, path) }
            ui.post {
                working = false
                gridFolders.removeAllViews()
                r.onSuccess { dirs ->
                    if (dirs.isEmpty()) gridFolders.addView(info(if (path.isEmpty()) "Nenhuma share visível." else "Sem subpastas. Toque em \"Usar esta pasta\"."))
                    dirs.forEach { d ->
                        val b = Button(this)
                        b.text = (if (path.isEmpty()) "🗄  " else "📁  ") + d
                        b.isAllCaps = false
                        b.gravity = Gravity.CENTER_VERTICAL or Gravity.START
                        b.isSingleLine = true
                        b.ellipsize = android.text.TextUtils.TruncateAt.END
                        b.layoutParams = GridLayout.LayoutParams(
                            GridLayout.spec(GridLayout.UNDEFINED), GridLayout.spec(GridLayout.UNDEFINED, 1f)
                        ).apply {
                            width = 0
                            setMargins(Ui.dp(this@WizardActivity, 4), Ui.dp(this@WizardActivity, 4), Ui.dp(this@WizardActivity, 4), Ui.dp(this@WizardActivity, 4))
                        }
                        b.setOnClickListener {
                            currentPath = if (path.isEmpty()) d else "$path/$d"
                            listFolders()
                        }
                        gridFolders.addView(b)
                    }
                    (if (gridFolders.childCount > 0 && dirs.isNotEmpty()) gridFolders.getChildAt(0) else btnNext).requestFocus()
                }.onFailure { gridFolders.addView(info("Erro: ${it.message}")) }
            }
        }
    }

    // ---------------- etapa 4: destino ----------------

    private fun updateDestPreview() {
        val d = etDest.text.toString().trim().trim('/')
        badgePreview.removeAllViews()
        badgePreview.addView(Ui.badge(this, d.ifEmpty { "?" }, 56))
        tvDestPreview.text = if (d.isEmpty()) "" else "Vai aparecer em /sdcard/$d  ←  //${connHost.ifEmpty { cfg.host }}/$currentPath"
    }

    private fun save(mountNow: Boolean) {
        val host = connHost.ifEmpty { etHost.text.toString().trim() }
        val user = connUser.ifEmpty { etUser.text.toString().trim() }
        val dest = etDest.text.toString().trim().trim('/')
        if (!MountManager.validDest(dest)) return toast("Nome inválido. Use letras, números, espaço, _ . -")
        store.destConflict(cfg.id, dest)?.let { return toast("\"$dest\" conflita com o bloco \"${it.dest}\"") }
        if (currentPath.isEmpty()) return goTo(3)
        val obscured = knownObscured(host, user)
        if (obscured.isEmpty()) return goTo(2)

        val wasMounted = !isNew && mm.isMounted(cfg.id)
        cfg = cfg.copy(
            host = host, user = user, obscuredPass = obscured, remotePath = currentPath,
            dest = dest, writable = cbWritable.isChecked, autoMount = cbAuto.isChecked,
            cacheFull = cbCache.isChecked, cacheSizeGb = cacheGb, maxConnections = maxConn,
        )
        store.save(cfg)
        startActivity(
            Intent(this, MountActivity::class.java)
                .putExtra(MountActivity.EXTRA_ID, cfg.id)
                .putExtra(MountActivity.EXTRA_MOUNT_NOW, mountNow || wasMounted)
                .addFlags(Intent.FLAG_ACTIVITY_CLEAR_TOP)
        )
        finish()
    }

    // ---------------- util ----------------

    private fun bigButton(text: String, onClick: () -> Unit) = Button(this).apply {
        this.text = text
        isAllCaps = false
        gravity = Gravity.CENTER_VERTICAL or Gravity.START
        layoutParams = LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT)
            .apply { topMargin = Ui.dp(this@WizardActivity, 6) }
        setOnClickListener { onClick() }
    }

    private fun info(s: String) = TextView(this).apply {
        text = s
        setTextColor(Ui.TEXT2)
        setPadding(Ui.dp(this@WizardActivity, 4), Ui.dp(this@WizardActivity, 10), 0, Ui.dp(this@WizardActivity, 10))
    }

    private fun toast(s: String) = Toast.makeText(this, s, Toast.LENGTH_LONG).show()

    override fun dispatchKeyEvent(event: KeyEvent): Boolean {
        if (event.action == KeyEvent.ACTION_DOWN && event.repeatCount == 0 && event.keyCode == KeyEvent.KEYCODE_BUTTON_A) {
            val f = currentFocus
            if (f is EditText) {
                getSystemService(InputMethodManager::class.java).showSoftInput(f, 0)
            } else f?.performClick()
            return true
        }
        return super.dispatchKeyEvent(event)
    }
}
