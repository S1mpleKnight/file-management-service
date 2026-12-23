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
  "fileName": "photo-ascii.png"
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

The converter must send header `X-Internal-Token` with the same secret as `FILE_MANAGEMENT_INTERNAL_TOKEN`. Missing, blank, or wrong tokens return 401 Problem Details. An unset secret rejects every `/internal/**` request.

Returns image bytes with `Content-Type` and `Content-Disposition: attachment` when the file is ready. Missing or expired files return 404 Problem Details. Files stay in memory for 15 minutes. The service rasterizes one export at a time and keeps at most 32 live files. A job that arrives when the store is full is published as `FAILED` with Problem Details status 409 and code `store-full`.

## Run

Needs JDK 25 and Kafka at `localhost:9092`. The service listens on port **8081** so it does not collide with the converter on 8080. Set `FILE_MANAGEMENT_INTERNAL_TOKEN` to a shared secret before start. `bootRun` binds `127.0.0.1`.

```powershell
$env:FILE_MANAGEMENT_INTERNAL_TOKEN = "replace-with-a-long-random-secret"
.\gradlew.bat bootRun
```

Or `FILE_MANAGEMENT_INTERNAL_TOKEN=... ./gradlew bootRun`. Glyph rendering matches the converter: IBM Plex Mono for brightness, Cascadia Mono for braille, glyph size 12, dark or light background. JPEG, PNG, GIF, BMP, and TIFF use ImageIO. WebP uses FFmpeg with libwebp when `ffmpeg` is on PATH; otherwise the service uses the bundled `sober-imageio-webp` writer. The Docker image installs the distribution `ffmpeg` package.

Keep port 8081 on the container network. The converter Compose stack already does that and does not publish 8081 on the host. Pass the same `FILE_MANAGEMENT_INTERNAL_TOKEN` into this service and the converter. Do not commit the secret.

```powershell
docker build -t file-management-service .
docker run --rm -e FILE_MANAGEMENT_INTERNAL_TOKEN file-management-service
```

Tests: `.\gradlew.bat test`.
