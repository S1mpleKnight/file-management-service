package ivan.zelezinski.files;

import java.util.Locale;
import java.util.Optional;

public enum Algorithm {
	BRIGHTNESS,
	BRAILLE;

	public static Algorithm parse(String value) {
		String normalized = Optional.ofNullable(value).orElse("").strip().toLowerCase(Locale.ROOT);
		return switch (normalized) {
			case "brightness" -> BRIGHTNESS;
			case "braille" -> BRAILLE;
			default -> throw new InvalidExportJobException("invalid-export-job");
		};
	}

	public boolean usesBrailleAspect() {
		return this == BRAILLE;
	}
}
