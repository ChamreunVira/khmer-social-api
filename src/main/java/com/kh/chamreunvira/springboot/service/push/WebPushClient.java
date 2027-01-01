package com.kh.chamreunvira.springboot.service.push;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.kh.chamreunvira.springboot.config.PushProperties;
import com.kh.chamreunvira.springboot.model.PushSubscription;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Component;

import javax.crypto.Cipher;
import javax.crypto.KeyAgreement;
import javax.crypto.Mac;
import javax.crypto.spec.GCMParameterSpec;
import javax.crypto.spec.SecretKeySpec;
import java.io.ByteArrayOutputStream;
import java.math.BigInteger;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.ByteBuffer;
import java.nio.charset.StandardCharsets;
import java.security.AlgorithmParameters;
import java.security.KeyFactory;
import java.security.KeyPair;
import java.security.KeyPairGenerator;
import java.security.PrivateKey;
import java.security.Signature;
import java.security.interfaces.ECPrivateKey;
import java.security.interfaces.ECPublicKey;
import java.security.spec.ECGenParameterSpec;
import java.security.spec.ECParameterSpec;
import java.security.spec.ECPoint;
import java.security.spec.ECPrivateKeySpec;
import java.security.spec.ECPublicKeySpec;
import java.security.spec.PKCS8EncodedKeySpec;
import java.time.Duration;
import java.time.Instant;
import java.util.Arrays;
import java.util.Base64;
import java.util.LinkedHashMap;
import java.util.Map;

/**
 * Minimal RFC 8291 (aes128gcm) / RFC 8292 (VAPID ES256) Web Push client built
 * only on JDK crypto and HttpClient, so no extra dependencies are required.
 */
@Slf4j
@Component
@RequiredArgsConstructor
public class WebPushClient {

    private static final String CURVE = "secp256r1";
    private static final int RECORD_SIZE = 4096;
    private static final int MAX_ATTEMPTS = 3;

    private final PushProperties properties;
    private final ObjectMapper objectMapper;

    private final HttpClient httpClient = HttpClient.newBuilder()
            .connectTimeout(Duration.ofSeconds(10))
            .build();

    public boolean isConfigured() {
        return properties.isEnabled()
                && !isBlank(properties.getPublicKey())
                && !isBlank(properties.getPrivateKey());
    }

    public String getPublicKey() {
        return properties.getPublicKey();
    }

    public WebPushResult send(PushSubscription subscription, String jsonPayload) {
        if (!isConfigured()) {
            return WebPushResult.configurationError("Web Push is not configured.");
        }
        if (subscription == null || isBlank(subscription.getEndpoint())) {
            return WebPushResult.invalid(400, "Subscription endpoint is missing.");
        }

        URI endpoint;
        try {
            endpoint = URI.create(subscription.getEndpoint());
            if (endpoint.getScheme() == null || endpoint.getHost() == null) {
                return WebPushResult.invalid(400, "Subscription endpoint is invalid.");
            }
        } catch (IllegalArgumentException ex) {
            return WebPushResult.invalid(400, "Subscription endpoint is invalid.");
        }

        try {
            byte[] body = encryptPayload(subscription, jsonPayload.getBytes(StandardCharsets.UTF_8));
            String authorization = buildVapidAuthorization(endpoint);
            HttpRequest request = HttpRequest.newBuilder(endpoint)
                    .timeout(Duration.ofSeconds(15))
                    .header("Content-Type", "application/octet-stream")
                    .header("Content-Encoding", "aes128gcm")
                    .header("TTL", String.valueOf(Math.max(0, properties.getTtlSeconds())))
                    .header("Urgency", "normal")
                    .header("Authorization", authorization)
                    .POST(HttpRequest.BodyPublishers.ofByteArray(body))
                    .build();

            HttpResponse<Void> response = httpClient.send(request, HttpResponse.BodyHandlers.discarding());
            int status = response.statusCode();
            if (status >= 200 && status < 300) {
                return WebPushResult.success(status);
            }
            if (status == 404 || status == 410) {
                return WebPushResult.invalid(status, "Subscription is no longer valid.");
            }
            if (status == 400 || status == 403 || status == 413) {
                return WebPushResult.invalid(status, "Push service rejected subscription.");
            }
            if (status == 429 || status >= 500) {
                return WebPushResult.transientFailure(status, "Push service temporarily unavailable.");
            }
            return WebPushResult.invalid(status, "Push service rejected the request.");
        } catch (InterruptedException ex) {
            Thread.currentThread().interrupt();
            return WebPushResult.transientFailure(0, "Push delivery interrupted.");
        } catch (Exception ex) {
            log.debug("Push delivery failed for endpoint {}: {}", endpoint, ex.getMessage());
            return WebPushResult.transientFailure(0, ex.getMessage());
        }
    }

