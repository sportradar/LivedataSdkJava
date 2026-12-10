package com.sportradar.livedata.sdk.common.settings;

import java.security.KeyFactory;
import java.security.interfaces.RSAPrivateKey;
import java.security.spec.PKCS8EncodedKeySpec;
import java.util.Base64;

public final class PropertyConstants {

    public static final String VALID_RSA_PRIVATE_KEY =
            "-----BEGIN PRIVATE KEY-----\n" +
            "MIIEvQIBADANBgkqhkiG9w0BAQEFAASCBKcwggSjAgEAAoIBAQC5+uddQrrPVwt5\n" +
            "N5ZgqMSh4+a8G07zlIPc8R8EVFTggivRo6MidKKNj/4BfhWkZIj+nr1Q44rDBQnP\n" +
            "r7UIrL0BdwJ3ZIpdLjSozH1P5xnrv2ry4rXMiwww1G6CDFwGEkcCXMmAmk8T5fve\n" +
            "r1z1n0KzgE5ETLxbGh1+JgrC2wepIWJwP+Jfz3rzK74Qr6cW2VTHUO2NLuRnYClv\n" +
            "rQhwUQ2R8YjgNhSEiARwReDk0iRnDxMj4GBovxd0FzlKH7CxylfPygv0vrb3VRMz\n" +
            "ltl2gIGeas0MWbOCh5Hz3yrGQDeMBEWle8us/H3SQmx70lBa61ry+hgQ7Aaz4X7n\n" +
            "gTQiBJFRAgMBAAECggEBAJCXSRlwr9xTSFBNr1Qm4fkbPmAwuwkVBg/YRs0O445I\n" +
            "pdiu6D35gAefU1PFuv28S+XpdDZXMaK9YAtgB9detPNWm0xHlmsraTVzBloAyl5G\n" +
            "y9dZ+w2zbR7piaECCumNfDeR+/dIAQLvYwqWPCeaUjlMH41qO2Z4v0U8PlGQCDys\n" +
            "q4Sotv5Px5LwV364PdngNvkB/7uljR0d/bBV/BhMB+GAoq78Fws1BoE6GWzTKyas\n" +
            "9u1Dp7MWDy2waoNqnP78l76rfYJUuSvFA9wzhYZqpwrBfR4QLKTkS61XNjZtYPaq\n" +
            "UtlU0MLBOiztVcz10MKpvHBpyXM0ZxFC3wOP/MVb4gECgYEA7F8upR5VmZaKmG4U\n" +
            "JDBKSsfx4rGX+Rjdm9lJH1hTfPEdmStipbIFwvfIur6BUlQhHTQQtGkRW2V9nkio\n" +
            "rusEB/m2E2EPIRCSGbaTDj0imiItNuR4iVtndvZBLfhcFXZ45VF+Fd+aYxhXGMtw\n" +
            "Arux/9y4H9cus69PkFwIxPvOM2kCgYEAyWx9LxJqDeJG+mPx/MKiaJwV4mS/Wei4\n" +
            "rmUNjNC5g7Kr9jhEyrX9hjZdlTaIAg6gzIZoYwLyGCoYYOe26hgACa4btSQiZ3lc\n" +
            "W//aBdvAoprJLvAko1B7JL/xp68LNJf1rwLMqYE+lnRs0gyxavYxXJA3oVb4zQ+I\n" +
            "kKhqZ5DYeakCgYB3vRPVA1PblP4qj4DWgDvyO+1VqB9TSXxhiaXYIhdQ8JfM0sSL\n" +
            "KW5vwLPHnd/HA+UudQSNT7hCM1x6RVZmHZmSLLZGhOF0H3/TVMCT8vZHXE7JQt2o\n" +
            "v0vfYInOLsT+/l/p0ulrTTVZQ6hDYDMiv1BBS99eCdSXo5RLjcPHfcOMGQKBgCY8\n" +
            "kxMRgtJ55xF3UaOy6xPCtaDRkUWnGQ/6HPVjViQ7Ecve6Kg2nhcRUPiXboA9eKb6\n" +
            "yOwqzfxqWVBkDGQqBC/SPm5HmsRb1H2edyvviIUVryVa7wmVqJrUWTKE1zK3uirr\n" +
            "9CAladUz6siBIlj0vXAd7IGTOg3rafhUEEbyxzVpAoGALDuTi7I3kR0Q2uXUx2Dk\n" +
            "p9/mKtp/+PBBQLoym54F68XFLSd2pPesQ2YuzAD+T6HsC8iklx3zdYb00yMXRC5C\n" +
            "i2y5YzhX8b5OZdMITVUIQXsRFwbwQ9QtMJTQQrEH80p3Ynf8HY9Hne5QdT5bawDb\n" +
            "e9HLcDb7jFyOABjPqpST8yo=\n" +
            "-----END PRIVATE KEY-----\n";
    public static final RSAPrivateKey PRIVATE_KEY;
    static {
        try {
            byte[] decoded = Base64.getDecoder().decode(VALID_RSA_PRIVATE_KEY.replaceAll("-{5}[\\w\\s]*-{5}|\\s", ""));
            PRIVATE_KEY = (RSAPrivateKey) KeyFactory.getInstance("RSA").generatePrivate(new PKCS8EncodedKeySpec(decoded));
        } catch (Exception e) {
            throw new RuntimeException(e);
        }
    }

    // Authentication-related constants
    public static final String AUTH0_DOMAIN = "sdk.livescout.auth0.domain";
    public static final String AUTH0_AUDIENCE = "sdk.livescout.auth0.audience";
    public static final String AUTH0_CLIENT_ID = "sdk.livescout.auth0.client_id";
    public static final String AUTH0_KID = "sdk.livescout.auth0.kid";
    public static final String AUTH0_PRIVATE_KEY = "sdk.livescout.auth0.private_key";

    // Legacy login constants
    public static final String USERNAME = "sdk.livescout.username";
    public static final String PASSWORD = "sdk.livescout.password";

    // Prevent instantiation
    private PropertyConstants() {
        throw new UnsupportedOperationException("This is a utility class and cannot be instantiated");
    }
}