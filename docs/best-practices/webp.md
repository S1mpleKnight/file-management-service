# WebP

Дата проверки: 24 декабря 2026.

Стек этого репозитория: команда `ascii.export.ffmpeg` (по умолчанию `ffmpeg`), запасной writer `com.soberlemur:sober-imageio-webp:1.0.0`, плагин TwelveMonkeys `imageio-webp` 3.15.3.

## Как кодируется WebP

Если `ffmpeg` на PATH и в списке encoder есть `libwebp`, сервис пишет временный PNG и вызывает FFmpeg с `-c:v libwebp -lossless 1`. Процесс ждут не дольше 30 секунд; при ошибке или таймауте кодирование переходит на ImageIO.

Если FFmpeg недоступен, используется ImageIO writer формата `webp`. На classpath для этого нужен `sober-imageio-webp`. Writer освобождают через `dispose()` в `finally`.

Готовые байты проверяют, что файл действительно WebP. Временные файлы FFmpeg удаляют на каждом пути выполнения.

## Docker

Образ ставит пакет `ffmpeg` из дистрибутива. Локальный `bootRun` может обойтись без FFmpeg, если на classpath есть `sober-imageio-webp`.

## Источники

- FFmpeg documentation: https://ffmpeg.org/ffmpeg.html
- TwelveMonkeys README: https://github.com/haraldk/TwelveMonkeys/blob/master/README.md
- ImageWriter, Java SE 25: https://docs.oracle.com/en/java/javase/25/docs/api/java.desktop/javax/imageio/ImageWriter.html