    /**
     * Retries transient failures while never retrying success or invalid
     * subscriptions.
     */
    public WebPushResult sendWithRetry(PushSubscription subscription, String jsonPayload) {
        WebPushResult result = null;
        for (int attempt = 1; attempt <= MAX_ATTEMPTS; attempt++) {
            result = send(subscription, jsonPayload);
            if (result.outcome() != WebPushResult.Outcome.TRANSIENT_FAILURE) {
                return result;
            }
            if (attempt < MAX_ATTEMPTS) {
                try {
                    Thread.sleep(200L * attempt);
                } catch (InterruptedException ex) {
                    Thread.currentThread().interrupt();
                    break;
                }
            }
        }
        return result == null
                ? WebPushResult.transientFailure(0, "Push delivery failed.")
                : result;
    }

    private String buildVapidAuthorization(URI endpoint) throws Exception {
        String audience = endpoint.getScheme() + "://" + endpoint.getRawAuthority();
        Map<String, Object> header = new LinkedHashMap<>();
        header.put("typ", "JWT");
        header.put("alg", "ES256");
        Map<String, Object> claims = new LinkedHashMap<>();
        claims.put("aud", audience);
        claims.put("exp", Instant.now().plusSeconds(12 * 3600).getEpochSecond());
        claims.put("sub", properties.getSubject());

        String encodedHeader = base64Url(objectMapper.writeValueAsBytes(header));
        String encodedClaims = base64Url(objectMapper.writeValueAsBytes(claims));
        String signingInput = encodedHeader + "." + encodedClaims;

        PrivateKey privateKey = decodeVapidPrivateKey(properties.getPrivateKey());
        Signature signature = Signature.getInstance("SHA256withECDSA");
        signature.initSign(privateKey);
        signature.update(signingInput.getBytes(StandardCharsets.US_ASCII));
        byte[] joseSignature = derToJose(signature.sign(), 64);
        String token = signingInput + "." + base64Url(joseSignature);
        return "vapid t=" + token + ", k=" + properties.getPublicKey();
    }

    private PrivateKey decodeVapidPrivateKey(String value) throws Exception {
        byte[] bytes = decodeBase64Url(value);
        KeyFactory keyFactory = KeyFactory.getInstance("EC");
        if (bytes.length > 0 && bytes[0] == 0x30) {
            return keyFactory.generatePrivate(new PKCS8EncodedKeySpec(bytes));
        }
        // Raw 32-byte VAPID private scalar.
        ECParameterSpec params = ecParameterSpec();
        BigInteger d = new BigInteger(1, bytes);
        return keyFactory.generatePrivate(new ECPrivateKeySpec(d, params));
    }

