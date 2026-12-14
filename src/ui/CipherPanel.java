package ui;

import cipher.CaesarCipher;
import cipher.Cipher;
import cipher.HillCipher;
import cipher.MonoalphabeticCipher;
import cipher.PlayfairCipher;
import cipher.RailFenceCipher;
import cipher.VigenereCipher;
import db.HistoryDao;

import javax.swing.*;
import javax.swing.event.DocumentEvent;
import javax.swing.event.DocumentListener;
import java.awt.*;
import java.awt.datatransfer.StringSelection;
import java.util.Map;
import java.util.Random;

public class CipherPanel extends JPanel {

    // Order here = order in the combo box. Names must match cipher_info in the database.
    private final Cipher[] ciphers = {
        new CaesarCipher(), new MonoalphabeticCipher(), new PlayfairCipher(),
        new VigenereCipher(), new HillCipher(), new RailFenceCipher()
    };

    // cipher name -> { sample text, sample key }. Replaced by the sample_texts table in Step 27.
    private static final Map<String, String[]> SAMPLES = Map.of(
        "Caesar",         new String[] { "HELLO WORLD", "3" },
        "Monoalphabetic", new String[] { "ATTACK AT DAWN", "QWERTYUIOPASDFGHJKLZXCVBNM" },
        "Playfair",       new String[] { "INSTRUMENTS", "MONARCHY" },
        "Vigenere",       new String[] { "ATTACKATDAWN", "LEMON" },
        "Hill",           new String[] { "ACT", "GYBNQKURP" },
        "Rail Fence",     new String[] { "WEAREDISCOVEREDFLEEATONCE", "3" }
    );

    private final JComboBox<String> cipherBox = new JComboBox<>();
    private final JTextField keyField = new JTextField(28);
    private final JLabel hintLabel = new JLabel();
    private final JLabel errorLabel = new JLabel(" ");      // a space keeps the row height stable
    private final JTextArea inputArea = makeArea(true);
    private final JTextArea outputArea = makeArea(false);
    private final JLabel infoLabel = new JLabel(" ");
    private final HistoryDao historyDao = new HistoryDao();
    private final Random random = new Random();

    public CipherPanel() {
        setLayout(new BorderLayout(8, 8));
        setBorder(BorderFactory.createEmptyBorder(10, 10, 10, 10));

        for (Cipher c : ciphers) cipherBox.addItem(c.name());

        add(buildTop(), BorderLayout.NORTH);
        add(buildCenter(), BorderLayout.CENTER);
        add(buildBottom(), BorderLayout.SOUTH);

        cipherBox.addActionListener(e -> onCipherChanged());
        keyField.addActionListener(e -> run(true));            // Enter in the key field = encrypt
        keyField.getDocument().addDocumentListener(new DocumentListener() {
            public void insertUpdate(DocumentEvent e)  { clearError(); }
            public void removeUpdate(DocumentEvent e)  { clearError(); }
            public void changedUpdate(DocumentEvent e) { clearError(); }
        });

        onCipherChanged();
    }

    // ================= Layout =================

    private JPanel buildTop() {
        JPanel p = new JPanel(new GridBagLayout());
        GridBagConstraints g = new GridBagConstraints();
        g.insets = new Insets(3, 4, 3, 4);
        g.anchor = GridBagConstraints.WEST;

        g.gridx = 0; g.gridy = 0;
        p.add(new JLabel("Cipher:"), g);
        g.gridx = 1;
        p.add(cipherBox, g);
        g.gridx = 2;
        p.add(new JLabel("Key:"), g);

        g.gridx = 3; g.weightx = 1; g.fill = GridBagConstraints.HORIZONTAL;
        p.add(keyField, g);

        JButton randomKey = new JButton("Random Key");
        randomKey.addActionListener(e -> {
            keyField.setText(randomKeyFor(current()));
            clearError();
        });
        g.gridx = 4; g.weightx = 0; g.fill = GridBagConstraints.NONE;
        p.add(randomKey, g);

        // hint and error rows sit directly under the key field
        hintLabel.setForeground(Color.GRAY);
        errorLabel.setForeground(new Color(210, 60, 60));
        g.gridx = 3; g.gridy = 1; g.gridwidth = 2; g.fill = GridBagConstraints.HORIZONTAL;
        p.add(hintLabel, g);
        g.gridy = 2;
        p.add(errorLabel, g);
        return p;
    }

    private JSplitPane buildCenter() {
        JScrollPane in = new JScrollPane(inputArea);
        in.setBorder(BorderFactory.createTitledBorder("Input"));
        JScrollPane out = new JScrollPane(outputArea);
        out.setBorder(BorderFactory.createTitledBorder("Output"));

        JSplitPane split = new JSplitPane(JSplitPane.HORIZONTAL_SPLIT, in, out);
        split.setResizeWeight(0.5);
        return split;
    }

    private JPanel buildBottom() {
        JButton encrypt = new JButton("Encrypt");
        JButton decrypt = new JButton("Decrypt");
        JButton copy    = new JButton("Copy");
        JButton swap    = new JButton("Swap");
        JButton sample  = new JButton("Load Sample");

        encrypt.addActionListener(e -> run(true));
        decrypt.addActionListener(e -> run(false));
        copy.addActionListener(e -> copyOutput());
        swap.addActionListener(e -> swapTexts());
        sample.addActionListener(e -> loadSample());

        JPanel buttons = new JPanel(new FlowLayout(FlowLayout.LEFT, 8, 4));
        buttons.add(encrypt);
        buttons.add(decrypt);
        buttons.add(copy);
        buttons.add(swap);
        buttons.add(sample);

        JPanel p = new JPanel(new BorderLayout());
        p.add(buttons, BorderLayout.NORTH);
        infoLabel.setBorder(BorderFactory.createEmptyBorder(2, 6, 2, 6));
        p.add(infoLabel, BorderLayout.SOUTH);
        return p;
    }

