package attack;

import cipher.HillCipher;

public class HillKnownPlaintext {

    private static final int MAX_BLOCKS = 12;      // limits how many block combinations we try

    // Tries a 2x2 key first, then 3x3. Returns the key as letters (e.g. GYBNQKURP) or null.
    public static String attack(String plaintext, String ciphertext) {
        String k = recoverKey(plaintext, ciphertext, 2);
        if (k != null) return k;
        return recoverKey(plaintext, ciphertext, 3);
    }

    // n = 2 or 3. Returns null if no key matches all the known text.
    public static String recoverKey(String plaintext, String ciphertext, int n) {
        String p = HillCipher.clean(plaintext);
        String c = HillCipher.clean(ciphertext);
        int blocks = Math.min(p.length(), c.length()) / n;
        if (blocks < n) return null;                           // need at least n blocks

        p = p.substring(0, blocks * n);
        c = c.substring(0, blocks * n);
        int usable = Math.min(blocks, MAX_BLOCKS);

        // try every choice of n blocks until one gives an invertible P
        int[] idx = new int[n];
        for (int i = 0; i < n; i++) idx[i] = i;
        do {
            int[][] P = blockMatrix(p, idx, n);
            int[][] C = blockMatrix(c, idx, n);
            if (!invertible(P)) continue;

            int[][] K = multiply(C, HillCipher.inverseMatrix(P));   // K = C * P^-1
            if (!invertible(K)) continue;

            String key = toKey(K);
            // accept only if the key explains ALL the known text
            if (HillCipher.process(p, K).equals(c)) return key;
        } while (nextCombo(idx, usable));
        return null;
    }

    // ---------- helpers ----------

    // Columns of the matrix are the chosen blocks: M[row][col] = letter 'row' of block idx[col]
    private static int[][] blockMatrix(String text, int[] idx, int n) {
        int[][] m = new int[n][n];
        for (int col = 0; col < n; col++)
            for (int row = 0; row < n; row++)
                m[row][col] = text.charAt(idx[col] * n + row) - 'A';
        return m;
    }

    private static boolean invertible(int[][] m) {
        return HillCipher.gcd(HillCipher.mod(HillCipher.determinant(m)), 26) == 1;
    }

    private static int[][] multiply(int[][] a, int[][] b) {
        int n = a.length;
        int[][] r = new int[n][n];
        for (int i = 0; i < n; i++)
            for (int j = 0; j < n; j++) {
                int sum = 0;
                for (int t = 0; t < n; t++) sum += a[i][t] * b[t][j];
                r[i][j] = HillCipher.mod(sum);
            }
        return r;
    }

    // matrix -> letters, row by row (same layout as HillCipher.parseKey)
    private static String toKey(int[][] m) {
        StringBuilder sb = new StringBuilder();
        for (int[] row : m) for (int v : row) sb.append((char) ('A' + v));
        return sb.toString();
    }

    // next combination of n indices out of 'total' (0,1,2 -> 0,1,3 -> ...). False when done.
    private static boolean nextCombo(int[] idx, int total) {
        int n = idx.length;
        int i = n - 1;
        while (i >= 0 && idx[i] == total - n + i) i--;
        if (i < 0) return false;
        idx[i]++;
        for (int j = i + 1; j < n; j++) idx[j] = idx[j - 1] + 1;
        return true;
    }
}