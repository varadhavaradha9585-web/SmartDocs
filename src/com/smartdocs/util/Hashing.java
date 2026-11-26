package com.smartdocs.util;

import java.security.MessageDigest;
import java.security.SecureRandom;
import java.util.HexFormat;

/** Salted SHA-256 password hashing. */
public final class Hashing {
    private Hashing() {}
    public static String hash(String pw) {
        byte[] s = new byte[8]; new SecureRandom().nextBytes(s);
        String salt = HexFormat.of().formatHex(s);
        return salt + ":" + sha(salt + pw);
    }
    public static boolean matches(String pw, String stored) {
        String[] p = stored.split(":");
        return p.length == 2 && sha(p[0] + pw).equals(p[1]);
    }
    public static String token() { byte[] b = new byte[24]; new SecureRandom().nextBytes(b); return HexFormat.of().formatHex(b); }
    private static String sha(String x) {
        try { return HexFormat.of().formatHex(MessageDigest.getInstance("SHA-256").digest(x.getBytes())); }
        catch (Exception e) { throw new IllegalStateException(e); }
    }
}
