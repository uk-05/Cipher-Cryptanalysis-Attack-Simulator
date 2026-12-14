package attack;
import cipher.VigenereCipher;
import cipher.RailFenceCipher;
import scoring.EnglishScorer;
import cipher.CaesarCipher;
import model.AttackResult;
import cipher.HillCipher;
import java.util.List;

public class AttackTest {    
	static void testVigenere() {
    System.out.println("\n===== Vigenere attack =====");
    VigenereAttack va = new VigenereAttack();

    String plain = "It was the best of times, it was the worst of times, it was the age of wisdom, "
        + "it was the age of foolishness, it was the epoch of belief, it was the epoch of incredulity, "
        + "it was the season of Light, it was the season of Darkness, it was the spring of hope, "
        + "it was the winter of despair, we had everything before us, we had nothing before us, "
        + "we were all going direct to Heaven, we were all going direct the other way";

    // 1. Recover three different keys (lengths 5, 6 and 3)
    String[] keys = { "LEMON", "SECRET", "KEY" };
    for (String key : keys) {
        String cipher = VigenereCipher.process(plain, key, 1);
        List<AttackResult> res = va.run(cipher);
        System.out.println("\n--- key " + key + " (top 3) ---");
        show(res, 3);
        check(key + ": key recovered", res.get(0).getKey().equals(key));
        check(key + ": plaintext recovered exactly", res.get(0).getPlaintext().equals(plain));
    }

    // 2. Key length estimate and IoC
    String c5 = VigenereCipher.process(plain, "LEMON", 1);
    String letters = VigenereAttack.lettersOnly(c5);
    check("Estimated key length is 5", VigenereAttack.estimateKeyLength(letters) == 5);
    System.out.printf("IoC plain: %.4f   cipher: %.4f   avg IoC at L=5: %.4f   at L=4: %.4f%n",
            scoring.EnglishScorer.indexOfCoincidence(plain),
            scoring.EnglishScorer.indexOfCoincidence(c5),
            VigenereAttack.averageIoC(letters, 5),
            VigenereAttack.averageIoC(letters, 4));
    check("Vigenere flattens the IoC (below 0.055)",
          scoring.EnglishScorer.indexOfCoincidence(c5) < 0.055);
    check("Right length has the higher IoC",
          VigenereAttack.averageIoC(letters, 5) > VigenereAttack.averageIoC(letters, 4));

    // 3. Helpers
    check("shortestPeriod LEMONLEMON -> LEMON", VigenereAttack.shortestPeriod("LEMONLEMON").equals("LEMON"));
    check("shortestPeriod LEMON stays LEMON", VigenereAttack.shortestPeriod("LEMON").equals("LEMON"));

    // 4. Kasiski (printed for you to read, not asserted: it is a statistical hint)
    System.out.println("\n" + VigenereAttack.kasiskiReport(c5));

    // 5. Edge cases must not crash
    check("Empty text gives empty list", va.run("").isEmpty());
    check("Tiny text gives empty list", va.run("AB").isEmpty());
    check("12 letters does not crash", va.run("LXFOPVEFRNHR").size() >= 0);
    check("Digits only does not crash", va.run("12345 !!!").isEmpty());
}

    static void check(String label, boolean ok) {
        System.out.println((ok ? "PASS  " : "FAIL  ") + label);
    }

    static void show(List<AttackResult> list, int rows) {
        for (int i = 0; i < rows && i < list.size(); i++) {
            AttackResult r = list.get(i);
            System.out.printf("  #%-2d key %-2s  %-28s score %.1f%n",
                    i + 1, r.getKey(), r.getPlaintext(), r.getScore());
        }
    }
    
    static final String LONG_TEXT = "It was the best of times, it was the worst of times, it was the age of wisdom, "
            + "it was the age of foolishness, it was the epoch of belief, it was the epoch of incredulity, "
            + "it was the season of Light, it was the season of Darkness, it was the spring of hope, "
            + "it was the winter of despair, we had everything before us, we had nothing before us, "
            + "we were all going direct to Heaven, we were all going direct the other way";
    
