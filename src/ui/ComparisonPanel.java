package ui;

import attack.CaesarBruteForce;
import attack.HillKnownPlaintext;
import attack.RailFenceBruteForce;
import attack.VigenereAttack;
import cipher.CaesarCipher;
import cipher.Cipher;
import cipher.HillCipher;
import cipher.MonoalphabeticCipher;
import cipher.PlayfairCipher;
import cipher.RailFenceCipher;
import cipher.VigenereCipher;
import db.CipherInfoDao;
import model.AttackResult;
import scoring.EnglishScorer;

import javax.swing.*;
import javax.swing.border.TitledBorder;
import javax.swing.table.DefaultTableCellRenderer;
import javax.swing.table.DefaultTableModel;
import java.awt.*;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.function.Supplier;

public class ComparisonPanel extends JPanel {

    private static final String SAMPLE_TEXT =
        "It was the best of times, it was the worst of times, it was the age of wisdom, "
      + "it was the age of foolishness, it was the epoch of belief, it was the epoch of incredulity, "
      + "it was the season of Light, it was the season of Darkness, it was the spring of hope, "
      + "it was the winter of despair, we had everything before us, we had nothing before us, "
      + "we were all going direct to Heaven, we were all going direct the other way";

    // Built-in copy of cipher_info, shown until (or instead of) the database rows.
    // Same order as CipherInfoDao: easiest to break first.
    private static final String[][] FALLBACK = {
        { "Caesar", "Substitution", "25", "Tiny key space", "Brute force", "1 / 5" },
        { "Rail Fence", "Transposition", "n - 1 (n = text length)",
          "Tiny key space, letters unchanged", "Brute force over rail counts", "1 / 5" },
        { "Monoalphabetic", "Substitution", "26! (about 4 x 10^26)",
          "Letter frequencies are preserved", "Frequency analysis / hill climbing", "3 / 5" },
        { "Vigenere", "Polyalphabetic", "26^n (n = key length)", "Repeating key",
          "Kasiski examination + IoC + per-column frequency analysis", "3 / 5" },
        { "Hill", "Block (matrix)", "depends on matrix size", "Fully linear",
          "Known-plaintext attack (solve for key matrix)", "4 / 5" },
        { "Playfair", "Digraph", "about 25!", "Digraph frequencies, no repeated-letter pairs",
          "Simulated annealing / known plaintext", "4 / 5" }
    };

    // Same order as FALLBACK. Names must match cipher_info.
    private final Cipher[] ciphers = {
        new CaesarCipher(), new RailFenceCipher(), new MonoalphabeticCipher(),
        new VigenereCipher(), new HillCipher(), new PlayfairCipher()
    };
    private final String[] keys = {
        "3", "3", "QWERTYUIOPASDFGHJKLZXCVBNM", "LEMON", "GYBNQKURP", "MONARCHY"
    };

    private static final Color ERROR_FG = new Color(210, 60, 60);

    // ----- Part 1: properties table -----
    private final TitledBorder propsBorder = BorderFactory.createTitledBorder("Cipher properties");
    private final DefaultTableModel propsModel = new DefaultTableModel(
            new String[] { "Cipher", "Type", "Key space", "Main weakness",
                           "How it is broken", "Difficulty" }, 0) {
        @Override public boolean isCellEditable(int row, int col) { return false; }
    };
    private final JTable propsTable = new JTable(propsModel);

    // ----- Part 2: comparison -----
    private final JTextArea inputArea = new JTextArea(4, 40);
    private final JButton runButton = new JButton("Run comparison");
    private final DefaultTableModel resultModel = new DefaultTableModel(
            new String[] { "Cipher", "Key", "Ciphertext (preview)", "IoC",
                           "Attack used", "Time (ms)", "Result" }, 0) {
        @Override public boolean isCellEditable(int row, int col) { return false; }
    };
    private final JTable resultTable = new JTable(resultModel);
    private final JTextArea detailArea = new JTextArea(5, 40);
    private final JLabel statusLabel = new JLabel(" ");
    private final Color defaultFg = statusLabel.getForeground();
    private List<Row> rows = new ArrayList<>();                 // same order as the result table

