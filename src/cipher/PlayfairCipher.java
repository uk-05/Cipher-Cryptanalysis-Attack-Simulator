package cipher;

import java.util.LinkedHashSet;
import java.util.Set;

public class PlayfairCipher implements Cipher {

    @Override
    public String name() { return "Playfair"; }          // matches cipher_info

    @Override
    public String keyHint() { return "Keyword, letters only, e.g. MONARCHY"; }

    @Override
    public boolean isValidKey(String key) {
        return key != null && key.trim().matches("[A-Za-z]+");
    }

    @Override
    public String encrypt(String text, String key) {
        return transform(prepare(text), buildGrid(key), 1);
    }

    @Override
    public String decrypt(String text, String key) {
        String letters = clean(text);
        if (letters.length() % 2 != 0) letters = letters.substring(0, letters.length() - 1);
        return transform(letters, buildGrid(key), -1);
    }

    // ---------- Step 1: build the 5x5 grid ----------
    public static char[][] buildGrid(String key) {
        Set<Character> seen = new LinkedHashSet<>();
        for (char c : clean(key).toCharArray()) seen.add(c);           // key letters first
        for (char c = 'A'; c <= 'Z'; c++) {
            if (c != 'J') seen.add(c);                                 // then the rest (no J)
        }
        char[][] grid = new char[5][5];
        int i = 0;
        for (char c : seen) {
            grid[i / 5][i % 5] = c;
            i++;
        }
        return grid;
    }

    private static String clean(String s) {
        return s.toUpperCase().replaceAll("[^A-Z]", "").replace('J', 'I');
    }

    private static String prepare(String text) {
        String t = clean(text);
        StringBuilder sb = new StringBuilder();
        int i = 0;
        while (i < t.length()) {
            char a = t.charAt(i);
            if (i + 1 >= t.length()) {              
                sb.append(a).append('X');
                break;
            }
            char b = t.charAt(i + 1);
            if (a == b) {                           
                sb.append(a).append(a == 'X' ? 'Q' : 'X');
                i += 1;
            } else {
                sb.append(a).append(b);
                i += 2;
            }
        }
        return sb.toString();
    }

    private static String transform(String pairs, char[][] grid, int dir) {
        int[] row = new int[26], col = new int[26];
        for (int r = 0; r < 5; r++)
            for (int c = 0; c < 5; c++) {
                row[grid[r][c] - 'A'] = r;
                col[grid[r][c] - 'A'] = c;
            }

        StringBuilder sb = new StringBuilder();
        for (int i = 0; i < pairs.length(); i += 2) {
            int a = pairs.charAt(i) - 'A', b = pairs.charAt(i + 1) - 'A';
            int ra = row[a], ca = col[a], rb = row[b], cb = col[b];

            if (ra == rb) {                         // same row: move along the row
                sb.append(grid[ra][(ca + dir + 5) % 5]);
                sb.append(grid[rb][(cb + dir + 5) % 5]);
            } else if (ca == cb) {                  // same column: move along the column
                sb.append(grid[(ra + dir + 5) % 5][ca]);
                sb.append(grid[(rb + dir + 5) % 5][cb]);
            } else {                                // rectangle: swap columns
                sb.append(grid[ra][cb]);
                sb.append(grid[rb][ca]);
            }
        }
        return sb.toString();
    }
}