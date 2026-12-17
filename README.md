# MusicDL (uso personal)

App Android que **reconoce una canción por un fragmento de audio** (micrófono, 10 s) y luego
**la busca y descarga de YouTube** en MP3, M4A o MP4 (1080p / 720p / 480p / 360p).

> Descargar contenido de YouTube puede ir contra sus Términos de Servicio. Proyecto solo para uso personal.

## Cómo funciona
| Parte | Tecnología |
|---|---|
| Reconocimiento | API de [AudD](https://audd.io) (necesita token; tiene prueba gratuita) |
| Búsqueda y descarga | [yt-dlp](https://github.com/yt-dlp/yt-dlp) embebido vía `youtubedl-android` |
| Conversión / unión audio+vídeo | ffmpeg embebido |
| UI | Kotlin + Jetpack Compose, Android 10+ (arm64) |

Los archivos se guardan en `Música/MusicDL` (audio) y `Películas/MusicDL` (vídeo).
También puedes **compartir un enlace de YouTube** a la app, o pegarlo en el buscador.

## Primer uso
1. Abre ⚙ Ajustes y pega tu token de AudD.
2. Pulsa "Actualizar yt-dlp" (recomendado; YouTube cambia a menudo).
3. Pulsa 🎵 Escuchar cerca del altavoz.

## Compilar
- **GitHub Actions**: cada push genera el APK en la pestaña *Actions → artefacto MusicDL-apk*.
- **Local**: abrir en Android Studio y `./gradlew assembleRelease`
  → `app/build/outputs/apk/release/app-release.apk`. Instalar con "orígenes desconocidos".
