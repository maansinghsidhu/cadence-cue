# Política de Privacidad — CadenceCue

**Fecha de vigencia:** 27 de diciembre de 2026  
**Desarrollador:** Northfield Software LTD (Maani Singh)  
**Dirección:** 89 Queens Head Road, Birmingham, Reino Unido  
**Correo de Soporte:** maanindersinghsidhu@gmail.com  
**Enlace Web:** https://maansinghsidhu.github.io/northfield-software-ltd/privacy-policy.html#cadence-cue

## 1. Arquitectura Offline-First y Cero Cuentas Obligatorias
CadenceCue ejecuta su medidor de cadencia WPM en vivo, su detector de actividad vocal acústico de núcleo silábico, su calculador de proporción de pausa y su detección de muletillas **100% de forma local en tu dispositivo**. Nunca se te exige crear una cuenta, iniciar sesión o subir audio de micrófono para usar las funciones principales de ensayo.

## 2. Audio de Micrófono (`RECORD_AUDIO`)
El audio del micrófono capturado durante el Ensayo con Micrófono en Vivo se procesa en búferes de memoria en tiempo real en el dispositivo para calcular envolventes de energía acústica, núcleos silábicos y varianza de cadencia. Las grabaciones de audio en bruto **no** se suben a los servidores de Northfield Software LTD. Cuando el reconocimiento de voz en el dispositivo está activo, la transcripción es manejada por el servicio `SpeechRecognizer` de Android.

## 3. Funciones Pro Opcionales (Crítica de IA y Sincronización Cloud)
- **Firebase AI Logic (`gemini-2.5-flash`)**: Solo cuando tocas explícitamente **Analizar Entrega con IA** en CadenceCue Pro, la transcripción de tu ensayo y la telemetría de cadencia anonimizada (WPM, conteo de pausas, marcas de tiempo) se envían a Firebase AI Logic para generar retroalimentación de ritmo.
- **Google Sign-In y Sincronización Cloud Opcionales**: Solo si eliges iniciar sesión con Google en la Configuración del Estudio, tus guiones de tarjetas, resúmenes de ensayo y listas de vigilancia personalizadas se sincronizan en tu ruta de usuario privada dentro de la base de datos Cloud Firestore con nombre `cadence-cue`.

## 4. Google Play Billing
Las suscripciones y desbloqueos vitalicios se procesan de forma segura mediante Google Play Billing. Northfield Software LTD no recopila ni almacena detalles de tarjetas de pago.

## 5. Eliminación de Datos y Contacto
Puedes eliminar tarjetas de apuntador y tomas de ensayo locales directamente dentro de la aplicación, o solicitar la eliminación completa de los datos de la cuenta en la nube en cualquier momento enviando un correo a `maanindersinghsidhu@gmail.com`.