    public static void main(String[] args) {
        CaesarBruteForce attack = new CaesarBruteForce();

        // 1. The headline demo
        System.out.println("--- KHOOR ZRUOG (top 5 of 25) ---");
        List<AttackResult> r1 = attack.run("KHOOR ZRUOG");
        show(r1, 5);
        check("25 candidates returned", r1.size() == 25);
        check("Best key is 3", r1.get(0).getKey().equals("3"));
        check("Best plaintext is HELLO WORLD", r1.get(0).getPlaintext().equals("HELLO WORLD"));

        // 2. Longer text, mixed case and punctuation
        String plain = "Meet me at the old bridge at midnight, and bring the secret message.";
        String cipher = CaesarCipher.shift(plain, 19);
        System.out.println("\n--- longer text, key 19 ---");
        List<AttackResult> r2 = attack.run(cipher);
        show(r2, 3);
        check("Longer text: best key is 19", r2.get(0).getKey().equals("19"));
        check("Longer text: plaintext recovered exactly", r2.get(0).getPlaintext().equals(plain));

        // 3. Every possible key must be recoverable
        boolean allOk = true;
        String msg = "Attack the eastern wall at dawn";
        for (int k = 1; k <= 25; k++) {
            String best = attack.run(CaesarCipher.shift(msg, k)).get(0).getKey();
            if (!best.equals(String.valueOf(k))) { allOk = false; System.out.println("  missed key " + k); }
        }
        check("All 25 keys recovered", allOk);

        // 4. Edge cases must not crash
        check("Empty text does not crash", attack.run("").size() == 25);
        check("Digits only does not crash", attack.run("12345 !!!").size() == 25);
        
        
        // ================= Rail Fence =================
        System.out.println("\n===== Rail Fence brute force =====");
        RailFenceBruteForce rf = new RailFenceBruteForce();

        // 1. Why chi-squared cannot be used here
        String sample = "WEAREDISCOVEREDFLEEATONCE";
        boolean sameChi = true;
        double first = EnglishScorer.chiSquared(RailFenceCipher.decrypt(sample, 2));
        for (int rails = 3; rails <= 10; rails++) {
            double c = EnglishScorer.chiSquared(RailFenceCipher.decrypt(sample, rails));
            if (Math.abs(c - first) > 1e-9) sameChi = false;
        }
        check("Chi-squared is identical for every rail count (so it is useless here)", sameChi);

        // 2. Classic vector, no spaces
        String c1 = "WECRLTEERDSOEEFEAOCAIVDEN";            // WEAREDISCOVEREDFLEEATONCE, 3 rails
        System.out.println("\n--- " + c1 + " (top 4) ---");
        List<AttackResult> a1 = rf.run(c1);
        show(a1, 4);
        check("Best rails is 3", a1.get(0).getKey().equals("3"));
        check("Recovered WEAREDISCOVEREDFLEEATONCE",
              a1.get(0).getPlaintext().equals("WEAREDISCOVEREDFLEEATONCE"));

        // 3. Sentence with spaces and punctuation, 5 rails
        String plain2 = "Meet me at the old bridge at midnight, and bring the secret message.";
        List<AttackResult> a2 = rf.run(RailFenceCipher.encrypt(plain2, 5));
        System.out.println("\n--- sentence, 5 rails (top 3) ---");
        show(a2, 3);
        check("Sentence: best rails is 5", a2.get(0).getKey().equals("5"));
        check("Sentence: plaintext recovered exactly", a2.get(0).getPlaintext().equals(plain2));

        // 4. Every rail count from 2 to 10 on a longer message
        // 4. Every rail count from 2 to 10 on a longer message
        String rfMsg = "ATTACK THE EASTERN WALL AT DAWN AND SEND THE MESSAGE TO THE REST OF THE ARMY";
        boolean rfAllOk = true;
        for (int rails = 2; rails <= 10; rails++) {
            String best = rf.run(RailFenceCipher.encrypt(rfMsg, rails)).get(0).getKey();
            if (!best.equals(String.valueOf(rails))) { rfAllOk = false; System.out.println("  missed rails " + rails); }
        }
        check("All rail counts 2-10 recovered", rfAllOk);
        // 5. Edge cases must not crash
        check("Empty text does not crash", rf.run("").size() >= 1);
        check("Tiny text does not crash", rf.run("AB").size() >= 1);
        check("Rails never exceed 20", rf.run(RailFenceCipher.encrypt(msg + msg + msg, 4)).size() == 19);
        testVigenere();
        testHill();
        testAuto();
    }

    static void testHill() {
        System.out.println("\n===== Hill known-plaintext attack =====");
        HillCipher hill = new HillCipher();

        // 1. 3x3 key recovered from known text
        String known = "HELPMEPLEASE";
        String key3 = "GYBNQKURP";
        String ct3 = hill.encrypt(known, key3);
        System.out.println("Plain " + known + "  ->  Cipher " + ct3);
        String found3 = HillKnownPlaintext.attack(known, ct3);
        System.out.println("Recovered key: " + found3);
        check("3x3 key recovered", key3.equals(found3));

        // 2. 2x2 key recovered
        String key2 = "DDCF";
        String found2 = HillKnownPlaintext.attack(known, hill.encrypt(known, key2));
        System.out.println("Recovered key: " + found2);
        check("2x2 key recovered", key2.equals(found2));

        // 3. The recovered key decrypts a different message
        String secret = "MEETMEATNOON";                        // 12 letters, no padding needed
        String secretCipher = hill.encrypt(secret, key3);
        check("Recovered key decrypts a new message",
              found3 != null && hill.decrypt(secretCipher, found3).equals(secret));

        // 4. Minimum amount of known text: exactly 3 blocks (9 letters)
        String mini = "HELPMEPLE";
        check("9 known letters are enough", key3.equals(
              HillKnownPlaintext.attack(mini, hill.encrypt(mini, key3))));

        // 5. Cases that must fail cleanly (return null, never crash)
        String bad = "ATTACKATDAWN";                            // every block starts with A: det(P) = 0
        check("Singular plaintext matrix gives null",
              HillKnownPlaintext.attack(bad, hill.encrypt(bad, key3)) == null);
        check("Too little known text gives null", HillKnownPlaintext.attack("ACT", "POH") == null);
        check("Empty input gives null", HillKnownPlaintext.attack("", "") == null);
        check("Wrong ciphertext gives null",
              HillKnownPlaintext.attack(known, "QQQQQQQQQQQQ") == null);
        check("Spaces and lowercase are ignored", key3.equals(
              HillKnownPlaintext.attack("help me please", hill.encrypt("HELPMEPLEASE", key3).toLowerCase())));
    }

