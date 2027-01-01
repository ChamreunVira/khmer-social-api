package com.kh.chamreunvira.springboot.service.push;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.kh.chamreunvira.springboot.config.PushProperties;
import com.kh.chamreunvira.springboot.model.PushSubscription;
import com.sun.net.httpserver.HttpServer;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import javax.crypto.Cipher;
import javax.crypto.KeyAgreement;
import javax.crypto.Mac;
import javax.crypto.spec.GCMParameterSpec;
import javax.crypto.spec.SecretKeySpec;
import java.io.ByteArrayOutputStream;
import java.math.BigInteger;
import java.net.InetSocketAddress;
import java.nio.ByteBuffer;
import java.nio.charset.StandardCharsets;
import java.security.AlgorithmParameters;
import java.security.KeyFactory;
import java.security.KeyPair;
import java.security.KeyPairGenerator;
import java.security.Signature;
import java.security.interfaces.ECPrivateKey;
import java.security.interfaces.ECPublicKey;
import java.security.spec.ECGenParameterSpec;
import java.security.spec.ECParameterSpec;
import java.security.spec.ECPoint;
import java.security.spec.ECPublicKeySpec;
import java.util.Arrays;
import java.util.Base64;
import java.util.concurrent.atomic.AtomicReference;

import static org.junit.jupiter.api.Assertions.*;

class WebPushClientTest {

    private static final String CURVE = "secp256r1";

    private HttpServer server;
    private final AtomicReference<byte[]> bodyRef = new AtomicReference<>();
    private final AtomicReference<String> authRef = new AtomicReference<>();
    private final AtomicReference<String> encodingRef = new AtomicReference<>();
    private final AtomicReference<Integer> responseStatus = new AtomicReference<>(201);

    @BeforeEach
    void startServer() throws Exception {
        server = HttpServer.create(new InetSocketAddress("127.0.0.1", 0), 0);
        server.createContext("/push", exchange -> {
            bodyRef.set(exchange.getRequestBody().readAllBytes());
            authRef.set(exchange.getRequestHeaders().getFirst("Authorization"));
            encodingRef.set(exchange.getRequestHeaders().getFirst("Content-Encoding"));
            int status = responseStatus.get();
            exchange.sendResponseHeaders(status, -1);
            exchange.close();
        });
        server.start();
    }

    @AfterEach
    void stopServer() {
        if (server != null) {
            server.stop(0);
        }
    }

    @Test
    void send_encryptsPayloadAndSignsVapidToken() throws Exception {
        KeyPair vapid = generateKeyPair();
        PushProperties properties = new PushProperties();
        properties.setEnabled(true);
        properties.setPublicKey(base64Url(uncompressedPoint((ECPublicKey) vapid.getPublic())));
        properties.setPrivateKey(base64Url(rawPrivateKey((ECPrivateKey) vapid.getPrivate())));
        properties.setSubject("mailto:test@khsocial.com");

        ObjectMapper objectMapper = new ObjectMapper();
        WebPushClient client = new WebPushClient(properties, objectMapper);

        KeyPair receiver = generateKeyPair();
        byte[] authSecret = new byte[]{1, 2, 3, 4, 5, 6, 7, 8, 9, 10, 11, 12, 13, 14, 15, 16};
        PushSubscription subscription = PushSubscription.builder()
                .endpoint("http://127.0.0.1:" + server.getAddress().getPort() + "/push")
                .p256dh(base64Url(uncompressedPoint((ECPublicKey) receiver.getPublic())))
                .auth(base64Url(authSecret))
                .build();

        String payload = "{\"title\":\"New post\",\"body\":\"Hello\",\"url\":\"/posts/1\"}";
        WebPushResult result = client.send(subscription, payload);

        assertEquals(WebPushResult.Outcome.SUCCESS, result.outcome());
        assertEquals(201, result.statusCode());
        assertEquals("aes128gcm", encodingRef.get());
        assertNotNull(authRef.get());
        assertTrue(authRef.get().startsWith("vapid t="));

        String plaintext = decrypt(
                bodyRef.get(),
                (ECPrivateKey) receiver.getPrivate(),
                uncompressedPoint((ECPublicKey) receiver.getPublic()),
                authSecret
        );
        assertEquals(payload, plaintext);

        verifyVapidToken(authRef.get(), (ECPublicKey) vapid.getPublic());
    }

