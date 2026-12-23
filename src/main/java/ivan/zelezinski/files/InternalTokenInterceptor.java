package ivan.zelezinski.files;

import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.util.Optional;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;
import org.springframework.web.servlet.HandlerInterceptor;

@Component
public class InternalTokenInterceptor implements HandlerInterceptor {

	static final String HEADER = "X-Internal-Token";

	private final byte[] expectedDigest;

	public InternalTokenInterceptor(@Value("${ascii.internal.token}") String token) {
		this.expectedDigest = digest(token);
	}

	@Override
	public boolean preHandle(HttpServletRequest request, HttpServletResponse response, Object handler) {
		String provided = Optional.ofNullable(request.getHeader(HEADER)).orElse("");
		if (expectedDigest.length == 0 || !MessageDigest.isEqual(expectedDigest, digest(provided))) {
			throw new InternalUnauthorizedException();
		}
		return true;
	}

	private static byte[] digest(String token) {
		if (token == null || token.isBlank()) {
			return new byte[0];
		}
		try {
			return MessageDigest.getInstance("SHA-256").digest(token.getBytes(StandardCharsets.UTF_8));
		} catch (NoSuchAlgorithmException ex) {
			throw new IllegalStateException(ex);
		}
	}

}
