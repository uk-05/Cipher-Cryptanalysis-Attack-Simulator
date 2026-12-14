package cipher;

public class VigenereCipher implements Cipher {

    @Override
    public String name() { return "Vigenere"; }       // no accent, matches the DB

    @Override
    public String keyHint() { return "Letters only, e.g. LEMON"; }

    @Override
    public boolean isValidKey(String key) {
        return key != null && key.trim().matches("[A-Za-z]+");
    }

    @Override
    public String encrypt(String text, String key) {
        return process(text, key, 1);
    }

    @Override
    public String decrypt(String text, String key) {
        return process(text, key, -1);
    }

    // Static so the attack can reuse it later
    public static String process(String text, String key, int direction) {
        String k = key.trim().toUpperCase();
        StringBuilder sb = new StringBuilder();
        int ki = 0;                                    // advances only on letters
        for (char c : text.toCharArray()) {
            int shift = (k.charAt(ki % k.length()) - 'A') * direction;
            if (c >= 'A' && c <= 'Z') {
                sb.append((char) ('A' + Math.floorMod(c - 'A' + shift, 26)));
                ki++;
            } else if (c >= 'a' && c <= 'z') {
                sb.append((char) ('a' + Math.floorMod(c - 'a' + shift, 26)));
                ki++;
            } else {
                sb.append(c);
            }
        }
        return sb.toString();
    }
}