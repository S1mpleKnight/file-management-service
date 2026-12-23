package ivan.zelezinski.files;

public class InternalUnauthorizedException extends RuntimeException {

	public InternalUnauthorizedException() {
		super("internal-unauthorized");
	}

}
