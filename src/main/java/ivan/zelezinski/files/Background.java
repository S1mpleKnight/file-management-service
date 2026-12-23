package ivan.zelezinski.files;

import java.util.Locale;
import java.util.Optional;

public enum Background {
	DARK,
	LIGHT;

	public static Background parse(String value) {
		String normalized = Optional.ofNullable(value).orElse("").strip().toLowerCase(Locale.ROOT);
		return switch (normalized) {
			case "dark" -> DARK;
			case "light" -> LIGHT;
			default -> throw new InvalidExportJobException("invalid-export-job");
		};
	}
}