    static void showFindings(List<AutoDecryptor.Finding> list) {
        for (int i = 0; i < list.size(); i++) {
            AutoDecryptor.Finding f = list.get(i);
            String preview = f.best.getPlaintext();
            if (preview.length() > 30) preview = preview.substring(0, 30) + "...";
            System.out.printf("  #%d %-24s key %-8s score %5.1f  %4d ms  %s%n",
                    i + 1, f.attackName, f.best.getKey(), f.confidence, f.millis, preview);
        }
    }

    static void testAuto() {
        System.out.println("\n===== AutoDecryptor =====");
        AutoDecryptor auto = new AutoDecryptor();

        // 1. Caesar ciphertext
        System.out.println("\n--- Caesar, key 7 ---");
        List<AutoDecryptor.Finding> r1 = auto.run(CaesarCipher.shift(LONG_TEXT, 7));
        showFindings(r1);
        check("Caesar text: top result is Caesar", r1.get(0).cipherName.equals("Caesar"));
        check("Caesar text: key 7", r1.get(0).best.getKey().equals("7"));
        check("Caesar text: plaintext recovered", r1.get(0).best.getPlaintext().equals(LONG_TEXT));
        check("Caesar text: marked likely", r1.get(0).isLikely());

        // 2. Vigenere ciphertext
        System.out.println("\n--- Vigenere, key LEMON ---");
        List<AutoDecryptor.Finding> r2 = auto.run(VigenereCipher.process(LONG_TEXT, "LEMON", 1));
        showFindings(r2);
        check("Vigenere text: top result is Vigenere", r2.get(0).cipherName.equals("Vigenere"));
        check("Vigenere text: key LEMON", r2.get(0).best.getKey().equals("LEMON"));
        check("Vigenere text: marked likely", r2.get(0).isLikely());

        // 3. Rail Fence ciphertext
        System.out.println("\n--- Rail Fence, 4 rails ---");
        List<AutoDecryptor.Finding> r3 = auto.run(RailFenceCipher.encrypt(LONG_TEXT, 4));
        showFindings(r3);
        check("Rail text: top result is Rail Fence", r3.get(0).cipherName.equals("Rail Fence"));
        check("Rail text: 4 rails", r3.get(0).best.getKey().equals("4"));
        check("Rail text: plaintext recovered", r3.get(0).best.getPlaintext().equals(LONG_TEXT));

        // 4. The headline demo through the auto attacker
        System.out.println("\n--- KHOOR ZRUOG ---");
        List<AutoDecryptor.Finding> r4 = auto.run("KHOOR ZRUOG");
        showFindings(r4);
        System.out.println("  " + AutoDecryptor.summary(r4));
        check("Short text: top result is Caesar key 3",
              r4.get(0).cipherName.equals("Caesar") && r4.get(0).best.getKey().equals("3"));
        check("Short text: HELLO WORLD", r4.get(0).best.getPlaintext().equals("HELLO WORLD"));

        // 5. Scores are comparable: English beats gibberish
        double eng = AutoDecryptor.confidence(LONG_TEXT);
        double gib = AutoDecryptor.confidence("QZXJK WVBNM QQZXJ KWVBN MPLOK IJNUH BYGVC TFXRD");
        System.out.printf("  English-likeness: English %.1f   gibberish %.1f%n", eng, gib);
        check("English scores higher than gibberish", eng > gib);

        // 6. Results are sorted, highest first
        boolean sorted = true;
        for (int i = 1; i < r2.size(); i++)
            if (r2.get(i).confidence > r2.get(i - 1).confidence) sorted = false;
        check("Findings sorted by confidence", sorted);
        check("bests() has one row per finding", AutoDecryptor.bests(r2).size() == r2.size());

        // 7. Edge cases must not crash
        check("Empty text does not crash", auto.run("") != null);
        check("Digits only does not crash", auto.run("12345 !!!") != null);
        check("Tiny text does not crash", auto.run("AB") != null);
    }


}