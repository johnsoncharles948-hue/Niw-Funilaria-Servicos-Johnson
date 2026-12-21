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

class MainActivity : Activity() {
    private val bg = Color.rgb(9, 9, 11)
    private val panel = Color.rgb(25, 25, 29)
    private val panel2 = Color.rgb(36, 36, 41)
    private val red = Color.rgb(229, 57, 53)
    private val white = Color.WHITE
    private val muted = Color.rgb(170, 170, 178)
    private val prefs by lazy { getSharedPreferences("niw_servicos", Context.MODE_PRIVATE) }
    private val records = mutableListOf<JSONObject>()
    private lateinit var root: LinearLayout
    private val selectedPhotos = mutableListOf<String>()
    private val parts = listOf("Capô", "Teto", "Porta dianteira esquerda", "Porta dianteira direita", "Porta traseira esquerda", "Porta traseira direita", "Para-lama esquerdo", "Para-lama direito", "Para-choque dianteiro", "Para-choque traseiro", "Lateral esquerda", "Lateral direita", "Porta-malas", "Colunas", "Caixa de ar")

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        window.statusBarColor = bg
        window.navigationBarColor = bg
        loadRecords()
        showHome()
    }

    private fun base(title: String, subtitle: String = "") {
        root = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(18, 18, 18, 24)
            setBackgroundColor(bg)
        }
        setContentView(ScrollView(this).apply { isFillViewport = true; addView(root) })
        label(root, "NIW  /  FUNILARIA SERVIÇOS JOHNSON", 11, red, true)
        label(root, title, 27, white, true)
        if (subtitle.isNotBlank()) label(root, subtitle, 13, muted)
        root.addView(View(this), LinearLayout.LayoutParams(1, 8))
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

    private fun money(v: Double) = NumberFormat.getCurrencyInstance(Locale("pt", "BR")).format(v)

    private fun showHome() {
        base("Painel", "CONTROLE DE SERVIÇOS • FUNILARIA E PINTURA")
        val summary = card(root)
        label(summary, "VALOR TOTAL REGISTRADO", 11, muted, true)
        label(summary, money(records.sumOf { it.optDouble("value") }), 29, red, true)
        val stats = LinearLayout(this).apply { orientation = LinearLayout.HORIZONTAL }
        val services = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL }
        val photos = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL }
        label(services, "SERVIÇOS", 10, muted, true)
        label(services, records.size.toString(), 23, white, true)
        label(photos, "FOTOS", 10, muted, true)
        label(photos, records.sumOf { it.optJSONArray("photos")?.length() ?: 0 }.toString(), 23, white, true)
        stats.addView(services, LinearLayout.LayoutParams(0, -2, 1f))
        stats.addView(photos, LinearLayout.LayoutParams(0, -2, 1f))
        summary.addView(stats)
        button(root, "+  NOVO SERVIÇO", true) { showForm() }
        val shortcuts = card(root)
        label(shortcuts, "ACESSO RÁPIDO", 11, muted, true)
        button(shortcuts, "Histórico de serviços  ›") { showHistory() }
        button(shortcuts, "Galeria de fotos  ›") { showGallery() }
        button(shortcuts, "Relatórios  ›") { showReport() }
        label(root, "ÚLTIMOS SERVIÇOS", 12, muted, true)
        if (records.isEmpty()) {
            val empty = card(root)
            label(empty, "Nenhum serviço cadastrado", 17, white, true)
            label(empty, "Toque em Novo serviço para começar.", 13, muted)
        } else records.takeLast(3).reversed().forEach { serviceCard(it, false) }
        bottomNav("home")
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
            val photos = item.optJSONArray("photos") ?: JSONArray()
            if (photos.length() > 0) label(box, "📷  " + photos.length() + " foto(s) anexada(s)", 12, red, true)
        }
    }

    private fun bottomNav(active: String) {
        val nav = LinearLayout(this).apply { orientation = LinearLayout.HORIZONTAL; setPadding(0, 10, 0, 0) }
        listOf("Início" to "home", "Histórico" to "history", "Galeria" to "gallery", "Relatórios" to "report").forEach { item ->
            nav.addView(TextView(this).apply {
                text = item.first; gravity = android.view.Gravity.CENTER; textSize = 11f
                typeface = Typeface.DEFAULT_BOLD; setTextColor(if (active == item.second) red else muted)
                setPadding(2, 13, 2, 13)
                setOnClickListener {
                    when (item.second) {
                        "home" -> showHome()
                        "history" -> showHistory()
                        "gallery" -> showGallery()
                        else -> showReport()
                    }
                }
            }, LinearLayout.LayoutParams(0, -2, 1f))
        }
        root.addView(nav)
    }

    private fun showForm() {
        selectedPhotos.clear()
        base("Novo serviço", "Cadastre o veículo, as peças trabalhadas e o valor total.")
        val details = card(root)
        label(details, "DADOS DO VEÍCULO", 11, red, true)
        val model = field("Modelo do veículo (ex.: Gol 2018)")
        val color = field("Cor do veículo")
        val date = field("Data de entrada (DD/MM/AAAA)")
        val value = field("Valor total do serviço (R$)")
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
            checks.add(cb); partsBox.addView(cb)
        }
        val extra = card(root)
        label(extra, "FOTOS E OBSERVAÇÕES", 11, red, true)
        button(extra, "＋  ADICIONAR FOTOS", true) {
            val intent = Intent(Intent.ACTION_OPEN_DOCUMENT).apply {
                addCategory(Intent.CATEGORY_OPENABLE); type = "image/*"
                putExtra(Intent.EXTRA_ALLOW_MULTIPLE, true)
                addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION or Intent.FLAG_GRANT_PERSISTABLE_URI_PERMISSION)
            }
            startActivityForResult(intent, 410)
        }
        val notes = field("Observações do serviço", false)
        extra.addView(notes)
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
                    put("photos", JSONArray(selectedPhotos))
                }
                records.add(obj); saveRecords()
                Toast.makeText(this, "Serviço salvo com sucesso!", Toast.LENGTH_SHORT).show()
                showHome()
            }
        }
        button(root, "CANCELAR") { showHome() }
    }

    override fun onActivityResult(requestCode: Int, resultCode: Int, data: Intent?) {
        super.onActivityResult(requestCode, resultCode, data)
        if (requestCode == 410 && resultCode == RESULT_OK && data != null) {
            try {
                if (data.clipData != null) {
                    val clip = data.clipData!!
                    for (i in 0 until clip.itemCount) {
                        val uri = clip.getItemAt(i).uri
                        contentResolver.takePersistableUriPermission(uri, Intent.FLAG_GRANT_READ_URI_PERMISSION)
                        selectedPhotos.add(uri.toString())
                    }
                } else if (data.data != null) {
                    val uri = data.data!!
                    contentResolver.takePersistableUriPermission(uri, Intent.FLAG_GRANT_READ_URI_PERMISSION)
                    selectedPhotos.add(uri.toString())
                }
                Toast.makeText(this, selectedPhotos.size.toString() + " foto(s) selecionada(s).", Toast.LENGTH_SHORT).show()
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

    private fun showGallery() {
        base("Galeria", "Fotos anexadas aos serviços cadastrados.")
        var count = 0
        records.reversed().forEach { item ->
            val photos = item.optJSONArray("photos") ?: JSONArray()
            if (photos.length() > 0) {
                val box = card(root)
                label(box, item.optString("model") + " • " + item.optString("date"), 14, white, true)
                for (i in 0 until photos.length()) {
                    try {
                        val image = ImageView(this).apply {
                            setImageURI(Uri.parse(photos.optString(i)))
                            scaleType = ImageView.ScaleType.CENTER_CROP
                        }
                        box.addView(image, LinearLayout.LayoutParams(-1, 210).apply { setMargins(0, 5, 0, 5) })
                        count++
                    } catch (_: Exception) { label(box, "Foto indisponível", 12, muted) }
                }
            }
        }
        if (count == 0) {
            val empty = card(root)
            label(empty, "Sua galeria está vazia", 17, white, true)
            label(empty, "As fotos adicionadas no cadastro aparecerão aqui.", 13, muted)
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

    private fun loadRecords() {
        try {
            val array = JSONArray(prefs.getString("records", "[]") ?: "[]")
            for (i in 0 until array.length()) records.add(array.getJSONObject(i))
        } catch (_: Exception) { records.clear() }
    }

    private fun saveRecords() {
        val array = JSONArray()
        records.forEach { array.put(it) }
        prefs.edit().putString("records", array.toString()).apply()
    }
}
