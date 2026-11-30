package com.example.barber_shop.core.session;

import android.content.Context;
import android.content.SharedPreferences;
import android.security.keystore.KeyGenParameterSpec;
import android.security.keystore.KeyProperties;
import android.util.Base64;

import java.nio.ByteBuffer;
import java.nio.charset.StandardCharsets;
import java.security.KeyStore;
import java.util.Arrays;
import java.util.Objects;
import java.util.UUID;

import javax.crypto.Cipher;
import javax.crypto.KeyGenerator;
import javax.crypto.SecretKey;
import javax.crypto.spec.GCMParameterSpec;

public class SessionManager {

    private static final String PREF_NAME = "BarberShopSession";
    private static final String KEY_IS_LOGGED_IN = "is_logged_in";
    private static final String KEY_USER_ID = "user_id";
    private static final String KEY_USER_NAME = "user_name";
    private static final String KEY_USER_EMAIL = "user_email";
    private static final String KEY_USER_ROLE = "user_role";
    private static final String KEY_ACCESS_TOKEN = "access_token_encrypted";
    private static final String KEY_REFRESH_TOKEN = "refresh_token_encrypted";
    private static final String KEY_TOKEN_TYPE = "token_type";
    private static final String KEY_REFRESH_EXPIRES_AT = "refresh_expires_at";
    private static final String KEY_SESSION_GENERATION = "session_generation";

    private static final Object SESSION_LOCK = new Object();

    private static final String KEY_ALIAS = "barberupdate_session_key";

    public static final String ROLE_CUSTOMER = "CUSTOMER";
    public static final String ROLE_BARBER = "BARBER";
    public static final String ROLE_ADMIN = "ADMIN";

    private final SharedPreferences preferences;

    public SessionManager(Context context) {
        preferences = context.getApplicationContext()
                .getSharedPreferences(PREF_NAME, Context.MODE_PRIVATE);
    }

    public static final class SessionSnapshot {

        private final String generation;
        private final String userId;
        private final String userName;
        private final String userEmail;
        private final String userRole;
        private final String accessToken;
        private final String refreshToken;
        private final String tokenType;
        private final long refreshTokenExpiresAtMillis;

        private SessionSnapshot(
                String generation,
                String userId,
                String userName,
                String userEmail,
                String userRole,
                String accessToken,
                String refreshToken,
                String tokenType,
                long refreshTokenExpiresAtMillis
        ) {
            this.generation = generation;
            this.userId = userId;
            this.userName = userName;
            this.userEmail = userEmail;
            this.userRole = userRole;
            this.accessToken = accessToken;
            this.refreshToken = refreshToken;
            this.tokenType = tokenType;
            this.refreshTokenExpiresAtMillis = refreshTokenExpiresAtMillis;
        }

        public String getGeneration() {
            return generation;
        }

        public String getUserId() {
            return userId;
        }

        public String getUserName() {
            return userName;
        }

        public String getUserEmail() {
            return userEmail;
        }

        public String getUserRole() {
            return userRole;
        }

        public String getAccessToken() {
            return accessToken;
        }

        public String getRefreshToken() {
            return refreshToken;
        }

        public String getTokenType() {
            return tokenType;
        }

        public long getRefreshTokenExpiresAtMillis() {
            return refreshTokenExpiresAtMillis;
        }

        public boolean isAuthenticated() {
            return isValidIdentity(userId, userEmail, userRole)
                    && !isBlank(accessToken)
                    && !isBlank(refreshToken)
                    && "Bearer".equalsIgnoreCase(tokenType)
                    && refreshTokenExpiresAtMillis > System.currentTimeMillis();
        }

        public String getAuthorizationHeader() {
            return isBlank(accessToken)
                    ? ""
                    : "Bearer " + accessToken;
        }
    }

    public boolean saveSession(
            String userId,
            String userName,
            String userEmail,
            String userRole
    ) {
        synchronized (SESSION_LOCK) {
            if (!isValidIdentity(userId, userEmail, userRole)) {
                return false;
            }

            boolean sameAccount = isLoggedIn()
                    && userId.equals(getUserId())
                    && userRole.equals(getUserRole());

            SharedPreferences.Editor editor = preferences.edit();

            writeUser(
                    editor,
                    userId,
                    userName,
                    userEmail,
                    userRole
            );

            if (!sameAccount) {
                removeTokenData(editor);

                editor.putString(
                        KEY_SESSION_GENERATION,
                        UUID.randomUUID().toString()
                );
            } else if (isBlank(
                    preferences.getString(KEY_SESSION_GENERATION, "")
            )) {
                editor.putString(
                        KEY_SESSION_GENERATION,
                        UUID.randomUUID().toString()
                );
            }

            editor.apply();

            return true;
        }
    }

