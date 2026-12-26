# SolFi

Calendário para Android, em português, com tema escuro e sem servidor próprio.

## Recursos
- Visão de mês e agenda, com busca e eventos de vários dias
- Feriados e datas comemorativas do Brasil
- Categorias com cores personalizadas
- Widget redimensionável com contagem regressiva e fotos
- Integração com o Google Agenda pelos calendários sincronizados no aparelho
- Backup manual em arquivo

## Estrutura
- `assets/solfi.html`: interface do app (HTML, CSS e JavaScript)
- `src/`: código Java (WebView, widget e calendário)
- `res/`: ícones e layouts do Android

## Como compilar
Requer JDK 17 e Android SDK 34.

    ANDROID_HOME=/caminho/sdk ./build.sh

O APK sai em `build/solfi.apk`. Sem um `debug.keystore` na pasta, o script cria um novo.

## Créditos
Fonte IBM Plex Sans (licença OFL). O logo do Google Agenda pertence ao Google.
