# file-management-service

Internal Spring Boot worker that rasterizes an already-converted ASCII sheet into an image file.

It does not convert images to ASCII. The neighboring `ascii-image-converter` produces the sheet, publishes an export job, and later reads the finished file. Browsers and other clients use the converter API: `POST /api/export/jobs`, `GET /api/export/jobs/{exportJobId}`, and `GET /api/export/jobs/{exportJobId}/file`. They do not call this service.

## Compose network

Compose in `ascii-image-converter` starts this worker as `file-management`. Port **8081** stays on the Compose network (`expose`, not `ports`). The converter reaches it at `http://file-management:8081`. Local Compose publishes the API on `127.0.0.1:8080`. The home-server overlay publishes only the frontend.

Leave 8081 unpublished on the host. Kafka and this worker belong on that same Compose network.

## Internal contract

This contract is for the converter and this worker on the Compose network.

Kafka topics `ascii.export.jobs` and `ascii.export.results` carry JSON. Image bytes stay off Kafka. Job fields: `exportJobId`, `ascii`, `width`, `height`, `background`, `algorithm`, `format`, `fileName`. `background` is `dark` or `light`. `algorithm` is `brightness` or `braille`. `format` is `jpeg`, `png`, `gif`, `bmp`, `tiff`, or `webp`. Result fields: `exportJobId`, `status`, `contentType`, `fileName`, `problem`. `status` is `SUCCEEDED` or `FAILED`. On failure, `problem` includes `title`, `detail`, and `status` when practical.

The converter then reads the file with Compose-only HTTP:

`GET /internal/exports/{exportJobId}/file`

That path is for the Compose network. Missing or expired files return 404 Problem Details. Files stay in memory for 15 minutes. The service rasterizes one export at a time and keeps at most 32 live files. A job that arrives when the store is full is published as `FAILED` with Problem Details status 409 and code `store-full`.

## Run

Start the stack from `ascii-image-converter` with `docker compose up --build`. Clone this repository as a sibling first. That README covers Windows PATH, the home-server overlay, and the public export API.

A local worker for development needs JDK 25 and Kafka at `localhost:9092`.

```powershell
.\gradlew.bat bootRun
```

Or `./gradlew bootRun`. The process listens on 8081 so a converter on the same machine can use `http://localhost:8081`. That bind is for local development on one machine. Compose and the home server leave 8081 unpublished.

Glyph rendering matches the converter: IBM Plex Mono for brightness, Cascadia Mono for braille, glyph size 12, dark or light background. JPEG, PNG, GIF, BMP, and TIFF use ImageIO. WebP uses FFmpeg with libwebp when `ffmpeg` is on PATH; otherwise the service uses the bundled `sober-imageio-webp` writer. The Docker image installs the distribution `ffmpeg` package.

```powershell
docker build -t file-management-service .
```

Build the image here when needed. Run it through Compose so 8081 stays on the Compose network.

Tests: `.\gradlew.bat test`.
