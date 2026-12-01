package com.exemplo.cronometro

import android.app.*
import android.content.Context
import android.content.Intent
import android.content.pm.ServiceInfo
import android.graphics.Color
import android.graphics.PixelFormat
import android.graphics.Typeface
import android.graphics.drawable.GradientDrawable
import android.os.*
import android.view.*
import android.widget.*

class FloatingService : Service() {

    private lateinit var wm: WindowManager
    private lateinit var root: LinearLayout
    private lateinit var params: WindowManager.LayoutParams
    private lateinit var tvModo: TextView
    private lateinit var tvTempo: TextView
    private lateinit var btnPlay: Button

    private val handler = Handler(Looper.getMainLooper())
    private var rodando = false
    private var inicio = 0L
    private var acumulado = 0L
    private var modo = 0
    private var tamanho = 30f

    private val nomes = arrayOf("Segundos", "Minutos", "Horas", "Milésimos")

    private val tick = object : Runnable {
        override fun run() {
            atualizar()
            if (rodando) handler.postDelayed(this, 10)
        }
    }

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onCreate() {
        super.onCreate()
        iniciarNotificacao()
        wm = getSystemService(Context.WINDOW_SERVICE) as WindowManager
        criarJanela()
    }

    private fun iniciarNotificacao() {
        val canal = "cronometro"
        val nm = getSystemService(NotificationManager::class.java)
        nm.createNotificationChannel(
            NotificationChannel(canal, "Cronômetro", NotificationManager.IMPORTANCE_LOW)
        )
        val n = Notification.Builder(this, canal)
            .setContentTitle("Cronômetro voador ativo")
            .setSmallIcon(android.R.drawable.ic_menu_recent_history)
            .build()
        if (Build.VERSION.SDK_INT >= 34) {
            startForeground(1, n, ServiceInfo.FOREGROUND_SERVICE_TYPE_SPECIAL_USE)
        } else {
            startForeground(1, n)
        }
    }

    private fun botao(texto: String, acao: () -> Unit): Button {
        return Button(this).apply {
            text = texto
            textSize = 12f
            isAllCaps = false
            minWidth = 0
            minimumWidth = 0
            setPadding(18, 0, 18, 0)
            setOnClickListener { acao() }
        }
    }

    private fun criarJanela() {
        root = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            gravity = Gravity.CENTER
            setPadding(24, 16, 24, 16)
            background = GradientDrawable().apply {
                setColor(Color.parseColor("#CC000000"))
                cornerRadius = 32f
            }
        }

        tvModo = TextView(this).apply {
            setTextColor(Color.LTGRAY)
            textSize = 12f
            gravity = Gravity.CENTER
        }

        tvTempo = TextView(this).apply {
            setTextColor(Color.WHITE)
            typeface = Typeface.MONOSPACE
            textSize = tamanho
            gravity = Gravity.CENTER
        }

        btnPlay = botao("▶") { alternar() }

        val linha1 = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER
            addView(btnPlay)
            addView(botao("⟲") { zerar() })
            addView(botao("Forma") { modo = (modo + 1) % 4; atualizar() })
        }

        val linha2 = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER
            addView(botao("A−") { mudarTamanho(-4f) })
            addView(botao("A+") { mudarTamanho(4f) })
            addView(botao("✕") { stopSelf() })
        }

        root.addView(tvModo)
        root.addView(tvTempo)
        root.addView(linha1)
        root.addView(linha2)

        params = WindowManager.LayoutParams(
            WindowManager.LayoutParams.WRAP_CONTENT,
            WindowManager.LayoutParams.WRAP_CONTENT,
            WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY,
            WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE,
            PixelFormat.TRANSLUCENT
        ).apply {
            gravity = Gravity.TOP or Gravity.START
            x = 100
            y = 300
        }

        // Arrastar pela tela
        var iniX = 0
        var iniY = 0
        var toqueX = 0f
        var toqueY = 0f
        root.setOnTouchListener { _, e ->
            when (e.action) {
                MotionEvent.ACTION_DOWN -> {
                    iniX = params.x; iniY = params.y
                    toqueX = e.rawX; toqueY = e.rawY
                }
                MotionEvent.ACTION_MOVE -> {
                    params.x = iniX + (e.rawX - toqueX).toInt()
                    params.y = iniY + (e.rawY - toqueY).toInt()
                    wm.updateViewLayout(root, params)
                }
            }
            true
        }

        wm.addView(root, params)
        atualizar()
    }

    private fun mudarTamanho(delta: Float) {
        tamanho = (tamanho + delta).coerceIn(14f, 90f)
        tvTempo.textSize = tamanho
    }

    private fun alternar() {
        if (rodando) {
            acumulado += SystemClock.elapsedRealtime() - inicio
            rodando = false
            btnPlay.text = "▶"
            handler.removeCallbacks(tick)
        } else {
            inicio = SystemClock.elapsedRealtime()
            rodando = true
            btnPlay.text = "⏸"
            handler.post(tick)
        }
        atualizar()
    }

    private fun zerar() {
        acumulado = 0L
        inicio = SystemClock.elapsedRealtime()
        atualizar()
    }

    private fun atualizar() {
        val ms = acumulado + if (rodando) SystemClock.elapsedRealtime() - inicio else 0L
        val cs = (ms / 10) % 100
        val seg = (ms / 1000) % 60
        val min = (ms / 60000) % 60
        val hor = ms / 3600000

        tvModo.text = nomes[modo] + ":"
        tvTempo.text = when (modo) {
            0 -> String.format("%02d.%02d", ms / 1000, cs)          // 01.25
            1 -> String.format("%d.%02d.%02d", ms / 60000, seg, cs) // 1.01.25
            2 -> String.format("%d.%d.%02d.%02d", hor, min, seg, cs) // 1.1.01.25
            else -> ms.toString()                                    // milésimos
        }
    }

    override fun onDestroy() {
        handler.removeCallbacks(tick)
        if (::root.isInitialized) wm.removeView(root)
        super.onDestroy()
    }
}
