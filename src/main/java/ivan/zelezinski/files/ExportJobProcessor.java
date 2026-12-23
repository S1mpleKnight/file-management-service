package ivan.zelezinski.files;

import java.awt.image.BufferedImage;
import java.time.Instant;
import java.util.Locale;
import java.util.Optional;
import java.util.concurrent.TimeUnit;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.MessageSource;
import org.springframework.http.HttpStatus;
import org.springframework.kafka.core.KafkaTemplate;
import org.springframework.stereotype.Service;

@Service
public class ExportJobProcessor {

	private final AsciiGlyphRasterizer rasterizer;
	private final RasterImageWriter writer;
	private final ExportFileStore store;
	private final KafkaTemplate<String, String> kafkaTemplate;
	private final ExportJson exportJson;
	private final MessageSource messageSource;
	private final String resultsTopic;

	public ExportJobProcessor(
			AsciiGlyphRasterizer rasterizer,
			RasterImageWriter writer,
			ExportFileStore store,
			KafkaTemplate<String, String> kafkaTemplate,
			ExportJson exportJson,
			MessageSource messageSource,
			@Value("${ascii.export.results-topic}") String resultsTopic) {
		this.rasterizer = rasterizer;
		this.writer = writer;
		this.store = store;
		this.kafkaTemplate = kafkaTemplate;
		this.exportJson = exportJson;
		this.messageSource = messageSource;
		this.resultsTopic = resultsTopic;
	}

	public void process(String payload) {
		ExportJob job;
		try {
			job = exportJson.readJob(payload);
		} catch (InvalidExportJobException ex) {
			String exportJobId = exportJson.readExportJobId(payload).orElse(null);
			if (exportJobId == null || exportJobId.isBlank()) {
				return;
			}
			publishFailure(exportJobId, null, ex.getCode(), HttpStatus.BAD_REQUEST.value());
			return;
		}
		String exportJobId = Optional.ofNullable(job).map(ExportJob::exportJobId).orElse(null);
		if (exportJobId == null || exportJobId.isBlank()) {
			return;
		}
		if (store.find(exportJobId).isPresent() || expired(job.createdAt())) {
			return;
		}
		try {
			if (!store.canStore(exportJobId)) {
				publishFailure(exportJobId, job.fileName(), "store-full", HttpStatus.CONFLICT.value());
				return;
			}
			storeAndSucceed(job);
		} catch (ExportStoreFullException ex) {
			publishFailure(exportJobId, job.fileName(), "store-full", HttpStatus.CONFLICT.value());
		} catch (InvalidExportJobException ex) {
			publishFailure(exportJobId, job.fileName(), ex.getCode(), HttpStatus.BAD_REQUEST.value());
		} catch (ImageTooLargeException ex) {
			publishFailure(exportJobId, job.fileName(), "image-too-large", HttpStatus.CONTENT_TOO_LARGE.value());
		} catch (WebpEncodeException ex) {
			publishFailure(exportJobId, job.fileName(), "webp-encode-failed", HttpStatus.SERVICE_UNAVAILABLE.value());
		} catch (RuntimeException ex) {
			publishFailure(exportJobId, job.fileName(), "export-failed", HttpStatus.INTERNAL_SERVER_ERROR.value());
		}
	}

	private void storeAndSucceed(ExportJob job) {
		validate(job);
		Background background = Background.parse(job.background());
		Algorithm algorithm = Algorithm.parse(job.algorithm());
		ExportFormat format = ExportFormat.parse(job.format());
		BufferedImage raster = rasterizer.render(job.ascii(), job.width(), job.height(), background, algorithm);
		byte[] bytes = writer.write(raster, format);
		String fileName = fileName(job.fileName(), format);
		Instant storedAt = Optional.ofNullable(job.createdAt()).orElseGet(Instant::now);
		store.put(new StoredExportFile(
				job.exportJobId(), bytes, format.mediaType(), fileName, storedAt, job.accessToken()));
		publish(new ExportJobResult(
				job.exportJobId(),
				ExportStatus.SUCCEEDED.name(),
				format.mediaType(),
				fileName,
				null));
	}

	private static void validate(ExportJob job) {
		SheetLimits.requireValid(job.ascii(), job.width(), job.height());
		String accessToken = Optional.ofNullable(job.accessToken()).orElse("");
		if (accessToken.isBlank()) {
			throw new InvalidExportJobException("invalid-export-job");
		}
	}

	private static boolean expired(Instant createdAt) {
		return createdAt == null || createdAt.isBefore(Instant.now().minus(ExportFileStore.TTL));
	}

	private static String fileName(String requested, ExportFormat format) {
		String name = Optional.ofNullable(requested).orElse("").strip();
		if (name.isEmpty()) {
			return "ascii." + format.extension();
		}
		return name;
	}

	private void publishFailure(String exportJobId, String fileName, String code, int status) {
		Locale locale = Locale.ENGLISH;
		ExportProblem problem = new ExportProblem(
				messageSource.getMessage(code + ".title", null, locale),
				messageSource.getMessage(code + ".detail", null, locale),
				status);
		publish(new ExportJobResult(
				exportJobId,
				ExportStatus.FAILED.name(),
				null,
				fileName,
				problem));
	}

	private void publish(ExportJobResult result) {
		try {
			kafkaTemplate.send(resultsTopic, result.exportJobId(), exportJson.writeResult(result))
					.get(5, TimeUnit.SECONDS);
		} catch (Exception ex) {
			throw new IllegalStateException("Export result could not be published", ex);
		}
	}

}
