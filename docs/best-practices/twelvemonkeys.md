# TwelveMonkeys ImageIO 3.15.3

Дата проверки: 24 декабря 2026.

Стек этого репозитория: плагины `imageio-jpeg`, `imageio-bmp`, `imageio-tiff`, `imageio-webp` версии 3.15.3 и `com.twelvemonkeys.servlet:servlet:3.15.3` с classifier `jakarta`. PNG и GIF пишет штатный ImageIO JDK.

## Подключение

Официальный README: плагины достаточно добавить в classpath. Их находит механизм ImageIO.

`ImageOutputStream` открывают в try-with-resources.

## Освобождение writer

README TwelveMonkeys: `writer.dispose()` вызывают в `finally`, иначе возможны утечки памяти.

Oracle `ImageWriter.dispose()`: ресурсы writer нужно освободить, когда writer больше не нужен. После `dispose()` дальнейшие вызовы методов не определены.

Документация JPEG metadata в JDK отдельно требует вызывать `dispose()` у JPEG reader и writer: они держат native-ресурсы, которые сборщик мусора забирает плохо.

В этом сервисе `RasterImageWriter` вызывает `writer.dispose()` в `finally`. JPEG пишется с качеством 0.92.

## Веб-приложение

README: реестр ImageIO глобален для VM и плохо стыкуется с servlet context. Для web app strongly recommended `IIOProviderContextListener`: он вызывает `ImageIO.scanForPlugins()` при старте контекста и снимает локальные провайдеры при остановке. Для Jakarta Servlet нужен artifact с classifier `jakarta`.

Плагины регистрирует `IIOProviderContextListener` через `ServletListenerRegistrationBean`. Если меняете жизненный цикл плагинов, сверяйтесь с разделом README про web app.

WebP в этом сервисе кодируется отдельно. См. [webp.md](webp.md).

## Память

Сопровождающий TwelveMonkeys в issue о памяти: ImageIO строится вокруг `BufferedImage` в памяти.

Лимиты стороны и числа пикселей до растеризации согласуются с Secure Coding Guidelines for Java SE. См. [java.md](java.md).

## Источники

- TwelveMonkeys README: https://github.com/haraldk/TwelveMonkeys/blob/master/README.md
- ImageWriter, Java SE 25: https://docs.oracle.com/en/java/javase/25/docs/api/java.desktop/javax/imageio/ImageWriter.html
- JPEG Metadata Format Specification and Usage Notes: https://docs.oracle.com/en/java/javase/25/docs/api/java.desktop/javax/imageio/metadata/doc-files/jpeg_metadata.html
- Java Image I/O API Guide, Writing Image I/O Applications: https://docs.oracle.com/javase/8/docs/technotes/guides/imageio/spec/apps.fm3.html
