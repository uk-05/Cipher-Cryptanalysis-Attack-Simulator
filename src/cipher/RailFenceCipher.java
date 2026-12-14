package cipher;

public class RailFenceCipher implements Cipher {

    @Override
    public String name() { return "Rail Fence"; }     // must match cipher_info exactly

    @Override
    public String keyHint() { return "Integer rails >= 2"; }

    @Override
    public boolean isValidKey(String key) {
        if (key == null) return false;
        try {
            return Integer.parseInt(key.trim()) >= 2;
        } catch (NumberFormatException e) {
            return false;
        }
    }

    @Override
    public String encrypt(String text, String key) {
        return encrypt(text, Integer.parseInt(key.trim()));
    }

    @Override
    public String decrypt(String text, String key) {
        return decrypt(text, Integer.parseInt(key.trim()));
    }

    // Row number of each position: 0,1,2,1,0,1,2,1,0...
    private static int[] zigzag(int length, int rails) {
        int[] rows = new int[length];
        int row = 0, dir = 1;
        for (int i = 0; i < length; i++) {
            rows[i] = row;
            if (rails > 1) {
                if (row == 0) dir = 1;
                else if (row == rails - 1) dir = -1;
                row += dir;
            }
        }
        return rows;
    }

    // Static so the brute-force attack can reuse it later
    public static String encrypt(String text, int rails) {
        int n = text.length();
        if (n == 0 || rails < 2 || rails >= n) return text;
        int[] rows = zigzag(n, rails);
        StringBuilder sb = new StringBuilder();
        for (int r = 0; r < rails; r++) {
            for (int i = 0; i < n; i++) {
                if (rows[i] == r) sb.append(text.charAt(i));
            }
        }
        return sb.toString();
    }

    public static String decrypt(String text, int rails) {
        int n = text.length();
        if (n == 0 || rails < 2 || rails >= n) return text;
        int[] rows = zigzag(n, rails);
        char[] result = new char[n];
        int idx = 0;
        // Fill the rows in order from the ciphertext...
        for (int r = 0; r < rails; r++) {
            for (int i = 0; i < n; i++) {
                if (rows[i] == r) result[i] = text.charAt(idx++);
            }
        }
        // ...which places every character back at its original position
        return new String(result);
    }
}