    public boolean saveAuthenticatedSession(
            String userId,
            String userName,
            String userEmail,
            String userRole,
            String accessToken,
            String refreshToken,
            String tokenType,
            long refreshTokenExpiresInSeconds
    ) {
        synchronized (SESSION_LOCK) {
            if (!isValidIdentity(userId, userEmail, userRole)) {
                return false;
            }

            long expiresAt = calculateExpiresAt(
                    refreshTokenExpiresInSeconds
            );

            if (!isValidTokens(
                    accessToken,
                    refreshToken,
                    tokenType,
                    expiresAt
            )) {
                return false;
            }

            try {
                SharedPreferences.Editor editor = preferences.edit();

                writeUser(
                        editor,
                        userId,
                        userName,
                        userEmail,
                        userRole
                );

                writeTokens(
                        editor,
                        accessToken,
                        refreshToken,
                        expiresAt
                );

                editor.putString(
                        KEY_SESSION_GENERATION,
                        UUID.randomUUID().toString()
                );

                return editor.commit();

            } catch (Exception exception) {
                return false;
            }
        }
    }

    public boolean updateTokens(
            String accessToken,
            String refreshToken,
            String tokenType,
            long refreshTokenExpiresInSeconds
    ) {
        synchronized (SESSION_LOCK) {
            if (!isLoggedIn()) {
                return false;
            }

            return updateTokensLocked(
                    accessToken,
                    refreshToken,
                    tokenType,
                    refreshTokenExpiresInSeconds
            );
        }
    }

    public boolean updateTokensIfCurrent(
            SessionSnapshot expected,
            String accessToken,
            String refreshToken,
            String tokenType,
            long refreshTokenExpiresInSeconds
    ) {
        synchronized (SESSION_LOCK) {
            if (!isCurrentSessionLocked(expected)
                    || isBlank(expected.getRefreshToken())
                    || !expected.getRefreshToken().equals(
                    getRefreshToken()
            )) {
                return false;
            }

            return updateTokensLocked(
                    accessToken,
                    refreshToken,
                    tokenType,
                    refreshTokenExpiresInSeconds
            );
        }
    }

    private boolean updateTokensLocked(
            String accessToken,
            String refreshToken,
            String tokenType,
            long refreshTokenExpiresInSeconds
    ) {
        long expiresAt = calculateExpiresAt(
                refreshTokenExpiresInSeconds
        );

        if (!isValidTokens(
                accessToken,
                refreshToken,
                tokenType,
                expiresAt
        )) {
            return false;
        }

        try {
            SharedPreferences.Editor editor = preferences.edit();

            writeTokens(
                    editor,
                    accessToken,
                    refreshToken,
                    expiresAt
            );

            if (isBlank(
                    preferences.getString(KEY_SESSION_GENERATION, "")
            )) {
                editor.putString(
                        KEY_SESSION_GENERATION,
                        UUID.randomUUID().toString()
                );
            }

            return editor.commit();

        } catch (Exception exception) {
            return false;
        }
    }

    public SessionSnapshot getSessionSnapshot() {
        synchronized (SESSION_LOCK) {
            if (!isLoggedIn()) {
                return null;
            }

            return new SessionSnapshot(
                    getOrCreateGenerationLocked(),
                    getUserId(),
                    getUserName(),
                    getUserEmail(),
                    getUserRole(),
                    getAccessToken(),
                    getRefreshToken(),
                    getTokenType(),
                    getRefreshTokenExpiresAtMillis()
            );
        }
    }

    public boolean isCurrentSession(
            SessionSnapshot expected
    ) {
        synchronized (SESSION_LOCK) {
            return isCurrentSessionLocked(expected);
        }
    }

    private boolean isCurrentSessionLocked(
            SessionSnapshot expected
    ) {
        return expected != null
                && isLoggedIn()
                && expected.getGeneration().equals(
                preferences.getString(
                        KEY_SESSION_GENERATION,
                        ""
                )
        )
                && Objects.equals(
                expected.getUserId(),
                getUserId()
        )
                && Objects.equals(
                expected.getUserRole(),
                getUserRole()
        );
    }

