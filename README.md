# FF Assistant — Shizuku Edition

Aplicativo Android auxiliar em Kotlin para abrir o Free Fire e verificar a conexão com Shizuku.

## Versão 1.1.0
- Declara visibilidade dos pacotes do Free Fire e Free Fire MAX no Android 11+.
- Usa a API oficial Shizuku 13.1.5.
- Mostra se o aplicativo Shizuku foi encontrado e se o serviço está ativo.
- Permite solicitar autorização do Shizuku de forma explícita.
- Atalho para abrir Free Fire / Free Fire MAX quando instalado.

## Requisitos
- Android 6.0 ou superior.
- Para recursos Shizuku: instalar o aplicativo oficial Shizuku e iniciar o serviço. Em aparelhos sem root, o Shizuku precisa ser iniciado pelo método oficial de depuração sem fio/ADB.
- Após autorizar o FF Assistant no Shizuku, a permissão pode precisar ser renovada quando o serviço for reiniciado.

## Segurança e limites
O aplicativo não inclui mira automática, macros, manipulação de memória, bypass de anti-cheat nem alterações ocultas no Free Fire. A versão atual usa Shizuku apenas para detectar o serviço e solicitar autorização; ainda não executa operações de ajuste de tela.

## Compilação
O GitHub Actions gera um APK de depuração em cada push para a branch `main`. O APK é um artefato temporário de teste, não uma publicação oficial na Play Store.
