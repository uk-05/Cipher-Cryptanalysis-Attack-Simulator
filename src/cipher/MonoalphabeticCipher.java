package cipher;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

public class MonoalphabeticCipher implements Cipher {

    private static final String ALPHABET = "ABCDEFGHIJKLMNOPQRSTUVWXYZ";

    @Override
    public String name() { return "Monoalphabetic"; }     // matches cipher_info

    @Override
    public String keyHint() { return "26 unique letters, e.g. QWERTYUIOPASDFGHJKLZXCVBNM"; }

    @Override
    public boolean isValidKey(String key) {
        if (key == null) return false;
        String k = key.trim().toUpperCase();
        if (!k.matches("[A-Z]{26}")) return false;          // length 26, letters only
        return k.chars().distinct().count() == 26;          // all unique
    }

    @Override
    public String encrypt(String text, String key) {
        return substitute(text, key.trim().toUpperCase(), true);
    }

    @Override
    public String decrypt(String text, String key) {
        return substitute(text, key.trim().toUpperCase(), false);
    }

    // Static so the hill-climbing attack can reuse it
    public static String substitute(String text, String key, boolean encrypt) {
        char[] map = new char[26];
        if (encrypt) {
            // plain letter index -> key letter
            for (int i = 0; i < 26; i++) map[i] = key.charAt(i);
        } else {
            // inverse map, built once: cipher letter -> plain letter
            for (int i = 0; i < 26; i++) map[key.charAt(i) - 'A'] = (char) ('A' + i);
        }
        StringBuilder sb = new StringBuilder();
        for (char c : text.toCharArray()) {
            if (c >= 'A' && c <= 'Z') {
                sb.append(map[c - 'A']);
            } else if (c >= 'a' && c <= 'z') {
                sb.append(Character.toLowerCase(map[c - 'a']));
            } else {
                sb.append(c);                               // spaces, digits, punctuation unchanged
            }
        }
        return sb.toString();
    }

    // For the "Random Key" button in the UI
    public static String randomKey() {
        List<Character> letters = new ArrayList<>();
        for (char c : ALPHABET.toCharArray()) letters.add(c);
        Collections.shuffle(letters);
        StringBuilder sb = new StringBuilder();
        for (char c : letters) sb.append(c);
        return sb.toString();
    }
}