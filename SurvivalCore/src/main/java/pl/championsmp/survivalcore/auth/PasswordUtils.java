package pl.championsmp.survivalcore.auth;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.security.SecureRandom;
import java.util.Base64;

public final class PasswordUtils {

    private static final String ALGORITHM = "SHA-256";
    private static final int SALT_LENGTH = 16;
    private static final int HASH_LENGTH = 32;

    private PasswordUtils() {
    }

    /**
     * Nowy format:
     *
     * SHA-256(password + salt)
     *
     * zapis:
     *
     * sha256$base64(salt)$base64(hash)
     */
    public static String hashPassword(String password) {

        if (password == null) {
            throw new IllegalArgumentException("Hasło nie może być null.");
        }

        byte[] salt = new byte[SALT_LENGTH];
        new SecureRandom().nextBytes(salt);

        byte[] hash = hash(password, salt);

        return "sha256$"
                + Base64.getEncoder().encodeToString(salt)
                + "$"
                + Base64.getEncoder().encodeToString(hash);
    }

    /**
     * Sprawdza hasło zarówno w nowym formacie,
     * jak i w starym SHA-256.
     *
     * Stary format pozostaje obsługiwany wyłącznie
     * po to, aby istniejące konta nie zostały zablokowane.
     */
    public static boolean verifyPassword(
            String password,
            String storedHash
    ) {

        if (password == null
                || storedHash == null
                || storedHash.isBlank()) {
            return false;
        }

        if (storedHash.startsWith("sha256$")) {
            return verifySaltedPassword(
                    password,
                    storedHash
            );
        }

        /*
         * Kompatybilność ze starym systemem.
         */
        String legacyHash = sha256(password);

        return MessageDigest.isEqual(
                legacyHash.getBytes(StandardCharsets.UTF_8),
                storedHash.getBytes(StandardCharsets.UTF_8)
        );
    }

    public static boolean isLegacyHash(
            String storedHash
    ) {

        return storedHash != null
                && !storedHash.startsWith("sha256$");
    }

    private static boolean verifySaltedPassword(
            String password,
            String storedHash
    ) {

        try {

            String[] parts =
                    storedHash.split("\\$", -1);

            if (parts.length != 3) {
                return false;
            }

            if (!"sha256".equals(parts[0])) {
                return false;
            }

            byte[] salt =
                    Base64.getDecoder()
                            .decode(parts[1]);

            byte[] expectedHash =
                    Base64.getDecoder()
                            .decode(parts[2]);

            if (salt.length != SALT_LENGTH
                    || expectedHash.length != HASH_LENGTH) {
                return false;
            }

            byte[] actualHash =
                    hash(password, salt);

            return MessageDigest.isEqual(
                    actualHash,
                    expectedHash
            );

        } catch (IllegalArgumentException e) {

            return false;
        }
    }

    private static byte[] hash(
            String password,
            byte[] salt
    ) {

        try {

            MessageDigest digest =
                    MessageDigest.getInstance(ALGORITHM);

            digest.update(salt);

            return digest.digest(
                    password.getBytes(
                            StandardCharsets.UTF_8
                    )
            );

        } catch (NoSuchAlgorithmException e) {

            throw new IllegalStateException(
                    "SHA-256 nie jest dostępne.",
                    e
            );
        }
    }

    public static String sha256(
            String text
    ) {

        try {

            MessageDigest digest =
                    MessageDigest.getInstance(ALGORITHM);

            byte[] hash =
                    digest.digest(
                            text.getBytes(
                                    StandardCharsets.UTF_8
                            )
                    );

            StringBuilder result =
                    new StringBuilder();

            for (byte value : hash) {

                result.append(
                        String.format(
                                "%02x",
                                value
                        )
                );
            }

            return result.toString();

        } catch (NoSuchAlgorithmException e) {

            throw new IllegalStateException(
                    "SHA-256 nie jest dostępne.",
                    e
            );
        }
    }
}