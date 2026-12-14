package cipher;

public class CipherTests {

    static int passed = 0, failed = 0;

    static void assertEq(String label, String actual, String expected) {
        boolean ok = actual.equals(expected);
        if (ok) passed++; else failed++;
        System.out.println((ok ? "PASS  " : "FAIL  ") + label
                + (ok ? "" : "   expected [" + expected + "] got [" + actual + "]"));
    }

    // letters only, uppercase, J -> I (what Playfair / Hill keep)
    static String normalise(String s, boolean jToI) {
        String t = s.toUpperCase().replaceAll("[^A-Z]", "");
        return jToI ? t.replace('J', 'I') : t;
    }

    public static void main(String[] args) {

        Cipher[] ciphers = {
            new CaesarCipher(),
            new MonoalphabeticCipher(),
            new PlayfairCipher(),
            new VigenereCipher(),
            new HillCipher(),
            new HillCipher(),
            new RailFenceCipher()
        };
        String[] keys = {
            "7",
            MonoalphabeticCipher.randomKey(),
            "MONARCHY",
            "LEMON",
            "GYBNQKURP",       // Hill 3x3
            "DDCF",            // Hill 2x2
            "4"
        };
        // true = cipher drops spaces/case and adds padding, so only compare normalised letters
        boolean[] lossy = { false, false, true, false, true, true, false };

        // Chosen with no double letters so Playfair adds no filler in the middle
        String sample = "Send more money now!";

        for (int i = 0; i < ciphers.length; i++) {
            Cipher c = ciphers[i];
            String key = keys[i];
            String label = c.name() + " (key " + key + ")";

            assertEq(label + " key valid", String.valueOf(c.isValidKey(key)), "true");

            String enc = c.encrypt(sample, key);
            String dec = c.decrypt(enc, key);

            if (!lossy[i]) {
                // exact round trip: spaces, case and punctuation come back untouched
                assertEq(label + " round trip", dec, sample);
            } else {
                // padding allowed: decrypted text must START with the original letters
                String expected = normalise(sample, true);
                boolean ok = dec.startsWith(expected)
                          && dec.length() - expected.length() < 3;     // at most a few X
                assertEq(label + " round trip (ignoring padding)",
                         String.valueOf(ok), "true");
            }
        }

        // ----- edge cases -----
        System.out.println("\n--- Edge cases ---");
        for (int i = 0; i < ciphers.length; i++) {
            Cipher c = ciphers[i];
            assertEq(c.name() + " empty text", c.encrypt("", keys[i]), "");
        }
        assertEq("Caesar key 0 invalid", String.valueOf(new CaesarCipher().isValidKey("0")), "false");
        assertEq("Caesar key 26 invalid", String.valueOf(new CaesarCipher().isValidKey("26")), "false");
        assertEq("Caesar null key invalid", String.valueOf(new CaesarCipher().isValidKey(null)), "false");
        assertEq("Vigenere digit key invalid", String.valueOf(new VigenereCipher().isValidKey("AB1")), "false");
        assertEq("Hill bad key invalid", String.valueOf(new HillCipher().isValidKey("AAAA")), "false");

        // lowercase input must work for the exact ciphers
        assertEq("Vigenere lowercase", new VigenereCipher().decrypt(
                 new VigenereCipher().encrypt("attack at dawn", "lemon"), "lemon"), "attack at dawn");

        // long text must not crash or slow down
        StringBuilder longText = new StringBuilder();
        for (int i = 0; i < 2000; i++) longText.append("The quick brown fox. ");
        String big = longText.toString();
        assertEq("Vigenere 40k chars round trip",
                 String.valueOf(new VigenereCipher().decrypt(new VigenereCipher().encrypt(big, "KEY"), "KEY").equals(big)),
                 "true");
        assertEq("Rail Fence 40k chars round trip",
                 String.valueOf(new RailFenceCipher().decrypt(new RailFenceCipher().encrypt(big, "5"), "5").equals(big)),
                 "true");

        System.out.println("\n===== " + passed + " passed, " + failed + " failed =====");
    }
}