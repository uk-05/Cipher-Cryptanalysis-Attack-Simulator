package ui;

import attack.Attack;
import attack.AutoDecryptor;
import attack.CaesarBruteForce;
import attack.HillKnownPlaintext;
import attack.RailFenceBruteForce;
import attack.VigenereAttack;
import cipher.HillCipher;
import db.AttackDao;
import model.AttackResult;

import javax.swing.*;
import javax.swing.table.DefaultTableCellRenderer;
import javax.swing.table.DefaultTableModel;
import java.awt.*;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;

public class AttackPanel extends JPanel {

    // positions in the combo box
    private static final int AUTO = 0, CAESAR = 1, RAIL = 2, VIGENERE = 3, HILL = 4;

    private static final int ANIMATION_MS = 150;
    private static final Color BEST_BG  = new Color(190, 235, 200);   // green: best match
    private static final Color TRY_BG   = new Color(255, 236, 170);   // amber: key being tried
    private static final Color ERROR_FG = new Color(210, 60, 60);

    // attacks[i] belongs to combo position i + 1; target names must match cipher_info
    private final Attack[] attacks = {
        new CaesarBruteForce(), new RailFenceBruteForce(), new VigenereAttack()
    };
    private final String[] targets = { "Caesar", "Rail Fence", "Vigenere" };
    private final AutoDecryptor auto = new AutoDecryptor();
    private final AttackDao attackDao = new AttackDao();

    private final JComboBox<String> attackBox;
    private final JCheckBox animateBox = new JCheckBox("Animate brute force", true);
    private final JButton runButton = new JButton("Run Attack");
    private final JButton clearButton = new JButton("Clear");
    private final JTextArea cipherArea = makeArea(true, 5);
    private final JTextField knownField = new JTextField(30);
    private final JLabel knownLabel = new JLabel("Known plaintext (Hill only):");
    private final JTextArea detailArea = makeArea(false, 4);
    private final JProgressBar progress = new JProgressBar();
    private final JLabel statusLabel = new JLabel(" ");
    private final Color defaultStatusColor = statusLabel.getForeground();

    private final DefaultTableModel model = new DefaultTableModel(
            new String[] { "Rank", "Key", "Plaintext (preview)", "Score (lower = better)" }, 0) {
        @Override public boolean isCellEditable(int row, int col) { return false; }
    };
    private final JTable table = new JTable(model);
    private final List<AttackResult> tableData = new ArrayList<>();   // mirrors the table rows

    private Timer timer;          // javax.swing.Timer for the animation
    private int bestRow = -1;     // row painted green
    private int currentRow = -1;  // row painted amber while animating
    private int runId = 0;        // stops an old save from overwriting a newer status

    // Everything a finished attack hands from the background thread to the UI thread
    private static class Outcome {
        String ciphertext, attackType, targetCipher, message;
        List<AttackResult> ranked = new ArrayList<>();   // best first (also what goes to the DB)
        List<AttackResult> shown = new ArrayList<>();    // order the table displays
        AttackResult best;
        boolean success, animated, showScore = true;
        long ms;
    }

    public AttackPanel() {
        setLayout(new BorderLayout(8, 8));
        setBorder(BorderFactory.createEmptyBorder(10, 10, 10, 10));

        attackBox = new JComboBox<>(new String[] {
            "Auto Decrypt (try every attack)",
            attacks[0].name(), attacks[1].name(), attacks[2].name(),
            "Hill Known-Plaintext"
        });

        add(buildTop(), BorderLayout.NORTH);
        add(buildCenter(), BorderLayout.CENTER);
        add(buildBottom(), BorderLayout.SOUTH);

        attackBox.addActionListener(e -> updateControls());
        runButton.addActionListener(e -> onRun());
        clearButton.addActionListener(e -> clearTable());
        table.getSelectionModel().addListSelectionListener(e -> {
            if (!e.getValueIsAdjusting()) showSelected();
        });
        updateControls();
    }

    // ================= Layout =================

