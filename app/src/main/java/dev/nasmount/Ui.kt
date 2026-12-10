package dev.nasmount

import android.content.Context
import android.graphics.Typeface
import android.graphics.drawable.GradientDrawable
import android.graphics.drawable.StateListDrawable
import android.view.Gravity
import android.view.View
import android.view.ViewGroup
import android.widget.LinearLayout
import android.widget.TextView

/** Cores e componentes visuais compartilhados (tema escuro, estilo launcher de handheld). */
object Ui {
    const val BG = 0xFF121316.toInt()
    const val SURFACE = 0xFF1C1E22.toInt()
    const val SURFACE2 = 0xFF25282D.toInt()
    const val BORDER = 0xFF33373E.toInt()
    const val TEXT = 0xFFE8EAED.toInt()
    const val TEXT2 = 0xFF9AA0A6.toInt()
    const val ACCENT = 0xFF8AB4F8.toInt()

    val SUCCESS = 0xFF1B3B2A.toInt() to 0xFF81D4A0.toInt()
    val WARNING = 0xFF3D3220.toInt() to 0xFFF2C46B.toInt()
    val DANGER = 0xFF46201F.toInt() to 0xFFF28B82.toInt()
    val NEUTRAL = 0xFF2A2D33.toInt() to TEXT2
    val INFO = 0xFF1B2E46.toInt() to ACCENT

    /** pares (fundo, texto) para os selos dos blocos */
    private val TINTS = listOf(
        0xFF2E2A4A.toInt() to 0xFFB7AEF5.toInt(), // violeta
        0xFF173B3B.toInt() to 0xFF7FDBD0.toInt(), // aqua
        0xFF40291A.toInt() to 0xFFF5B37A.toInt(), // laranja
        0xFF40202E.toInt() to 0xFFF29BBE.toInt(), // rosa
        0xFF233A1C.toInt() to 0xFFA6D98A.toInt(), // verde
        0xFF1B2E46.toInt() to 0xFF8AB4F8.toInt(), // azul
        0xFF3B3417.toInt() to 0xFFEED27A.toInt(), // amarelo
        0xFF431E1E.toInt() to 0xFFF19A94.toInt(), // vermelho
    )

    fun dp(ctx: Context, v: Number) = (v.toFloat() * ctx.resources.displayMetrics.density).toInt()

    fun rounded(fill: Int, radius: Int, strokeW: Int = 0, stroke: Int = 0, dash: Int = 0): GradientDrawable =
        GradientDrawable().apply {
            setColor(fill)
            cornerRadius = radius.toFloat()
            if (strokeW > 0) {
                if (dash > 0) setStroke(strokeW, stroke, dash.toFloat(), dash * 0.6f) else setStroke(strokeW, stroke)
            }
        }

    /** fundo de cartao com borda de foco (direcional) */
    fun cardBg(ctx: Context, fill: Int = SURFACE, dashed: Boolean = false): StateListDrawable {
        val r = dp(ctx, 20)
        val dash = if (dashed) dp(ctx, 10) else 0
        return StateListDrawable().apply {
            addState(intArrayOf(android.R.attr.state_pressed), rounded(SURFACE2, r, dp(ctx, 3), ACCENT))
            addState(intArrayOf(android.R.attr.state_focused), rounded(SURFACE2, r, dp(ctx, 3), ACCENT))
            addState(intArrayOf(), rounded(fill, r, dp(ctx, if (dashed) 2 else 1), if (dashed) 0xFF4A4F57.toInt() else BORDER, dash))
        }
    }

    fun pill(ctx: Context, text: String, colors: Pair<Int, Int>): TextView = TextView(ctx).apply {
        this.text = text
        textSize = 12f
        isSingleLine = true
        setTextColor(colors.second)
        background = rounded(colors.first, dp(ctx, 99))
        setPadding(dp(ctx, 10), dp(ctx, 3), dp(ctx, 10), dp(ctx, 3))
        layoutParams = LinearLayout.LayoutParams(ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT)
            .apply { marginEnd = dp(ctx, 6) }
    }