    public boolean updateIdentityIfCurrent(
            SessionSnapshot expected,
            String userId,
            String userName,
            String userEmail,
            String userRole
    ) {
        synchronized (SESSION_LOCK) {
            if (!isCurrentSessionLocked(expected)
                    || !isValidIdentity(userId, userEmail, userRole)
                    || isBlank(userName)
                    || !userId.equals(expected.getUserId())
                    || !userRole.equals(expected.getUserRole())) {
                return false;
            }

            SharedPreferences.Editor editor = preferences.edit();

            writeUser(
                    editor,
                    userId,
                    userName,
                    userEmail,
                    userRole
            );

            editor.apply();

            return true;
        }
    }

    private String getOrCreateGenerationLocked() {
        String generation = preferences.getString(
                KEY_SESSION_GENERATION,
                ""
        );

        if (isBlank(generation)) {
            generation = UUID.randomUUID().toString();

            preferences.edit()
                    .putString(
                            KEY_SESSION_GENERATION,
                            generation
                    )
                    .apply();
        }

        return generation;
    }

    public boolean isLoggedIn() {
        return preferences.getBoolean(
                KEY_IS_LOGGED_IN,
                false
        );
    }

    public String getUserId() {
        return preferences.getString(
                KEY_USER_ID,
                ""
        );
    }

    public String getUserName() {
        return preferences.getString(
                KEY_USER_NAME,
                ""
        );
    }

    public String getUserEmail() {
        return preferences.getString(
                KEY_USER_EMAIL,
                ""
        );
    }

    public String getUserRole() {
        return preferences.getString(
                KEY_USER_ROLE,
                ""
        );
    }

    public boolean isCustomer() {
        synchronized (SESSION_LOCK) {
            return isLoggedIn()
                    && ROLE_CUSTOMER.equals(getUserRole());
        }
    }

    public boolean isBarber() {
        synchronized (SESSION_LOCK) {
            return isLoggedIn()
                    && ROLE_BARBER.equals(getUserRole());
        }
    }

    public boolean isAdmin() {
        synchronized (SESSION_LOCK) {
            return isLoggedIn()
                    && ROLE_ADMIN.equals(getUserRole());
        }
    }

    public String getAccessToken() {
        return decrypt(
                preferences.getString(
                        KEY_ACCESS_TOKEN,
                        ""
                )
        );
    }

    public String getRefreshToken() {
        return decrypt(
                preferences.getString(
                        KEY_REFRESH_TOKEN,
                        ""
                )
        );
    }

    public String getTokenType() {
        return preferences.getString(
                KEY_TOKEN_TYPE,
                "Bearer"
        );
    }

    public long getRefreshTokenExpiresAtMillis() {
        return preferences.getLong(
                KEY_REFRESH_EXPIRES_AT,
                0L
        );
    }

    public boolean hasAuthenticatedSession() {
        SessionSnapshot snapshot = getSessionSnapshot();

        return snapshot != null
                && snapshot.isAuthenticated();
    }

    public String getAuthorizationHeader() {
        synchronized (SESSION_LOCK) {
            String accessToken = getAccessToken();

            return accessToken.isEmpty()
                    ? ""
                    : "Bearer " + accessToken;
        }
    }

    public void logout() {
        synchronized (SESSION_LOCK) {
            preferences.edit()
                    .clear()
                    .apply();
        }
    }

    public boolean logoutIfCurrent(
            SessionSnapshot expected
    ) {
        synchronized (SESSION_LOCK) {
            if (!isCurrentSessionLocked(expected)) {
                return false;
            }

            preferences.edit()
                    .clear()
                    .apply();

            return true;
        }
    }

    private static long calculateExpiresAt(
            long expiresInSeconds
    ) {
        long now = System.currentTimeMillis();

        if (expiresInSeconds <= 0
                || expiresInSeconds > (Long.MAX_VALUE - now) / 1000L) {
            return 0L;
        }

        return now + expiresInSeconds * 1000L;
    }

    private static boolean isValidTokens(
            String accessToken,
            String refreshToken,
            String tokenType,
            long expiresAt
    ) {
        return !isBlank(accessToken)
                && !isBlank(refreshToken)
                && "Bearer".equalsIgnoreCase(tokenType)
                && expiresAt > System.currentTimeMillis();
    }

