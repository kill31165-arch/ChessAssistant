package com.example.chessassistant

import android.app.Activity
import android.os.Bundle
import android.graphics.Typeface
import android.view.Gravity
import android.widget.*
import android.graphics.Color
import android.view.ViewGroup
import java.io.File
import java.util.concurrent.Executors

class MainActivity : Activity() {
    private val executor = Executors.newSingleThreadExecutor()
    private lateinit var fenInput: EditText
    private lateinit var depthBar: SeekBar
    private lateinit var depthLabel: TextView
    private lateinit var boardText: TextView
    private lateinit var resultText: TextView
    private lateinit var analyzeButton: Button

    private val startFen = "rnbqkbnr/pppppppp/8/8/8/8/PPPPPPPP/RNBQKBNR w KQkq - 0 1"

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        buildUi()
        fenInput.setText(startFen)
        renderBoard(startFen)
    }

    private fun buildUi() {
        val scroll = ScrollView(this)
        val root = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(22, 24, 22, 24)
            setBackgroundColor(Color.rgb(247, 247, 243))
        }
        scroll.addView(root)
        setContentView(scroll)

        val title = TextView(this).apply {
            text = "♟ Chess Assistant"
            textSize = 27f
            setTextColor(Color.rgb(30, 45, 38))
            typeface = Typeface.DEFAULT_BOLD
        }
        root.addView(title)

        val subtitle = TextView(this).apply {
            text = "Локальный анализ позиций с помощью Stockfish"
            textSize = 14f
            setTextColor(Color.DKGRAY)
            setPadding(0, 5, 0, 18)
        }
        root.addView(subtitle)

        root.addView(label("Позиция (FEN)"))
        fenInput = EditText(this).apply {
            setTextSize(13f)
            setSingleLine(false)
            minLines = 2
            maxLines = 3
            inputType = android.text.InputType.TYPE_CLASS_TEXT
            setTextColor(Color.BLACK)
            setBackgroundColor(Color.WHITE)
            setPadding(12, 10, 12, 10)
        }
        root.addView(fenInput, matchWrap())

        val showButton = Button(this).apply {
            text = "Показать позицию"
            setOnClickListener { renderBoard(fenInput.text.toString().trim()) }
        }
        root.addView(showButton, matchWrap())

        boardText = TextView(this).apply {
            textSize = 26f
            typeface = Typeface.MONOSPACE
            gravity = Gravity.CENTER
            setTextColor(Color.rgb(35, 40, 35))
            setBackgroundColor(Color.rgb(232, 229, 215))
            setPadding(8, 14, 8, 14)
        }
        val boardParams = matchWrap()
        boardParams.setMargins(0, 10, 0, 16)
        root.addView(boardText, boardParams)

        root.addView(label("Глубина анализа:"))
        depthLabel = TextView(this).apply { text = "16"; textSize = 16f }
        root.addView(depthLabel)
        depthBar = SeekBar(this).apply {
            max = 30
            progress = 16
            setOnSeekBarChangeListener(object : SeekBar.OnSeekBarChangeListener {
                override fun onProgressChanged(s: SeekBar?, p: Int, user: Boolean) {
                    val d = p.coerceAtLeast(1)
                    depthLabel.text = d.toString()
                }
                override fun onStartTrackingTouch(s: SeekBar?) {}
                override fun onStopTrackingTouch(s: SeekBar?) {}
            })
        }
        root.addView(depthBar, matchWrap())

        analyzeButton = Button(this).apply {
            text = "АНАЛИЗИРОВАТЬ"
            setOnClickListener { analyze() }
        }
        root.addView(analyzeButton, matchWrap())

        resultText = TextView(this).apply {
            text = "Результат анализа появится здесь."
            textSize = 17f
            setTextColor(Color.rgb(25, 45, 35))
            setPadding(12, 16, 12, 16)
            setBackgroundColor(Color.WHITE)
        }
        val resultParams = matchWrap()
        resultParams.setMargins(0, 14, 0, 8)
        root.addView(resultText, resultParams)

        val note = TextView(this).apply {
            text = "Подсказка: вставь FEN из своего разбора партии. Для работы нужен совместимый исполняемый файл Stockfish в assets."
            textSize = 12f
            setTextColor(Color.DKGRAY)
            setPadding(0, 10, 0, 0)
        }
        root.addView(note)
    }

    private fun label(s: String) = TextView(this).apply {
        text = s
        textSize = 15f
        typeface = Typeface.DEFAULT_BOLD
        setTextColor(Color.rgb(40, 50, 45))
        setPadding(0, 8, 0, 6)
    }

    private fun matchWrap() = LinearLayout.LayoutParams(
        ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT
    )

    private fun renderBoard(fen: String) {
        try {
            val placement = fen.trim().split(Regex("\\s+"))[0]
            val rows = placement.split("/")
            require(rows.size == 8)
            val symbols = mapOf(
                'K' to "♔", 'Q' to "♕", 'R' to "♖", 'B' to "♗", 'N' to "♘", 'P' to "♙",
                'k' to "♚", 'q' to "♛", 'r' to "♜", 'b' to "♝", 'n' to "♞", 'p' to "♟"
            )
            val out = StringBuilder("   a  b  c  d  e  f  g  h\n")
            rows.forEachIndexed { index, row ->
                val expanded = mutableListOf<Char>()
                row.forEach { ch ->
                    if (ch.isDigit()) repeat(ch.digitToInt()) { expanded.add('.') }
                    else expanded.add(ch)
                }
                require(expanded.size == 8)
                out.append(8 - index).append(" ")
                expanded.forEachIndexed { col, ch ->
                    val piece = symbols[ch] ?: if (ch == '.') "·" else throw IllegalArgumentException()
                    out.append(piece).append(" ")
                }
                out.append(8 - index).append("\n")
            }
            out.append("   a  b  c  d  e  f  g  h")
            boardText.text = out.toString()
        } catch (_: Exception) {
            boardText.text = "Некорректный FEN. Проверь запись позиции."
        }
    }

    private fun analyze() {
        val fen = fenInput.text.toString().trim()
        if (fen.split(Regex("\\s+")).size < 4) {
            resultText.text = "Пожалуйста, введи корректный FEN."
            return
        }
        analyzeButton.isEnabled = false
        resultText.text = "Stockfish анализирует позицию…"
        val depth = depthBar.progress.coerceAtLeast(1)
        executor.execute {
            val output = try {
                runStockfish(fen, depth)
            } catch (e: Exception) {
                "Не удалось запустить Stockfish.\n\n${e.message ?: "Проверь, что движок добавлен в assets."}"
            }
            runOnUiThread {
                resultText.text = output
                analyzeButton.isEnabled = true
            }
        }
    }

    private fun runStockfish(fen: String, depth: Int): String {
        val assetName = "stockfish-arm64"
        val engineFile = File(filesDir, "stockfish")
        if (!engineFile.exists()) {
            assets.open(assetName).use { input ->
                engineFile.outputStream().use { output -> input.copyTo(output) }
            }
            engineFile.setExecutable(true, true)
        }
        if (!engineFile.canExecute()) throw IllegalStateException("Файл движка не имеет права на запуск.")
        val process = ProcessBuilder(engineFile.absolutePath)
            .redirectErrorStream(true)
            .start()
        val writer = process.outputStream.bufferedWriter()
        val reader = process.inputStream.bufferedReader()

        fun send(command: String) {
            writer.write(command)
            writer.newLine()
            writer.flush()
        }
        fun readUntil(token: String, timeoutLines: Int = 100000): List<String> {
            val lines = mutableListOf<String>()
            repeat(timeoutLines) {
                val line = reader.readLine() ?: return lines
                lines.add(line)
                if (line.contains(token)) return lines
            }
            return lines
        }

        try {
            send("uci")
            readUntil("uciok")
            send("isready")
            readUntil("readyok")
            send("position fen $fen")
            send("go depth $depth")
            val lines = readUntil("bestmove")
            send("quit")
            val best = lines.lastOrNull { it.startsWith("bestmove ") } ?: "bestmove не найден"
            val info = lines.lastOrNull { it.startsWith("info ") && it.contains(" score ") }
            val score = info?.let {
                val cp = Regex("""score cp (-?\d+)""").find(it)?.groupValues?.get(1)
                val mate = Regex("""score mate (-?\d+)""").find(it)?.groupValues?.get(1)
                when {
                    mate != null -> "Мат: ${mate} (со стороны текущего игрока)"
                    cp != null -> {
                        val value = cp.toInt() / 100.0
                        "Оценка: ${"%.2f".format(java.util.Locale.US, value)} пешки (со стороны текущего игрока)"
                    }
                    else -> "Оценка недоступна"
                }
            } ?: "Оценка недоступна"
            val pv = info?.let { Regex("""\bpv (.+)$""").find(it)?.groupValues?.get(1) }
            return buildString {
                appendLine("Лучший ход: ${best.removePrefix("bestmove ").substringBefore(" ")}")
                appendLine(score)
                if (!pv.isNullOrBlank()) append("Вариант: $pv")
                else append("Линия анализа не получена.")
            }
        } finally {
            try { process.destroy() } catch (_: Exception) {}
        }
    }

    override fun onDestroy() {
        executor.shutdownNow()
        super.onDestroy()
    }
}