    private byte[] encryptPayload(PushSubscription subscription, byte[] payload) throws Exception {
        if (payload.length > RECORD_SIZE - 17) {
            throw new IllegalArgumentException("Push payload is too large.");
        }
        ECPublicKey userPublicKey = parseUncompressedPublicKey(decodeBase64Url(subscription.getP256dh()));
        byte[] authSecret = decodeBase64Url(subscription.getAuth());
        if (authSecret.length == 0) {
            throw new IllegalArgumentException("Push auth secret is empty.");
        }

        KeyPairGenerator generator = KeyPairGenerator.getInstance("EC");
        generator.initialize(new ECGenParameterSpec(CURVE));
        KeyPair ephemeral = generator.generateKeyPair();
        ECPublicKey ephemeralPublic = (ECPublicKey) ephemeral.getPublic();
        byte[] ephemeralPublicBytes = toUncompressedPoint(ephemeralPublic);

        KeyAgreement agreement = KeyAgreement.getInstance("ECDH");
        agreement.init(ephemeral.getPrivate());
        agreement.doPhase(userPublicKey, true);
        byte[] sharedSecret = agreement.generateSecret();

        ByteArrayOutputStream keyInfo = new ByteArrayOutputStream();
        keyInfo.write("WebPush: info".getBytes(StandardCharsets.US_ASCII));
        keyInfo.write(0);
        keyInfo.write(toUncompressedPoint(userPublicKey));
        keyInfo.write(ephemeralPublicBytes);

        byte[] prkKey = hkdfExtract(authSecret, sharedSecret);
        byte[] ikm = hkdfExpand(prkKey, keyInfo.toByteArray(), 32);

        byte[] salt = new byte[16];
        java.security.SecureRandom secureRandom = new java.security.SecureRandom();
        secureRandom.nextBytes(salt);

        byte[] cek = hkdfExpand(
                hkdfExtract(salt, ikm),
                "Content-Encoding: aes128gcm\u0000".getBytes(StandardCharsets.US_ASCII),
                16
        );
        byte[] nonce = hkdfExpand(
                hkdfExtract(salt, ikm),
                "Content-Encoding: nonce\u0000".getBytes(StandardCharsets.US_ASCII),
                12
        );

        ByteArrayOutputStream header = new ByteArrayOutputStream();
        header.write(salt);
        header.write(ByteBuffer.allocate(4).putInt(RECORD_SIZE).array());
        header.write(ephemeralPublicBytes.length);
        header.write(ephemeralPublicBytes);

        byte[] plaintext = concatenate(payload, new byte[]{0x02});

        Cipher cipher = Cipher.getInstance("AES/GCM/NoPadding");
        cipher.init(Cipher.ENCRYPT_MODE, new SecretKeySpec(cek, "AES"), new GCMParameterSpec(128, nonce));
        cipher.updateAAD(header.toByteArray());
        byte[] ciphertext = cipher.doFinal(plaintext);

        return concatenate(header.toByteArray(), ciphertext);
    }

    private ECPublicKey parseUncompressedPublicKey(byte[] bytes) throws Exception {
        byte[] pointBytes = bytes;
        if (pointBytes.length == 64) {
            byte[] prefixed = new byte[65];
            prefixed[0] = 0x04;
            System.arraycopy(pointBytes, 0, prefixed, 1, 64);
            pointBytes = prefixed;
        }
        if (pointBytes.length != 65 || pointBytes[0] != 0x04) {
            throw new IllegalArgumentException("Invalid p256dh public key.");
        }
        byte[] x = Arrays.copyOfRange(pointBytes, 1, 33);
        byte[] y = Arrays.copyOfRange(pointBytes, 33, 65);
        ECPoint point = new ECPoint(new BigInteger(1, x), new BigInteger(1, y));
        ECPublicKeySpec keySpec = new ECPublicKeySpec(point, ecParameterSpec());
        return (ECPublicKey) KeyFactory.getInstance("EC").generatePublic(keySpec);
    }

    private byte[] toUncompressedPoint(ECPublicKey key) {
        ECPoint point = key.getW();
        return concatenate(
                new byte[]{0x04},
                concatenate(toFixedLength(point.getAffineX(), 32), toFixedLength(point.getAffineY(), 32))
        );
    }

    private ECParameterSpec ecParameterSpec() throws Exception {
        AlgorithmParameters parameters = AlgorithmParameters.getInstance("EC");
        parameters.init(new ECGenParameterSpec(CURVE));
        return parameters.getParameterSpec(ECParameterSpec.class);
    }