    private static void writeTokens(
            SharedPreferences.Editor editor,
            String accessToken,
            String refreshToken,
            long expiresAt
    ) throws Exception {
        editor.putString(
                KEY_ACCESS_TOKEN,
                encrypt(accessToken)
        );

        editor.putString(
                KEY_REFRESH_TOKEN,
                encrypt(refreshToken)
        );

        editor.putString(
                KEY_TOKEN_TYPE,
                "Bearer"
        );

        editor.putLong(
                KEY_REFRESH_EXPIRES_AT,
                expiresAt
        );
    }

    private static boolean isValidIdentity(
            String userId,
            String userEmail,
            String userRole
    ) {
        return !isBlank(userId)
                && !isBlank(userEmail)
                && (ROLE_CUSTOMER.equals(userRole)
                || ROLE_BARBER.equals(userRole)
                || ROLE_ADMIN.equals(userRole));
    }

    private static boolean isBlank(String value) {
        return value == null || value.trim().isEmpty();
    }

    private static void writeUser(
            SharedPreferences.Editor editor,
            String userId,
            String userName,
            String userEmail,
            String userRole
    ) {
        editor.putBoolean(KEY_IS_LOGGED_IN, true);
        editor.putString(KEY_USER_ID, userId);
        editor.putString(KEY_USER_NAME, userName == null ? "" : userName);
        editor.putString(KEY_USER_EMAIL, userEmail);
        editor.putString(KEY_USER_ROLE, userRole);
    }

    private static void removeTokenData(
            SharedPreferences.Editor editor
    ) {
        editor.remove(KEY_ACCESS_TOKEN);
        editor.remove(KEY_REFRESH_TOKEN);
        editor.remove(KEY_TOKEN_TYPE);
        editor.remove(KEY_REFRESH_EXPIRES_AT);
    }

    private static synchronized SecretKey getOrCreateKey() throws Exception {
        KeyStore keyStore = KeyStore.getInstance("AndroidKeyStore");
        keyStore.load(null);

        SecretKey existingKey = (SecretKey) keyStore.getKey(KEY_ALIAS, null);
        if (existingKey != null) {
            return existingKey;
        }

        KeyGenerator generator = KeyGenerator.getInstance(
                KeyProperties.KEY_ALGORITHM_AES, "AndroidKeyStore");
        KeyGenParameterSpec spec = new KeyGenParameterSpec.Builder(
                KEY_ALIAS,
                KeyProperties.PURPOSE_ENCRYPT | KeyProperties.PURPOSE_DECRYPT)
                .setBlockModes(KeyProperties.BLOCK_MODE_GCM)
                .setEncryptionPaddings(KeyProperties.ENCRYPTION_PADDING_NONE)
                .setKeySize(256)
                .build();
        generator.init(spec);
        return generator.generateKey();
    }

    private static String encrypt(String plainText) throws Exception {
        Cipher cipher = Cipher.getInstance("AES/GCM/NoPadding");
        cipher.init(Cipher.ENCRYPT_MODE, getOrCreateKey());

        byte[] iv = cipher.getIV();
        byte[] encrypted = cipher.doFinal(
                plainText.getBytes(StandardCharsets.UTF_8));
        byte[] packed = ByteBuffer.allocate(1 + iv.length + encrypted.length)
                .put((byte) iv.length)
                .put(iv)
                .put(encrypted)
                .array();
        return Base64.encodeToString(packed, Base64.NO_WRAP);
    }

    private static String decrypt(String encryptedText) {
        if (isBlank(encryptedText)) {
            return "";
        }

        try {
            byte[] packed = Base64.decode(encryptedText, Base64.NO_WRAP);
            if (packed.length < 2) {
                return "";
            }

            int ivLength = packed[0] & 0xFF;
            if (ivLength <= 0 || packed.length <= 1 + ivLength) {
                return "";
            }

            byte[] iv = Arrays.copyOfRange(packed, 1, 1 + ivLength);
            byte[] cipherText = Arrays.copyOfRange(
                    packed, 1 + ivLength, packed.length);

            Cipher cipher = Cipher.getInstance("AES/GCM/NoPadding");
            cipher.init(Cipher.DECRYPT_MODE, getOrCreateKey(),
                    new GCMParameterSpec(128, iv));
            return new String(cipher.doFinal(cipherText), StandardCharsets.UTF_8);
        } catch (Exception exception) {
            return "";
        }
    }
}