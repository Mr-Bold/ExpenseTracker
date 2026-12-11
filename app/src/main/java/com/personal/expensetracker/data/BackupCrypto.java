package com.personal.expensetracker.data;

import java.io.IOException;
import java.nio.ByteBuffer;
import java.security.GeneralSecurityException;
import java.security.SecureRandom;
import java.util.Arrays;

import javax.crypto.Cipher;
import javax.crypto.SecretKeyFactory;
import javax.crypto.spec.GCMParameterSpec;
import javax.crypto.spec.PBEKeySpec;
import javax.crypto.spec.SecretKeySpec;

public final class BackupCrypto {
    public static final int MIN_PASSWORD_LENGTH = 12;
    public static final int MAX_BACKUP_BYTES = 50 * 1024 * 1024;

    private static final byte[] MAGIC = {
            'B', 'D', 'O', 'B', 'A', 'K', '0', '1'
    };
    private static final int FORMAT_VERSION = 1;
    private static final int SALT_LENGTH = 16;
    private static final int IV_LENGTH = 12;
    private static final int TAG_LENGTH_BITS = 128;
    private static final int KEY_LENGTH_BITS = 256;
    private static final int PBKDF2_ITERATIONS = 600_000;
    private static final int HEADER_LENGTH = MAGIC.length + 1 + SALT_LENGTH + IV_LENGTH;

    private BackupCrypto() {
    }

    public static byte[] encrypt(byte[] plaintext, char[] password)
            throws GeneralSecurityException, IOException {
        requirePassword(password);
        if (plaintext.length > MAX_BACKUP_BYTES - HEADER_LENGTH - TAG_LENGTH_BITS / 8) {
            throw new IOException("Backup data is too large.");
        }

        byte[] salt = new byte[SALT_LENGTH];
        byte[] iv = new byte[IV_LENGTH];
        SecureRandom random = new SecureRandom();
        random.nextBytes(salt);
        random.nextBytes(iv);

        ByteBuffer headerBuffer = ByteBuffer.allocate(HEADER_LENGTH);
        headerBuffer.put(MAGIC);
        headerBuffer.put((byte) FORMAT_VERSION);
        headerBuffer.put(salt);
        headerBuffer.put(iv);
        byte[] header = headerBuffer.array();

        Cipher cipher = Cipher.getInstance("AES/GCM/NoPadding");
        cipher.init(
                Cipher.ENCRYPT_MODE,
                deriveKey(password, salt),
                new GCMParameterSpec(TAG_LENGTH_BITS, iv));
        cipher.updateAAD(header);
        byte[] ciphertext = cipher.doFinal(plaintext);
        if (ciphertext.length + HEADER_LENGTH > MAX_BACKUP_BYTES) {
            throw new IOException("Encrypted backup is too large.");
        }

        ByteBuffer result = ByteBuffer.allocate(HEADER_LENGTH + ciphertext.length);
        result.put(header);
        result.put(ciphertext);
        return result.array();
    }

    public static byte[] decrypt(byte[] backup, char[] password)
            throws GeneralSecurityException, IOException {
        requirePassword(password);
        if (backup.length > MAX_BACKUP_BYTES
                || backup.length < HEADER_LENGTH + TAG_LENGTH_BITS / 8) {
            throw new IOException("Backup file is invalid or too large.");
        }

        ByteBuffer headerBuffer = ByteBuffer.wrap(backup, 0, HEADER_LENGTH);
        byte[] magic = new byte[MAGIC.length];
        headerBuffer.get(magic);
        if (!Arrays.equals(magic, MAGIC) || headerBuffer.get() != FORMAT_VERSION) {
            throw new IOException("Backup file format is not supported.");
        }

        byte[] salt = new byte[SALT_LENGTH];
        byte[] iv = new byte[IV_LENGTH];
        headerBuffer.get(salt);
        headerBuffer.get(iv);
        byte[] header = Arrays.copyOf(backup, HEADER_LENGTH);
        byte[] ciphertext = Arrays.copyOfRange(backup, HEADER_LENGTH, backup.length);

        Cipher cipher = Cipher.getInstance("AES/GCM/NoPadding");
        cipher.init(
                Cipher.DECRYPT_MODE,
                deriveKey(password, salt),
                new GCMParameterSpec(TAG_LENGTH_BITS, iv));
        cipher.updateAAD(header);
        byte[] plaintext = cipher.doFinal(ciphertext);
        if (plaintext.length > MAX_BACKUP_BYTES) {
            Arrays.fill(plaintext, (byte) 0);
            throw new IOException("Backup data is too large.");
        }
        return plaintext;
    }

    private static SecretKeySpec deriveKey(char[] password, byte[] salt)
            throws GeneralSecurityException {
        PBEKeySpec keySpec = new PBEKeySpec(
                password,
                salt,
                PBKDF2_ITERATIONS,
                KEY_LENGTH_BITS);
        try {
            byte[] key = SecretKeyFactory.getInstance("PBKDF2WithHmacSHA256")
                    .generateSecret(keySpec)
                    .getEncoded();
            return new SecretKeySpec(key, "AES");
        } finally {
            keySpec.clearPassword();
        }
    }

    private static void requirePassword(char[] password) {
        if (password == null || password.length < MIN_PASSWORD_LENGTH) {
            throw new IllegalArgumentException("Backup passwords must be at least 12 characters.");
        }
    }
}
