# file-management-service

Internal Spring Boot worker that rasterizes an already-converted ASCII sheet into an image file.

It does not convert images to ASCII. The neighboring `ascii-image-converter` produces the sheet, publishes an export job, and later reads the finished file. Browsers and other clients use the converter API: `POST /api/export/jobs`, `GET /api/export/jobs/{exportJobId}`, and `GET /api/export/jobs/{exportJobId}/file`. They do not call this service.

## Compose network

Compose in `ascii-image-converter` starts this worker as `file-management`. Port **8081** stays on the Compose network (`expose`, not `ports`). The converter reaches it at `http://file-management:8081`. Local Compose publishes the API on `127.0.0.1:8080`. The home-server overlay publishes only the frontend.

Leave 8081 unpublished on the host. Kafka and this worker belong on that same Compose network.

## Internal contract

This contract is for the converter and this worker on the Compose network.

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

`background` is `dark` or `light`. `algorithm` is `brightness` or `braille`. `format` is `jpeg`, `png`, `gif`, `bmp`, `tiff`, or `webp`. `createdAt` is the converter job timestamp in ISO-8601. A job with a missing `createdAt`, or with `createdAt` older than 15 minutes, is skipped and does not occupy the file store. A job without `accessToken` is published as `FAILED`. Kafka topics keep records for 30 minutes. Image bytes stay off Kafka.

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

The converter then reads the file with Compose-only HTTP:

`GET /health`

Returns 200 when the export Kafka listener is running and has joined its topic assignment. Returns 503 while the listener is stopped or still joining.

`GET /internal/exports/{exportJobId}/file`

The converter must send header `X-Internal-Token` with the same secret as `FILE_MANAGEMENT_INTERNAL_TOKEN`. Missing, blank, or wrong tokens return 401 Problem Details. An unset secret rejects every `/internal/**` request. The GET also requires header `X-Job-Access-Token` with the `accessToken` from the Kafka export job. Missing or wrong job tokens return 404 Problem Details.

Returns image bytes with `Content-Type` and `Content-Disposition: attachment` when the file is ready. Missing or expired files return 404 Problem Details.

`DELETE /internal/exports/{exportJobId}`

Removes the stored file if it is present. The converter calls this when its export job expires. Missing ids still return 204. The same `X-Internal-Token` header is required.

Files stay in memory for 15 minutes from the converter job `createdAt`. The service rasterizes one export at a time and keeps at most 32 live files and 128 MiB of stored file bytes. A job that arrives when the store is full is published as `FAILED` with Problem Details status 409 and code `store-full`. A job whose `exportJobId` is already stored is ignored and does not replace the file.

## Run

Start the stack from `ascii-image-converter` with `docker compose up --build`. Clone this repository as a sibling first. That README covers Windows PATH, the home-server overlay, and the public export API. Set `ASCII_EXPORT_HMAC_SECRET` and `FILE_MANAGEMENT_INTERNAL_TOKEN` to the same secrets on this worker and on the converter.

A local worker for development needs JDK 25 and Kafka at `localhost:9092`. The service listens on port **8081**. `bootRun` binds `127.0.0.1`.

```powershell
$env:ASCII_EXPORT_HMAC_SECRET = "replace-with-a-32-character-secret"
$env:FILE_MANAGEMENT_INTERNAL_TOKEN = "replace-with-a-long-random-secret"
.\gradlew.bat bootRun
```

Or `FILE_MANAGEMENT_INTERNAL_TOKEN=... ./gradlew bootRun`. The process listens on 8081 so a converter on the same machine can use `http://localhost:8081`. That bind is for local development on one machine. Compose and the home server leave 8081 unpublished.

Glyph rendering matches the converter: IBM Plex Mono for brightness, Cascadia Mono for braille, glyph size 12, dark or light background. JPEG, PNG, GIF, BMP, and TIFF use ImageIO. WebP uses FFmpeg with libwebp when `ffmpeg` is on PATH; otherwise the service uses the bundled `sober-imageio-webp` writer. The Docker image installs the distribution `ffmpeg` package.

```powershell
docker build -t file-management-service .
```

Build the image here when needed. Run it through Compose so 8081 stays on the Compose network. Do not commit the secrets.

Tests: `.\gradlew.bat test`.
