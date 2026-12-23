package ivan.zelezinski.files;

import java.util.Locale;
import org.springframework.context.MessageSource;
import org.springframework.http.HttpStatus;
import org.springframework.http.ProblemDetail;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;
import org.springframework.web.context.request.WebRequest;
import org.springframework.web.servlet.mvc.method.annotation.ResponseEntityExceptionHandler;

@RestControllerAdvice
public class ExportExceptionHandler extends ResponseEntityExceptionHandler {

	private final MessageSource messageSource;

	public ExportExceptionHandler(MessageSource messageSource) {
		this.messageSource = messageSource;
	}

	@ExceptionHandler(ExportFileNotFoundException.class)
	public ProblemDetail handleExportFileNotFound(ExportFileNotFoundException ex, WebRequest request) {
		return problem(HttpStatus.NOT_FOUND, "export-not-found", request);
	}

	@ExceptionHandler(InternalUnauthorizedException.class)
	public ProblemDetail handleInternalUnauthorized(InternalUnauthorizedException ex, WebRequest request) {
		return problem(HttpStatus.UNAUTHORIZED, "internal-unauthorized", request);
	}

	private ProblemDetail problem(HttpStatus status, String code, WebRequest request) {
		Locale locale = request.getLocale();
		ProblemDetail problem = ProblemDetail.forStatus(status);
		problem.setTitle(messageSource.getMessage(code + ".title", null, locale));
		problem.setDetail(messageSource.getMessage(code + ".detail", null, locale));
		return problem;
	}

}