    private static JTextArea makeArea(boolean editable) {
        JTextArea a = new JTextArea();
        a.setEditable(editable);
        a.setLineWrap(true);
        a.setWrapStyleWord(true);
        a.setFont(new Font(Font.MONOSPACED, Font.PLAIN, 14));
        return a;
    }

    // ================= Actions =================

    private Cipher current() {
        return ciphers[cipherBox.getSelectedIndex()];
    }

    private void onCipherChanged() {
        hintLabel.setText("Key: " + current().keyHint());
        clearError();
    }

    private void run(boolean encrypt) {
        Cipher c = current();
        String key = keyField.getText().trim();
        String text = inputArea.getText();

        if (!c.isValidKey(key)) {
            showError("Invalid key for " + c.name() + ". Expected: " + c.keyHint());
            keyField.requestFocusInWindow();
            return;
        }
        if (text.isEmpty()) {
            showError("Type or paste some text in the input box first.");
            inputArea.requestFocusInWindow();
            return;
        }
        clearError();

        String result;
        try {
            result = encrypt ? c.encrypt(text, key) : c.decrypt(text, key);
        } catch (RuntimeException ex) {
            showError("Could not process the text: " + ex.getMessage());
            return;
        }
        outputArea.setText(result);
        outputArea.setCaretPosition(0);

        // Save to SQL Server off the UI thread so an offline DB never freezes the window
        final String name = c.name();
        final String op = encrypt ? "ENCRYPT" : "DECRYPT";
        final String prefix = (encrypt ? "Encrypted" : "Decrypted") + " with " + name + ".";
        final String note = noteFor(name);
        setInfo(prefix + " Saving to history..." + note);

        new SwingWorker<Boolean, Void>() {
            @Override
            protected Boolean doInBackground() {
                return historyDao.save(name, op, key, text, result);
            }

            @Override
            protected void done() {
                boolean saved;
                try { saved = get(); } catch (Exception e) { saved = false; }
                setInfo(prefix + (saved ? " Saved to history." : " DB offline: not saved to history.") + note);
            }
        }.execute();
    }

    private void copyOutput() {
        String out = outputArea.getText();
        if (out.isEmpty()) {
            setInfo("Nothing to copy yet.");
            return;
        }
        Toolkit.getDefaultToolkit().getSystemClipboard().setContents(new StringSelection(out), null);
        setInfo("Output copied to the clipboard.");
    }

    // Moves the output into the input box, so you can decrypt what you just encrypted
    private void swapTexts() {
        String in = inputArea.getText();
        inputArea.setText(outputArea.getText());
        outputArea.setText(in);
        setInfo("Input and output swapped.");
    }

    private void loadSample() {
        String[] s = SAMPLES.get(current().name());
        if (s == null) return;
        inputArea.setText(s[0]);
        keyField.setText(s[1]);
        outputArea.setText("");
        clearError();
        setInfo("Sample loaded for " + current().name() + ". Press Encrypt.");
    }

    // Used by the History tab in Step 25 ("Reload into Encrypt tab")
    public void load(String cipherName, String key, String input, String output) {
        for (int i = 0; i < ciphers.length; i++) {
            if (ciphers[i].name().equals(cipherName)) cipherBox.setSelectedIndex(i);
        }
        keyField.setText(key == null ? "" : key);
        inputArea.setText(input == null ? "" : input);
        outputArea.setText(output == null ? "" : output);
        clearError();
    }

    // ================= Helpers =================

    private void showError(String msg) { errorLabel.setText(msg); }
    private void clearError()          { errorLabel.setText(" "); }
    private void setInfo(String msg)   { infoLabel.setText(msg); }

    private static String noteFor(String cipherName) {
        switch (cipherName) {
            case "Playfair":
                return " Note: spaces and punctuation are removed, J becomes I, and X filler may be added.";
            case "Hill":
                return " Note: spaces and punctuation are removed and X padding may be added.";
            default:
                return "";
        }
    }

    private String randomKeyFor(Cipher c) {
        switch (c.name()) {
            case "Caesar":         return String.valueOf(1 + random.nextInt(25));
            case "Rail Fence":     return String.valueOf(2 + random.nextInt(5));
            case "Monoalphabetic": return MonoalphabeticCipher.randomKey();
            case "Vigenere":       return randomWord(4 + random.nextInt(4));
            case "Playfair":       return randomWord(6 + random.nextInt(4));
            case "Hill": {
                // keep drawing until the matrix is invertible mod 26
                String key;
                int len = random.nextBoolean() ? 4 : 9;
                do { key = randomWord(len); } while (!c.isValidKey(key));
                return key;
            }
            default: return "";
        }
    }

    private String randomWord(int len) {
        StringBuilder sb = new StringBuilder();
        for (int i = 0; i < len; i++) sb.append((char) ('A' + random.nextInt(26)));
        return sb.toString();
    }
}