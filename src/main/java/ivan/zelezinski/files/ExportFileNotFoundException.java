package ivan.zelezinski.files;

public class ExportFileNotFoundException extends RuntimeException {

	public ExportFileNotFoundException() {
		super("export-not-found");
	}

}
