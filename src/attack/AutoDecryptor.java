package attack;

import model.AttackResult;
import scoring.EnglishScorer;

import java.util.ArrayList;
import java.util.List;

public class AutoDecryptor {

    // English-likeness (0-100) at or above this is labelled "most likely"
    public static final double LIKELY_THRESHOLD = 35.0;

    // One result per attack: its best guess plus everything it tried
    public static class Finding {
        public final String attackName;
        public final String cipherName;               // matches cipher_info, or null
        public final AttackResult best;
        public final double confidence;               // 0-100, comparable across attacks
        public final List<AttackResult> candidates;   // the attack's full ranked list
        public final long millis;

        Finding(String attackName, String cipherName, AttackResult best,
                double confidence, List<AttackResult> candidates, long millis) {
            this.attackName = attackName;
            this.cipherName = cipherName;
            this.best = best;
            this.confidence = confidence;
            this.candidates = candidates;
            this.millis = millis;
        }

        public boolean isLikely() { return confidence >= LIKELY_THRESHOLD; }
    }

    private final List<Attack> attacks = new ArrayList<>();
    private final List<String> cipherNames = new ArrayList<>();

    public AutoDecryptor() {
        register(new CaesarBruteForce(),    "Caesar");
        register(new RailFenceBruteForce(), "Rail Fence");
        register(new VigenereAttack(),      "Vigenere");
        // When you build Step 18, add one line here:
        // register(new MonoHillClimb(), "Monoalphabetic");
    }

    public void register(Attack attack, String cipherName) {
        attacks.add(attack);
        cipherNames.add(cipherName);
    }

    // Runs every attack, keeps each one's best guess, sorted by confidence (highest first).
    // Attacks that return nothing (e.g. Vigenere on 3 letters) are left out.
    public List<Finding> run(String ciphertext) {
        List<Finding> out = new ArrayList<>();
        for (int i = 0; i < attacks.size(); i++) {
            long start = System.nanoTime();
            List<AttackResult> res = attacks.get(i).run(ciphertext);
            long ms = (System.nanoTime() - start) / 1_000_000;
            if (res == null || res.isEmpty()) continue;

            AttackResult best = res.get(0);                 // every attack returns best first
            out.add(new Finding(attacks.get(i).name(), cipherNames.get(i), best,
                                confidence(best.getPlaintext()), res, ms));
        }
        // List.sort is stable, so equal scores keep registration order (Caesar first)
        out.sort((a, b) -> Double.compare(b.confidence, a.confidence));
        return out;
    }

    // Same yardstick for every attack, so results can be compared
    public static double confidence(String plain) {
        int n = plain.replaceAll("[^A-Za-z]", "").length();
        if (n < 2) return 0;
        double coverage = Math.min(1.0, (double) EnglishScorer.dictionaryLetters(plain) / n);
        double bigrams = (double) EnglishScorer.bigramHits(plain) / (n - 1);
        return Math.min(100.0, 100.0 * coverage + 50.0 * bigrams);
    }

    // One line for the UI's headline label
    public static String summary(List<Finding> findings) {
        if (findings.isEmpty()) return "No attack could run on this text.";
        Finding top = findings.get(0);
        String what = top.cipherName + " (key " + top.best.getKey() + ")";
        long score = Math.round(top.confidence);
        if (top.isLikely()) return "Most likely: " + what + ", English-likeness " + score + "/100";
        return "No confident match. Closest guess: " + what + ", English-likeness " + score + "/100";
    }

    // The best guess of each attack as AttackResults (score = -confidence, so lower = better).
    // Used to fill the results table and to save an "Auto Decrypt" session.
    public static List<AttackResult> bests(List<Finding> findings) {
        List<AttackResult> out = new ArrayList<>();
        for (Finding f : findings) {
            out.add(new AttackResult(f.cipherName + ": " + f.best.getKey(),
                                     f.best.getPlaintext(), -f.confidence));
        }
        return out;
    }
}