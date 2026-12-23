package ivan.zelezinski.files;

public class InvalidExportJobException extends RuntimeException {

	private final String code;

	public InvalidExportJobException(String code) {
		super(code);
		this.code = code;
	}

	public String getCode() {
		return code;
	}

}
