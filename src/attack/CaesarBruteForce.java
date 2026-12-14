package attack;

import cipher.CaesarCipher;
import model.AttackResult;
import scoring.EnglishScorer;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;

public class CaesarBruteForce implements Attack {

    @Override
    public String name() { return "Caesar Brute Force"; }

    // Ranked: best (lowest score) first
    @Override
    public List<AttackResult> run(String ciphertext) {
        List<AttackResult> out = tryAllKeys(ciphertext);
        out.sort(Comparator.comparingDouble(AttackResult::getScore));
        return out;
    }

    // Unranked, in key order 1..25. The animated demo in the UI uses this
    // so the rows appear one by one, then the best one is highlighted.
    public List<AttackResult> tryAllKeys(String ciphertext) {
        List<AttackResult> out = new ArrayList<>();
        for (int k = 1; k <= 25; k++) {
            String p = CaesarCipher.shift(ciphertext, 26 - k);
            out.add(new AttackResult(String.valueOf(k), p, EnglishScorer.combinedScore(p)));
        }
        return out;
    }
}