    @Test
    void send_returnsInvalidForGoneSubscription() throws Exception {
        KeyPair vapid = generateKeyPair();
        PushProperties properties = new PushProperties();
        properties.setEnabled(true);
        properties.setPublicKey(base64Url(uncompressedPoint((ECPublicKey) vapid.getPublic())));
        properties.setPrivateKey(base64Url(rawPrivateKey((ECPrivateKey) vapid.getPrivate())));
        WebPushClient client = new WebPushClient(properties, new ObjectMapper());
        responseStatus.set(410);

        KeyPair receiver = generateKeyPair();
        PushSubscription subscription = PushSubscription.builder()
                .endpoint("http://127.0.0.1:" + server.getAddress().getPort() + "/push")
                .p256dh(base64Url(uncompressedPoint((ECPublicKey) receiver.getPublic())))
                .auth(base64Url(new byte[]{1, 2, 3, 4, 5, 6, 7, 8, 9, 10, 11, 12, 13, 14, 15, 16}))
                .build();

        WebPushResult result = client.send(subscription, "{}");

        assertEquals(WebPushResult.Outcome.INVALID_SUBSCRIPTION, result.outcome());
        assertEquals(410, result.statusCode());
    }

    @Test
    void send_returnsConfigurationErrorWhenKeysMissing() {
        PushProperties properties = new PushProperties();
        WebPushClient client = new WebPushClient(properties, new ObjectMapper());

        WebPushResult result = client.send(PushSubscription.builder().endpoint("https://push.example/x").build(), "{}");

        assertEquals(WebPushResult.Outcome.CONFIGURATION_ERROR, result.outcome());
        assertFalse(client.isConfigured());
    }

    private void verifyVapidToken(String authorization, ECPublicKey publicKey) throws Exception {
        assertTrue(authorization.startsWith("vapid t="));
        int keyIndex = authorization.indexOf(", k=");
        assertTrue(keyIndex > 8);
        String token = authorization.substring("vapid t=".length(), keyIndex);
        String[] parts = token.split("\\.");
        assertEquals(3, parts.length);

        JsonNode header = new ObjectMapper().readTree(Base64.getUrlDecoder().decode(parts[0]));
        JsonNode claims = new ObjectMapper().readTree(Base64.getUrlDecoder().decode(parts[1]));
        assertEquals("ES256", header.get("alg").asText());
        assertEquals("mailto:test@khsocial.com", claims.get("sub").asText());
        assertTrue(claims.get("aud").asText().endsWith(":" + server.getAddress().getPort()));

        byte[] jose = Base64.getUrlDecoder().decode(parts[2]);
        assertEquals(64, jose.length);
        byte[] r = new BigInteger(1, Arrays.copyOfRange(jose, 0, 32)).toByteArray();
        byte[] s = new BigInteger(1, Arrays.copyOfRange(jose, 32, 64)).toByteArray();
        byte[] der = derSignature(r, s);

        Signature signature = Signature.getInstance("SHA256withECDSA");
        signature.initVerify(publicKey);
        signature.update((parts[0] + "." + parts[1]).getBytes(StandardCharsets.US_ASCII));
        assertTrue(signature.verify(der));
    }