    // One line of the comparison
    private static class Row {
        String cipher, key, ciphertext, ioc, attack, time, result, note;
    }

    // A value plus how long it took
    private static class Timed<T> {
        T value;
        double ms;
    }

    public ComparisonPanel() {
        setLayout(new BorderLayout(8, 8));
        setBorder(BorderFactory.createEmptyBorder(10, 10, 10, 10));

        JSplitPane main = new JSplitPane(JSplitPane.VERTICAL_SPLIT, buildProperties(), buildComparison());
        main.setResizeWeight(0.35);
        add(main, BorderLayout.CENTER);

        inputArea.setText(SAMPLE_TEXT);
        inputArea.setCaretPosition(0);

        runButton.addActionListener(e -> onRun());
        resultTable.getSelectionModel().addListSelectionListener(e -> {
            if (!e.getValueIsAdjusting()) showSelected();
        });

        fillProperties(Arrays.asList(FALLBACK), false);         // visible straight away
        loadPropertiesFromDatabase();                           // then swap in the DB rows
    }

    // ================= Layout =================

    private JScrollPane buildProperties() {
        propsTable.setRowHeight(24);
        propsTable.setFillsViewportHeight(true);
        int[] widths = { 110, 110, 160, 240, 330, 80 };
        for (int i = 0; i < widths.length; i++) {
            propsTable.getColumnModel().getColumn(i).setPreferredWidth(widths[i]);
        }
        JScrollPane sp = new JScrollPane(propsTable);
        sp.setBorder(propsBorder);
        return sp;
    }

    private JPanel buildComparison() {
        // input and buttons
        inputArea.setLineWrap(true);
        inputArea.setWrapStyleWord(true);
        inputArea.setFont(new Font(Font.MONOSPACED, Font.PLAIN, 13));
        JScrollPane inputScroll = new JScrollPane(inputArea);
        inputScroll.setBorder(BorderFactory.createTitledBorder("Plain text to encrypt with every cipher"));

        JButton sample = new JButton("Load sample");
        JButton clear  = new JButton("Clear results");
        sample.addActionListener(e -> inputArea.setText(SAMPLE_TEXT));
        clear.addActionListener(e -> clearResults());

        JPanel buttons = new JPanel(new FlowLayout(FlowLayout.LEFT, 8, 4));
        buttons.add(runButton);
        buttons.add(sample);
        buttons.add(clear);

        JPanel top = new JPanel(new BorderLayout(4, 4));
        top.add(inputScroll, BorderLayout.CENTER);
        top.add(buttons, BorderLayout.SOUTH);

        // results
        resultTable.setRowHeight(24);
        resultTable.setFillsViewportHeight(true);
        resultTable.setSelectionMode(ListSelectionModel.SINGLE_SELECTION);
        resultTable.setDefaultRenderer(Object.class, new ResultRenderer());
        int[] widths = { 110, 190, 260, 60, 230, 80, 170 };
        for (int i = 0; i < widths.length; i++) {
            resultTable.getColumnModel().getColumn(i).setPreferredWidth(widths[i]);
        }
        JScrollPane tableScroll = new JScrollPane(resultTable);
        tableScroll.setBorder(BorderFactory.createTitledBorder("Results"));

        detailArea.setEditable(false);
        detailArea.setLineWrap(true);
        detailArea.setWrapStyleWord(true);
        detailArea.setFont(new Font(Font.MONOSPACED, Font.PLAIN, 13));
        JScrollPane detailScroll = new JScrollPane(detailArea);
        detailScroll.setBorder(BorderFactory.createTitledBorder("Selected cipher (full ciphertext)"));

        JSplitPane lower = new JSplitPane(JSplitPane.VERTICAL_SPLIT, tableScroll, detailScroll);
        lower.setResizeWeight(0.7);

        statusLabel.setBorder(BorderFactory.createEmptyBorder(2, 6, 2, 6));

        JPanel p = new JPanel(new BorderLayout(4, 4));
        p.add(top, BorderLayout.NORTH);
        p.add(lower, BorderLayout.CENTER);
        p.add(statusLabel, BorderLayout.SOUTH);
        return p;
    }

