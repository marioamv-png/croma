# Croma — Reproductor de Video para Android TV (v1.2.1)

Creado por **Mario Muñoz**.

Reproductor de video para **Android TV** con paridad de funciones de video de VLC, construido en **Kotlin**, **Jetpack Compose para TV** y el motor nativo **VideoLAN LibVLC 3.7.8**.

## Características principales (v1.2)
- **Motor VideoLAN LibVLC 3.7.8**: soporte nativo para MKV, MP4, AVI, TS/M2TS, WebM, MOV, FLV, WMV, VOB, H.264/HEVC 10-bit/AV1/VP9 y audio AC3/EAC3/DTS/TrueHD/Opus/FLAC.
- **Pipeline de alto rendimiento**: prioridad a MediaCodec NDK (zero-copy 4K/HEVC/AV1), decodificación software multihilo, modo salto de fotogramas tardíos, compilación R8 + Resource Shrinking y caché en disco de miniaturas `RGB_565`.
- **Vistas de biblioteca personalizables**: cambia entre **Vistas previas**, **Iconos** y **Lista** (además de vista por carpetas, ordenación, búsqueda y **reproducción aleatoria**).
- **Reproductor completo para control remoto D-pad**:
  - Línea de tiempo interactiva con control remoto (◀/▶, mantén pulsado para acelerar x2/x4, `OK` para reproducir/pausar, o clic/arrastre).
  - Pistas de audio y subtítulos integrados + carga de archivos externos (`.srt`, `.ass`, `.vtt`, `.sub`).
  - Sincronización de audio y subtítulos (±ms), velocidad (`0.25x`–`4.0x`), relación de aspecto y recorte (incluyendo 21:9 Cine).
  - Capítulos MKV/MP4, marcadores personalizados, Ir a tiempo exacto, Bucle A-B, Repetición, Aleatorio, Temporizador de apagado, Ecualizador de 10 bandas y filtros de imagen.
- **Explorador local/USB y Red**: almacenamiento interno, memorias USB, descubrimiento LAN (UPnP/DLNA/mDNS/SMB), servidores SMB/FTP/SFTP/NFS y flujos HTTP/HLS/DASH/RTSP.
- **Privacidad**: sin pantallas de historial visibles y opción en Ajustes para guardar o no la posición de reproducción.

## Compilación
```powershell
.\gradlew.bat assembleRelease testDebugUnitTest
```
Los APK firmados por arquitectura (`arm64-v8a`, `armeabi-v7a`, `x86_64` y `universal`) se generan en `app/build/outputs/apk/release/`.
