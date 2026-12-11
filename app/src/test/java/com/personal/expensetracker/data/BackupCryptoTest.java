package com.personal.expensetracker.data;

import org.junit.Test;

import java.security.GeneralSecurityException;
import static org.junit.Assert.assertArrayEquals;
import static org.junit.Assert.fail;

public class BackupCryptoTest {
    private static final char[] PASSWORD = "correct horse battery".toCharArray();

    @Test
    public void encryptsAndDecryptsBackupWithPassword() throws Exception {
        byte[] plaintext = "{\"formatVersion\":1}".getBytes("UTF-8");
        byte[] encrypted = BackupCrypto.encrypt(plaintext, PASSWORD);

        assertArrayEquals(
                "{\"formatVersion\":1}".getBytes("UTF-8"),
                BackupCrypto.decrypt(encrypted, PASSWORD));
    }

    @Test
    public void rejectsWrongPasswordAndTamperedCiphertext() throws Exception {
        byte[] encrypted = BackupCrypto.encrypt(
                "finance data".getBytes("UTF-8"),
                PASSWORD);
        char[] wrongPassword = "another incorrect password".toCharArray();
        try {
            BackupCrypto.decrypt(encrypted, wrongPassword);
            fail("A wrong password must not decrypt the backup.");
        } catch (GeneralSecurityException expected) {
        }

        byte[] tampered = encrypted.clone();
        tampered[tampered.length - 1] ^= 1;
        try {
            BackupCrypto.decrypt(tampered, PASSWORD);
            fail("Modified ciphertext must fail authentication.");
        } catch (GeneralSecurityException expected) {
        }
    }

    @Test
    public void rejectsPasswordsBelowMinimumLength() throws Exception {
        try {
            BackupCrypto.encrypt(new byte[]{1}, "short".toCharArray());
            fail("Short passwords must be rejected.");
        } catch (IllegalArgumentException expected) {
        }
    }
}
