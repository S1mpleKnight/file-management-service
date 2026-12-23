# file-management-service

Internal Spring Boot service that rasterizes an already-converted ASCII sheet into an image file.

It does not convert images to ASCII. The neighboring `ascii-image-converter` produces the sheet and publishes an export job.

## Contract

Kafka topic `ascii.export.jobs`, JSON value:

```json
{
  "exportJobId": "…",
  "ascii": "…",
  "width": 80,
  "height": 40,
  "background": "dark",
  "algorithm": "brightness",
  "format": "png",
  "fileName": "photo-ascii.png",
  "createdAt": "2026-12-24T00:00:00Z"
}
```

`background` is `dark` or `light`. `algorithm` is `brightness` or `braille`. `format` is `jpeg`, `png`, `gif`, `bmp`, `tiff`, or `webp`.

Kafka topic `ascii.export.results`, JSON value:

```json
{
  "exportJobId": "…",
  "status": "SUCCEEDED",
  "contentType": "image/png",
  "fileName": "photo-ascii.png",
  "problem": null
}
```

`status` is `SUCCEEDED` or `FAILED`. On failure, `problem` includes `title`, `detail`, and `status` when practical.

Internal HTTP:

`GET /internal/exports/{exportJobId}/file`

Returns image bytes with `Content-Type` and `Content-Disposition: attachment` when the file is ready. Missing or expired files return 404 Problem Details.

`DELETE /internal/exports/{exportJobId}`

Removes the stored file if it is present. The converter calls this when its export job expires. Missing ids still return 204.

Files stay in memory for 15 minutes from the converter job `createdAt` when that field is present, otherwise from store time. The service rasterizes one export at a time and keeps at most 32 live files. A job that arrives when the store is full is published as `FAILED` with Problem Details status 409 and code `store-full`.

## Run

Needs JDK 25 and Kafka at `localhost:9092`. The service listens on port **8081** so it does not collide with the converter on 8080.

```powershell
.\gradlew.bat bootRun
```

Or `./gradlew bootRun`. Glyph rendering matches the converter: IBM Plex Mono for brightness, Cascadia Mono for braille, glyph size 12, dark or light background. JPEG, PNG, GIF, BMP, and TIFF use ImageIO. WebP uses FFmpeg with libwebp when `ffmpeg` is on PATH; otherwise the service uses the bundled `sober-imageio-webp` writer. The Docker image installs the distribution `ffmpeg` package.

```powershell
docker build -t file-management-service .
docker run --rm -p 8081:8081 file-management-service
```

Tests: `.\gradlew.bat test`.
