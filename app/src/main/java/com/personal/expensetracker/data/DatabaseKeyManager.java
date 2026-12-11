package com.personal.expensetracker.data;

import android.content.Context;
import android.content.SharedPreferences;
import android.security.keystore.KeyGenParameterSpec;
import android.security.keystore.KeyProperties;
import android.util.Base64;

import java.io.IOException;
import java.security.GeneralSecurityException;
import java.security.KeyStore;
import java.security.SecureRandom;
import java.util.Arrays;

import javax.crypto.Cipher;
import javax.crypto.KeyGenerator;
import javax.crypto.SecretKey;
import javax.crypto.spec.GCMParameterSpec;

final class DatabaseKeyManager {
    private static final String PREFERENCES_NAME = "protected_database_key";
    private static final String PREFERENCE_KEY = "wrapped_passphrase";
    private static final String KEYSTORE_ALIAS = "expense_tracker_database_key";
    private static final int PASSPHRASE_LENGTH_BYTES = 32;
    private static final int GCM_TAG_LENGTH_BITS = 128;

    private DatabaseKeyManager() {
    }

    static synchronized byte[] getOrCreatePassphrase(Context context)
            throws GeneralSecurityException, IOException {
        Context appContext = context.getApplicationContext();
        SharedPreferences preferences =
                appContext.getSharedPreferences(PREFERENCES_NAME, Context.MODE_PRIVATE);
        String wrappedPassphrase = preferences.getString(PREFERENCE_KEY, null);
        SecretKey wrappingKey = getOrCreateWrappingKey();

        if (wrappedPassphrase != null) {
            return decryptPassphrase(wrappedPassphrase, wrappingKey);
        }

        byte[] passphrase = new byte[PASSPHRASE_LENGTH_BYTES];
        new SecureRandom().nextBytes(passphrase);
        Cipher cipher = Cipher.getInstance("AES/GCM/NoPadding");
        cipher.init(Cipher.ENCRYPT_MODE, wrappingKey);
        byte[] ciphertext = cipher.doFinal(passphrase);

        String storedValue = Base64.encodeToString(cipher.getIV(), Base64.NO_WRAP)
                + ":"
                + Base64.encodeToString(ciphertext, Base64.NO_WRAP);
        boolean saved = preferences.edit().putString(PREFERENCE_KEY, storedValue).commit();
        if (!saved) {
            Arrays.fill(passphrase, (byte) 0);
            throw new IOException("Unable to persist the protected database key.");
        }
        return passphrase;
    }

    private static SecretKey getOrCreateWrappingKey() throws GeneralSecurityException, IOException {
        KeyStore keyStore = KeyStore.getInstance("AndroidKeyStore");
        keyStore.load(null);
        if (keyStore.containsAlias(KEYSTORE_ALIAS)) {
            java.security.Key key = keyStore.getKey(KEYSTORE_ALIAS, null);
            if (key instanceof SecretKey) {
                return (SecretKey) key;
            }
            throw new GeneralSecurityException("The protected database key is unavailable.");
        }

        KeyGenerator keyGenerator =
                KeyGenerator.getInstance(KeyProperties.KEY_ALGORITHM_AES, "AndroidKeyStore");
        KeyGenParameterSpec keySpec = new KeyGenParameterSpec.Builder(
                KEYSTORE_ALIAS,
                KeyProperties.PURPOSE_ENCRYPT | KeyProperties.PURPOSE_DECRYPT)
                .setBlockModes(KeyProperties.BLOCK_MODE_GCM)
                .setEncryptionPaddings(KeyProperties.ENCRYPTION_PADDING_NONE)
                .setRandomizedEncryptionRequired(true)
                .build();
        keyGenerator.init(keySpec);
        return keyGenerator.generateKey();
    }

    private static byte[] decryptPassphrase(String storedValue, SecretKey wrappingKey)
            throws GeneralSecurityException {
        String[] parts = storedValue.split(":", 2);
        if (parts.length != 2) {
            throw new GeneralSecurityException("The protected database key is invalid.");
        }

        try {
            byte[] iv = Base64.decode(parts[0], Base64.NO_WRAP);
            byte[] ciphertext = Base64.decode(parts[1], Base64.NO_WRAP);
            Cipher cipher = Cipher.getInstance("AES/GCM/NoPadding");
            cipher.init(
                    Cipher.DECRYPT_MODE,
                    wrappingKey,
                    new GCMParameterSpec(GCM_TAG_LENGTH_BITS, iv));
            return cipher.doFinal(ciphertext);
        } catch (IllegalArgumentException exception) {
            throw new GeneralSecurityException("The protected database key is invalid.", exception);
        }
    }
}
