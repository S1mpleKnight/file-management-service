package ivan.zelezinski.files;

final class SheetLimits {

	static final int MIN_WIDTH = 20;
	static final int MAX_WIDTH = 400;
	static final int MIN_HEIGHT = 1;
	static final int MAX_HEIGHT = 400;

	private SheetLimits() {
	}

	static void requireValid(String ascii, int width, int height) {
		if (ascii == null
				|| width < MIN_WIDTH
				|| width > MAX_WIDTH
				|| height < MIN_HEIGHT
				|| height > MAX_HEIGHT) {
			throw new InvalidExportJobException("invalid-export-job");
		}
		int expectedLength = width * height + (height - 1);
		if (ascii.length() != expectedLength) {
			throw new InvalidExportJobException("invalid-export-job");
		}
		String[] lines = ascii.split("\n", -1);
		if (lines.length != height) {
			throw new InvalidExportJobException("invalid-export-job");
		}
		for (String line : lines) {
			if (line.length() != width) {
				throw new InvalidExportJobException("invalid-export-job");
			}
		}
	}

}
