package br.com.ffassistant.shizuku

import android.app.Activity
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Bundle
import android.provider.Settings
import android.view.Gravity
import android.view.View
import android.view.ViewGroup
import android.widget.Button
import android.widget.LinearLayout
import android.widget.TextView
import android.widget.Toast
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
    }

    override fun onResume() {
        super.onResume()
        if (::gameStatus.isInitialized && ::shizukuStatus.isInitialized) refreshStatuses()
    }

    override fun onDestroy() {
        Shizuku.removeRequestPermissionResultListener(permissionResultListener)
        super.onDestroy()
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
        root.addView(label("O painel flutuante mostra informações do aparelho. Não altera a mira nem modifica o jogo.", 13f), params())
        setContentView(root)
        refreshStatuses()
    }

    private fun showSettings() {
        root = baseLayout()
        root.addView(label("Configurações dos auxílios", 24f), params())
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
        root.addView(button("Treino de mira e sensibilidade") { showAimTraining() }, params())
        root.addView(button("Voltar") { showHome() }, params())
        setContentView(root)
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
