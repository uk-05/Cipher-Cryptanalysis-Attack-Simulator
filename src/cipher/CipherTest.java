package cipher;

public class CipherTest {

    static void check(String label, String actual, String expected) {
        System.out.println((actual.equals(expected) ? "PASS  " : "FAIL  ")
                + label + " -> " + actual);
    }

    public static void main(String[] args) {
        Cipher caesar = new CaesarCipher();
        Cipher rail   = new RailFenceCipher();
        Cipher vig    = new VigenereCipher();

        // Caesar
        check("Caesar encrypt", caesar.encrypt("HELLO WORLD", "3"), "KHOOR ZRUOG");
        check("Caesar decrypt", caesar.decrypt("KHOOR ZRUOG", "3"), "HELLO WORLD");

        // Vigenere
        check("Vigenere encrypt", vig.encrypt("ATTACKATDAWN", "LEMON"), "LXFOPVEFRNHR");
        check("Vigenere decrypt", vig.decrypt("LXFOPVEFRNHR", "LEMON"), "ATTACKATDAWN");
        check("Vigenere spaces/case", vig.decrypt(vig.encrypt("Attack at Dawn!", "LEMON"), "LEMON"),
              "Attack at Dawn!");

        // Rail Fence
        check("Rail encrypt", rail.encrypt("WEAREDISCOVEREDFLEEATONCE", "3"),
              "WECRLTEERDSOEEFEAOCAIVDEN");
        check("Rail decrypt", rail.decrypt("WECRLTEERDSOEEFEAOCAIVDEN", "3"),
              "WEAREDISCOVEREDFLEEATONCE");
        check("Rail round trip", rail.decrypt(rail.encrypt("Hello, World!", "4"), "4"),
              "Hello, World!");

        // Key validation
        System.out.println("Vigenere key 'LEMON' valid? " + vig.isValidKey("LEMON"));
        System.out.println("Vigenere key 'LE MON1' valid? " + vig.isValidKey("LE MON1"));
        System.out.println("Rail key '1' valid? " + rail.isValidKey("1"));
        System.out.println("Rail key '3' valid? " + rail.isValidKey("3"));
        
        Cipher mono = new MonoalphabeticCipher();
        String mkey = "QWERTYUIOPASDFGHJKLZXCVBNM";
        check("Mono encrypt", mono.encrypt("HELLO WORLD", mkey), "ITSSG VGKSR");
        check("Mono decrypt", mono.decrypt("ITSSG VGKSR", mkey), "HELLO WORLD");
        check("Mono case/punct", mono.decrypt(mono.encrypt("Hello, World!", mkey), mkey), "Hello, World!");

        String rk = MonoalphabeticCipher.randomKey();
        System.out.println("Random key: " + rk + " valid? " + mono.isValidKey(rk));
        check("Random key round trip", mono.decrypt(mono.encrypt("ATTACK AT DAWN", rk), rk), "ATTACK AT DAWN");

        System.out.println("Key too short valid? " + mono.isValidKey("ABC"));
        System.out.println("Duplicate letters valid? " + mono.isValidKey("AACDEFGHIJKLMNOPQRSTUVWXYZ"));
        
        
        // Playfair
        Cipher pf = new PlayfairCipher();
        check("Playfair encrypt", pf.encrypt("INSTRUMENTS", "MONARCHY"), "GATLMZCLRQXA");
        check("Playfair decrypt", pf.decrypt("GATLMZCLRQXA", "MONARCHY"), "INSTRUMENTSX");
        check("Playfair double letters", pf.decrypt(pf.encrypt("BALLOON", "MONARCHY"), "MONARCHY"),
              "BALXLOON");
        check("Playfair J becomes I", pf.encrypt("JAM", "MONARCHY"), pf.encrypt("IAM", "MONARCHY"));
        System.out.println("Playfair key 'MONARCHY' valid? " + pf.isValidKey("MONARCHY"));
        System.out.println("Playfair key '' valid? " + pf.isValidKey(""));
        
        // Hill: helpers first
        System.out.println("\n--- Hill helpers ---");
        check("modInverse(3,26)", String.valueOf(HillCipher.modInverse(3, 26)), "9");
        check("modInverse(25,26)", String.valueOf(HillCipher.modInverse(25, 26)), "25");
        check("modInverse(2,26) none", String.valueOf(HillCipher.modInverse(2, 26)), "-1");

        int[][] k3 = HillCipher.parseKey("GYBNQKURP");
        check("det mod 26 of GYBNQKURP", String.valueOf(HillCipher.mod(HillCipher.determinant(k3))), "25");

        // K * K^-1 must equal the identity matrix mod 26
        int[][] inv = HillCipher.inverseMatrix(k3);
        boolean identity = true;
        for (int i = 0; i < 3; i++)
            for (int j = 0; j < 3; j++) {
                int s = 0;
                for (int t = 0; t < 3; t++) s += k3[i][t] * inv[t][j];
                if (HillCipher.mod(s) != (i == j ? 1 : 0)) identity = false;
            }
        check("K * K^-1 = identity", String.valueOf(identity), "true");

        // Hill: cipher
        System.out.println("\n--- Hill cipher ---");
        Cipher hill = new HillCipher();
        check("Hill 3x3 encrypt", hill.encrypt("ACT", "GYBNQKURP"), "POH");
        check("Hill 3x3 decrypt", hill.decrypt("POH", "GYBNQKURP"), "ACT");
        check("Hill 2x2 encrypt", hill.encrypt("HELP", "DDCF"), "HIAT");
        check("Hill 2x2 decrypt", hill.decrypt("HIAT", "DDCF"), "HELP");
        check("Hill padding", hill.decrypt(hill.encrypt("HELLO", "GYBNQKURP"), "GYBNQKURP"), "HELLOX");

        // Hill: key validation
        System.out.println("GYBNQKURP valid? " + hill.isValidKey("GYBNQKURP"));      // true
        System.out.println("DDCF valid? " + hill.isValidKey("DDCF"));                // true
        System.out.println("AAAA valid (det 0)? " + hill.isValidKey("AAAA"));        // false
        System.out.println("CAAC valid (det 4, gcd 2)? " + hill.isValidKey("CAAC")); // false
        System.out.println("ABCDEFGHI valid (det 0)? " + hill.isValidKey("ABCDEFGHI")); // false
        System.out.println("ABCDE valid (bad length)? " + hill.isValidKey("ABCDE")); // false
    }
}