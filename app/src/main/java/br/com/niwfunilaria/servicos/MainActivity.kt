package br.com.niwfunilaria.servicos

import android.app.Activity
import android.os.Bundle
import android.content.Context
import android.content.Intent
import android.graphics.Color
import android.graphics.Typeface
import android.graphics.drawable.GradientDrawable
import android.net.Uri
import android.view.View
import android.widget.*
import android.text.Editable
import android.text.TextWatcher
import org.json.JSONArray
import org.json.JSONObject
import java.text.NumberFormat
import java.util.Locale
import java.io.File
import java.util.zip.ZipEntry
import java.util.zip.ZipInputStream
import java.util.zip.ZipOutputStream

class MainActivity : Activity() {
    private val bg = Color.rgb(9, 9, 11)
    private val panel = Color.rgb(25, 25, 29)
    private val panel2 = Color.rgb(36, 36, 41)
    private val red = Color.rgb(229, 57, 53)
    private val white = Color.WHITE
    private val muted = Color.rgb(170, 170, 178)
    private val prefs by lazy { getSharedPreferences("niw_servicos", Context.MODE_PRIVATE) }
    private val records = mutableListOf<JSONObject>()
    private val polishRecords = mutableListOf<JSONObject>()
    private lateinit var root: LinearLayout
    private var pendingPhotoPart = ""
    private var editingIndex: Int? = null
    private var currentScreenKey = ""
    private val screenHistory = mutableListOf<String>()
    private var restoringScreen = false
    private var selectedServiceIndex: Int? = null
    private var selectedPolishIndex: Int? = null
    private val photoMap = JSONObject()
    private val parts = listOf("Capô", "Teto", "Porta dianteira esquerda", "Porta dianteira direita", "Porta traseira esquerda", "Porta traseira direita", "Para-lama esquerdo", "Para-lama direito", "Para-choque dianteiro", "Para-choque traseiro", "Lateral esquerda", "Lateral direita", "Porta-malas", "Colunas", "Caixa de ar")

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        window.statusBarColor = bg
        window.navigationBarColor = bg
        loadRecords()
        showHome()
    }

    private fun base(title: String, subtitle: String = "") {
        val nextKey = when {
            title == "Painel" -> "home"
            title == "Novo serviço" || title == "Editar serviço" -> "service_form"
            title == "Histórico" -> "service_history"
            title == "Galeria por serviço" -> "gallery"
            title == "Relatórios" -> "report"
            title == "Polimentos" -> "polish_home"
            title == "Novo polimento" || title == "Editar polimento" -> "polish_form"
            title == "Histórico de polimentos" -> "polish_history"
            subtitle == "DETALHES DO SERVIÇO" -> "service_detail"
            subtitle == "DETALHES DO POLIMENTO" -> "polish_detail"
            else -> currentScreenKey
        }
        if (!restoringScreen && currentScreenKey.isNotBlank() && nextKey != currentScreenKey) screenHistory.add(currentScreenKey)
        currentScreenKey = nextKey
        restoringScreen = false
        root = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(18, 18, 18, 24)
            setBackgroundColor(bg)
        }
        setContentView(ScrollView(this).apply { isFillViewport = true; addView(root) })
        if (title != "Painel") {
            val brand = LinearLayout(this).apply {
                orientation = LinearLayout.VERTICAL
                setPadding(16, 10, 16, 10)
                background = shape(panel, 16)
            }
            label(brand, "NIW FUNILARIA", 14, white, true)
            label(brand, "SERVIÇOS JOHNSON", 10, muted, true)
            root.addView(brand, LinearLayout.LayoutParams(-1, -2).apply { setMargins(0, 0, 0, 14) })
        }
        label(root, title, 25, white, true)
        if (subtitle.isNotBlank()) label(root, subtitle, 11, muted)
        val accent = View(this).apply { setBackgroundColor(red) }
        root.addView(accent, LinearLayout.LayoutParams(42, 3).apply { setMargins(0, 10, 0, 9) })
        root.addView(View(this), LinearLayout.LayoutParams(1, 4))
    }

    private fun label(parent: LinearLayout, value: String, size: Int = 15, color: Int = white, bold: Boolean = false) {
        parent.addView(TextView(this).apply {
            text = value; textSize = size.toFloat(); setTextColor(color)
            if (bold) setTypeface(null, Typeface.BOLD)
            setPadding(0, 5, 0, 5)
        })
    }

    private fun shape(color: Int, radius: Int) = GradientDrawable().apply { setColor(color); cornerRadius = radius.toFloat() }

    private fun card(parent: LinearLayout): LinearLayout {
        val box = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(15, 12, 15, 12)
            background = shape(panel, 16)
        }
        parent.addView(box, LinearLayout.LayoutParams(-1, -2).apply { setMargins(0, 7, 0, 7) })
        return box
    }

    private fun button(parent: LinearLayout, value: String, primary: Boolean = false, action: () -> Unit) {
        parent.addView(TextView(this).apply {
            text = value; textSize = 14f; typeface = Typeface.DEFAULT_BOLD
            gravity = android.view.Gravity.CENTER
            setTextColor(if (primary) white else muted)
            background = shape(if (primary) red else panel2, 13)
            setPadding(14, 15, 14, 15)
            setOnClickListener { action() }
        }, LinearLayout.LayoutParams(-1, -2).apply { setMargins(0, 5, 0, 5) })
    }

    private fun field(hint: String, single: Boolean = true) = EditText(this).apply {
        this.hint = hint; setHintTextColor(Color.GRAY); setTextColor(white)
        textSize = 15f; setPadding(13, 10, 13, 10)
        background = shape(panel2, 12); isSingleLine = single
        if (!single) minLines = 3
    }

    private val vehicleModels = listOf(
        "Gol", "Voyage", "Saveiro", "Parati", "Fox", "CrossFox", "Polo", "Virtus", "Nivus", "T-Cross", "Taos", "Jetta", "Golf", "Passat", "Tiguan", "Amarok", "Up!", "Kombi",
        "Uno", "Palio", "Siena", "Strada", "Argo", "Cronos", "Mobi", "Punto", "Bravo", "Idea", "Weekend", "Toro", "Fastback", "Pulse", "Grand Siena",
        "Onix", "Prisma", "Celta", "Corsa", "Astra", "Vectra", "Cruze", "Tracker", "Spin", "Montana", "S10", "Trailblazer", "Captiva", "Meriva", "Zafira", "Classic",
        "Civic", "City", "Fit", "HR-V", "WR-V", "CR-V", "Accord",
        "Corolla", "Yaris", "Etios", "Hilux", "SW4", "RAV4", "Corolla Cross", "Prius",
        "Ka", "Fiesta", "Focus", "Fusion", "EcoSport", "Territory", "Ranger", "Bronco Sport", "Edge", "Courier",
        "Sandero", "Logan", "Duster", "Kwid", "Captur", "Oroch", "Fluence", "Clio", "Megane", "Master",
        "C3", "C4 Cactus", "Aircross", "C4 Lounge", "Jumper", "Berlingo",
        "208", "2008", "308", "408", "3008", "5008", "Partner", "Expert",
        "Kicks", "Versa", "March", "Sentra", "Frontier", "Livina", "Tiida", "Leaf",
        "HB20", "HB20S", "Creta", "Tucson", "ix35", "Santa Fe", "Kona", "Azera",
        "Picanto", "Cerato", "Sportage", "Sorento", "Soul", "Seltos", "Carnival", "Bongo",
        "Pajero", "L200", "ASX", "Outlander", "Eclipse Cross",
        "Renegade", "Compass", "Commander", "Wrangler", "Grand Cherokee", "Cherokee", "RAM 1500", "RAM 2500",
        "C4", "C5", "A3", "A4", "A5", "A6", "Q3", "Q5", "Q7", "Q8",
        "Série 1", "Série 3", "Série 5", "X1", "X3", "X5", "X6",
        "Classe A", "Classe C", "Classe E", "GLA", "GLB", "GLC", "GLE",
        "XC40", "XC60", "XC90", "Discovery", "Defender", "Evoque", "Range Rover Sport",
        "Fusca", "Brasília", "Chevette", "Opala", "Monza", "Kadett", "Corcel", "Del Rey", "Belina", "Santana"
    )
    private val vehicleColors = listOf(
        "Branco", "Branco perolizado", "Preto", "Prata", "Cinza", "Cinza grafite", "Chumbo",
        "Vermelho", "Vermelho metálico", "Azul", "Azul metálico", "Azul escuro", "Verde",
        "Verde metálico", "Amarelo", "Bege", "Marrom", "Dourado", "Laranja", "Vinho",
        "Roxo", "Prata metálico", "Preto fosco", "Outra cor"
    )

    private fun suggestionField(hint: String, suggestions: List<String>) = AutoCompleteTextView(this).apply {
        this.hint = hint
        setHintTextColor(Color.GRAY)
        setTextColor(white)
        textSize = 15f
        setPadding(13, 10, 13, 10)
        background = shape(panel2, 12)
        threshold = 1
        setAdapter(ArrayAdapter(this@MainActivity, android.R.layout.simple_dropdown_item_1line, suggestions.distinct()))
        setOnFocusChangeListener { _, hasFocus -> if (hasFocus) post { showDropDown() } }
    }

    private fun money(v: Double) = NumberFormat.getCurrencyInstance(Locale("pt", "BR")).format(v)

    private fun todayDate(): String = java.text.SimpleDateFormat("dd/MM/yyyy", Locale("pt", "BR")).format(java.util.Date())


    @Suppress("DEPRECATION")
    override fun onBackPressed() {
        if (screenHistory.isNotEmpty()) {
            val previous = screenHistory.removeAt(screenHistory.lastIndex)
            restoringScreen = true
            when (previous) {
                "home" -> showHome()
                "service_form" -> showForm(editingIndex)
                "service_history" -> showHistory()
                "gallery" -> showGallery()
                "report" -> showReport()
                "service_detail" -> selectedServiceIndex?.let { records.getOrNull(it)?.let { item -> openService(item) } } ?: showHistory()
                "polish_home" -> showPolishHome()
                "polish_form" -> showPolishForm(selectedPolishIndex)
                "polish_history" -> showPolishHistory()
                "polish_detail" -> selectedPolishIndex?.let { polishRecords.getOrNull(it)?.let { item -> openPolish(item) } } ?: showPolishHome()
                else -> showHome()
            }
        } else {
            // Na tela inicial, mantém o comportamento padrão do Android.
            super.onBackPressed()
        }
    }

    private fun showHome() {
        base("Painel")
        root.removeAllViews()
        root.setPadding(dp(12), dp(6), dp(12), dp(16))
        root.addView(BrandArt(), LinearLayout.LayoutParams(-1, dp(125)))
        val banner = android.widget.FrameLayout(this).apply {
            background = GradientDrawable().apply { setColor(Color.BLACK); cornerRadius = dp(16).toFloat(); setStroke(dp(1), Color.rgb(220, 25, 42)) }
            clipToOutline = true
        }
        banner.addView(AutomotiveHeroArt(), android.widget.FrameLayout.LayoutParams(-1, -1))
        root.addView(banner, LinearLayout.LayoutParams(-1, dp(156)).apply { setMargins(0, dp(8), 0, dp(14)) })
        val hero = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(dp(14), dp(14), dp(14), dp(10))
            background = GradientDrawable(GradientDrawable.Orientation.TL_BR, intArrayOf(Color.rgb(42, 13, 20), Color.rgb(10, 10, 14), Color.rgb(24, 24, 30))).apply {
                cornerRadius = dp(18).toFloat(); setStroke(dp(2), Color.rgb(230, 30, 45))
            }
        }
        root.addView(hero, LinearLayout.LayoutParams(-1, -2))
        val amountRow = LinearLayout(this).apply { orientation = LinearLayout.HORIZONTAL; gravity = android.view.Gravity.CENTER_VERTICAL }
        val badge = TextView(this).apply {
            text = "$"; textSize = 32f; typeface = Typeface.DEFAULT_BOLD; gravity = android.view.Gravity.CENTER
            setTextColor(Color.WHITE); background = GradientDrawable(GradientDrawable.Orientation.TL_BR, intArrayOf(Color.rgb(250, 40, 49), Color.rgb(112, 0, 8))).apply { cornerRadius = dp(40).toFloat(); setStroke(dp(1), red) }
        }
        amountRow.addView(badge, LinearLayout.LayoutParams(dp(54), dp(54)).apply { setMargins(0, 0, dp(12), 0) })
        val amount = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL }
        label(amount, "FATURAMENTO EM SERVIÇOS", 10, muted, true)
        label(amount, money(records.sumOf { it.optDouble("value") }), 30, white, true)
        label(amount, "Polimentos: " + money(polishRecords.sumOf { it.optDouble("value") }), 12, red, true)
        amountRow.addView(amount, LinearLayout.LayoutParams(0, -2, 1f)); hero.addView(amountRow)
        hero.addView(View(this).apply { setBackgroundColor(Color.rgb(91, 33, 40)) }, LinearLayout.LayoutParams(-1, dp(1)).apply { setMargins(0, dp(12), 0, dp(8)) })
        val metrics = LinearLayout(this).apply { orientation = LinearLayout.HORIZONTAL }
        fun metric(title: String, value: Int) {
            val cell = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL; gravity = android.view.Gravity.CENTER }
            label(cell, title, 10, muted, true); label(cell, value.toString(), 25, white, true)
            metrics.addView(cell, LinearLayout.LayoutParams(0, -2, 1f))
        }
        metric("SERVIÇOS", records.size); metric("POLIMENTOS", polishRecords.size); metric("FOTOS", records.sumOf { photoCount(it) })
        hero.addView(metrics)
        button(root, if (prefs.getString("draft", null) != null) "＋  CONTINUAR RASCUNHO" else "＋  NOVO SERVIÇO", true) {
            photoMap.keys().asSequence().toList().forEach { photoMap.remove(it) }; showForm()
        }
        label(root, "///   ACESSO RÁPIDO", 16, white, true)
        fun row() = LinearLayout(this).apply { orientation = LinearLayout.HORIZONTAL; root.addView(this) }
        val r1 = row()
        homeTile(r1, "", "Histórico", "Consulte e edite", 0) { showHistory() }
        homeTile(r1, "", "Galeria", "Fotos por serviço", 1) { showGallery() }
        val r2 = row()
        homeTile(r2, "", "Relatórios", "Resumo financeiro", 0) { showReport() }
        homeTile(r2, "", "Novo serviço", "Registrar trabalho", 1) { showForm() }
        val r3 = row()
        homeTile(r3, "", "Polimentos", "Gerenciar", 0) { showPolishHome() }
        homeTile(r3, "", "Novo polimento", "Registrar", 1) { showPolishForm() }
        val backupBox = card(root)
        label(backupBox, "SEGURANÇA DOS DADOS", 11, red, true)
        button(backupBox, "FAZER BACKUP COMPLETO", true) {
            val intent = Intent(Intent.ACTION_CREATE_DOCUMENT).apply { addCategory(Intent.CATEGORY_OPENABLE); type = "application/zip"; putExtra(Intent.EXTRA_TITLE, "Niw_Funilaria_Backup.zip") }
            startActivityForResult(intent, 411)
        }
        button(backupBox, "RESTAURAR BACKUP") {
            val intent = Intent(Intent.ACTION_OPEN_DOCUMENT).apply { addCategory(Intent.CATEGORY_OPENABLE); type = "application/zip"; addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION) }
            startActivityForResult(intent, 412)
        }
        label(root, "ATIVIDADE RECENTE", 13, white, true)
        records.takeLast(3).reversed().forEach { serviceCard(it, true) }
        bottomNav("home")
    }

    private fun dp(n: Int) = (n * resources.displayMetrics.density + 0.5f).toInt()

    private inner class BrandArt : View(this@MainActivity) {
        private val p = android.graphics.Paint(android.graphics.Paint.ANTI_ALIAS_FLAG)
        override fun onDraw(canvas: android.graphics.Canvas) {
            val w = width.toFloat()
            val h = height.toFloat()
            canvas.drawColor(Color.BLACK)
            p.color = Color.rgb(195, 18, 35)
            p.strokeWidth = 2f
            for (i in 0..2) {
                val x = w * .78f + i * 9f
                canvas.drawLine(x, h * .95f, w, h * .12f + i * 9f, p)
            }
            canvas.save()
            canvas.translate(0f, 0f)
            canvas.scale(w / 340f, h / 132f)
            val path = android.graphics.Path().apply {
                moveTo(50f, 39f); cubicTo(86f, 24f, 112f, 3f, 166f, 8f)
                cubicTo(199f, 8f, 217f, 24f, 250f, 28f)
                cubicTo(269f, 30f, 282f, 35f, 290f, 41f)
            }
            p.style = android.graphics.Paint.Style.STROKE
            p.strokeWidth = 3f; p.color = Color.rgb(244, 26, 39)
            canvas.drawPath(path, p)
            p.style = android.graphics.Paint.Style.FILL
            p.textAlign = android.graphics.Paint.Align.CENTER
            p.typeface = Typeface.create("sans-serif-black", Typeface.BOLD_ITALIC)
            p.textSize = 63f
            p.shader = android.graphics.LinearGradient(0f, 27f, 0f, 79f, intArrayOf(Color.WHITE, Color.rgb(150, 157, 169), Color.WHITE), null, android.graphics.Shader.TileMode.CLAMP)
            canvas.drawText("NIW", 170f, 78f, p)
            p.shader = null
            p.color = Color.WHITE; p.textSize = 21f
            canvas.drawText("FUNILARIA E PINTURA", 170f, 103f, p)
            p.typeface = Typeface.DEFAULT_BOLD; p.textSize = 9f
            p.color = Color.LTGRAY
            canvas.drawText("RETOQUES  •  POLIMENTOS  •  SOLDAS", 170f, 122f, p)
            canvas.restore()
        }
    }

    private inner class AutomotiveHeroArt : View(this@MainActivity) {
        private val p = android.graphics.Paint(android.graphics.Paint.ANTI_ALIAS_FLAG or android.graphics.Paint.FILTER_BITMAP_FLAG)
        override fun onDraw(canvas: android.graphics.Canvas) {
            super.onDraw(canvas)
            val sx = width / 700f
            val sy = height / 180f
            canvas.save()
            canvas.scale(sx, sy)
            canvas.drawColor(Color.rgb(5, 5, 8))
            p.shader = android.graphics.LinearGradient(0f, 0f, 700f, 180f,
                intArrayOf(Color.rgb(10, 12, 18), Color.rgb(35, 7, 13), Color.BLACK), null, android.graphics.Shader.TileMode.CLAMP)
            canvas.drawRect(0f, 0f, 700f, 180f, p)
            p.shader = null
            // Faixas de luz vermelha no fundo
            p.style = android.graphics.Paint.Style.STROKE
            p.strokeWidth = 5f
            p.color = Color.rgb(105, 12, 24)
            for (i in 0..5) canvas.drawLine(i * 22f, 0f, i * 22f + 65f, 180f, p)
            for (i in 0..4) canvas.drawLine(420f + i * 45f, 0f, 365f + i * 45f, 180f, p)
            p.style = android.graphics.Paint.Style.FILL
            // reflexo de cabine
            p.shader = android.graphics.LinearGradient(0f, 75f, 0f, 170f,
                intArrayOf(0x00ff263d, 0x88ff172d.toInt(), 0x00ff172d), null, android.graphics.Shader.TileMode.CLAMP)
            canvas.drawRect(0f, 70f, 475f, 180f, p)
            p.shader = null
            // carro esportivo: carroceria
            val body = android.graphics.Path().apply {
                moveTo(28f, 125f); cubicTo(42f, 111f, 83f, 103f, 112f, 98f)
                lineTo(158f, 55f); cubicTo(176f, 38f, 206f, 34f, 260f, 36f)
                lineTo(340f, 43f); cubicTo(375f, 46f, 399f, 68f, 424f, 88f)
                lineTo(457f, 100f); lineTo(477f, 119f); lineTo(468f, 145f)
                lineTo(38f, 145f); close()
            }
            p.shader = android.graphics.LinearGradient(0f, 40f, 0f, 150f,
                intArrayOf(Color.rgb(95, 101, 112), Color.rgb(12, 15, 22), Color.BLACK), null, android.graphics.Shader.TileMode.CLAMP)
            canvas.drawPath(body, p); p.shader = null
            p.style = android.graphics.Paint.Style.STROKE; p.strokeWidth = 3f; p.color = Color.rgb(170, 178, 190)
            canvas.drawPath(body, p)
            // vidros
            val glass = android.graphics.Path().apply {
                moveTo(166f, 57f); lineTo(207f, 43f); lineTo(259f, 45f); lineTo(270f, 91f); lineTo(132f, 91f); close()
            }
            p.style = android.graphics.Paint.Style.FILL
            p.shader = android.graphics.LinearGradient(0f, 42f, 0f, 94f, intArrayOf(Color.rgb(90, 115, 137), Color.rgb(4, 8, 14)), null, android.graphics.Shader.TileMode.CLAMP)
            canvas.drawPath(glass, p); p.shader = null
            p.style = android.graphics.Paint.Style.STROKE; p.strokeWidth = 2f; p.color = Color.rgb(180, 190, 202); canvas.drawPath(glass, p)
            val glass2 = android.graphics.Path().apply { moveTo(278f,45f); lineTo(337f,51f); lineTo(397f,91f); lineTo(286f,91f); close() }
            p.style = android.graphics.Paint.Style.FILL; p.color = Color.rgb(8, 15, 23); canvas.drawPath(glass2,p)
            p.style = android.graphics.Paint.Style.STROKE; p.color = Color.rgb(160,170,185); canvas.drawPath(glass2,p)
            // vincos e faróis
            p.strokeWidth = 3f; p.color = Color.rgb(235, 35, 52); canvas.drawLine(55f,118f,130f,108f,p)
            p.color = Color.WHITE; p.strokeWidth = 4f; canvas.drawLine(398f,105f,450f,113f,p)
            p.color = Color.rgb(255, 35, 48); p.strokeWidth = 2f; canvas.drawLine(410f,112f,453f,119f,p)
            // rodas e aros
            p.style = android.graphics.Paint.Style.FILL; p.color = Color.BLACK
            canvas.drawCircle(130f, 139f, 28f, p); canvas.drawCircle(370f, 139f, 28f, p)
            p.style = android.graphics.Paint.Style.STROKE; p.strokeWidth = 5f; p.color = Color.rgb(135,145,158)
            canvas.drawCircle(130f,139f,19f,p); canvas.drawCircle(370f,139f,19f,p)
            p.strokeWidth = 2f; p.color = Color.rgb(220,225,235)
            for (cx in listOf(130f,370f)) for (ang in 0..4) {
                val rad = ang * Math.PI / 2.5
                canvas.drawLine(cx,139f,(cx+17*Math.cos(rad)).toFloat(),(139+17*Math.sin(rad)).toFloat(),p)
            }
            // névoa / jato de tinta
            p.shader = android.graphics.LinearGradient(450f, 0f, 620f, 0f,
                intArrayOf(0x00ff142b, 0x99ff1830.toInt(), 0x00ff142b), null, android.graphics.Shader.TileMode.CLAMP)
            canvas.drawOval(405f, 18f, 635f, 98f, p); p.shader = null
            // pistola de pintura estilizada
            p.style = android.graphics.Paint.Style.FILL
            p.shader = android.graphics.LinearGradient(540f, 15f, 620f, 72f, intArrayOf(Color.WHITE, Color.rgb(105,115,130), Color.rgb(35,40,48)), null, android.graphics.Shader.TileMode.CLAMP)
            canvas.drawRoundRect(566f, 52f, 660f, 68f, 7f, 7f, p)
            canvas.drawRoundRect(604f, 30f, 628f, 57f, 8f, 8f, p)
            canvas.drawRoundRect(608f, 9f, 624f, 39f, 6f, 6f, p)
            canvas.drawRoundRect(614f, 67f, 630f, 91f, 5f, 5f, p)
            p.shader = null
            p.style = android.graphics.Paint.Style.STROKE; p.strokeWidth = 2f; p.color = Color.rgb(220,225,235)
            canvas.drawRoundRect(566f,52f,660f,68f,7f,7f,p)
            // chamada de impacto
            p.style = android.graphics.Paint.Style.FILL; p.textAlign = android.graphics.Paint.Align.CENTER
            p.typeface = Typeface.create("sans-serif-condensed", Typeface.BOLD_ITALIC)
            p.setShadowLayer(5f, 1f, 2f, Color.BLACK)
            p.textSize = 23f; p.color = Color.WHITE
            canvas.drawText("QUALIDADE", 575f, 119f, p)
            canvas.drawText("EM CADA", 575f, 145f, p)
            p.textSize = 27f; p.color = Color.rgb(255, 45, 60)
            canvas.drawText("DETALHE", 575f, 171f, p)
            p.clearShadowLayer()
            canvas.restore()
        }
    }

    private inner class ActionIcon(private val kind: String, private val selected: Boolean = true) : View(this@MainActivity) {
        private val p = android.graphics.Paint(android.graphics.Paint.ANTI_ALIAS_FLAG)
        override fun onDraw(canvas: android.graphics.Canvas) {
            super.onDraw(canvas)
            canvas.save()
            canvas.scale(width / 44f, height / 44f)
            p.style = android.graphics.Paint.Style.FILL
            p.color = if (selected) Color.rgb(52, 12, 19) else Color.rgb(24, 24, 29)
            canvas.drawRoundRect(0f, 0f, 44f, 44f, 12f, 12f, p)
            p.color = if (selected) Color.rgb(255, 47, 58) else muted
            p.style = android.graphics.Paint.Style.STROKE
            p.strokeWidth = 2.2f
            p.strokeCap = android.graphics.Paint.Cap.ROUND
            p.strokeJoin = android.graphics.Paint.Join.ROUND
            fun line(x: Float, y: Float, xx: Float, yy: Float) { canvas.drawLine(x,y,xx,yy,p) }
            fun rect(l: Float,t: Float,r: Float,b: Float) { canvas.drawRoundRect(l,t,r,b,2f,2f,p) }
            when (kind) {
                "Início" -> { line(10f,22f,22f,11f); line(22f,11f,34f,22f); line(14f,20f,14f,33f); line(14f,33f,30f,33f); line(30f,33f,30f,20f); rect(20f,25f,25f,33f) }
                "Histórico" -> { canvas.drawCircle(22f,22f,10f,p); line(22f,16f,22f,22f); line(22f,22f,27f,25f) }
                "Galeria" -> { rect(11f,13f,33f,31f); line(13f,28f,19f,22f); line(19f,22f,24f,26f); line(24f,26f,29f,20f); canvas.drawCircle(18f,18f,2f,p) }
                "Relatórios" -> { line(11f,32f,33f,32f); line(16f,28f,16f,22f); line(22f,28f,22f,15f); line(28f,28f,28f,19f) }
                "Polimentos" -> { line(22f,11f,25f,20f); line(25f,20f,33f,23f); line(33f,23f,25f,26f); line(25f,26f,22f,34f); line(22f,34f,19f,26f); line(19f,26f,11f,23f); line(11f,23f,19f,20f); line(19f,20f,22f,11f) }
                "Novo serviço" -> { rect(10f,17f,34f,32f); rect(17f,12f,27f,17f); line(10f,23f,34f,23f); rect(20f,21f,24f,26f) }
                "Novo polimento" -> { line(13f,31f,29f,15f); line(22f,12f,25f,18f); line(28f,20f,34f,23f); line(29f,11f,32f,14f) }
                else -> { rect(13f,13f,31f,31f); line(22f,17f,22f,27f); line(17f,22f,27f,22f) }
            }
            canvas.restore()
        }
    }

    private fun homeTile(parent: LinearLayout, icon: String, title: String, subtitle: String, column: Int, action: () -> Unit) {
        val tile = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = android.view.Gravity.CENTER_VERTICAL
            setPadding(dp(10), dp(12), dp(8), dp(12))
            background = GradientDrawable().apply {
                setColor(Color.rgb(25, 25, 30))
                cornerRadius = 15f
                setStroke(1, Color.rgb(48, 48, 55))
            }
            isClickable = true
            isFocusable = true
            setOnClickListener { action() }
        }
        tile.addView(ActionIcon(title), LinearLayout.LayoutParams(dp(38), dp(38)).apply { setMargins(0, 0, dp(8), 0) })
        val textBox = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL }
        label(textBox, title, 14, white, true)
        label(textBox, subtitle, 10, muted)
        tile.addView(textBox, LinearLayout.LayoutParams(0, -2, 1f))
        parent.addView(tile, LinearLayout.LayoutParams(0, -2, 1f).apply {
            setMargins(if (column == 0) 0 else 5, 4, if (column == 0) 5 else 0, 4)
        })
    }

    private fun serviceCard(item: JSONObject, details: Boolean) {
        val box = card(root)
        val row = LinearLayout(this).apply { orientation = LinearLayout.HORIZONTAL; gravity = android.view.Gravity.CENTER_VERTICAL }
        row.addView(TextView(this).apply {
            text = item.optString("model", "Veículo"); textSize = 17f
            typeface = Typeface.DEFAULT_BOLD; setTextColor(white)
        }, LinearLayout.LayoutParams(0, -2, 1f))
        row.addView(TextView(this).apply {
            text = money(item.optDouble("value")); textSize = 15f
            typeface = Typeface.DEFAULT_BOLD; setTextColor(red)
        })
        box.addView(row)
        label(box, item.optString("color") + "  •  " + item.optString("date"), 12, muted)
        if (details) {
            val arr = item.optJSONArray("parts") ?: JSONArray()
            label(box, "Peças: " + (0 until arr.length()).joinToString(", ") { arr.optString(it) }, 13, white)
            if (item.optString("notes").isNotBlank()) label(box, "Observações: " + item.optString("notes"), 13, muted)
            val totalPhotos = photoCount(item)
            if (totalPhotos > 0) label(box, "📷  " + totalPhotos + " foto(s) anexada(s)", 12, red, true)
            val byPart = item.optJSONObject("photosByPart")
            if (byPart != null) for (key in byPart.keys()) { val n = byPart.optJSONArray(key)?.length() ?: 0; if (n > 0) label(box, "• $key: $n foto(s)", 12, muted) }
            button(box, "ABRIR SERVIÇO  /  EDITAR", true) { openService(item) }
        }
    }

    private fun bottomNav(active: String) {
        val nav = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            setPadding(dp(4), dp(5), dp(4), dp(6))
            background = GradientDrawable(GradientDrawable.Orientation.TOP_BOTTOM, intArrayOf(Color.rgb(31, 14, 20), Color.BLACK)).apply { setStroke(dp(1), Color.rgb(125, 24, 36)) }
        }
        listOf("Início" to "home", "Relatórios" to "report", "Galeria" to "gallery", "Histórico" to "history").forEach { item ->
            val selected = active == item.second
            val cell = LinearLayout(this).apply {
                orientation = LinearLayout.VERTICAL
                gravity = android.view.Gravity.CENTER
                setPadding(0, dp(4), 0, dp(4))
                setOnClickListener {
                    when (item.second) {
                        "home" -> showHome()
                        "history" -> showHistory()
                        "gallery" -> showGallery()
                        else -> showReport()
                    }
                }
            }
            cell.addView(ActionIcon(item.first, selected), LinearLayout.LayoutParams(dp(30), dp(30)))
            cell.addView(TextView(this).apply {
                text = item.first; textSize = 11f; gravity = android.view.Gravity.CENTER
                setTextColor(if (selected) red else muted)
            })
            nav.addView(cell, LinearLayout.LayoutParams(0, -2, 1f))
        }
        val scroll = root.parent as? ScrollView
        if (scroll != null) {
            (scroll.parent as? android.view.ViewGroup)?.removeView(scroll)
            val shell = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL; setBackgroundColor(bg) }
            shell.addView(scroll, LinearLayout.LayoutParams(-1, 0, 1f))
            shell.addView(nav, LinearLayout.LayoutParams(-1, -2))
            setContentView(shell)
        } else root.addView(nav)
    }

    private fun openService(item: JSONObject) {
        val boxIndex = records.indexOf(item)
        if (boxIndex < 0) return
        selectedServiceIndex = boxIndex
        base(item.optString("model", "Serviço"), "DETALHES DO SERVIÇO")
        serviceCard(item, false)
        val partList = item.optJSONArray("parts") ?: JSONArray()
        label(root, "PEÇAS TRABALHADAS", 11, red, true)
        label(root, (0 until partList.length()).joinToString(", ") { partList.optString(it) }.ifBlank { "Nenhuma peça informada" }, 14, white)
        if (item.optString("notes").isNotBlank()) {
            label(root, "OBSERVAÇÕES", 11, red, true)
            label(root, item.optString("notes"), 14, white)
        }
        label(root, "FOTOS DO SERVIÇO", 11, red, true)
        val byPart = item.optJSONObject("photosByPart") ?: JSONObject()
        for (part in byPart.keys()) {
            val photos = byPart.optJSONArray(part) ?: JSONArray()
            if (photos.length() == 0) continue
            val section = card(root)
            label(section, part.uppercase(Locale.getDefault()) + " • " + photos.length() + " FOTO(S)", 12, red, true)
            for (i in 0 until photos.length()) {
                val uri = Uri.parse(photos.optString(i))
                val image = ImageView(this).apply {
                    setImageURI(uri); scaleType = ImageView.ScaleType.CENTER_CROP
                    setOnClickListener { openPhoto(uri, item.optString("model") + " • " + part) }
                }
                section.addView(image, LinearLayout.LayoutParams(-1, 210).apply { setMargins(0, 5, 0, 5) })
            }
        }
        button(root, "EDITAR ESTE SERVIÇO", true) { showForm(boxIndex) }
        button(root, "VOLTAR AO HISTÓRICO") { showHistory() }
        bottomNav("history")
    }

    private fun showForm(editIndex: Int? = null) {
        editingIndex = editIndex
        val existing = editIndex?.let { records.getOrNull(it) }
        base(if (existing == null) "Novo serviço" else "Editar serviço", if (existing == null) "Cadastre o veículo, as peças trabalhadas e o valor total." else "Altere os dados, peças e fotos deste serviço.")
        val savedDraft = try { if (existing != null) JSONObject(existing.toString()) else JSONObject(prefs.getString("draft", "{}") ?: "{}") } catch (_: Exception) { JSONObject() }
        // Sempre recarrega as fotos da fonte correta: o serviço em edição ou o rascunho atual.
        photoMap.keys().asSequence().toList().forEach { photoMap.remove(it) }
        val savedPhotos = savedDraft.optJSONObject("photosByPart")
        if (savedPhotos != null) {
            for (key in savedPhotos.keys()) {
                val source = savedPhotos.optJSONArray(key) ?: JSONArray()
                photoMap.put(key, JSONArray(source.toString()))
            }
        }
        val details = card(root)
        label(details, "DADOS DO VEÍCULO", 11, red, true)
        val modelOptions = (vehicleModels + records.map { it.optString("model") } + savedDraft.optString("model")).filter { it.isNotBlank() }.distinct()
        val colorOptions = (vehicleColors + records.map { it.optString("color") } + savedDraft.optString("color")).filter { it.isNotBlank() }.distinct()
        val model = suggestionField("Modelo do veículo (ex.: Gol)", modelOptions)
        val color = suggestionField("Cor do veículo", colorOptions)
        val date = field("Data de entrada (DD/MM/AAAA)").apply {
            inputType = android.text.InputType.TYPE_CLASS_DATETIME or android.text.InputType.TYPE_DATETIME_VARIATION_DATE
        }
        val value = field("Valor total do serviço (R$)").apply {
            inputType = android.text.InputType.TYPE_CLASS_NUMBER or android.text.InputType.TYPE_NUMBER_FLAG_DECIMAL
        }
        model.setText(savedDraft.optString("model"))
        color.setText(savedDraft.optString("color"))
        date.setText(savedDraft.optString("date").ifBlank { if (existing == null) todayDate() else "" })
        value.setText(savedDraft.optString("value"))
        details.addView(model); details.addView(color); details.addView(date); details.addView(value)
        val partsBox = card(root)
        label(partsBox, "PEÇAS TRABALHADAS", 11, red, true)
        label(partsBox, "Marque todas as peças que receberam serviço.", 12, muted)
        val checks = mutableListOf<CheckBox>()
        parts.forEach { part ->
            val cb = CheckBox(this).apply {
                text = part; textSize = 13f; setTextColor(white)
                buttonTintList = android.content.res.ColorStateList.valueOf(red)
            }
            cb.isChecked = savedDraft.optJSONArray("parts")?.let { selected -> (0 until selected.length()).any { selected.optString(it) == part } } ?: false
            checks.add(cb); partsBox.addView(cb)
        }
        val extra = card(root)
        label(extra, "FOTOS POR PEÇA", 11, red, true)
        label(extra, "Marque as peças acima. Cada uma terá seu próprio botão para adicionar fotos.", 12, muted)
        val photoCategories = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL }
        extra.addView(photoCategories)
        fun refreshPhotoCategories() {
            photoCategories.removeAllViews()
            checks.filter { it.isChecked }.forEach { cb ->
                val part = cb.text.toString()
                val category = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL; setPadding(11, 9, 11, 9); background = shape(panel2, 12) }
                label(category, part.uppercase(Locale.getDefault()), 13, white, true)
                label(category, (photoMap.optJSONArray(part)?.length() ?: 0).toString() + " foto(s) nesta peça", 12, muted)
                button(category, "＋  ADICIONAR FOTOS DE $part", true) {
                    pendingPhotoPart = part
                    val intent = Intent(Intent.ACTION_OPEN_DOCUMENT).apply {
                        addCategory(Intent.CATEGORY_OPENABLE); type = "image/*"
                        putExtra(Intent.EXTRA_ALLOW_MULTIPLE, true)
                        addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION or Intent.FLAG_GRANT_PERSISTABLE_URI_PERMISSION)
                    }
                    startActivityForResult(intent, 410)
                }
                if ((photoMap.optJSONArray(part)?.length() ?: 0) > 0) button(category, "REMOVER ÚLTIMA FOTO") {
                    val current = photoMap.optJSONArray(part) ?: JSONArray()
                    if (current.length() > 0) current.remove(current.length() - 1)
                    photoMap.put(part, current)
                    val saved = try { JSONObject(prefs.getString("draft", "{}") ?: "{}") } catch (_: Exception) { JSONObject() }
                    saved.put("photosByPart", JSONObject(photoMap.toString()))
                    prefs.edit().putString("draft", saved.toString()).apply()
                    refreshPhotoCategories()
                }
                photoCategories.addView(category, LinearLayout.LayoutParams(-1, -2).apply { setMargins(0, 5, 0, 5) })
            }
            if (checks.none { it.isChecked }) label(photoCategories, "Nenhuma peça selecionada ainda.", 12, muted)
        }
        checks.forEach { cb -> cb.setOnCheckedChangeListener { _, _ -> refreshPhotoCategories() } }
        refreshPhotoCategories()
        label(extra, "OBSERVAÇÕES", 11, red, true)
        val notes = field("Observações do serviço", false)
        notes.setText(savedDraft.optString("notes"))
        extra.addView(notes)
        fun persistDraft() {
            val draft = JSONObject().apply {
                put("model", model.text.toString())
                put("color", color.text.toString())
                put("date", date.text.toString())
                put("value", value.text.toString())
                put("notes", notes.text.toString())
                put("parts", JSONArray(checks.filter { it.isChecked }.map { it.text.toString() }))
                put("photosByPart", JSONObject(photoMap.toString()))
            }
            prefs.edit().putString("draft", draft.toString()).apply()
        }
        val draftWatcher = object : TextWatcher {
            override fun beforeTextChanged(s: CharSequence?, start: Int, count: Int, after: Int) {}
            override fun onTextChanged(s: CharSequence?, start: Int, before: Int, count: Int) { persistDraft() }
            override fun afterTextChanged(s: Editable?) {}
        }
        model.addTextChangedListener(draftWatcher)
        color.addTextChangedListener(draftWatcher)
        date.addTextChangedListener(draftWatcher)
        value.addTextChangedListener(draftWatcher)
        notes.addTextChangedListener(draftWatcher)
        checks.forEach { cb -> cb.setOnCheckedChangeListener { _, _ -> persistDraft(); refreshPhotoCategories() } }
        refreshPhotoCategories()
        persistDraft()
        button(root, "SALVAR SERVIÇO", true) {
            val amount = value.text.toString().replace(".", "").replace(",", ".").toDoubleOrNull()
            if (model.text.isBlank() || amount == null || amount < 0) {
                Toast.makeText(this, "Informe o modelo e um valor válido.", Toast.LENGTH_LONG).show()
            } else {
                val selected = checks.filter { it.isChecked }.map { it.text.toString() }
                val obj = JSONObject().apply {
                    put("model", model.text.toString().trim())
                    put("color", color.text.toString().trim())
                    put("date", date.text.toString().trim())
                    put("value", amount)
                    put("notes", notes.text.toString().trim())
                    put("parts", JSONArray(selected))
                    put("photosByPart", JSONObject(photoMap.toString()))
                }
                if (editIndex != null && editIndex in records.indices) records[editIndex] = obj else records.add(obj)
                saveRecords()
                prefs.edit().remove("draft").apply()
                editingIndex = null
                photoMap.keys().asSequence().toList().forEach { photoMap.remove(it) }
                Toast.makeText(this, "Serviço salvo com sucesso!", Toast.LENGTH_SHORT).show()
                showHome()
            }
        }
        button(root, "CANCELAR") { prefs.edit().remove("draft").apply(); photoMap.keys().asSequence().toList().forEach { photoMap.remove(it) }; editingIndex = null; showHome() }
    }

    override fun onActivityResult(requestCode: Int, resultCode: Int, data: Intent?) {
        super.onActivityResult(requestCode, resultCode, data)
        if ((requestCode == 411 || requestCode == 412) && resultCode == RESULT_OK && data?.data != null) {
            try { if (requestCode == 411) exportBackup(data.data!!) else importBackup(data.data!!) }
            catch (e: Exception) { Toast.makeText(this, "Falha ao processar backup: ${e.message ?: "arquivo inválido"}", Toast.LENGTH_LONG).show() }
            return
        }
        if (requestCode == 410 && resultCode == RESULT_OK && data != null) {
            try {
                if (pendingPhotoPart.isBlank()) return
                val list = photoMap.optJSONArray(pendingPhotoPart) ?: JSONArray()
                var added = 0
                fun addPhoto(uri: Uri) {
                    try { contentResolver.takePersistableUriPermission(uri, Intent.FLAG_GRANT_READ_URI_PERMISSION) } catch (_: Exception) {}
                    list.put(uri.toString()); added++
                }
                if (data.clipData != null) {
                    val clip = data.clipData!!
                    for (i in 0 until clip.itemCount) addPhoto(clip.getItemAt(i).uri)
                } else if (data.data != null) addPhoto(data.data!!)
                photoMap.put(pendingPhotoPart, list)
                val draft = try { JSONObject(prefs.getString("draft", "{}") ?: "{}") } catch (_: Exception) { JSONObject() }
                draft.put("photosByPart", photoMap)
                prefs.edit().putString("draft", draft.toString()).apply()
                Toast.makeText(this, "$added foto(s) adicionada(s) em $pendingPhotoPart.", Toast.LENGTH_SHORT).show()
                showForm(editingIndex)
            } catch (_: Exception) {
                Toast.makeText(this, "Não foi possível acessar uma das fotos.", Toast.LENGTH_SHORT).show()
            }
        }
    }

    private fun showHistory() {
        base("Histórico", "Pesquise serviços e confira os valores.")
        val search = field("Buscar por veículo, cor ou data")
        val filter = field("Filtrar mês/ano (MM/AAAA) — opcional")
        root.addView(search); root.addView(filter)
        val list = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL }
        root.addView(list)
        fun render() {
            list.removeAllViews()
            val q = search.text.toString().lowercase(Locale.getDefault())
            val m = filter.text.toString().trim()
            val found = records.reversed().filter {
                val text = (it.optString("model") + " " + it.optString("color") + " " + it.optString("date")).lowercase(Locale.getDefault())
                text.contains(q) && (m.isBlank() || it.optString("date").contains(m))
            }
            label(list, found.size.toString() + " serviço(s) encontrado(s)", 12, muted, true)
            if (found.isEmpty()) label(list, "Nenhum resultado para essa busca.", 14, muted)
            found.forEach { serviceCard(it, true) }
        }
        val watcher = object : TextWatcher {
            override fun beforeTextChanged(s: CharSequence?, start: Int, count: Int, after: Int) {}
            override fun onTextChanged(s: CharSequence?, start: Int, before: Int, count: Int) { render() }
            override fun afterTextChanged(s: Editable?) {}
        }
        search.addTextChangedListener(watcher); filter.addTextChangedListener(watcher)
        render()
        bottomNav("history")
    }

    private fun openPhoto(uri: Uri, title: String) {
        val image = ImageView(this).apply {
            setImageURI(uri)
            adjustViewBounds = true
            scaleType = ImageView.ScaleType.FIT_CENTER
            setBackgroundColor(Color.BLACK)
        }
        val dialog = android.app.Dialog(this, android.R.style.Theme_Black_NoTitleBar_Fullscreen)
        val layout = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setBackgroundColor(Color.BLACK)
            setPadding(12, 18, 12, 12)
        }
        val heading = TextView(this).apply {
            text = title + "   ×"
            textSize = 17f
            setTextColor(white)
            setPadding(8, 8, 8, 16)
            setOnClickListener { dialog.dismiss() }
        }
        layout.addView(heading)
        layout.addView(image, LinearLayout.LayoutParams(-1, 0, 1f))
        dialog.setContentView(layout)
        dialog.show()
    }

    private fun showGallery() {
        base("Galeria por serviço", "Abra qualquer foto tocando nela. As imagens ficam separadas por veículo e peça.")
        var count = 0
        records.reversed().forEach { item ->
            val byPart = item.optJSONObject("photosByPart") ?: JSONObject()
            val legacy = item.optJSONArray("photos")
            if (byPart.length() > 0 || (legacy?.length() ?: 0) > 0) {
                val box = card(root)
                label(box, item.optString("model") + " • " + item.optString("date"), 16, white, true)
                for (part in byPart.keys()) {
                    val photos = byPart.optJSONArray(part) ?: JSONArray()
                    if (photos.length() == 0) continue
                    label(box, "$part  •  ${photos.length()} foto(s)", 13, red, true)
                    for (i in 0 until photos.length()) {
                        val uri = Uri.parse(photos.optString(i))
                        val image = ImageView(this).apply {
                            setImageURI(uri)
                            scaleType = ImageView.ScaleType.CENTER_CROP
                            contentDescription = "Abrir foto de $part"
                            setOnClickListener { openPhoto(uri, item.optString("model") + " • " + part) }
                        }
                        box.addView(image, LinearLayout.LayoutParams(-1, 210).apply { setMargins(0, 5, 0, 5) })
                        count++
                    }
                }
                if ((legacy?.length() ?: 0) > 0) {
                    label(box, "Fotos antigas • sem categoria", 12, muted)
                    for (i in 0 until legacy!!.length()) {
                        val uri = Uri.parse(legacy.optString(i))
                        val image = ImageView(this).apply {
                            setImageURI(uri)
                            scaleType = ImageView.ScaleType.CENTER_CROP
                            setOnClickListener { openPhoto(uri, item.optString("model") + " • Foto antiga") }
                        }
                        box.addView(image, LinearLayout.LayoutParams(-1, 210).apply { setMargins(0, 5, 0, 5) })
                        count++
                    }
                }
            }
        }
        if (count == 0) {
            val empty = card(root)
            label(empty, "Sua galeria está vazia", 17, white, true)
            label(empty, "As fotos aparecerão dentro de cada serviço, separadas pelas peças.", 13, muted)
        }
        bottomNav("gallery")
    }

    private fun showReport() {
        base("Relatórios", "Resumo financeiro dos serviços registrados.")
        val month = java.text.SimpleDateFormat("MM/yyyy", Locale.getDefault()).format(java.util.Date())
        val current = records.filter { it.optString("date").contains(month) }
        val box = card(root)
        label(box, "MÊS ATUAL • " + month, 11, red, true)
        label(box, money(current.sumOf { it.optDouble("value") }), 28, white, true)
        label(box, current.size.toString() + " serviço(s) registrado(s)", 13, muted)
        val all = card(root)
        label(all, "ACUMULADO GERAL", 11, red, true)
        label(all, money(records.sumOf { it.optDouble("value") }), 24, white, true)
        label(all, records.size.toString() + " veículo(s)/serviço(s)", 13, muted)
        label(root, "RESUMO POR MÊS", 12, muted, true)
        val grouped = records.groupBy {
            val d = it.optString("date")
            if (d.length >= 7 && d.contains("/")) d.takeLast(7) else "Data não informada"
        }.toSortedMap(compareByDescending { it })
        grouped.forEach { entry ->
            val c = card(root)
            label(c, entry.key, 15, white, true)
            label(c, entry.value.size.toString() + " serviço(s)  •  " + money(entry.value.sumOf { it.optDouble("value") }), 14, red, true)
        }
        bottomNav("report")
    }

    private fun photoCount(item: JSONObject): Int {
        val byPart = item.optJSONObject("photosByPart")
        var total = 0
        if (byPart != null) for (key in byPart.keys()) total += byPart.optJSONArray(key)?.length() ?: 0
        total += item.optJSONArray("photos")?.length() ?: 0
        return total
    }



    // Área independente de polimentos: não mistura dados com os serviços de funilaria.
    private fun showPolishHome() {
        base("Polimentos", "CONTROLE EXCLUSIVO DE POLIMENTOS")
        val box = card(root)
        label(box, "TOTAL EM POLIMENTOS", 11, red, true)
        label(box, money(polishRecords.sumOf { it.optDouble("value") }), 28, white, true)
        label(box, "${polishRecords.size} polimento(s) cadastrado(s)", 12, muted)
        button(root, "＋  CADASTRAR POLIMENTO", true) { showPolishForm() }
        button(root, "◷  HISTÓRICO DE POLIMENTOS") { showPolishHistory() }
        if (polishRecords.isEmpty()) {
            val empty = card(root)
            label(empty, "Nenhum polimento cadastrado", 15, white, true)
            label(empty, "Os registros desta área ficam separados dos serviços.", 12, muted)
        } else polishRecords.takeLast(5).reversed().forEach { polishCard(it, true) }
        button(root, "VOLTAR AO PAINEL") { showHome() }
    }

    private fun polishCard(item: JSONObject, details: Boolean) {
        val box = card(root)
        val row = LinearLayout(this).apply { orientation = LinearLayout.HORIZONTAL; gravity = android.view.Gravity.CENTER_VERTICAL }
        row.addView(TextView(this).apply {
            text = item.optString("model", "Veículo"); textSize = 17f
            typeface = Typeface.DEFAULT_BOLD; setTextColor(white)
        }, LinearLayout.LayoutParams(0, -2, 1f))
        row.addView(TextView(this).apply {
            text = money(item.optDouble("value")); textSize = 15f
            typeface = Typeface.DEFAULT_BOLD; setTextColor(red)
        })
        box.addView(row)
        label(box, item.optString("color") + " • " + item.optString("date"), 12, muted)
        label(box, "Tipo: " + item.optString("polishType"), 13, white)
        if (details && item.optString("notes").isNotBlank()) label(box, "Observações: " + item.optString("notes"), 12, muted)
        if (details) button(box, "ABRIR / EDITAR POLIMENTO", true) { openPolish(item) }
    }

    private fun openPolish(item: JSONObject) {
        val index = polishRecords.indexOf(item)
        if (index < 0) return
        selectedPolishIndex = index
        base(item.optString("model", "Polimento"), "DETALHES DO POLIMENTO")
        polishCard(item, true)
        button(root, "EDITAR POLIMENTO", true) { showPolishForm(index) }
        button(root, "EXCLUIR POLIMENTO") {
            android.app.AlertDialog.Builder(this).setTitle("Excluir polimento?")
                .setMessage("Este registro será removido permanentemente.")
                .setNegativeButton("Cancelar", null)
                .setPositiveButton("Excluir") { _, _ ->
                    polishRecords.removeAt(index); savePolishRecords(); showPolishHistory()
                }.show()
        }
        button(root, "VOLTAR AO HISTÓRICO") { showPolishHistory() }
    }

    private fun showPolishForm(editIndex: Int? = null) {
        selectedPolishIndex = editIndex
        val existing = editIndex?.let { polishRecords.getOrNull(it) }
        base(if (existing == null) "Novo polimento" else "Editar polimento",
            "CADASTRO SIMPLES • DADOS SEPARADOS DOS SERVIÇOS")
        val form = card(root)
        label(form, "DADOS DO VEÍCULO", 11, red, true)
        val model = suggestionField("Modelo do veículo (ex.: Gol)", (vehicleModels + polishRecords.map { it.optString("model") }).filter { it.isNotBlank() }.distinct())
        val color = suggestionField("Cor do veículo", (vehicleColors + polishRecords.map { it.optString("color") }).filter { it.isNotBlank() }.distinct())
        val date = field("Data do polimento (DD/MM/AAAA)").apply {
            inputType = android.text.InputType.TYPE_CLASS_DATETIME or android.text.InputType.TYPE_DATETIME_VARIATION_DATE
        }
        val type = suggestionField("Tipo de polimento", listOf("Polimento comercial", "Polimento técnico", "Polimento de 1 etapa", "Polimento de 2 etapas", "Polimento de 3 etapas", "Espelhamento", "Cristalização", "Outro"))
        val value = field("Preço cobrado (R$)").apply {
            inputType = android.text.InputType.TYPE_CLASS_NUMBER or android.text.InputType.TYPE_NUMBER_FLAG_DECIMAL
        }
        val notes = field("Observações (opcional)", false)
        model.setText(existing?.optString("model") ?: "")
        color.setText(existing?.optString("color") ?: "")
        date.setText(existing?.optString("date") ?: todayDate())
        type.setText(existing?.optString("polishType") ?: "")
        value.setText(existing?.optString("value") ?: "")
        notes.setText(existing?.optString("notes") ?: "")
        listOf(model, color, date, type, value, notes).forEach { form.addView(it) }
        button(root, "SALVAR POLIMENTO", true) {
            val amount = value.text.toString().replace(".", "").replace(",", ".").toDoubleOrNull()
            if (model.text.isBlank() || type.text.isBlank() || amount == null || amount < 0) {
                Toast.makeText(this, "Informe o veículo, o tipo e um preço válido.", Toast.LENGTH_LONG).show()
            } else {
                val obj = JSONObject().apply {
                    put("model", model.text.toString().trim())
                    put("color", color.text.toString().trim())
                    put("date", date.text.toString().trim())
                    put("polishType", type.text.toString().trim())
                    put("value", amount)
                    put("notes", notes.text.toString().trim())
                }
                if (editIndex != null && editIndex in polishRecords.indices) polishRecords[editIndex] = obj else polishRecords.add(obj)
                savePolishRecords()
                Toast.makeText(this, "Polimento salvo!", Toast.LENGTH_SHORT).show()
                showPolishHome()
            }
        }
        button(root, "CANCELAR") { showPolishHome() }
    }

    private fun showPolishHistory() {
        base("Histórico de polimentos", "CONSULTA E EDIÇÃO • SOMENTE POLIMENTOS")
        val search = field("Buscar por veículo, cor ou tipo")
        val filter = field("Filtrar mês/ano (MM/AAAA) — opcional")
        root.addView(search); root.addView(filter)
        val list = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL }
        root.addView(list)
        fun render() {
            list.removeAllViews()
            val q = search.text.toString().lowercase(Locale.getDefault())
            val m = filter.text.toString().trim()
            val found = polishRecords.reversed().filter {
                val text = (it.optString("model") + " " + it.optString("color") + " " + it.optString("date") + " " + it.optString("polishType")).lowercase(Locale.getDefault())
                text.contains(q) && (m.isBlank() || it.optString("date").contains(m))
            }
            label(list, "${found.size} polimento(s) encontrado(s)", 12, muted, true)
            if (found.isEmpty()) label(list, "Nenhum resultado para essa busca.", 14, muted)
            found.forEach { polishCard(it, true) }
        }
        val watcher = object : TextWatcher {
            override fun beforeTextChanged(s: CharSequence?, start: Int, count: Int, after: Int) {}
            override fun onTextChanged(s: CharSequence?, start: Int, before: Int, count: Int) { render() }
            override fun afterTextChanged(s: Editable?) {}
        }
        search.addTextChangedListener(watcher); filter.addTextChangedListener(watcher)
        render()
        button(root, "VOLTAR A POLIMENTOS") { showPolishHome() }
    }

    private fun exportBackup(destination: Uri) {
        val backup = JSONObject().put("format", "niw-funilaria-backup").put("version", 2)
        val photoBytes = linkedMapOf<String, ByteArray>()
        var photoIndex = 0
        fun packPhotos(obj: JSONObject) {
            fun packArray(array: JSONArray?) {
                if (array == null) return
                for (i in 0 until array.length()) {
                    val raw = array.optString(i)
                    if (!raw.startsWith("content://") && !raw.startsWith("file://")) continue
                    val bytes = contentResolver.openInputStream(Uri.parse(raw))?.use { it.readBytes() } ?: continue
                    val entryName = "photos/photo_${++photoIndex}.jpg"
                    photoBytes[entryName] = bytes
                    array.put(i, "backup://"+entryName)
                }
            }
            val byPart = obj.optJSONObject("photosByPart")
            if (byPart != null) for (key in byPart.keys()) packArray(byPart.optJSONArray(key))
            packArray(obj.optJSONArray("photos"))
        }
        val recordsCopy = JSONArray()
        records.forEach { val copy = JSONObject(it.toString()); packPhotos(copy); recordsCopy.put(copy) }
        backup.put("records", recordsCopy)
        val polishCopy = JSONArray()
        polishRecords.forEach { val copy = JSONObject(it.toString()); packPhotos(copy); polishCopy.put(copy) }
        backup.put("polishRecords", polishCopy)
        prefs.getString("draft", null)?.takeIf { it.isNotBlank() }?.let { raw ->
            val draft = JSONObject(raw); packPhotos(draft); backup.put("draft", draft)
        }
        contentResolver.openOutputStream(destination)?.use { output ->
            ZipOutputStream(output).use { zip ->
                zip.putNextEntry(ZipEntry("backup.json")); zip.write(backup.toString().toByteArray(Charsets.UTF_8)); zip.closeEntry()
                photoBytes.forEach { (name, bytes) -> zip.putNextEntry(ZipEntry(name)); zip.write(bytes); zip.closeEntry() }
            }
        } ?: throw Exception("Não foi possível gravar o arquivo")
        Toast.makeText(this, "Backup completo: ${records.size} serviço(s), ${polishRecords.size} polimento(s) e ${photoBytes.size} foto(s).", Toast.LENGTH_LONG).show()
    }

    private fun importBackup(source: Uri) {
        val entries = mutableMapOf<String, ByteArray>()
        contentResolver.openInputStream(source)?.use { input ->
            ZipInputStream(input).use { zip ->
                var entry = zip.nextEntry
                while (entry != null) {
                    if (!entry.isDirectory && (entry.name == "backup.json" || entry.name.startsWith("photos/"))) entries[entry.name] = zip.readBytes()
                    zip.closeEntry(); entry = zip.nextEntry
                }
            }
        } ?: throw Exception("Não foi possível ler o arquivo")
        val json = entries["backup.json"]?.toString(Charsets.UTF_8)?.let { JSONObject(it) } ?: throw Exception("Backup inválido")
        if (json.optString("format") != "niw-funilaria-backup") throw Exception("Arquivo não é um backup da Niw Funilaria")
        val photoDir = File(filesDir, "niw_backup_photos").apply { mkdirs() }
        fun restorePhotos(obj: JSONObject) {
            fun restoreArray(array: JSONArray?) {
                if (array == null) return
                for (i in 0 until array.length()) {
                    val raw = array.optString(i)
                    if (!raw.startsWith("backup://")) continue
                    val name = raw.removePrefix("backup://")
                    val bytes = entries[name] ?: continue
                    val file = File(photoDir, name.substringAfterLast('/'))
                    file.writeBytes(bytes); array.put(i, Uri.fromFile(file).toString())
                }
            }
            val byPart = obj.optJSONObject("photosByPart")
            if (byPart != null) for (key in byPart.keys()) restoreArray(byPart.optJSONArray(key))
            restoreArray(obj.optJSONArray("photos"))
        }
        val imported = json.optJSONArray("records") ?: JSONArray()
        val restored = mutableListOf<JSONObject>()
        for (i in 0 until imported.length()) {
            val item = imported.optJSONObject(i) ?: continue
            restorePhotos(item); restored.add(item)
        }
        records.clear(); records.addAll(restored); saveRecords()
        polishRecords.clear()
        val importedPolishes = json.optJSONArray("polishRecords") ?: JSONArray()
        for (i in 0 until importedPolishes.length()) {
            val item = importedPolishes.optJSONObject(i) ?: continue
            restorePhotos(item); polishRecords.add(item)
        }
        savePolishRecords()
        val draft = json.optJSONObject("draft")
        if (draft != null) { restorePhotos(draft); prefs.edit().putString("draft", draft.toString()).apply() }
        else prefs.edit().remove("draft").apply()
        photoMap.keys().asSequence().toList().forEach { photoMap.remove(it) }
        Toast.makeText(this, "Backup restaurado: ${records.size} serviço(s) e ${polishRecords.size} polimento(s).", Toast.LENGTH_LONG).show()
        showHome()
    }

    private fun loadRecords() {
        try {
            val array = JSONArray(prefs.getString("records", "[]") ?: "[]")
            for (i in 0 until array.length()) records.add(array.getJSONObject(i))
        } catch (_: Exception) { records.clear() }
        try {
            val array = JSONArray(prefs.getString("polish_records", "[]") ?: "[]")
            for (i in 0 until array.length()) polishRecords.add(array.getJSONObject(i))
        } catch (_: Exception) { polishRecords.clear() }
    }

    private fun savePolishRecords() {
        val array = JSONArray()
        polishRecords.forEach { array.put(it) }
        prefs.edit().putString("polish_records", array.toString()).apply()
    }

    private fun saveRecords() {
        val array = JSONArray()
        records.forEach { array.put(it) }
        prefs.edit().putString("records", array.toString()).apply()
    }
}