    private static byte[] hkdfExtract(byte[] salt, byte[] ikm) throws Exception {
        Mac mac = Mac.getInstance("HmacSHA256");
        mac.init(new SecretKeySpec(salt.length == 0 ? new byte[32] : salt, "HmacSHA256"));
        return mac.doFinal(ikm);
    }

    private static byte[] hkdfExpand(byte[] prk, byte[] info, int length) throws Exception {
        Mac mac = Mac.getInstance("HmacSHA256");
        mac.init(new SecretKeySpec(prk, "HmacSHA256"));
        ByteArrayOutputStream output = new ByteArrayOutputStream();
        byte[] previous = new byte[0];
        int counter = 1;
        while (output.size() < length) {
            mac.reset();
            mac.update(previous);
            mac.update(info);
            mac.update((byte) counter++);
            previous = mac.doFinal();
            output.write(previous);
        }
        return Arrays.copyOf(output.toByteArray(), length);
    }

    private static byte[] derToJose(byte[] der, int outputLength) {
        int offset = 0;
        if (der[offset++] != 0x30) {
            throw new IllegalArgumentException("Invalid DER signature.");
        }
        int seqLength = der[offset] & 0xff;
        if ((seqLength & 0x80) != 0) {
            int count = seqLength & 0x7f;
            seqLength = 0;
            for (int i = 0; i < count; i++) {
                seqLength = (seqLength << 8) | (der[offset + 1 + i] & 0xff);
            }
            offset += 1 + count;
        } else {
            offset++;
        }
        if (der[offset++] != 0x02) {
            throw new IllegalArgumentException("Invalid DER signature: missing R.");
        }
        int rLength = der[offset++] & 0xff;
        byte[] r = Arrays.copyOfRange(der, offset, offset + rLength);
        offset += rLength;
        if (der[offset++] != 0x02) {
            throw new IllegalArgumentException("Invalid DER signature: missing S.");
        }
        int sLength = der[offset++] & 0xff;
        byte[] s = Arrays.copyOfRange(der, offset, offset + sLength);

        byte[] jose = new byte[outputLength];
        copySignedInt(r, jose, 0, outputLength / 2);
        copySignedInt(s, jose, outputLength / 2, outputLength / 2);
        return jose;
    }

    private static void copySignedInt(byte[] source, byte[] target, int offset, int length) {
        int sourceOffset = 0;
        while (sourceOffset < source.length - length && source[sourceOffset] == 0) {
            sourceOffset++;
        }
        int copyLength = Math.min(source.length - sourceOffset, length);
        System.arraycopy(source, sourceOffset, target, offset + length - copyLength, copyLength);
    }

    private static byte[] toFixedLength(BigInteger value, int length) {
        byte[] bytes = value.toByteArray();
        if (bytes.length == length) {
            return bytes;
        }
        if (bytes.length > length && bytes[0] == 0) {
            return Arrays.copyOfRange(bytes, bytes.length - length, bytes.length);
        }
        byte[] fixed = new byte[length];
        int copyLength = Math.min(bytes.length, length);
        System.arraycopy(bytes, bytes.length - copyLength, fixed, length - copyLength, copyLength);
        return fixed;
    }

    private static byte[] concatenate(byte[]... arrays) {
        int length = 0;
        for (byte[] array : arrays) {
            length += array.length;
        }
        byte[] result = new byte[length];
        int offset = 0;
        for (byte[] array : arrays) {
            System.arraycopy(array, 0, result, offset, array.length);
            offset += array.length;
        }
        return result;
    }

    private static byte[] decodeBase64Url(String value) {
        String normalized = value.trim().replace('+', '-').replace('/', '_').replace("=", "");
        return Base64.getUrlDecoder().decode(normalized);
    }

    private static String base64Url(byte[] bytes) {
        return Base64.getUrlEncoder().withoutPadding().encodeToString(bytes);
    }

    private static boolean isBlank(String value) {
        return value == null || value.trim().isEmpty();
    }
}
