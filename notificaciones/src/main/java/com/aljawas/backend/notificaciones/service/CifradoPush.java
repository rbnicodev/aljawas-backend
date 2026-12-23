package com.aljawas.backend.notificaciones.service;

import javax.crypto.Cipher;
import javax.crypto.KeyAgreement;
import javax.crypto.Mac;
import javax.crypto.spec.GCMParameterSpec;
import javax.crypto.spec.SecretKeySpec;
import java.io.ByteArrayOutputStream;
import java.math.BigInteger;
import java.nio.ByteBuffer;
import java.nio.charset.StandardCharsets;
import java.security.AlgorithmParameters;
import java.security.GeneralSecurityException;
import java.security.KeyFactory;
import java.security.KeyPair;
import java.security.KeyPairGenerator;
import java.security.SecureRandom;
import java.security.interfaces.ECPublicKey;
import java.security.spec.ECFieldFp;
import java.security.spec.ECGenParameterSpec;
import java.security.spec.ECParameterSpec;
import java.security.spec.ECPoint;
import java.security.spec.ECPublicKeySpec;
import java.util.Arrays;

/**
 * Cifrado del contenido de una notificación para un navegador (RFC 8291, aes128gcm): el servicio de Google o Apple que
 * la reparte no puede leerla. Lo comprueba CifradoPushTest con el ejemplo del propio RFC.
 */
final class CifradoPush {

    private static final int TAMANO_REGISTRO = 4096;
    private static final SecureRandom AZAR = new SecureRandom();

    private CifradoPush() {
    }

    /** @param p256dh clave pública del navegador (65 bytes); @param auth su secreto (16 bytes) */
    static byte[] cifrar(byte[] mensaje, byte[] p256dh, byte[] auth) throws GeneralSecurityException {
        KeyPairGenerator generador = KeyPairGenerator.getInstance("EC");
        generador.initialize(new ECGenParameterSpec("secp256r1"));
        byte[] sal = new byte[16];
        AZAR.nextBytes(sal);
        return cifrar(mensaje, p256dh, auth, generador.generateKeyPair(), sal);
    }

    static byte[] cifrar(byte[] mensaje, byte[] p256dh, byte[] auth, KeyPair efimera, byte[] sal) throws GeneralSecurityException {
        byte[] propia = punto((ECPublicKey) efimera.getPublic());
        KeyAgreement acuerdo = KeyAgreement.getInstance("ECDH");
        acuerdo.init(efimera.getPrivate());
        acuerdo.doPhase(clavePublica(p256dh), true);

        byte[] ikm = hkdf(auth, acuerdo.generateSecret(), unir(texto("WebPush: info\0"), p256dh, propia), 32);
        byte[] clave = hkdf(sal, ikm, texto("Content-Encoding: aes128gcm\0"), 16);
        byte[] nonce = hkdf(sal, ikm, texto("Content-Encoding: nonce\0"), 12);

        Cipher aes = Cipher.getInstance("AES/GCM/NoPadding");
        aes.init(Cipher.ENCRYPT_MODE, new SecretKeySpec(clave, "AES"), new GCMParameterSpec(128, nonce));
        byte[] cifrado = aes.doFinal(unir(mensaje, new byte[] {2})); // 2 = último registro
        return ByteBuffer.allocate(16 + 4 + 1 + propia.length + cifrado.length)
            .put(sal).putInt(TAMANO_REGISTRO).put((byte) propia.length).put(propia).put(cifrado).array();
    }

    /** Punto sin comprimir (0x04, x, y), como lo mandan los navegadores. Falla si no está en la curva P-256. */
    static ECPublicKey clavePublica(byte[] punto) throws GeneralSecurityException {
        if (punto.length != 65 || punto[0] != 4) {
            throw new GeneralSecurityException("Clave P-256 no válida");
        }
        AlgorithmParameters p256 = AlgorithmParameters.getInstance("EC");
        p256.init(new ECGenParameterSpec("secp256r1"));
        ECParameterSpec curva = p256.getParameterSpec(ECParameterSpec.class);
        BigInteger x = new BigInteger(1, Arrays.copyOfRange(punto, 1, 33));
        BigInteger y = new BigInteger(1, Arrays.copyOfRange(punto, 33, 65));
        BigInteger p = ((ECFieldFp) curva.getCurve().getField()).getP();
        BigInteger derecha = x.pow(3).add(curva.getCurve().getA().multiply(x)).add(curva.getCurve().getB()).mod(p);
        if (x.compareTo(p) >= 0 || y.compareTo(p) >= 0 || !y.pow(2).mod(p).equals(derecha)) {
            throw new GeneralSecurityException("Clave P-256 no válida");
        }
        return (ECPublicKey) KeyFactory.getInstance("EC").generatePublic(new ECPublicKeySpec(new ECPoint(x, y), curva));
    }

    static byte[] punto(ECPublicKey clave) {
        return unir(new byte[] {4}, fijo(clave.getW().getAffineX()), fijo(clave.getW().getAffineY()));
    }

    private static byte[] fijo(BigInteger n) {
        byte[] b = n.toByteArray();
        byte[] r = new byte[32];
        int largo = Math.min(b.length, 32);
        System.arraycopy(b, b.length - largo, r, 32 - largo, largo);
        return r;
    }

    /** HKDF-SHA256 para salidas de hasta 32 bytes, que es todo lo que hace falta aquí. */
    private static byte[] hkdf(byte[] sal, byte[] ikm, byte[] info, int largo) throws GeneralSecurityException {
        return Arrays.copyOf(hmac(hmac(sal, ikm), unir(info, new byte[] {1})), largo);
    }

    private static byte[] hmac(byte[] clave, byte[] datos) throws GeneralSecurityException {
        Mac mac = Mac.getInstance("HmacSHA256");
        mac.init(new SecretKeySpec(clave, "HmacSHA256"));
        return mac.doFinal(datos);
    }

    private static byte[] texto(String s) {
        return s.getBytes(StandardCharsets.US_ASCII);
    }

    private static byte[] unir(byte[]... partes) {
        ByteArrayOutputStream salida = new ByteArrayOutputStream();
        for (byte[] parte : partes) {
            salida.writeBytes(parte);
        }
        return salida.toByteArray();
    }
}
