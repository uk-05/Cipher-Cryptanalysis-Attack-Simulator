package model;

public class AttackResult {
    private final String key;
    private final String plaintext;
    private final double score;

    public AttackResult(String key, String plaintext, double score) {
        this.key = key;
        this.plaintext = plaintext;
        this.score = score;
    }

    public String getKey()       { return key; }
    public String getPlaintext() { return plaintext; }
    public double getScore()     { return score; }
}