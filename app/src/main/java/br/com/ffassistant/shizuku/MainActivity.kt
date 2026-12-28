package br.com.ffassistant.shizuku

import android.app.Activity
import android.content.Intent
import android.graphics.Color
import android.graphics.Typeface
import android.graphics.drawable.GradientDrawable
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Bundle
import android.provider.Settings
import android.view.Gravity
import android.view.View
import android.view.ViewGroup
import android.widget.Button
import android.widget.LinearLayout
import android.widget.SeekBar
import android.widget.TextView
import android.widget.Toast
import android.app.AlertDialog
import android.os.Handler
import android.os.Looper
import java.net.HttpURLConnection
import java.net.URL
import org.json.JSONObject
import rikka.shizuku.Shizuku

class MainActivity : Activity() {

    companion object {
        private const val REQUEST_SHIZUKU_PERMISSION = 1001
        private const val FREE_FIRE_PACKAGE = "com.dts.freefireth"
        private const val FREE_FIRE_MAX_PACKAGE = "com.dts.freefiremax"
        private const val SHIZUKU_PACKAGE = "moe.shizuku.privileged.api"
    }

    private lateinit var root: LinearLayout
    private lateinit var gameStatus: TextView
    private lateinit var shizukuStatus: TextView

    private val permissionResultListener =
        Shizuku.OnRequestPermissionResultListener { requestCode, grantResult ->
            if (requestCode == REQUEST_SHIZUKU_PERMISSION) {
                shizukuStatus.text = if (grantResult == PackageManager.PERMISSION_GRANTED) {
                    "Shizuku conectado e autorizado para o FF Assistant."
                } else {
                    "A autorização não foi concedida. Você pode tentar novamente."
                }
            }
        }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        Shizuku.addRequestPermissionResultListener(permissionResultListener)
        showHome()
        checkForUpdates()
    }

    override fun onResume() {
        super.onResume()
        if (::gameStatus.isInitialized && ::shizukuStatus.isInitialized) refreshStatuses()
    }

    override fun onDestroy() {
        Shizuku.removeRequestPermissionResultListener(permissionResultListener)
        super.onDestroy()
    }


    private fun checkForUpdates(showUpToDate: Boolean = false) {
        Thread {
            try {
                val connection = (URL("https://raw.githubusercontent.com/joaocac64-ui/FF-Assistant-Shizuku/main/latest.json").openConnection() as HttpURLConnection).apply {
                    connectTimeout = 7000
                    readTimeout = 7000
                    requestMethod = "GET"
                }
                val data = connection.inputStream.bufferedReader().use { it.readText() }
                connection.disconnect()
                val latest = JSONObject(data)
                val latestCode = latest.optInt("versionCode", 0)
                val latestName = latest.optString("versionName", "mais recente")
                val downloadUrl = latest.optString("downloadUrl", "")
                val currentCode = packageManager.getPackageInfo(packageName, 0).longVersionCode.toInt()
                Handler(Looper.getMainLooper()).post {
                    if (latestCode > currentCode && downloadUrl.startsWith("https://")) {
                        AlertDialog.Builder(this)
                            .setTitle("Atualização disponível")
                            .setMessage("A versão $latestName está disponível. O FF Assistant vai baixar a atualização aqui mesmo e abrir a instalação do Android. Nenhum site será aberto.")
                            .setNegativeButton("Depois", null)
                            .setPositiveButton("Atualizar agora") { _, _ ->
                                downloadAndInstallUpdate(downloadUrl, latestName)
                            }
                            .show()
                    } else if (showUpToDate && latestCode <= currentCode) {
                        Toast.makeText(this, "Seu FF Assistant já está atualizado.", Toast.LENGTH_LONG).show()
                    } else if (showUpToDate) {
                        Toast.makeText(this, "Link de atualização inválido.", Toast.LENGTH_LONG).show()
                    }
                }
            } catch (_: Exception) {
                if (showUpToDate) Handler(Looper.getMainLooper()).post {
                    Toast.makeText(this, "Não foi possível verificar atualizações. Confira sua internet.", Toast.LENGTH_LONG).show()
                }
            }
        }.start()
    }

    private fun downloadAndInstallUpdate(downloadUrl: String, versionName: String) {
        if (android.os.Build.VERSION.SDK_INT >= android.os.Build.VERSION_CODES.O &&
            !packageManager.canRequestPackageInstalls()) {
            AlertDialog.Builder(this)
                .setTitle("Permitir atualização")
                .setMessage("Autorize o FF Assistant a instalar a própria atualização. Depois volte ao aplicativo e toque em Atualizar agora novamente.")
                .setNegativeButton("Cancelar", null)
                .setPositiveButton("Abrir permissão") { _, _ ->
                    startActivity(Intent(Settings.ACTION_MANAGE_UNKNOWN_APP_SOURCES, Uri.parse("package:$packageName")))
                }
                .show()
            return
        }

        val progress = android.app.ProgressDialog(this).apply {
            setTitle("Atualizando FF Assistant")
            setMessage("Baixando a versão $versionName…")
            setProgressStyle(android.app.ProgressDialog.STYLE_HORIZONTAL)
            isIndeterminate = true
            setCancelable(false)
            show()
        }

        Thread {
            try {
                val connection = (URL(downloadUrl).openConnection() as HttpURLConnection).apply {
                    connectTimeout = 15000
                    readTimeout = 30000
                    instanceFollowRedirects = true
                    requestMethod = "GET"
                }
                connection.connect()
                if (connection.responseCode !in 200..299) {
                    throw IllegalStateException("Falha no download: HTTP ${connection.responseCode}")
                }
                val total = connection.contentLengthLong
                val installer = packageManager.packageInstaller
                val params = android.content.pm.PackageInstaller.SessionParams(
                    android.content.pm.PackageInstaller.SessionParams.MODE_FULL_INSTALL
                ).apply {
                    setAppPackageName(packageName)
                    if (total > 0) setSize(total)
                }
                val sessionId = installer.createSession(params)
                installer.openSession(sessionId).use { session ->
                    connection.inputStream.use { input ->
                        session.openWrite("ff-assistant-update.apk", 0, total).use { output ->
                            val buffer = ByteArray(64 * 1024)
                            var copied = 0L
                            while (true) {
                                val count = input.read(buffer)
                                if (count < 0) break
                                output.write(buffer, 0, count)
                                copied += count
                                if (total > 0) {
                                    val percent = ((copied * 100) / total).toInt().coerceIn(0, 100)
                                    Handler(Looper.getMainLooper()).post {
                                        progress.isIndeterminate = false
                                        progress.progress = percent
                                    }
                                }
                            }
                            session.fsync(output)
                        }
                    }
                    val callback = Intent(this, UpdateInstallReceiver::class.java)
                    val pendingFlags = android.app.PendingIntent.FLAG_UPDATE_CURRENT or
                        if (android.os.Build.VERSION.SDK_INT >= 31) android.app.PendingIntent.FLAG_MUTABLE else 0
                    val pending = android.app.PendingIntent.getBroadcast(this, sessionId, callback, pendingFlags)
                    session.commit(pending.intentSender)
                }
                connection.disconnect()
                Handler(Looper.getMainLooper()).post {
                    progress.dismiss()
                    Toast.makeText(this, "Download concluído. O Android vai abrir a instalação.", Toast.LENGTH_LONG).show()
                }
            } catch (error: Exception) {
                Handler(Looper.getMainLooper()).post {
                    progress.dismiss()
                    AlertDialog.Builder(this)
                        .setTitle("Não foi possível atualizar")
                        .setMessage("O download ou a preparação da instalação falhou. Verifique a internet e tente novamente. Detalhe: ${error.message ?: "erro desconhecido"}")
                        .setPositiveButton("OK", null)
                        .show()
                }
            }
        }.start()
    }

    private fun baseLayout(): LinearLayout = LinearLayout(this).apply {
        orientation = LinearLayout.VERTICAL
        gravity = Gravity.CENTER_HORIZONTAL
        setPadding(28, 30, 28, 24)
    }

    private fun params(): LinearLayout.LayoutParams =
        LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT).apply {
            bottomMargin = 10
        }

    private fun label(value: String, size: Float = 16f): TextView = TextView(this).apply {
        text = value
        textSize = size
        gravity = Gravity.CENTER
        setPadding(0, 8, 0, 8)
    }

    private fun button(value: String, action: () -> Unit): Button =
        Button(this).apply {
            text = value
            setOnClickListener { action() }
        }

    private fun showHome() {
        root = baseLayout()
        root.addView(label("FF Assistant", 28f), params())
        root.addView(label("Escolha uma opção para começar.", 16f), params())
        root.addView(button("Configurações dos auxílios") { showSettings() }, params())
        gameStatus = label("")
        root.addView(gameStatus, params())
        root.addView(button("Abrir Free Fire") { openFreeFire() }, params())
        shizukuStatus = label("")
        root.addView(shizukuStatus, params())
        root.addView(button("Conectar / autorizar Shizuku") { connectToShizuku() }, params())
        root.addView(button("Abrir aplicativo Shizuku") { openShizukuManager() }, params())
        root.addView(button("Atualizar status") { refreshStatuses() }, params())
        root.addView(button("Verificar atualizações") { checkForUpdates(showUpToDate = true) }, params())
        root.addView(label("O painel flutuante mostra informações do aparelho. Não altera a mira nem modifica o jogo.", 13f), params())
        setContentView(root)
        refreshStatuses()
    }

    private fun showSettings() {
        root = baseLayout()
        root.addView(label("Configurações dos auxílios", 24f), params())
        root.addView(label("Deslize para cima para ver todas as opções.", 13f), params())
        root.addView(label("Painel flutuante", 18f), params())
        root.addView(label("Mostra informações do aparelho por cima de outros aplicativos. Você pode fechar o painel quando quiser.", 14f), params())
        root.addView(button("Ativar painel flutuante") { enableFloatingPanel() }, params())
        root.addView(label("Taxa de atualização da tela", 18f), params())
        root.addView(label(refreshRateDescription(), 14f), params())
        root.addView(button("Verificar compatibilidade de 120 Hz") {
            Toast.makeText(this, refreshRateDescription(), Toast.LENGTH_LONG).show()
        }, params())
        root.addView(label("Atenção: 120 Hz da tela não significa 120 FPS dentro do Free Fire. O jogo e o aparelho precisam oferecer suporte.", 13f), params())
        root.addView(label("Menu de texturas do painel", 18f), params())
        root.addView(label("Escolha uma aparência para o painel do FF Assistant.", 14f), params())
        root.addView(button("Textura: Carbono") { applyPanelTheme("carbono", "Carbono") }, params())
        root.addView(button("Textura: Neon") { applyPanelTheme("neon", "Neon") }, params())
        root.addView(button("Textura: Gelo") { applyPanelTheme("gelo", "Gelo") }, params())
        root.addView(button("Textura: Fogo") { applyPanelTheme("fogo", "Fogo") }, params())
        root.addView(label("Toque em uma opção para aplicar e receber a confirmação.", 12f), params())
        root.addView(label("Desempenho", 18f), params())
        root.addView(label("O painel informa temperatura da bateria e estado térmico do Android quando o aparelho disponibiliza esses dados. Não força desempenho nem altera arquivos do jogo.", 14f), params())
        root.addView(button("Catálogo visual") { showCatalog() }, params())
        root.addView(button("Treino de mira e sensibilidade") { showAimTraining() }, params())
        root.addView(button("Bolinha de auxílio visual") { showAimDotSettings() }, params())
        root.addView(button("Voltar") { showHome() }, params())
        setContentView(android.widget.ScrollView(this).apply {
            isFillViewport = true
            addView(root)
        })
    }

    private fun catalogCard(title: String, tag: String, description: String, startColor: String, endColor: String, action: () -> Unit) {
        val card = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(20, 18, 20, 18)
            background = GradientDrawable(GradientDrawable.Orientation.TL_BR,
                intArrayOf(Color.parseColor(startColor), Color.parseColor(endColor))).apply {
                cornerRadius = 24f
                setStroke(1, Color.parseColor("#557FFFFFF"))
            }
            isClickable = true
            isFocusable = true
            setOnClickListener { action() }
        }
        card.addView(TextView(this).apply {
            text = tag.uppercase(); textSize = 10f; setTextColor(Color.WHITE)
            typeface = Typeface.DEFAULT_BOLD; letterSpacing = 0.12f
        })
        card.addView(TextView(this).apply {
            text = title; textSize = 21f; setTextColor(Color.WHITE)
            typeface = Typeface.create("sans-serif-black", Typeface.BOLD)
            setPadding(0, 8, 0, 5)
        })
        card.addView(TextView(this).apply {
            text = description; textSize = 13f; setTextColor(Color.parseColor("#E8EDF7"))
        })
        root.addView(card, params().apply { bottomMargin = 14 })
    }

    private fun showCatalog() {
        root = baseLayout()
        root.setPadding(22, 26, 22, 24)
        root.setBackgroundColor(Color.parseColor("#0B1020"))
        root.addView(label("CATÁLOGO VISUAL", 25f).apply {
            setTextColor(Color.WHITE); typeface = Typeface.create("sans-serif-black", Typeface.BOLD)
        }, params())
        root.addView(label("Escolha um estilo e veja a proposta visual. Catálogo demonstrativo de conceitos para o FF Assistant.", 14f).apply {
            setTextColor(Color.parseColor("#B9C4D8"))
        }, params())
        catalogCard("Neon urbano", "Destaque • brilho e contraste", "Visual escuro com detalhes luminosos em azul e roxo.", "#172554", "#6D28D9") {
            showCatalogDetail("Neon urbano", "Azul elétrico, roxo e contraste alto", "Uma proposta futurista para personalizar a aparência do painel do FF Assistant.")
        }
        catalogCard("Gelo ártico", "Frio • visual limpo", "Tons de azul-claro, branco e efeitos cristalinos.", "#164E63", "#2563EB") {
            showCatalogDetail("Gelo ártico", "Azul-claro, branco e brilho suave", "Uma proposta fria e limpa, inspirada em gelo e tecnologia.")
        }
        catalogCard("Fogo intenso", "Quente • energia", "Degradê vermelho e laranja com aparência de calor.", "#7F1D1D", "#EA580C") {
            showCatalogDetail("Fogo intenso", "Vermelho, laranja e tons escuros", "Uma proposta marcante com cores quentes para o painel.")
        }
        catalogCard("Carbono tático", "Minimalista • discreto", "Preto, grafite e textura visual inspirada em fibra de carbono.", "#111827", "#374151") {
            showCatalogDetail("Carbono tático", "Preto e grafite", "Uma proposta discreta e minimalista para quem prefere menos brilho.")
        }
        root.addView(label("Importante: estas são prévias de estilo do aplicativo. Não são skins do Free Fire e não modificam personagens, roupas ou arquivos do jogo.", 12f).apply {
            setTextColor(Color.parseColor("#FCDFA5"))
        }, params())
        root.addView(button("Voltar às configurações") { showSettings() }, params())
        setContentView(root)
    }

    private fun showCatalogDetail(name: String, palette: String, description: String) {
        root = baseLayout()
        root.setBackgroundColor(Color.parseColor("#0B1020"))
        root.addView(label(name, 27f).apply { setTextColor(Color.WHITE); typeface = Typeface.DEFAULT_BOLD }, params())
        root.addView(label(palette, 15f).apply { setTextColor(Color.parseColor("#9FB5D9")) }, params())
        root.addView(label(description, 16f).apply { setTextColor(Color.WHITE) }, params())
        root.addView(label("Estado: conceito visual demonstrativo. Ainda não há pacote externo para baixar nem aplicação de textura no Free Fire.", 13f).apply {
            setTextColor(Color.parseColor("#FCDFA5"))
        }, params())
        root.addView(button("Voltar ao catálogo") { showCatalog() }, params())
        root.addView(button("Voltar às configurações") { showSettings() }, params())
        setContentView(root)
    }


    private fun showAimDotSettings() {
        val prefs = getSharedPreferences("ff_assistant", MODE_PRIVATE)
        val enabled = prefs.getBoolean("aim_dot_enabled", false)
        root = baseLayout()
        root.setBackgroundColor(Color.parseColor("#0B1020"))
        root.addView(label("BOLINHA DE AUXÍLIO VISUAL", 22f).apply {
            setTextColor(Color.WHITE)
            typeface = Typeface.create("sans-serif-black", Typeface.BOLD)
        }, params())
        root.addView(label("Um ponto fixo na tela que serve apenas como referência visual. Ele não acompanha inimigos, não move a mira e não dispara pelo jogador.", 14f).apply {
            setTextColor(Color.parseColor("#D1D9E8"))
        }, params())
        val locked = prefs.getBoolean("aim_dot_locked", false)
        root.addView(label(
            if (!enabled) "Status: desativada"
            else if (locked) "Status: ativada — posição TRAVADA 🔒"
            else "Status: ativada — posição LIVRE 🔓"
        ).apply {
            setTextColor(if (enabled) Color.rgb(120, 230, 170) else Color.WHITE)
        }, params())
        root.addView(button(if (enabled) "Desativar bolinha" else "Ativar bolinha") {
            toggleAimDot()
        }, params())

        val size = prefs.getInt("aim_dot_size", 16).coerceIn(8, 40)
        val sizeLabel = label("Tamanho: $size dp").apply { setTextColor(Color.WHITE) }
        root.addView(sizeLabel, params())
        root.addView(SeekBar(this).apply {
            max = 32
            progress = size - 8
            setOnSeekBarChangeListener(object : SeekBar.OnSeekBarChangeListener {
                override fun onProgressChanged(seekBar: SeekBar?, progress: Int, fromUser: Boolean) {
                    val value = progress + 8
                    sizeLabel.text = "Tamanho: $value dp"
                    prefs.edit().putInt("aim_dot_size", value).apply()
                    updateAimDotAppearance()
                }
                override fun onStartTrackingTouch(seekBar: SeekBar?) {}
                override fun onStopTrackingTouch(seekBar: SeekBar?) {}
            })
        }, params())

        val opacity = prefs.getInt("aim_dot_opacity", 85).coerceIn(20, 100)
        val opacityLabel = label("Visibilidade: $opacity%").apply { setTextColor(Color.WHITE) }
        root.addView(opacityLabel, params())
        root.addView(SeekBar(this).apply {
            max = 80
            progress = opacity - 20
            setOnSeekBarChangeListener(object : SeekBar.OnSeekBarChangeListener {
                override fun onProgressChanged(seekBar: SeekBar?, progress: Int, fromUser: Boolean) {
                    val value = progress + 20
                    opacityLabel.text = "Visibilidade: $value%"
                    prefs.edit().putInt("aim_dot_opacity", value).apply()
                    updateAimDotAppearance()
                }
                override fun onStartTrackingTouch(seekBar: SeekBar?) {}
                override fun onStopTrackingTouch(seekBar: SeekBar?) {}
            })
        }, params())

        root.addView(label("Cor da bolinha", 16f).apply { setTextColor(Color.WHITE) }, params())
        val colorOptions = listOf(
            "Branco" to Color.WHITE,
            "Vermelho" to Color.RED,
            "Ciano" to Color.CYAN,
            "Amarelo" to Color.YELLOW
        )
        colorOptions.forEach { option ->
            root.addView(button(option.first) {
                prefs.edit().putInt("aim_dot_color", option.second).apply()
                updateAimDotAppearance()
                Toast.makeText(this, "Cor \${option.first} selecionada.", Toast.LENGTH_SHORT).show()
            }, params())
        }

        root.addView(button("Centralizar bolinha") {
            if (prefs.getBoolean("aim_dot_enabled", false)) {
                startAimDotCommand(FloatingAimDotService.ACTION_RESET_POSITION)
            } else {
                prefs.edit().putInt("aim_dot_x", -1).putInt("aim_dot_y", -1).apply()
                Toast.makeText(this, "A posição será centralizada quando ativar.", Toast.LENGTH_SHORT).show()
            }
        }, params())
        root.addView(label("Use o cadeado ao lado da bolinha: 🔓 toque para travar a posição; 🔒 toque novamente para liberar e arrastar. O cadeado fica visível junto do ponto.", 12f).apply {
            setTextColor(Color.parseColor("#FCDFA5"))
        }, params())
        root.addView(button("Voltar às configurações") { showSettings() }, params())
        setContentView(android.widget.ScrollView(this).apply {
            isFillViewport = true
            addView(root)
        })
    }

    private fun toggleAimDot() {
        val prefs = getSharedPreferences("ff_assistant", MODE_PRIVATE)
        val enabled = prefs.getBoolean("aim_dot_enabled", false)
        if (enabled) {
            prefs.edit().putBoolean("aim_dot_enabled", false).apply()
            stopService(Intent(this, FloatingAimDotService::class.java))
            Toast.makeText(this, "Bolinha desativada.", Toast.LENGTH_SHORT).show()
            showAimDotSettings()
            return
        }
        if (!Settings.canDrawOverlays(this)) {
            val intent = Intent(Settings.ACTION_MANAGE_OVERLAY_PERMISSION, Uri.parse("package:$packageName"))
            startActivity(intent)
            Toast.makeText(this, "Permita 'Sobrepor a outros apps' e depois volte para ativar a bolinha.", Toast.LENGTH_LONG).show()
            return
        }
        prefs.edit().putBoolean("aim_dot_enabled", true).apply()
        startAimDotCommand(null)
        Toast.makeText(this, "Bolinha visual ativada.", Toast.LENGTH_SHORT).show()
        showAimDotSettings()
    }

    private fun updateAimDotAppearance() {
        val enabled = getSharedPreferences("ff_assistant", MODE_PRIVATE)
            .getBoolean("aim_dot_enabled", false)
        if (enabled) startAimDotCommand(FloatingAimDotService.ACTION_REFRESH)
    }

    private fun startAimDotCommand(action: String?) {
        try {
            val intent = Intent(this, FloatingAimDotService::class.java).apply {
                if (action != null) this.action = action
            }
            if (android.os.Build.VERSION.SDK_INT >= 26) startForegroundService(intent) else startService(intent)
        } catch (_: Exception) {
            Toast.makeText(this, "Não foi possível atualizar a bolinha. Confira a permissão de sobreposição.", Toast.LENGTH_LONG).show()
        }
    }

    private fun showAimTraining() {
        root = baseLayout()
        root.addView(label("Treino para Free Fire", 24f), params())
        root.addView(label("Este espaço ajuda você a praticar e organizar suas configurações. Os perfis são sugestões para anotar e ajustar manualmente no Free Fire; o aplicativo não controla a mira durante a partida.", 14f), params())
        root.addView(label("Escolha um perfil inicial", 18f), params())
        root.addView(button("Precisão — controle mais estável") {
            showSensitivityProfile("Precisão", "Comece com sensibilidade moderada e faça pequenos ajustes no modo de treinamento.")
        }, params())
        root.addView(button("Equilibrado — uso geral") {
            showSensitivityProfile("Equilibrado", "Use como ponto de partida e ajuste gradualmente conforme seu conforto.")
        }, params())
        root.addView(button("Rápido — movimentos ágeis") {
            showSensitivityProfile("Rápido", "Teste movimentos curtos e reduza a sensibilidade se ultrapassar o alvo.")
        }, params())
        root.addView(label("Dica: pratique arrastar a mira até o alvo e parar no centro, sem movimentos bruscos. Faça os testes no campo de treinamento.", 14f), params())
        root.addView(button("Voltar às configurações") { showSettings() }, params())
        setContentView(root)
    }

    private fun showSensitivityProfile(name: String, description: String) {
        getSharedPreferences("ff_assistant", MODE_PRIVATE).edit()
            .putString("last_sensitivity_profile", name).apply()
        Toast.makeText(this, "Perfil $name selecionado", Toast.LENGTH_SHORT).show()
        root = baseLayout()
        root.addView(label("Perfil $name", 24f), params())
        root.addView(label(description, 16f), params())
        root.addView(label("Este perfil não altera automaticamente a sensibilidade do jogo. Abra as configurações do Free Fire e ajuste manualmente.", 14f), params())
        root.addView(button("Voltar aos perfis") { showAimTraining() }, params())
        root.addView(button("Voltar às configurações") { showSettings() }, params())
        setContentView(root)
    }

    private fun applyPanelTheme(theme: String, title: String) {
        getSharedPreferences("ff_assistant", MODE_PRIVATE).edit().putString("panel_theme", theme).apply()
        if (Settings.canDrawOverlays(this)) {
            try {
                stopService(Intent(this, FloatingPanelService::class.java))
                val service = Intent(this, FloatingPanelService::class.java)
                if (android.os.Build.VERSION.SDK_INT >= 26) startForegroundService(service) else startService(service)
            } catch (_: Exception) {
                Toast.makeText(this, "Tema salvo. Reative o painel para aplicar.", Toast.LENGTH_LONG).show()
                return
            }
        }
        Toast.makeText(this, "Textura $title aplicada ao painel!", Toast.LENGTH_SHORT).show()
    }

    private fun refreshRateDescription(): String {
        val display = if (android.os.Build.VERSION.SDK_INT >= 30) display else windowManager.defaultDisplay
        val hz = display?.refreshRate ?: 0f
        val modes = if (android.os.Build.VERSION.SDK_INT >= 23) {
            display?.supportedModes?.map { it.refreshRate.toInt() }?.distinct()?.sorted()
        } else null
        val supported = modes?.joinToString(", ") { "$it Hz" } ?: "não disponível"
        return "Taxa atual aproximada: ${hz.toInt()} Hz. Modos informados pela tela: $supported."
    }

    private fun enableFloatingPanel() {
        if (!Settings.canDrawOverlays(this)) {
            val intent = Intent(Settings.ACTION_MANAGE_OVERLAY_PERMISSION, Uri.parse("package:$packageName"))
            startActivity(intent)
            Toast.makeText(this, "Permita 'Sobrepor a outros apps' e depois volte aqui.", Toast.LENGTH_LONG).show()
            return
        }
        try {
            val service = Intent(this, FloatingPanelService::class.java)
            if (android.os.Build.VERSION.SDK_INT >= 26) startForegroundService(service) else startService(service)
            Toast.makeText(this, "Painel flutuante ativado.", Toast.LENGTH_SHORT).show()
        } catch (_: Exception) {
            Toast.makeText(this, "Não foi possível iniciar o painel. Confira a permissão.", Toast.LENGTH_LONG).show()
        }
    }

    private fun findFreeFireLaunchIntent(): Intent? =
        packageManager.getLaunchIntentForPackage(FREE_FIRE_PACKAGE)
            ?: packageManager.getLaunchIntentForPackage(FREE_FIRE_MAX_PACKAGE)

    private fun refreshStatuses() {
        gameStatus.text = if (findFreeFireLaunchIntent() != null) {
            "Free Fire encontrado neste aparelho."
        } else {
            "Não consegui localizar o Free Fire. Confira se terminou de instalar."
        }
        val managerInstalled = packageManager.getLaunchIntentForPackage(SHIZUKU_PACKAGE) != null
        val binderReady = try { Shizuku.pingBinder() } catch (_: Throwable) { false }
        shizukuStatus.text = when {
            !managerInstalled -> "Shizuku não encontrado. Instale o aplicativo oficial."
            !binderReady -> "Shizuku instalado, mas o serviço ainda não está iniciado."
            permissionGrantedSafely() -> "Shizuku conectado e autorizado."
            else -> "Shizuku está ativo. Falta autorizar o FF Assistant."
        }
    }

    private fun permissionGrantedSafely(): Boolean =
        try { Shizuku.checkSelfPermission() == PackageManager.PERMISSION_GRANTED } catch (_: Throwable) { false }

    private fun openFreeFire() {
        val intent = findFreeFireLaunchIntent()
        if (intent != null) startActivity(intent)
        else gameStatus.text = "Free Fire não apareceu na lista. Confira a instalação e tente novamente."
    }

    private fun connectToShizuku() {
        if (packageManager.getLaunchIntentForPackage(SHIZUKU_PACKAGE) == null) {
            shizukuStatus.text = "O aplicativo Shizuku não está instalado."
            return
        }
        val binderReady = try { Shizuku.pingBinder() } catch (_: Throwable) { false }
        if (!binderReady) {
            shizukuStatus.text = "Abra o Shizuku, inicie o serviço e volte aqui."
            return
        }
        if (permissionGrantedSafely()) {
            shizukuStatus.text = "Shizuku já está conectado e autorizado."
            return
        }
        try {
            Shizuku.requestPermission(REQUEST_SHIZUKU_PERMISSION)
            shizukuStatus.text = "Pedido enviado. Confirme a autorização na janela do Shizuku."
        } catch (_: Throwable) {
            shizukuStatus.text = "Não foi possível solicitar autorização. Confira se o Shizuku está ativo."
        }
    }

    private fun openShizukuManager() {
        val intent = packageManager.getLaunchIntentForPackage(SHIZUKU_PACKAGE)
        if (intent != null) startActivity(intent)
        else shizukuStatus.text = "O aplicativo Shizuku não está instalado."
    }
}
