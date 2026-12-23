package ivan.zelezinski.files;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.util.HexFormat;
import java.util.Optional;
import javax.crypto.Mac;
import javax.crypto.spec.SecretKeySpec;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;

@Component
public class ExportJobHmac {

	public static final String HEADER = "ascii-export-hmac";

	private static final String ALGORITHM = "HmacSHA256";
	private static final int MIN_SECRET_LENGTH = 32;

	private final byte[] secret;

	public ExportJobHmac(@Value("${ascii.export.hmac-secret:}") String secret) {
		String value = Optional.ofNullable(secret).orElse("");
		this.secret = value.getBytes(StandardCharsets.UTF_8);
	}

	public boolean matches(String payload, byte[] header) {
		if (secret.length < MIN_SECRET_LENGTH || header == null || header.length == 0) {
			return false;
		}
		byte[] provided;
		try {
			provided = HexFormat.of().parseHex(new String(header, StandardCharsets.UTF_8).strip());
		} catch (IllegalArgumentException ex) {
			return false;
		}
		return MessageDigest.isEqual(digest(payload), provided);
	}

	private byte[] digest(String payload) {
		try {
			Mac mac = Mac.getInstance(ALGORITHM);
			mac.init(new SecretKeySpec(secret, ALGORITHM));
			return mac.doFinal(Optional.ofNullable(payload).orElse("").getBytes(StandardCharsets.UTF_8));
		} catch (Exception ex) {
			throw new IllegalStateException("Export HMAC could not be computed", ex);
		}
	}

}