    private JPanel buildTop() {
        JPanel p = new JPanel(new FlowLayout(FlowLayout.LEFT, 8, 4));
        p.add(new JLabel("Attack:"));
        p.add(attackBox);
        p.add(animateBox);
        p.add(runButton);
        p.add(clearButton);
        return p;
    }

    private JSplitPane buildCenter() {
        // ciphertext + known plaintext
        JScrollPane cipherScroll = new JScrollPane(cipherArea);
        cipherScroll.setBorder(BorderFactory.createTitledBorder("Ciphertext to attack"));

        knownField.setToolTipText("The plaintext that the start of the ciphertext decrypts to "
                + "(at least 3 blocks: 9 letters for a 3x3 key)");
        JPanel knownRow = new JPanel(new BorderLayout(6, 0));
        knownRow.add(knownLabel, BorderLayout.WEST);
        knownRow.add(knownField, BorderLayout.CENTER);

        JPanel input = new JPanel(new BorderLayout(4, 4));
        input.add(cipherScroll, BorderLayout.CENTER);
        input.add(knownRow, BorderLayout.SOUTH);

        // results table
        table.setRowHeight(24);
        table.setFillsViewportHeight(true);
        table.setSelectionMode(ListSelectionModel.SINGLE_SELECTION);
        table.setDefaultRenderer(Object.class, new RowRenderer());
        table.getColumnModel().getColumn(0).setPreferredWidth(50);
        table.getColumnModel().getColumn(0).setMaxWidth(70);
        table.getColumnModel().getColumn(1).setPreferredWidth(150);
        table.getColumnModel().getColumn(2).setPreferredWidth(500);
        table.getColumnModel().getColumn(3).setPreferredWidth(140);
        JScrollPane tableScroll = new JScrollPane(table);
        tableScroll.setBorder(BorderFactory.createTitledBorder("Candidates"));

        // full text of the selected row
        JScrollPane detailScroll = new JScrollPane(detailArea);
        detailScroll.setBorder(BorderFactory.createTitledBorder("Selected candidate (full text)"));

        JSplitPane lower = new JSplitPane(JSplitPane.VERTICAL_SPLIT, tableScroll, detailScroll);
        lower.setResizeWeight(0.75);
        JSplitPane main = new JSplitPane(JSplitPane.VERTICAL_SPLIT, input, lower);
        main.setResizeWeight(0.25);
        return main;
    }

    private JPanel buildBottom() {
        progress.setStringPainted(true);
        progress.setString(" ");
        statusLabel.setBorder(BorderFactory.createEmptyBorder(2, 6, 2, 6));
        JPanel p = new JPanel(new BorderLayout(4, 4));
        p.add(progress, BorderLayout.NORTH);
        p.add(statusLabel, BorderLayout.SOUTH);
        return p;
    }

    private static JTextArea makeArea(boolean editable, int rows) {
        JTextArea a = new JTextArea(rows, 40);
        a.setEditable(editable);
        a.setLineWrap(true);
        a.setWrapStyleWord(true);
        a.setFont(new Font(Font.MONOSPACED, Font.PLAIN, 14));
        return a;
    }

    // ================= Table rendering =================

    // Colours the best row green and the row being tried amber
    private class RowRenderer extends DefaultTableCellRenderer {
        @Override
        public Component getTableCellRendererComponent(JTable t, Object value, boolean selected,
                                                       boolean focus, int row, int col) {
            Component c = super.getTableCellRendererComponent(t, value, selected, focus, row, col);
            setHorizontalAlignment(col == 1 || col == 2 ? LEFT : RIGHT);
            setFont(t.getFont().deriveFont(row == bestRow ? Font.BOLD : Font.PLAIN));
            if (!selected) {
                if (row == bestRow) {
                    c.setBackground(BEST_BG);
                    c.setForeground(Color.BLACK);
                } else if (row == currentRow) {
                    c.setBackground(TRY_BG);
                    c.setForeground(Color.BLACK);
                } else {
                    c.setBackground(t.getBackground());     // renderers are reused, so reset
                    c.setForeground(t.getForeground());
                }
            }
            return c;
        }
    }

    // ================= Running an attack =================