    // Colours the Result column: green cracked, red not cracked, grey no attack
    private class ResultRenderer extends DefaultTableCellRenderer {
        @Override
        public Component getTableCellRendererComponent(JTable t, Object value, boolean selected,
                                                       boolean focus, int row, int col) {
            Component c = super.getTableCellRendererComponent(t, value, selected, focus, row, col);
            setHorizontalAlignment(col == 3 || col == 5 ? RIGHT : LEFT);
            if (!selected) {
                c.setBackground(t.getBackground());             // renderers are reused, so reset
                c.setForeground(t.getForeground());
                if (col == 6) {
                    String v = String.valueOf(value);
                    c.setForeground(Color.BLACK);
                    if (v.startsWith("Cracked"))   c.setBackground(new Color(190, 235, 200));
                    else if (v.startsWith("Not"))  c.setBackground(new Color(255, 205, 205));
                    else                           c.setBackground(new Color(222, 222, 222));
                }
            }
            return c;
        }
    }

    // ================= Part 1: properties =================

    private void loadPropertiesFromDatabase() {
        new SwingWorker<List<String[]>, Void>() {
            @Override
            protected List<String[]> doInBackground() {
                return new CipherInfoDao().listAll();           // empty if the DB is offline
            }

            @Override
            protected void done() {
                try {
                    List<String[]> list = get();
                    if (!list.isEmpty()) fillProperties(list, true);
                } catch (Exception ignored) {
                    // keep the built-in copy
                }
            }
        }.execute();
    }

    private void fillProperties(List<String[]> list, boolean fromDb) {
        propsModel.setRowCount(0);
        for (String[] r : list) propsModel.addRow(r);
        propsBorder.setTitle(fromDb
            ? "Cipher properties (from SQL Server, table cipher_info)"
            : "Cipher properties (built-in copy: database not read)");
        repaint();
    }

    // ================= Part 2: comparison =================

    private void onRun() {
        final String text = inputArea.getText();
        if (Arrays.stream(EnglishScorer.counts(text)).sum() == 0) {
            setStatus("Type or paste some text with letters in it first.", true);
            inputArea.requestFocusInWindow();
            return;
        }
        runButton.setEnabled(false);
        setStatus("Encrypting and attacking with every cipher...", false);

        new SwingWorker<List<Row>, Void>() {
            @Override
            protected List<Row> doInBackground() {
                return compute(text);                           // off the UI thread
            }

            @Override
            protected void done() {
                runButton.setEnabled(true);
                try {
                    show(get());
                } catch (Exception ex) {
                    Throwable t = ex.getCause() != null ? ex.getCause() : ex;
                    setStatus("Comparison failed: " + t, true);
                }
            }
        }.execute();
    }

