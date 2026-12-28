# Traducción al Español — CadenceCue

**CadenceCue** (`com.northfield.cadencecue`) es un estudio de ensayo de voz offline en Android construido en Kotlin y Jetpack Compose. Combina un **motor VAD acústico de núcleo silábico de Mermelstein** de doble etapa con sincronización de titubeos en el dispositivo mediante **SpeechRecognizer** dentro de una interfaz de **Estudio de Transmisión y Tarjetas de Apuntador Ámbar**.

## Capacidades Principales (Gratis y 100% Offline, Sin Registro Obligatorio, Sin Anuncios)
- **Medidor de Arco WPM en Vivo + Superposición de Apuntador**: Monitorea palabras por minuto en tiempo real, sílabas/seg, micro-pausas vs. pausas retóricas y varianza de cadencia directamente sobre tu tarjeta de apuntador ajustable.
- **Línea de Tiempo Interactiva Post-Toma**: Arrastra o toca la forma de onda sincronizada para inspeccionar ráfagas rápidas, estancamientos prolongados y **marcadores de muletillas de clic para saltar** (`eh`, `este`, `tipo`).
- **Ensayo Guiado y Exportaciones Locales**: Realiza ensayos con ritmo de guion en cualquier lugar, y luego comparte resúmenes de texto plano, informes CSV o respaldos JSON de tarjetas.
- **Superpoderes Nativos de Android**: Mosaico de Configuración Rápida para Ensayo Instantáneo, Widget Glance de cuenta regresiva para la próxima charla y Atajos de Aplicación estáticos.

## CadenceCue Pro (Google Play Billing v8)
- **Crítica de Ritmo con IA de Firebase (`gemini-2.5-flash`)**: Señala ventanas aceleradas, inserta pistas de respiración `[RESPIRACIÓN]` y pule respuestas de entrevistas STAR.
- **Sincronización Cloud Multidispositivo Opcional**: Google Sign-In aislado por inquilino (`cadence-cue-s8hr2`) + Cloud Firestore con nombre (`cadence-cue`).
- **Informes PDF con Marca, Gráficos de Progresión Multitoma y Listas de Vigilancia de Muletillas Personalizadas**.

## Compilación y Verificación
```bash
./gradlew spotlessCheck detekt lintDebug testDebugUnitTest --no-daemon
./gradlew assembleRelease --no-daemon
```
