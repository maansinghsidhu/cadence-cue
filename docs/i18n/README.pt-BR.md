# Tradução em Português (pt-BR) — CadenceCue

**CadenceCue** (`com.northfield.cadencecue`) é um estúdio de ensaio de voz offline para Android construído em Kotlin e Jetpack Compose. Ele combina um **motor VAD acústico de núcleo silábico de Mermelstein** de estágio duplo com marcação de hesitação no dispositivo via **SpeechRecognizer** dentro de uma interface de **Estúdio de Transmissão e Cartões Âmbar**.

## Principais Recursos (Grátis e 100% Offline, Sem Login Obrigatório, Sem Anúncios)
- **Medidor de Arco WPM ao Vivo + Sobreposição de Teleprompter**: Acompanhe palavras por minuto em tempo real, sílabas/seg, micro-pausas vs. pausas retóricas e variação de cadência diretamente sobre seu cartão ajustável.
- **Linha do Tempo Interativa Pós-Tomada**: Arraste ou toque na forma de onda sincronizada para inspecionar rajadas rápidas, estagnações prolongadas e **marcadores de vícios de clique para saltar** (`tipo`, `né`, `então`).
- **Ensaio Guiado e Exportações Locais**: Realize ensaios com ritmo de roteiro em qualquer lugar, e compartilhe resumos em texto plano, relatórios CSV ou backups JSON de cartões.
- **Superpoderes Nativos do Android**: Bloco de Configuração Rápida para Ensaio Instantâneo, Widget Glance de contagem regressiva para palestras e Atalhos de Aplicativo estáticos.

## CadenceCue Pro (Google Play Billing v8)
- **Crítica de Ritmo por IA do Firebase (`gemini-2.5-flash`)**: Sinaliza trechos acelerados, insere dicas de respiração `[RESPIRAÇÃO]` e aprimora respostas de entrevistas STAR.
- **Sincronização Cloud Multidispositivo Opcional**: Google Sign-In isolado por locatário (`cadence-cue-s8hr2`) + Cloud Firestore nomeado (`cadence-cue`).
- **Relatórios PDF com Marca, Gráficos de Progressão Multitomada e Listas de Observação de Vícios Personalizados**.

## Compilação e Verificação
```bash
./gradlew spotlessCheck detekt lintDebug testDebugUnitTest --no-daemon
./gradlew assembleRelease --no-daemon
```