    // Background thread: no Swing calls in here
    private List<Row> compute(final String text) {
        List<Row> out = new ArrayList<>();
        for (int i = 0; i < ciphers.length; i++) {
            Cipher c = ciphers[i];
            String key = keys[i];
            final String enc = c.encrypt(text, key);

            Row r = new Row();
            r.cipher = c.name();
            r.key = key;
            r.ciphertext = enc;
            r.ioc = String.format("%.4f", EnglishScorer.indexOfCoincidence(enc));

            switch (c.name()) {
                case "Caesar": {
                    Timed<List<AttackResult>> t = timed(() -> new CaesarBruteForce().run(enc));
                    fromRanked(r, "Brute force (25 keys)", t, text);
                    break;
                }
                case "Rail Fence": {
                    Timed<List<AttackResult>> t = timed(() -> new RailFenceBruteForce().run(enc));
                    fromRanked(r, "Brute force (rail counts)", t, text);
                    break;
                }
                case "Vigenere": {
                    Timed<List<AttackResult>> t = timed(() -> new VigenereAttack().run(enc));
                    fromRanked(r, "IoC + frequency analysis", t, text);
                    break;
                }
                case "Hill": {
                    Timed<String> t = timed(() -> HillKnownPlaintext.attack(text, enc));
                    r.attack = "Known plaintext (needs the plain text)";
                    r.time = String.format("%.2f", t.ms);
                    boolean ok = key.equals(t.value);
                    r.result = ok ? "Cracked: key " + t.value : "Not cracked";
                    r.note = ok ? "Key recovered from the known plain text and its ciphertext."
                                : "Needs at least 9 known letters and blocks that give an invertible matrix.";
                    break;
                }
                default: {                                      // Monoalphabetic, Playfair
                    boolean mono = c.name().equals("Monoalphabetic");
                    r.attack = mono ? "Hill climbing (not built yet)" : "Annealing (stretch goal)";
                    r.time = "-";
                    r.result = "No attack in this tool";
                    r.note = "This tool has no attack for this cipher. That is a gap in the tool, "
                           + "not proof that the cipher is secure.";
                }
            }
            out.add(r);
        }
        return out;
    }

    // Fills the attack-related fields from a ranked list of candidates
    private static void fromRanked(Row r, String attackName, Timed<List<AttackResult>> t, String original) {
        r.attack = attackName;
        r.time = String.format("%.2f", t.ms);
        List<AttackResult> res = t.value;
        if (res.isEmpty()) {
            r.result = "Not cracked";
            r.note = "The attack had too little text to work with.";
        } else if (res.get(0).getPlaintext().equals(original)) {
            r.result = "Cracked: key " + res.get(0).getKey();
            r.note = "The best-ranked candidate is exactly the original text.";
        } else {
            r.result = "Not cracked";
            r.note = "Best guess was key " + res.get(0).getKey() + ", which is not the original text.";
        }
    }

    // One warm-up run (lets the JIT compile the code), then the fastest of three timed runs
    private static <T> Timed<T> timed(Supplier<T> job) {
        Timed<T> t = new Timed<>();
        t.value = job.get();
        long best = Long.MAX_VALUE;
        for (int i = 0; i < 3; i++) {
            long start = System.nanoTime();
            t.value = job.get();
            best = Math.min(best, System.nanoTime() - start);
        }
        t.ms = best / 1_000_000.0;
        return t;
    }

    // ================= Showing the results =================

    private void show(List<Row> list) {
        rows = list;
        resultModel.setRowCount(0);
        int cracked = 0, none = 0;
        for (Row r : list) {
            resultModel.addRow(new Object[] {
                r.cipher, r.key, preview(r.ciphertext), r.ioc, r.attack, r.time, r.result
            });
            if (r.result.startsWith("Cracked")) cracked++;
            else if (r.result.startsWith("No attack")) none++;
        }
        detailArea.setText("");
        setStatus("Cracked " + cracked + " of " + list.size() + " ciphers."
                + (none > 0 ? " " + none + " have no attack in this tool (a gap in the tool, "
                            + "not proof of security)." : ""), false);
    }

    private void showSelected() {
        int i = resultTable.getSelectedRow();
        if (i < 0 || i >= rows.size()) return;
        Row r = rows.get(i);
        detailArea.setText("Cipher: " + r.cipher + "     Key: " + r.key + "     IoC: " + r.ioc
                + "\nResult: " + r.result + "\n" + r.note
                + "\n\nCIPHERTEXT\n" + r.ciphertext);
        detailArea.setCaretPosition(0);
    }

    private void clearResults() {
        resultModel.setRowCount(0);
        rows = new ArrayList<>();
        detailArea.setText("");
        setStatus(" ", false);
    }

    // ================= Helpers =================

    private void setStatus(String msg, boolean error) {
        statusLabel.setText(msg);
        statusLabel.setForeground(error ? ERROR_FG : defaultFg);
    }

    private static String preview(String s) {
        String t = s.replace('\n', ' ');
        return t.length() > 60 ? t.substring(0, 60) + "..." : t;
    }
}