    private void updateControls() {
        int mode = attackBox.getSelectedIndex();
        boolean hill = mode == HILL;
        knownField.setEnabled(hill);
        knownLabel.setEnabled(hill);
        animateBox.setEnabled(mode == CAESAR || mode == RAIL);
    }

    private void onRun() {
        final String text = cipherArea.getText();
        final String known = knownField.getText();
        final int mode = attackBox.getSelectedIndex();

        if (text.trim().isEmpty()) {
            setStatus("Paste some ciphertext first.", true);
            cipherArea.requestFocusInWindow();
            return;
        }
        if (mode == HILL && HillCipher.clean(known).isEmpty()) {
            setStatus("Hill needs known plaintext. Type it in the field under the ciphertext.", true);
            knownField.requestFocusInWindow();
            return;
        }

        final boolean animate = animateBox.isSelected();
        runId++;
        clearTable();
        setRunning(true);

        new SwingWorker<Outcome, Void>() {
            @Override
            protected Outcome doInBackground() {
                return compute(mode, text, known, animate);       // off the UI thread
            }

            @Override
            protected void done() {
                try {
                    display(get());                               // back on the UI thread
                } catch (Exception ex) {
                    Throwable t = ex.getCause() != null ? ex.getCause() : ex;
                    setRunning(false);
                    setStatus("Attack failed: " + t, true);
                }
            }
        }.execute();
    }

    // Runs on the background thread: no Swing calls in here
    private Outcome compute(int mode, String text, String known, boolean animate) {
        Outcome o = new Outcome();
        o.ciphertext = text;
        long start = System.nanoTime();

        if (mode == AUTO) {
            List<AutoDecryptor.Finding> f = auto.run(text);
            o.attackType = "Auto Decrypt";
            o.targetCipher = null;                                // null = auto-detect
            o.ranked = AutoDecryptor.bests(f);
            o.success = !f.isEmpty() && f.get(0).isLikely();
            o.message = AutoDecryptor.summary(f);

        } else if (mode == HILL) {
            o.attackType = "Hill Known-Plaintext";
            o.targetCipher = "Hill";
            o.showScore = false;
            String key = HillKnownPlaintext.attack(known, text);
            if (key != null) {
                String plain = new HillCipher().decrypt(text, key);
                o.ranked.add(new AttackResult(key, plain, 0));
                o.success = true;
                o.message = "Key recovered: " + key + ".";
            } else {
                o.message = "No key found. The known plaintext must be the start of the message, "
                          + "cover at least 3 blocks (9 letters) and give an invertible matrix.";
            }

        } else {
            Attack a = attacks[mode - 1];
            o.attackType = a.name();
            o.targetCipher = targets[mode - 1];
            o.ranked = a.run(text);
            if (o.ranked.isEmpty()) {
                o.message = "Not enough text for this attack (Vigenere needs roughly 100+ letters).";
            } else {
                double conf = AutoDecryptor.confidence(o.ranked.get(0).getPlaintext());
                o.success = conf >= AutoDecryptor.LIKELY_THRESHOLD;
                o.message = (o.success ? "Most likely: key " : "No confident match. Closest guess: key ")
                          + o.ranked.get(0).getKey() + ", English-likeness " + Math.round(conf) + "/100.";
            }
        }

        o.ms = (System.nanoTime() - start) / 1_000_000;
        o.best = o.ranked.isEmpty() ? null : o.ranked.get(0);
        o.shown = o.ranked;

        // Brute-force attacks: show the keys in order 1, 2, 3... for the animation
        if (animate && (mode == CAESAR || mode == RAIL) && o.ranked.size() > 1) {
            o.animated = true;
            o.shown = new ArrayList<>(o.ranked);
            o.shown.sort(Comparator.comparingInt(r -> Integer.parseInt(r.getKey())));
        }
        return o;
    }

    // ================= Showing the results =================

    private void display(Outcome o) {
        if (o.animated) {
            animate(o);
        } else {
            for (AttackResult r : o.shown) addRow(r, o);
            finish(o);
        }
    }

