package com.hundun.server.license;

import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.security.GeneralSecurityException;
import java.security.KeyFactory;
import java.security.MessageDigest;
import java.security.Signature;
import java.security.interfaces.RSAPrivateCrtKey;
import java.security.spec.PKCS8EncodedKeySpec;
import java.util.Base64;
import java.util.HexFormat;
import java.util.Map;
import java.util.TreeMap;

@Component
class ActivationSigner {

    static final String PRODUCT = "hundun-error-notebook";
    static final int PROTOCOL = 1;
    private static final Logger LOG = LoggerFactory.getLogger(ActivationSigner.class);
    private static final Base64.Encoder BASE64_URL = Base64.getUrlEncoder().withoutPadding();

    private final ObjectMapper json = new ObjectMapper();
    private final RSAPrivateCrtKey key;

    ActivationSigner(@Value("${HUNDUN_ACTIVATION_KEY_FILE:}") String keyFile) {
        key = loadKey(keyFile);
    }

    boolean ready() {
        return key != null;
    }

    String issue(long id, String device, long issuedAt) {
        if (!ready()) throw new IllegalStateException("Activation signing key is unavailable");
        try {
            byte[] digest = MessageDigest.getInstance("SHA-256")
                    .digest(Long.toString(id).getBytes(StandardCharsets.US_ASCII));
            String cid = HexFormat.of().formatHex(digest, 0, 4);
            var claims = new TreeMap<>(Map.of(
                    "cid", cid, "dev", device, "iat", issuedAt,
                    "lic", "perpetual", "prod", PRODUCT, "v", PROTOCOL));
            String payload = BASE64_URL.encodeToString(json.writeValueAsBytes(claims));
            Signature signer = Signature.getInstance("SHA256withRSA");
            signer.initSign(key);
            signer.update(payload.getBytes(StandardCharsets.US_ASCII));
            return payload + "." + BASE64_URL.encodeToString(signer.sign());
        } catch (GeneralSecurityException | JsonProcessingException ex) {
            throw new IllegalStateException("Unable to issue activation certificate", ex);
        }
    }

    private static RSAPrivateCrtKey loadKey(String keyFile) {
        if (keyFile.isBlank()) return null;
        try {
            String pem = Files.readString(Path.of(keyFile)).strip();
            if (!pem.startsWith("-----BEGIN PRIVATE KEY-----") || !pem.endsWith("-----END PRIVATE KEY-----")) {
                throw new IllegalArgumentException("Expected PKCS#8 PEM");
            }
            byte[] der = Base64.getDecoder().decode(pem.replace("-----BEGIN PRIVATE KEY-----", "")
                    .replace("-----END PRIVATE KEY-----", "").replaceAll("\\s", ""));
            var privateKey = KeyFactory.getInstance("RSA").generatePrivate(new PKCS8EncodedKeySpec(der));
            if (privateKey instanceof RSAPrivateCrtKey rsa
                    && rsa.getModulus().bitLength() == 2048 && rsa.getPublicExponent().intValueExact() == 65537) {
                return rsa;
            }
            throw new IllegalArgumentException("Expected RSA-2048 with public exponent 65537");
        } catch (IOException | GeneralSecurityException | RuntimeException ex) {
            LOG.error("Cannot load software activation signing key type={}", ex.getClass().getSimpleName());
            return null;
        }
    }
}
