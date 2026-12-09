package com.ericsson.leaving.api.services.utils;

import org.apache.commons.lang3.StringUtils;
import org.springframework.stereotype.Component;

import javax.crypto.Cipher;
import javax.crypto.KeyGenerator;
import javax.crypto.SecretKey;
import javax.crypto.spec.SecretKeySpec;
import java.nio.charset.StandardCharsets;
import java.security.SecureRandom;
import java.util.*;
import java.util.stream.Collectors;

@Component
public class AESUtil {
    private static final String UPPER_CHAR = "ABCDEFGHIJKLMNOPQRSTUVWXYZ";
    private static final String LOWER_CHAR = "abcdefghijklmnopqrstuvwxyz";
    private static final String NUMBER = "0123456789";
    private static final String SPECIAL_CHAR = "!@#$*";

    public String randomSalt() {
        return randomString(null, 8);
    }

    public String encode(String content, String salt) throws Exception {
        if (StringUtils.isEmpty(content)) {
            return "";
        }
        Cipher cipher = getCipher(salt, Cipher.ENCRYPT_MODE);
        byte[] encoded = cipher.doFinal(content.getBytes(StandardCharsets.UTF_8));
        return Base64.getEncoder().encodeToString(encoded);
    }

    public String decode(String content, String salt) throws Exception {
        if (StringUtils.isEmpty(content)) {
            return "";
        }
        Cipher cipher = getCipher(salt, Cipher.DECRYPT_MODE);
        byte[] toDecode = Base64.getDecoder().decode(content);
        return new String(cipher.doFinal(toDecode), StandardCharsets.UTF_8);
    }

    private Cipher getCipher(String salt, int opmode) throws Exception {
        String calculate = calculateKey(salt);
        SecretKey key = new SecretKeySpec(calculate.getBytes(StandardCharsets.UTF_8), "AES");
        Cipher cipher = Cipher.getInstance("AES");
        cipher.init(opmode, key);
        return cipher;
    }

    private String calculateKey(String salt) {
        long seed = 1L;
        for (char sc : salt.toCharArray()) {
            seed = seed * sc;
        }
        return randomString(seed, 16);
    }

    private String randomString(Long seed, int length) {
        String ALL_CHARS = UPPER_CHAR + LOWER_CHAR + NUMBER + SPECIAL_CHAR;
        StringBuilder randomBuilder = new StringBuilder(length);
        Random random = (seed == null) ? new SecureRandom() : new Random(seed);
        for (int i = 0; i < length; i++) {
            int randChar = random.nextInt(ALL_CHARS.length());
            char randUpChar = ALL_CHARS.charAt(randChar);
            randomBuilder.append(randUpChar);
        }

        if (seed == null) {
            List<String> randomList = Arrays.asList(randomBuilder.toString().split(""));
            Collections.shuffle(randomList);
            return String.join("", randomList);
        } else {
            return randomBuilder.toString();
        }
    }
}
