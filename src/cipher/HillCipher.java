package cipher;

public class HillCipher implements Cipher {

    public String name() { return "Hill"; }                 // matches cipher_info

    public String keyHint() { return "4 letters (2x2) or 9 letters (3x3), e.g. GYBNQKURP"; }

    public boolean isValidKey(String key) {
        if (key == null) return false;
        String k = key.trim().toUpperCase();
        if (!k.matches("[A-Z]+")) return false;
        if (k.length() != 4 && k.length() != 9) return false;
        int det = mod(determinant(parseKey(k)));
        return gcd(det, 26) == 1;                           // must be invertible mod 26
    }

    public String encrypt(String text, String key) {
        int[][] m = parseKey(key.trim().toUpperCase());
        String letters = clean(text);
        while (letters.length() % m.length != 0) letters += 'X';     // pad with X
        return process(letters, m);
    }

    public String decrypt(String text, String key) {
        int[][] inv = inverseMatrix(parseKey(key.trim().toUpperCase()));
        String letters = clean(text);
        letters = letters.substring(0, letters.length() - letters.length() % inv.length);
        return process(letters, inv);
    }


    public static String clean(String s) {
        return s.toUpperCase().replaceAll("[^A-Z]", "");
    }

    public static int mod(int a) {
        return ((a % 26) + 26) % 26;
    }

    public static int gcd(int a, int b) {
        return b == 0 ? a : gcd(b, a % b);
    }

    public static int modInverse(int a, int m) {
        a = ((a % m) + m) % m;
        for (int x = 1; x < m; x++) if ((a * x) % m == 1) return x;
        return -1;
    }

    public static int[][] parseKey(String key) {
        int n = (int) Math.round(Math.sqrt(key.length()));
        int[][] m = new int[n][n];
        for (int i = 0; i < key.length(); i++) m[i / n][i % n] = key.charAt(i) - 'A';
        return m;
    }

    public static int determinant(int[][] m) {
        if (m.length == 2) return m[0][0] * m[1][1] - m[0][1] * m[1][0];
        return m[0][0] * (m[1][1] * m[2][2] - m[1][2] * m[2][1])
             - m[0][1] * (m[1][0] * m[2][2] - m[1][2] * m[2][0])
             + m[0][2] * (m[1][0] * m[2][1] - m[1][1] * m[2][0]);
    }

    public static int[][] adjugate(int[][] m) {
        int n = m.length;
        int[][] adj = new int[n][n];
        if (n == 2) {
            adj[0][0] =  m[1][1];  adj[0][1] = -m[0][1];
            adj[1][0] = -m[1][0];  adj[1][1] =  m[0][0];
            return adj;
        }
        for (int i = 0; i < 3; i++) {
            for (int j = 0; j < 3; j++) {
                int[][] minor = minor(m, i, j);
                int cofactor = ((i + j) % 2 == 0 ? 1 : -1) * determinant(minor);
                adj[j][i] = cofactor;                       // transpose happens here
            }
        }
        return adj;
    }

    private static int[][] minor(int[][] m, int r, int c) {
        int[][] out = new int[2][2];
        int oi = 0;
        for (int i = 0; i < 3; i++) {
            if (i == r) continue;
            int oj = 0;
            for (int j = 0; j < 3; j++) {
                if (j == c) continue;
                out[oi][oj++] = m[i][j];
            }
            oi++;
        }
        return out;
    }

    public static int[][] inverseMatrix(int[][] m) {
        int detInv = modInverse(mod(determinant(m)), 26);
        if (detInv == -1) throw new IllegalArgumentException("Matrix is not invertible mod 26");
        int[][] adj = adjugate(m);
        int n = m.length;
        int[][] inv = new int[n][n];
        for (int i = 0; i < n; i++)
            for (int j = 0; j < n; j++)
                inv[i][j] = mod(detInv * adj[i][j]);
        return inv;
    }

    public static String process(String letters, int[][] m) {
        int n = m.length;
        StringBuilder sb = new StringBuilder();
        for (int i = 0; i + n <= letters.length(); i += n) {
            for (int r = 0; r < n; r++) {
                int sum = 0;
                for (int c = 0; c < n; c++) sum += m[r][c] * (letters.charAt(i + c) - 'A');
                sb.append((char) ('A' + mod(sum)));
            }
        }
        return sb.toString();
    }
}