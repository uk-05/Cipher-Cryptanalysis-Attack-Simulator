package cipher;

public class CaesarCipher implements Cipher {

    @Override
    public String name() { return "Caesar"; }          // must match cipher_info exactly

    @Override
    public String keyHint() { return "Integer 1-25"; }

    @Override
    public boolean isValidKey(String key) {
        if (key == null) return false;
        try {
            int k = Integer.parseInt(key.trim());
            return k >= 1 && k <= 25;
        } catch (NumberFormatException e) {
            return false;
        }
    }

    @Override
    public String encrypt(String text, String key) {
        return shift(text, Integer.parseInt(key.trim()));
    }

    @Override
    public String decrypt(String text, String key) {
        return shift(text, 26 - Integer.parseInt(key.trim()));
    }

    // Reusable by the brute-force attack later
    public static String shift(String text, int k) {
        StringBuilder sb = new StringBuilder();
        for (char c : text.toCharArray()) {
            if (c >= 'A' && c <= 'Z') {
                sb.append((char) ('A' + (c - 'A' + k) % 26));
            } else if (c >= 'a' && c <= 'z') {
                sb.append((char) ('a' + (c - 'a' + k) % 26));
            } else {
                sb.append(c);        // spaces, digits, punctuation stay unchanged
            }
        }
        return sb.toString();
    }
}