    // One row per tick; the last tick highlights the winner
    private void animate(final Outcome o) {
        final int n = o.shown.size();
        progress.setIndeterminate(false);
        progress.setMinimum(0);
        progress.setMaximum(n);
        progress.setValue(0);
        final int[] next = { 0 };

        timer = new Timer(ANIMATION_MS, e -> {
            if (next[0] < n) {
                AttackResult r = o.shown.get(next[0]);
                addRow(r, o);
                currentRow = next[0];
                table.scrollRectToVisible(table.getCellRect(next[0], 0, true));
                next[0]++;
                progress.setValue(next[0]);
                progress.setString("Trying key " + r.getKey() + "  (" + next[0] + " of " + n + ")");
                table.repaint();
            } else {
                timer.stop();
                finish(o);
            }
        });
        timer.setInitialDelay(0);
        timer.start();
    }

    private void addRow(AttackResult r, Outcome o) {
        int rank = o.ranked.indexOf(r) + 1;
        model.addRow(new Object[] {
            rank, r.getKey(), preview(r.getPlaintext()),
            o.showScore ? String.format("%.1f", r.getScore()) : "-"
        });
        tableData.add(r);
    }

    private void finish(Outcome o) {
        currentRow = -1;
        bestRow = o.best == null ? -1 : o.shown.indexOf(o.best);
        table.repaint();

        if (o.best != null) {
            detailArea.setText("Key: " + o.best.getKey() + "\n\n" + o.best.getPlaintext());
            detailArea.setCaretPosition(0);
        }
        progress.setIndeterminate(false);
        progress.setMinimum(0);
        progress.setMaximum(1);
        progress.setValue(1);
        progress.setString("Done");
        setControlsEnabled(true);

        setStatus(o.message + " (" + o.ms + " ms)  Saving session...", false);
        save(o);
    }

    // Saves the session and its candidates without ever blocking the window
    private void save(final Outcome o) {
        final int myRun = runId;
        new SwingWorker<Integer, Void>() {
            @Override
            protected Integer doInBackground() {
                return attackDao.save(o.targetCipher, o.attackType, o.ciphertext,
                                      o.best, o.success, o.ms, o.ranked, 25);
            }

            @Override
            protected void done() {
                if (myRun != runId) return;                       // a newer run is on screen
                int id;
                try { id = get(); } catch (Exception e) { id = -1; }
                setStatus(o.message + " (" + o.ms + " ms)  "
                        + (id > 0 ? "Saved as session #" + id + "." : "DB offline: not saved."), false);
            }
        }.execute();
    }

    private void showSelected() {
        int row = table.getSelectedRow();
        if (row < 0 || row >= tableData.size()) return;
        AttackResult r = tableData.get(row);
        detailArea.setText("Key: " + r.getKey() + "\n\n" + r.getPlaintext());
        detailArea.setCaretPosition(0);
    }

    // ================= Helpers =================

    private void clearTable() {
        if (timer != null && timer.isRunning()) timer.stop();
        model.setRowCount(0);
        tableData.clear();
        bestRow = -1;
        currentRow = -1;
        detailArea.setText("");
        progress.setIndeterminate(false);
        progress.setValue(0);
        progress.setString(" ");
    }

    private void setRunning(boolean running) {
        setControlsEnabled(!running);
        progress.setIndeterminate(running);
        progress.setString(running ? "Working..." : " ");
        if (running) setStatus("Running...", false);
    }

    private void setControlsEnabled(boolean on) {
        runButton.setEnabled(on);
        clearButton.setEnabled(on);
        attackBox.setEnabled(on);
    }

    private void setStatus(String msg, boolean error) {
        statusLabel.setText(msg);
        statusLabel.setForeground(error ? ERROR_FG : defaultStatusColor);
    }

    private static String preview(String s) {
        String t = s.replace('\n', ' ');
        return t.length() > 90 ? t.substring(0, 90) + "..." : t;
    }

    // Used by the "Run Demo" button in Step 27
    public void startDemo(String ciphertext) {
        cipherArea.setText(ciphertext);
        attackBox.setSelectedIndex(CAESAR);
        animateBox.setSelected(true);
        updateControls();
        onRun();
    }
}