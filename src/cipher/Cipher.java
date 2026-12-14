package cipher;

public interface Cipher {
    String name();                              // must match cipher_info.cipher_name exactly
    String encrypt(String text, String key);
    String decrypt(String text, String key);
    String keyHint();                           // shown under the key field in the UI
    boolean isValidKey(String key);
}