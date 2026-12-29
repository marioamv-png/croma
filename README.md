# Croma — Reproductor de Video para Android TV (v2.0)

Creado por **Mario Muñoz**.

Reproductor de video para **Android TV** con paridad de funciones de video de VLC y diseño visual estilo **Disney+ Midnight Sapphire**, construido en **Kotlin**, **Jetpack Compose para TV** y el motor nativo **VideoLAN LibVLC 3.7.8**.

## Novedades de la versión 2.0
- **Diseño estilo Disney+ TV**: fondo radial Midnight Sapphire (`#0E111B` → `#1D2C54`), foco blanco luminoso de alta visibilidad, banner cinematográfico `CROMA+` y accesos rápidos *Brand Hub Tiles*.
- **Subtítulos amigables + Búsqueda en línea sin API key**: panel de 3 pestañas (*Pistas*, *En línea*, *Estilo*) con limpieza automática de títulos y episodios (`S01E02`), descarga y aplicación en vivo vía Cinemeta + OpenSubtitles v3, vista previa visual de tamaño/color/fondo y sincronización rápida.
- **Arranque instantáneo de videos**: precalentamiento asíncrono de LibVLC, pausa automática de miniaturas al reproducir, caché de disco `RGB_565` y compilación optimizada con R8 + Resource Shrinking.
- **Vistas de biblioteca y red**: cambia entre **Vistas previas**, **Iconos** y **Lista** en Biblioteca, y entre **Lista** e **Iconos con vista previa** en el **Explorador de Red** (SMB, UPnP/DLNA, FTP, SFTP, NFS, HLS, DASH, RTSP).
- **Control remoto completo**: línea de tiempo interactiva con D-pad (◀/▶ con aceleración al mantener pulsado), pistas de audio/subtítulos, velocidad `0.25x–4.0x`, relación de aspecto/recorte, capítulos, marcadores, Bucle A-B, Repetición, Aleatorio, Temporizador y Ecualizador de 10 bandas.

## Compilación
```powershell
.\gradlew.bat assembleRelease testDebugUnitTest
```
Los APK firmados por arquitectura (`arm64-v8a`, `armeabi-v7a`, `x86_64` y `universal`) se generan en `app/build/outputs/apk/release/`.
