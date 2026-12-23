package ivan.zelezinski.files;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.awt.image.BufferedImage;
import java.io.ByteArrayInputStream;
import javax.imageio.ImageIO;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;

@SpringBootTest
class ExportFormatsTest {

	@Autowired
	private AsciiGlyphRasterizer rasterizer;

	@Autowired
	private RasterImageWriter writer;

	@Test
	void writesJpegPngGifBmpTiffAndWebp() throws Exception {
		BufferedImage image = rasterizer.render("@@\n@@", 2, 2, Background.DARK, Algorithm.BRIGHTNESS);
		assertWritten(image, ExportFormat.JPEG);
		assertWritten(image, ExportFormat.PNG);
		assertWritten(image, ExportFormat.GIF);
		assertWritten(image, ExportFormat.BMP);
		assertWritten(image, ExportFormat.TIFF);
		byte[] webp = writer.write(image, ExportFormat.WEBP);
		assertEquals(ExportFormat.WEBP, ImageFormat.detect(webp).orElseThrow());
		assertReadable(webp);
	}

	private void assertWritten(BufferedImage image, ExportFormat format) throws Exception {
		byte[] bytes = writer.write(image, format);
		assertEquals(format, ImageFormat.detect(bytes).orElseThrow());
		assertReadable(bytes);
	}

	private static void assertReadable(byte[] body) throws Exception {
		BufferedImage image = ImageIO.read(new ByteArrayInputStream(body));
		assertTrue(image != null && image.getWidth() > 0 && image.getHeight() > 0);
	}

}