    private String decrypt(
            byte[] body,
            ECPrivateKey receiverPrivate,
            byte[] receiverPublicBytes,
            byte[] authSecret
    ) throws Exception {
        byte[] salt = Arrays.copyOfRange(body, 0, 16);
        int recordSize = ByteBuffer.wrap(Arrays.copyOfRange(body, 16, 20)).getInt();
        assertEquals(4096, recordSize);
        int keyIdLength = body[20] & 0xff;
        byte[] ephemeralPublicBytes = Arrays.copyOfRange(body, 21, 21 + keyIdLength);
        int headerLength = 21 + keyIdLength;
        byte[] header = Arrays.copyOfRange(body, 0, headerLength);
        byte[] ciphertext = Arrays.copyOfRange(body, headerLength, body.length);

        ECPublicKey ephemeralPublic = parsePublicKey(ephemeralPublicBytes);
        KeyAgreement agreement = KeyAgreement.getInstance("ECDH");
        agreement.init(receiverPrivate);
        agreement.doPhase(ephemeralPublic, true);
        byte[] sharedSecret = agreement.generateSecret();

        ByteArrayOutputStream keyInfo = new ByteArrayOutputStream();
        keyInfo.write("WebPush: info".getBytes(StandardCharsets.US_ASCII));
        keyInfo.write(0);
        keyInfo.write(receiverPublicBytes);
        keyInfo.write(ephemeralPublicBytes);

        byte[] ikm = hkdfExpand(hkdfExtract(authSecret, sharedSecret), keyInfo.toByteArray(), 32);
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

        Cipher cipher = Cipher.getInstance("AES/GCM/NoPadding");
        cipher.init(Cipher.DECRYPT_MODE, new SecretKeySpec(cek, "AES"), new GCMParameterSpec(128, nonce));
        cipher.updateAAD(header);
        byte[] plaintext = cipher.doFinal(ciphertext);
        assertEquals(0x02, plaintext[plaintext.length - 1]);
        return new String(plaintext, 0, plaintext.length - 1, StandardCharsets.UTF_8);
    }

    private ECPublicKey parsePublicKey(byte[] bytes) throws Exception {
        ECPoint point = new ECPoint(
                new BigInteger(1, Arrays.copyOfRange(bytes, 1, 33)),
                new BigInteger(1, Arrays.copyOfRange(bytes, 33, 65))
        );
        return (ECPublicKey) KeyFactory.getInstance("EC")
                .generatePublic(new ECPublicKeySpec(point, ecParameterSpec()));
    }

    private static KeyPair generateKeyPair() throws Exception {
        KeyPairGenerator generator = KeyPairGenerator.getInstance("EC");
        generator.initialize(new ECGenParameterSpec(CURVE));
        return generator.generateKeyPair();
    }

    private static byte[] uncompressedPoint(ECPublicKey key) {
        return concatenate(
                new byte[]{0x04},
                toFixedLength(key.getW().getAffineX(), 32),
                toFixedLength(key.getW().getAffineY(), 32)
        );
    }

    private static byte[] rawPrivateKey(ECPrivateKey key) {
        return toFixedLength(key.getS(), 32);
    }

    private static byte[] toFixedLength(BigInteger value, int length) {
        byte[] bytes = value.toByteArray();
        if (bytes.length == length) return bytes;
        if (bytes.length > length && bytes[0] == 0) {
            return Arrays.copyOfRange(bytes, bytes.length - length, bytes.length);
        }
        byte[] fixed = new byte[length];
        int copyLength = Math.min(bytes.length, length);
        System.arraycopy(bytes, bytes.length - copyLength, fixed, length - copyLength, copyLength);
        return fixed;
    }

    private static ECParameterSpec ecParameterSpec() throws Exception {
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

    private static byte[] derSignature(byte[] r, byte[] s) {
        int length = 2 + r.length + 2 + s.length;
        ByteArrayOutputStream output = new ByteArrayOutputStream();
        output.write(0x30);
        output.write(length);
        output.write(0x02);
        output.write(r.length);
        output.writeBytes(r);
        output.write(0x02);
        output.write(s.length);
        output.writeBytes(s);
        return output.toByteArray();
    }

    private static byte[] concatenate(byte[]... arrays) {
        int length = 0;
        for (byte[] array : arrays) length += array.length;
        byte[] result = new byte[length];
        int offset = 0;
        for (byte[] array : arrays) {
            System.arraycopy(array, 0, result, offset, array.length);
            offset += array.length;
        }
        return result;
    }

    private static String base64Url(byte[] bytes) {
        return Base64.getUrlEncoder().withoutPadding().encodeToString(bytes);
    }
}
