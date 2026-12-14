package attack;

import cipher.RailFenceCipher;
import model.AttackResult;
import scoring.EnglishScorer;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;

public class RailFenceBruteForce implements Attack {

    @Override
    public String name() { return "Rail Fence Brute Force"; }

    // Ranked: best (lowest score) first
    @Override
    public List<AttackResult> run(String ciphertext) {
        List<AttackResult> out = tryAllKeys(ciphertext);
        out.sort(Comparator.comparingDouble(AttackResult::getScore));
        return out;
    }

    // Unranked, rails 2, 3, 4 ... in order (used by the animated demo in the UI)
    public List<AttackResult> tryAllKeys(String ciphertext) {
        List<AttackResult> out = new ArrayList<>();
        int maxRails = Math.max(2, Math.min(ciphertext.length() / 2, 20));
        for (int rails = 2; rails <= maxRails; rails++) {
            String p = RailFenceCipher.decrypt(ciphertext, rails);
            out.add(new AttackResult(String.valueOf(rails), p,
                                     EnglishScorer.transpositionScore(p)));
        }
        return out;
    }
}