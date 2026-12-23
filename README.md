# file-management-service

Internal Spring Boot service that rasterizes an already-converted ASCII sheet into an image file.

It does not convert images to ASCII. The neighboring `ascii-image-converter` produces the sheet and publishes an export job.

## Contract

Kafka topic `ascii.export.jobs`. The record must carry header `ascii-export-hmac` with the hex HMAC-SHA256 of the JSON value, keyed by `ASCII_EXPORT_HMAC_SECRET` (at least 32 characters). Records with a missing or wrong header are dropped. JSON value:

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
  "createdAt": "2026-12-24T00:00:00Z",
  "accessToken": "…"
}
```

`background` is `dark` or `light`. `algorithm` is `brightness` or `braille`. `format` is `jpeg`, `png`, `gif`, `bmp`, `tiff`, or `webp`. `createdAt` is the converter job timestamp in ISO-8601. A job with a missing `createdAt`, or with `createdAt` older than 15 minutes, is skipped and does not occupy the file store. Kafka topics keep records for 30 minutes.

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

The converter must send header `X-Internal-Token` with the same secret as `FILE_MANAGEMENT_INTERNAL_TOKEN`. Missing, blank, or wrong tokens return 401 Problem Details. An unset secret rejects every `/internal/**` request. The GET also requires header `X-Job-Access-Token` with the `accessToken` from the Kafka export job. Missing or wrong job tokens return 404 Problem Details.

Returns image bytes with `Content-Type` and `Content-Disposition: attachment` when the file is ready. Missing or expired files return 404 Problem Details.

`DELETE /internal/exports/{exportJobId}`

Removes the stored file if it is present. The converter calls this when its export job expires. Missing ids still return 204. The same `X-Internal-Token` header is required.

Files stay in memory for 15 minutes from the converter job `createdAt`. The service rasterizes one export at a time and keeps at most 32 live files and 128 MiB of stored file bytes. A job that arrives when the store is full is published as `FAILED` with Problem Details status 409 and code `store-full`. A job whose `exportJobId` is already stored is ignored and does not replace the file. A job without `accessToken` is published as `FAILED`.

## Run

Needs JDK 25 and Kafka at `localhost:9092`. Set `ASCII_EXPORT_HMAC_SECRET` to the same secret the converter uses. Set `FILE_MANAGEMENT_INTERNAL_TOKEN` to a shared secret before start. The service listens on port **8081** so it does not collide with the converter on 8080. `bootRun` binds `127.0.0.1`.

```powershell
$env:ASCII_EXPORT_HMAC_SECRET = "replace-with-a-32-character-secret"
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
