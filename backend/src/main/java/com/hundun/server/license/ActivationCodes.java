package com.hundun.server.license;

import java.security.SecureRandom;
import java.util.Locale;
import java.util.stream.Collectors;
import java.util.stream.IntStream;

final class ActivationCodes {

    private static final String PREFIX = "HDNB";
    private static final String BASE32 = "0123456789ABCDEFGHJKMNPQRSTVWXYZ";
    private static final String CHECK_ALPHABET = BASE32 + "*~$=U";
    private static final int BODY_LENGTH = 16;
    private static final SecureRandom RANDOM = new SecureRandom();

    private ActivationCodes() {
    }

    static String generate() {
        StringBuilder body = new StringBuilder(BODY_LENGTH);
        for (int index = 0; index < BODY_LENGTH - 1; index++) {
            body.append(BASE32.charAt(RANDOM.nextInt(BASE32.length())));
        }
        return format(body.append(checkDigit(body)).toString());
    }

    static String canonical(String raw) {
        if (raw == null || raw.length() > 64) return null;
        String body = raw.strip().toUpperCase(Locale.ROOT)
                .replace("-", "").replace(" ", "").replace("\u00a0", "");
        if (body.length() > BODY_LENGTH && body.startsWith(PREFIX)) {
            body = body.substring(PREFIX.length());
        }
        body = body.replace('I', '1').replace('L', '1').replace('O', '0');
        if (body.length() != BODY_LENGTH) return null;
        char expected = checkDigit(body.substring(0, BODY_LENGTH - 1));
        return expected != '\0' && expected == body.charAt(BODY_LENGTH - 1) ? format(body) : null;
    }

    private static char checkDigit(CharSequence body) {
        int remainder = 0;
        for (int index = 0; index < body.length(); index++) {
            int value = BASE32.indexOf(body.charAt(index));
            if (value < 0) return '\0';
            remainder = (remainder * BASE32.length() + value) % CHECK_ALPHABET.length();
        }
        return CHECK_ALPHABET.charAt(remainder);
    }

    private static String format(String body) {
        return IntStream.range(0, 4)
                .mapToObj(group -> body.substring(group * 4, group * 4 + 4))
                .collect(Collectors.joining("-", PREFIX + "-", ""));
    }
}
