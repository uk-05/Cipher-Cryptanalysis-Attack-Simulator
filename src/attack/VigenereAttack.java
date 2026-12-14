package attack;

import cipher.CaesarCipher;
import cipher.VigenereCipher;
import model.AttackResult;
import scoring.EnglishScorer;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

public class VigenereAttack implements Attack {

    private static final int MAX_KEY_LEN = 16;

    @Override
    public String name() { return "Vigenere IoC + Frequency"; }

    // Needs roughly 100+ letters for a short key. Returns an empty list for very short input.
    @Override
    public List<AttackResult> run(String ciphertext) {
        List<AttackResult> out = new ArrayList<>();
        String letters = lettersOnly(ciphertext);
        int maxL = Math.min(MAX_KEY_LEN, letters.length() / 2);
        if (maxL < 2) return out;

        // average IoC for every candidate length
        final double[] avg = new double[maxL + 1];
        for (int len = 2; len <= maxL; len++) avg[len] = averageIoC(letters, len);

        int chosen = estimateKeyLength(letters);

        // order: IoC-chosen length first, then the rest by IoC (highest first)
        List<Integer> lengths = new ArrayList<>();
        for (int len = 2; len <= maxL; len++) lengths.add(len);
        lengths.sort((a, b) -> Double.compare(avg[b], avg[a]));
        lengths.remove(Integer.valueOf(chosen));
        lengths.add(0, chosen);

        for (int len : lengths) {
            String key = shortestPeriod(findKey(letters, len));
            String plain = VigenereCipher.process(ciphertext, key, -1);
            out.add(new AttackResult(key, plain, EnglishScorer.combinedScore(plain)));
        }
        return out;
    }

    // ---------- helpers (public static so the UI and AutoDecryptor can reuse them) ----------

    public static String lettersOnly(String t) {
        return t.toUpperCase().replaceAll("[^A-Z]", "");
    }

    // Letters at positions c, c+len, c+2*len ...
    private static String column(String letters, int len, int c) {
        StringBuilder sb = new StringBuilder();
        for (int i = c; i < letters.length(); i += len) sb.append(letters.charAt(i));
        return sb.toString();
    }

    // Step 1: average IoC of the columns for a guessed key length
    public static double averageIoC(String letters, int len) {
        double sum = 0;
        for (int c = 0; c < len; c++) {
            sum += EnglishScorer.indexOfCoincidence(column(letters, len, c));
        }
        return sum / len;
    }

    // Smallest length whose average IoC is close to the best. -1 if text is too short.
    public static int estimateKeyLength(String letters) {
        int maxL = Math.min(MAX_KEY_LEN, letters.length() / 2);
        if (maxL < 2) return -1;
        double[] avg = new double[maxL + 1];
        double best = 0;
        for (int len = 2; len <= maxL; len++) {
            avg[len] = averageIoC(letters, len);
            if (avg[len] > best) best = avg[len];
        }
        for (int len = 2; len <= maxL; len++) {
            if (avg[len] >= best - 0.008) return len;      // smallest good length wins
        }
        return maxL;
    }

    // Step 2: every column is a Caesar cipher, so pick the shift with the lowest chi-squared
    public static String findKey(String letters, int len) {
        StringBuilder key = new StringBuilder();
        for (int c = 0; c < len; c++) {
            String col = column(letters, len, c);
            int bestShift = 0;
            double bestChi = Double.MAX_VALUE;
            for (int s = 0; s < 26; s++) {
                double chi = EnglishScorer.chiSquared(CaesarCipher.shift(col, 26 - s));
                if (chi < bestChi) { bestChi = chi; bestShift = s; }
            }
            key.append((char) ('A' + bestShift));
        }
        return key.toString();
    }

    // LEMONLEMON -> LEMON (a key that is just a repeated shorter key)
    public static String shortestPeriod(String key) {
        for (int p = 1; p <= key.length() / 2; p++) {
            if (key.length() % p != 0) continue;
            boolean repeats = true;
            for (int i = p; i < key.length(); i++) {
                if (key.charAt(i) != key.charAt(i - p)) { repeats = false; break; }
            }
            if (repeats) return key.substring(0, p);
        }
        return key;
    }

    // ---------- Step 4 (optional): Kasiski explanation, for the UI text area ----------
    public static String kasiskiReport(String ciphertext) {
        String s = lettersOnly(ciphertext);
        Map<String, List<Integer>> pos = new LinkedHashMap<>();
        for (int i = 0; i + 3 <= s.length(); i++) {
            pos.computeIfAbsent(s.substring(i, i + 3), k -> new ArrayList<>()).add(i);
        }

        int[] votes = new int[MAX_KEY_LEN + 1];
        StringBuilder sb = new StringBuilder("Kasiski examination (repeated trigrams)\n");
        int shown = 0;
        for (Map.Entry<String, List<Integer>> e : pos.entrySet()) {
            List<Integer> p = e.getValue();
            if (p.size() < 2) continue;
            int g = 0;
            StringBuilder dist = new StringBuilder();
            for (int i = 1; i < p.size(); i++) {
                int d = p.get(i) - p.get(i - 1);
                dist.append(d).append(' ');
                g = gcd(g, d);
                for (int f = 2; f <= MAX_KEY_LEN; f++) if (d % f == 0) votes[f]++;
            }
            if (shown++ < 8) {
                sb.append("  ").append(e.getKey()).append("  distances: ").append(dist)
                  .append(" gcd = ").append(g).append('\n');
            }
        }
        if (shown == 0) return sb.append("  No repeated trigrams found (text too short).").toString();

        int bestF = 2;
        for (int f = 3; f <= MAX_KEY_LEN; f++) if (votes[f] > votes[bestF]) bestF = f;
        sb.append("Most common factor of the distances: ").append(bestF)
          .append("  (suggests key length ").append(bestF).append(" or a multiple)");
        return sb.toString();
    }

    private static int gcd(int a, int b) { return b == 0 ? a : gcd(b, a % b); }
}