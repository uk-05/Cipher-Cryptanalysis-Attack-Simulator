package scoring;

import java.util.HashSet;
import java.util.Set;
import java.util.Arrays;

public class EnglishScorer {

    // English letter frequencies in percent, A to Z
    public static final double[] ENG = {
        8.17, 1.49, 2.78, 4.25, 12.70, 2.23, 2.02, 6.09, 6.97, 0.15, 0.77,
        4.03, 2.41, 6.75, 7.51, 1.93, 0.10, 5.99, 6.33, 9.06, 2.76, 0.98,
        2.36, 0.15, 1.97, 0.07
    };

    // How many times each letter A-Z appears (case-insensitive, ignores everything else)
    public static int[] counts(String t) {
        int[] c = new int[26];
        for (char ch : t.toUpperCase().toCharArray())
            if (ch >= 'A' && ch <= 'Z') c[ch - 'A']++;
        return c;
    }

    // Letter percentages (0-100), used by the frequency chart
    public static double[] percentages(String t) {
        int[] c = counts(t);
        int n = Arrays.stream(c).sum();
        double[] p = new double[26];
        if (n == 0) return p;
        for (int i = 0; i < 26; i++) p[i] = 100.0 * c[i] / n;
        return p;
    }

    // LOWER = more English-like
    public static double chiSquared(String t) {
        int[] c = counts(t);
        int n = Arrays.stream(c).sum();
        if (n == 0) return Double.MAX_VALUE;
        double chi = 0;
        for (int i = 0; i < 26; i++) {
            double exp = n * ENG[i] / 100.0;
            chi += Math.pow(c[i] - exp, 2) / exp;
        }
        return chi;
    }

    // About 0.066 for English / monoalphabetic, about 0.038 for random / polyalphabetic
    public static double indexOfCoincidence(String t) {
        int[] c = counts(t);
        int n = Arrays.stream(c).sum();
        if (n < 2) return 0;
        double s = 0;
        for (int x : c) s += (double) x * (x - 1);
        return s / ((double) n * (n - 1));
    }

    // Most frequent letter, or '?' if the text has no letters
    public static char mostCommonLetter(String t) {
        int[] c = counts(t);
        int best = 0;
        for (int i = 1; i < 26; i++) if (c[i] > c[best]) best = i;
        return c[best] == 0 ? '?' : (char) ('A' + best);
    }
    private static final Set<String> WORDS = new HashSet<>(Arrays.asList(
            "THE", "AND", "OF", "TO", "IN", "IS", "IT", "YOU", "THAT", "HE", "WAS", "FOR",
            "ON", "ARE", "WITH", "AS", "HIS", "THEY", "BE", "AT", "ONE", "HAVE", "THIS",
            "FROM", "OR", "HAD", "BY", "BUT", "NOT", "WHAT", "ALL", "WERE", "WE", "WHEN",
            "YOUR", "CAN", "SAID", "THERE", "EACH", "SHE", "WHICH", "DO", "THEIR", "TIME",
            "IF", "WILL", "WAY", "ABOUT", "MANY", "THEN", "THEM", "WOULD", "MY", "NO",
            "HELLO", "WORLD", "ATTACK", "DAWN", "WALL", "EASTERN", "MESSAGE", "SECRET",
            "MEET", "AT", "NOW", "MORE", "MONEY", "SEND", "BEST", "WORST", "TIMES", "AGE",
            "MEET", "AT", "NOW", "MORE", "MONEY", "SEND", "BEST", "WORST", "TIMES", "AGE",
            "FLEE", "ONCE", "DISCOVER", "DISCOVERED", "OLD", "BRIDGE", "MIDNIGHT", "BRING",
            "ARMY", "REST", "QUICK", "BROWN", "FOX", "OVER", "LAZY", "DOG", "ENEMY", "ATTACK"
        ));

        // How many words (2+ letters) of the text are common English words
        public static int wordHits(String t) {
            int hits = 0;
            for (String w : t.toUpperCase().split("[^A-Z]+")) {
                if (w.length() >= 2 && WORDS.contains(w)) hits++;
            }
            return hits;
        }

        // LOWER = more English-like. Chi-squared, minus a bonus for every real word found.
        public static double combinedScore(String t) {
            return chiSquared(t) - 40.0 * wordHits(t);
        }
        // Very common English letter pairs
        private static final Set<String> BIGRAMS = new HashSet<>(Arrays.asList(
            "TH", "HE", "IN", "ER", "AN", "RE", "ND", "AT", "ON", "NT", "HA", "ES", "ST",
            "EN", "ED", "TO", "IT", "OU", "EA", "HI", "IS", "OR", "TI", "AS", "TE", "ET",
            "NG", "OF", "AL", "DE", "SE", "LE", "SA", "SI", "AR", "VE", "RA", "LD", "UR"
        ));

        private static String lettersOnly(String t) {
            return t.toUpperCase().replaceAll("[^A-Z]", "");
        }

        // Number of letter pairs that are common English pairs
        public static int bigramHits(String t) {
            String s = lettersOnly(t);
            int hits = 0;
            for (int i = 0; i + 1 < s.length(); i++) {
                if (BIGRAMS.contains(s.substring(i, i + 2))) hits++;
            }
            return hits;
        }

        // Letters covered by dictionary words (3+ letters) found ANYWHERE in the text.
        // Works on text with no spaces, which transposition ciphertext often has.
        public static int dictionaryLetters(String t) {
            String s = lettersOnly(t);
            int total = 0;
            for (String w : WORDS) {
                if (w.length() < 3) continue;
                int from = 0;
                while ((from = s.indexOf(w, from)) != -1) {
                    total += w.length();
                    from += w.length();
                }
            }
            return total;
        }

        // For transposition ciphers (letter counts never change, so chi-squared is useless).
        // LOWER = more English-like.
        public static double transpositionScore(String t) {
            return -(10.0 * dictionaryLetters(t) + bigramHits(t));
        }
}