    fun setPill(tv: TextView, text: String, colors: Pair<Int, Int>) {
        tv.text = text
        tv.setTextColor(colors.second)
        tv.background = rounded(colors.first, dp(tv.context, 99))
    }

    private val IGNORE = setOf("roms", "rom", "games", "game", "jogos", "de", "the")

    /** iniciais do selo: "ROMs_PS2" -> "PS2", "Switch" -> "SW", "Saves GBA" -> "SG" */
    fun initials(name: String): String {
        // separa por simbolos e por camelCase: "RomsPC" -> Roms, PC
        val all = name.split(Regex("[^A-Za-z0-9]+"))
            .flatMap { it.split(Regex("(?<=[a-z])(?=[A-Z])|(?<=[A-Za-z])(?=[0-9]{2,})")) }
            .filter { it.isNotEmpty() }
        if (all.isEmpty()) return "?"
        // "ROMs_NAS": tudo e palavra comum -> usa a ultima mesmo assim (NAS)
        val tokens = all.filter { it.lowercase() !in IGNORE }.ifEmpty { listOf(all.last()) }
        val t = tokens.last()
        return when {
            t.length <= 3 -> t.uppercase()
            tokens.size >= 2 -> (tokens[tokens.size - 2].first().toString() + t.first()).uppercase()
            else -> t.take(2).uppercase()
        }
    }

    fun tint(name: String): Pair<Int, Int> = TINTS[Math.floorMod(name.lowercase().hashCode(), TINTS.size)]

    fun badge(ctx: Context, name: String, sizeDp: Int): TextView = TextView(ctx).apply {
        val c = tint(name)
        text = initials(name)
        gravity = Gravity.CENTER
        typeface = Typeface.DEFAULT_BOLD
        textSize = sizeDp / 3.2f
        setTextColor(c.second)
        background = rounded(c.first, dp(ctx, sizeDp * 0.3f))
        layoutParams = LinearLayout.LayoutParams(dp(ctx, sizeDp), dp(ctx, sizeDp))
    }

    /** botao da barra inferior com a dica do controle: (A) Abrir — tocar executa a mesma acao */
    fun keyHint(ctx: Context, key: String, label: String, onClick: () -> Unit): View = LinearLayout(ctx).apply {
        orientation = LinearLayout.HORIZONTAL
        gravity = Gravity.CENTER_VERTICAL
        isClickable = true
        isFocusable = true
        val r = dp(ctx, 99)
        background = StateListDrawable().apply {
            addState(intArrayOf(android.R.attr.state_pressed), rounded(0xFF3A3F47.toInt(), r, dp(ctx, 2), ACCENT))
            addState(intArrayOf(android.R.attr.state_focused), rounded(SURFACE2, r, dp(ctx, 2), ACCENT))
            addState(intArrayOf(), rounded(0x00000000, r))
        }
        setPadding(dp(ctx, 8), dp(ctx, 6), dp(ctx, 14), dp(ctx, 6))
        layoutParams = LinearLayout.LayoutParams(ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT)
            .apply { marginEnd = dp(ctx, 8) }
        setOnClickListener { onClick() }
        addView(TextView(ctx).apply {
            text = key
            gravity = Gravity.CENTER
            textSize = 11f
            typeface = Typeface.DEFAULT_BOLD
            setTextColor(TEXT)
            background = rounded(SURFACE2, dp(ctx, 99), dp(ctx, 1), 0xFF4A4F57.toInt())
            layoutParams = LinearLayout.LayoutParams(dp(ctx, 24), dp(ctx, 24)).apply { marginEnd = dp(ctx, 6) }
        })
        addView(TextView(ctx).apply {
            text = label
            textSize = 13f
            setTextColor(TEXT2)
        })
    }
}
