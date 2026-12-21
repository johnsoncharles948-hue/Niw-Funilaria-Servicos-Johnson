package br.com.niwfunilaria.servicos

import android.app.Activity
import android.os.Bundle
import android.graphics.Color
import android.view.Gravity
import android.view.View
import android.widget.*
import android.content.Context
import org.json.JSONArray
import org.json.JSONObject

class MainActivity : Activity() {
    private val bg = Color.rgb(8, 8, 8)
    private val panel = Color.rgb(25, 25, 25)
    private val red = Color.rgb(229, 57, 53)
    private val white = Color.WHITE
    private val prefs by lazy { getSharedPreferences("niw_servicos", Context.MODE_PRIVATE) }
    private val records = mutableListOf<JSONObject>()
    private lateinit var root: LinearLayout

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        window.statusBarColor = bg
        window.navigationBarColor = bg
        loadRecords()
        showHome()
    }

    private fun base(title: String) {
        root = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(20, 18, 20, 18)
            setBackgroundColor(bg)
        }
        val scroller = ScrollView(this).apply { addView(root) }
        setContentView(scroller)
        label(root, title, 25, red, true)
    }

    private fun label(parent: LinearLayout, value: String, size: Int = 16, color: Int = white, bold: Boolean = false) {
        parent.addView(TextView(this).apply {
            text = value
            textSize = size.toFloat()
            setTextColor(color)
            if (bold) setTypeface(null, android.graphics.Typeface.BOLD)
            setPadding(0, 8, 0, 8)
        })
    }

    private fun button(parent: LinearLayout, value: String, action: () -> Unit) {
        parent.addView(Button(this).apply {
            text = value
            setTextColor(white)
            setBackgroundColor(red)
            setOnClickListener { action() }
        }, LinearLayout.LayoutParams(-1, -2).apply { setMargins(0, 7, 0, 7) })
    }

    private fun field(hint: String): EditText = EditText(this).apply {
        this.hint = hint
        setHintTextColor(Color.LTGRAY)
        setTextColor(white)
        textSize = 16f
        setPadding(12, 8, 12, 8)
        setBackgroundColor(panel)
    }

    private fun showHome() {
        base("NIW FUNILARIA")
        label(root, "Serviços Johnson", 16, Color.LTGRAY)
        label(root, "Resumo dos serviços", 18, white, true)
        label(root, "Total registrado: " + money(records.sumOf { it.optDouble("value") }), 17, red, true)
        label(root, "Veículos cadastrados: ${records.size}", 15, Color.LTGRAY)
        button(root, "+ NOVO SERVIÇO") { showForm() }
        button(root, "HISTÓRICO") { showHistory() }
        button(root, "RELATÓRIO DO MÊS") { showReport() }
        if (records.isEmpty()) label(root, "Nenhum serviço cadastrado ainda.", 14, Color.LTGRAY)
        else records.takeLast(3).reversed().forEach { item ->
            label(root, "${item.optString("model")} • ${item.optString("date")}", 16, white, true)
            label(root, money(item.optDouble("value")), 15, red)
        }
    }

    private fun showForm() {
        base("NOVO SERVIÇO")
        val model = field("Modelo do veículo (ex.: Gol 2018)")
        val color = field("Cor")
        val date = field("Data de entrada (DD/MM/AAAA)")
        val value = field("Valor total do serviço (R$)")
        val notes = field("Observações")
        listOf(model, color, date, value, notes).forEach { root.addView(it, LinearLayout.LayoutParams(-1, -2).apply { setMargins(0, 6, 0, 6) }) }
        label(root, "Peças trabalhadas — selecione todas as aplicáveis", 15, red, true)
        val parts = listOf("Capô", "Teto", "Porta dianteira esquerda", "Porta dianteira direita", "Porta traseira esquerda", "Porta traseira direita", "Para-lama esquerdo", "Para-lama direito", "Para-choque dianteiro", "Para-choque traseiro", "Lateral esquerda", "Lateral direita", "Porta-malas", "Colunas", "Caixa de ar")
        val selected = mutableListOf<String>()
        parts.forEach { part ->
            val cb = CheckBox(this).apply {
                text = part
                setTextColor(white)
                buttonTintList = android.content.res.ColorStateList.valueOf(red)
            }
            cb.setOnCheckedChangeListener { _, checked -> if (checked) selected.add(part) else selected.remove(part) }
            root.addView(cb)
        }
        button(root, "SALVAR SERVIÇO") {
            val amount = value.text.toString().replace(",", ".").toDoubleOrNull()
            if (model.text.isBlank() || amount == null) {
                Toast.makeText(this, "Informe o modelo e um valor válido.", Toast.LENGTH_LONG).show()
            } else {
                val obj = JSONObject().apply {
                    put("model", model.text.toString())
                    put("color", color.text.toString())
                    put("date", date.text.toString())
                    put("value", amount)
                    put("notes", notes.text.toString())
                    put("parts", JSONArray(selected))
                }
                records.add(obj)
                saveRecords()
                Toast.makeText(this, "Serviço salvo!", Toast.LENGTH_SHORT).show()
                showHome()
            }
        }
        button(root, "CANCELAR") { showHome() }
    }

    private fun showHistory() {
        base("HISTÓRICO")
        if (records.isEmpty()) label(root, "Ainda não há serviços.", 15, Color.LTGRAY)
        records.reversed().forEach { item ->
            label(root, item.optString("model"), 18, red, true)
            label(root, "Cor: ${item.optString("color")}   Data: ${item.optString("date")}")
            label(root, "Peças: " + item.optJSONArray("parts")?.let { a -> (0 until a.length()).joinToString(", ") { a.optString(it) } }.orEmpty(), 14, Color.LTGRAY)
            label(root, "Total: " + money(item.optDouble("value")))
            if (item.optString("notes").isNotBlank()) label(root, "Obs.: ${item.optString("notes")}", 14, Color.LTGRAY)
            root.addView(View(this).apply { setBackgroundColor(Color.DKGRAY) }, LinearLayout.LayoutParams(-1, 1))
        }
        button(root, "VOLTAR") { showHome() }
    }

    private fun showReport() {
        base("RELATÓRIO")
        val month = java.text.SimpleDateFormat("MM/yyyy", java.util.Locale.getDefault()).format(java.util.Date())
        val current = records.filter { it.optString("date").contains(month) }
        label(root, "Mês atual: $month", 17, red, true)
        label(root, "Serviços: ${current.size}")
        label(root, "Total: " + money(current.sumOf { it.optDouble("value") }), 21, white, true)
        button(root, "VOLTAR") { showHome() }
    }

    private fun money(v: Double) = java.text.NumberFormat.getCurrencyInstance(java.util.Locale("pt", "BR")).format(v)

    private fun loadRecords() {
        val raw = prefs.getString("records", "[]") ?: "[]"
        val array = JSONArray(raw)
        for (i in 0 until array.length()) records.add(array.getJSONObject(i))
    }

    private fun saveRecords() {
        val array = JSONArray()
        records.forEach { array.put(it) }
        prefs.edit().putString("records", array.toString()).apply()
    }
}
