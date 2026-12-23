package ivan.zelezinski.files;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.awt.image.BufferedImage;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;

@SpringBootTest
class AsciiGlyphRasterizerTest {

	private static final int DARK_PAPER = 0x000000;

	@Autowired
	private AsciiGlyphRasterizer rasterizer;

	@Test
	void darkSheetUsesLightInkOnDarkPaper() {
		BufferedImage image = rasterizer.render("@@\n@@", 2, 2, Background.DARK, Algorithm.BRIGHTNESS);

		assertTrue(image.getWidth() >= 2);
		assertTrue(image.getHeight() >= 2);
		assertEquals(DARK_PAPER, image.getRGB(0, 0) & 0xffffff);
	}

	@Test
	void lightSheetUsesLightMatte() {
		BufferedImage image = rasterizer.render(".", 1, 1, Background.LIGHT, Algorithm.BRIGHTNESS);

		assertEquals(0xf5f5f5, image.getRGB(0, 0) & 0xffffff);
	}

	@Test
	void brailleSheetDrawsKnownCellsOnDarkPaper() {
		BufferedImage dotted = rasterizer.render("\u2801\u2801", 2, 1, Background.DARK, Algorithm.BRAILLE);
		BufferedImage blank = rasterizer.render("\u2800\u2800", 2, 1, Background.DARK, Algorithm.BRAILLE);
		BufferedImage full = rasterizer.render("\u28ff\u28ff", 2, 1, Background.DARK, Algorithm.BRAILLE);

		assertTrue(dotted.getWidth() >= 2);
		assertTrue(dotted.getHeight() >= 1);
		assertEquals(DARK_PAPER, dotted.getRGB(0, 0) & 0xffffff);
		assertTrue(containsInk(dotted, DARK_PAPER), "Braille dots-1 must paint ink");
		assertFalse(containsInk(blank, DARK_PAPER), "Braille blank cells must stay paper");
		assertFalse(containsInkBelowMidline(dotted, DARK_PAPER), "Dots-1 must leave the lower cell empty");
		assertTrue(containsInkBelowMidline(full, DARK_PAPER), "A full Braille cell must paint lower dots");
	}

	private static boolean containsInk(BufferedImage image, int paper) {
		return inkCount(image, paper, 0, image.getHeight()) > 0;
	}

	private static boolean containsInkBelowMidline(BufferedImage image, int paper) {
		return inkCount(image, paper, image.getHeight() / 2, image.getHeight()) > 0;
	}

	private static int inkCount(BufferedImage image, int paper, int fromY, int toY) {
		int ink = 0;
		for (int y = fromY; y < toY; y++) {
			for (int x = 0; x < image.getWidth(); x++) {
				if ((image.getRGB(x, y) & 0xffffff) != paper) {
					ink++;
				}
			}
		}
		return ink;
	}

}
