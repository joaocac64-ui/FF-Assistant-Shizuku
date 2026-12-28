package br.com.ffassistant.shizuku

import android.app.Activity
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Bundle
import android.view.Gravity
import android.view.ViewGroup
import android.widget.Button
import android.widget.LinearLayout
import android.widget.TextView
import rikka.shizuku.Shizuku

class MainActivity : Activity() {

    companion object {
        private const val REQUEST_SHIZUKU_PERMISSION = 1001
        private const val FREE_FIRE_PACKAGE = "com.dts.freefireth"
        private const val FREE_FIRE_MAX_PACKAGE = "com.dts.freefiremax"
        private const val SHIZUKU_PACKAGE = "moe.shizuku.privileged.api"
    }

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

        val root = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            gravity = Gravity.CENTER_HORIZONTAL
            setPadding(28, 36, 28, 28)
        }

        val title = TextView(this).apply {
            text = "FF Assistant"
            textSize = 28f
            gravity = Gravity.CENTER
        }

        gameStatus = TextView(this).apply {
            textSize = 16f
            gravity = Gravity.CENTER
            setPadding(0, 24, 0, 12)
        }

        shizukuStatus = TextView(this).apply {
            textSize = 16f
            gravity = Gravity.CENTER
            setPadding(0, 12, 0, 20)
        }

        val openGame = Button(this).apply {
            text = "Abrir Free Fire"
            setOnClickListener { openFreeFire() }
        }

        val connectShizuku = Button(this).apply {
            text = "Conectar / autorizar Shizuku"
            setOnClickListener { connectToShizuku() }
        }

        val openShizuku = Button(this).apply {
            text = "Abrir aplicativo Shizuku"
            setOnClickListener { openShizukuManager() }
        }

        val refresh = Button(this).apply {
            text = "Atualizar status"
            setOnClickListener { refreshStatuses() }
        }

        val note = TextView(this).apply {
            text = "O Shizuku precisa estar instalado e iniciado. A autorização é confirmada por você no próprio Android."
            textSize = 13f
            gravity = Gravity.CENTER
            setPadding(0, 18, 0, 0)
        }

        root.addView(title, matchWrap())
        root.addView(gameStatus, matchWrap())
        root.addView(openGame, matchWrap())
        root.addView(shizukuStatus, matchWrap())
        root.addView(connectShizuku, matchWrap())
        root.addView(openShizuku, matchWrap())
        root.addView(refresh, matchWrap())
        root.addView(note, matchWrap())

        setContentView(root)
        refreshStatuses()
    }

    override fun onResume() {
        super.onResume()
        if (::gameStatus.isInitialized && ::shizukuStatus.isInitialized) {
            refreshStatuses()
        }
    }

    override fun onDestroy() {
        Shizuku.removeRequestPermissionResultListener(permissionResultListener)
        super.onDestroy()
    }

    private fun matchWrap(): LinearLayout.LayoutParams =
        LinearLayout.LayoutParams(
            ViewGroup.LayoutParams.MATCH_PARENT,
            ViewGroup.LayoutParams.WRAP_CONTENT
        )

    private fun findFreeFireLaunchIntent(): Intent? {
        return packageManager.getLaunchIntentForPackage(FREE_FIRE_PACKAGE)
            ?: packageManager.getLaunchIntentForPackage(FREE_FIRE_MAX_PACKAGE)
    }

    private fun refreshStatuses() {
        val gameIntent = findFreeFireLaunchIntent()
        gameStatus.text = if (gameIntent != null) {
            "Free Fire encontrado neste aparelho."
        } else {
            "Não consegui localizar o Free Fire. Confira se o jogo terminou de instalar."
        }

        val managerInstalled =
            packageManager.getLaunchIntentForPackage(SHIZUKU_PACKAGE) != null

        val binderReady = try {
            Shizuku.pingBinder()
        } catch (_: Throwable) {
            false
        }

        shizukuStatus.text = when {
            !managerInstalled ->
                "Shizuku não encontrado. Instale o aplicativo oficial primeiro."
            !binderReady ->
                "Shizuku instalado, mas o serviço ainda não está iniciado."
            permissionGrantedSafely() ->
                "Shizuku conectado e autorizado."
            else ->
                "Shizuku está ativo. Falta autorizar o FF Assistant."
        }
    }

    private fun permissionGrantedSafely(): Boolean {
        return try {
            Shizuku.checkSelfPermission() == PackageManager.PERMISSION_GRANTED
        } catch (_: Throwable) {
            false
        }
    }

    private fun openFreeFire() {
        val intent = findFreeFireLaunchIntent()
        if (intent != null) {
            startActivity(intent)
        } else {
            gameStatus.text =
                "Free Fire não apareceu na lista. Feche e abra o FF Assistant após concluir a instalação do jogo."
        }
    }

    private fun connectToShizuku() {
        val managerIntent = packageManager.getLaunchIntentForPackage(SHIZUKU_PACKAGE)
        if (managerIntent == null) {
            shizukuStatus.text =
                "O aplicativo Shizuku não está instalado. Instale-o pela fonte oficial."
            return
        }

        val binderReady = try {
            Shizuku.pingBinder()
        } catch (_: Throwable) {
            false
        }

        if (!binderReady) {
            shizukuStatus.text =
                "Abra o Shizuku, inicie o serviço e volte aqui. O FF Assistant não inicia esse serviço sozinho."
            return
        }

        if (permissionGrantedSafely()) {
            shizukuStatus.text = "Shizuku já está conectado e autorizado."
            return
        }

        try {
            Shizuku.requestPermission(REQUEST_SHIZUKU_PERMISSION)
            shizukuStatus.text =
                "Pedido enviado. Confirme a autorização na janela do Shizuku."
        } catch (_: Throwable) {
            shizukuStatus.text =
                "Não foi possível solicitar a autorização. Confira se o serviço Shizuku continua ativo."
        }
    }

    private fun openShizukuManager() {
        val intent = packageManager.getLaunchIntentForPackage(SHIZUKU_PACKAGE)
        if (intent != null) {
            startActivity(intent)
        } else {
            shizukuStatus.text =
                "O aplicativo Shizuku não está instalado neste aparelho."
        }
    }
}
