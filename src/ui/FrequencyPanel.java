package ui;

import cipher.CaesarCipher;
import cipher.VigenereCipher;
import scoring.EnglishScorer;

import javax.swing.*;
import java.awt.*;
import java.util.Arrays;

public class FrequencyPanel extends JPanel {

    private static final String ENGLISH_TEXT =
        "It was the best of times, it was the worst of times, it was the age of wisdom, "
      + "it was the age of foolishness, it was the epoch of belief, it was the epoch of incredulity, "
      + "it was the season of Light, it was the season of Darkness, it was the spring of hope, "
      + "it was the winter of despair, we had everything before us, we had nothing before us, "
      + "we were all going direct to Heaven, we were all going direct the other way";

    private static final String[] SAMPLE_NAMES = {
        "Plain English", "Caesar (key 3)", "Vigenere (key LEMON)"
    };

    private static final Color ERROR_FG = new Color(210, 60, 60);

    private final JTextArea inputArea = new JTextArea(5, 40);
    private final JComboBox<String> sampleBox = new JComboBox<>(SAMPLE_NAMES);
    private final BarChartPanel chart = new BarChartPanel();

    private final JLabel lettersLabel = new JLabel(" ");
    private final JLabel iocLabel     = new JLabel(" ");
    private final JLabel verdictLabel = new JLabel(" ");
    private final JLabel shiftLabel   = new JLabel(" ");
    private final JLabel previewLabel = new JLabel(" ");
    private final JLabel messageLabel = new JLabel(" ");
    private final Color defaultFg = messageLabel.getForeground();

    public FrequencyPanel() {
        setLayout(new BorderLayout(8, 8));
        setBorder(BorderFactory.createEmptyBorder(10, 10, 10, 10));

        add(buildTop(), BorderLayout.NORTH);
        add(chart, BorderLayout.CENTER);
        add(buildResults(), BorderLayout.SOUTH);

        // show the empty English reference chart straight away
        chart.setData(new double[26], EnglishScorer.ENG, false);
    }

    // ================= Layout =================

    private JPanel buildTop() {
        inputArea.setLineWrap(true);
        inputArea.setWrapStyleWord(true);
        inputArea.setFont(new Font(Font.MONOSPACED, Font.PLAIN, 14));
        JScrollPane scroll = new JScrollPane(inputArea);
        scroll.setBorder(BorderFactory.createTitledBorder("Text to analyse"));

        JButton analyze = new JButton("Analyze");
        JButton load    = new JButton("Load sample");
        JButton clear   = new JButton("Clear");
        analyze.addActionListener(e -> analyze(inputArea.getText()));
        load.addActionListener(e -> loadSample());
        clear.addActionListener(e -> clear());

        JPanel buttons = new JPanel(new FlowLayout(FlowLayout.LEFT, 8, 4));
        buttons.add(analyze);
        buttons.add(new JLabel("   Sample:"));
        buttons.add(sampleBox);
        buttons.add(load);
        buttons.add(clear);

        JPanel p = new JPanel(new BorderLayout(4, 4));
        p.add(scroll, BorderLayout.CENTER);
        p.add(buttons, BorderLayout.SOUTH);
        return p;
    }

    private JPanel buildResults() {
        JPanel grid = new JPanel(new GridLayout(0, 1, 0, 2));
        grid.add(lettersLabel);
        grid.add(iocLabel);
        grid.add(verdictLabel);
        grid.add(shiftLabel);
        grid.add(previewLabel);
        grid.add(messageLabel);
        grid.setBorder(BorderFactory.createTitledBorder("Analysis"));
        return grid;
    }

    // ================= Actions =================

    private void loadSample() {
        String text;
        switch (sampleBox.getSelectedIndex()) {
            case 1:  text = CaesarCipher.shift(ENGLISH_TEXT, 3); break;
            case 2:  text = VigenereCipher.process(ENGLISH_TEXT, "LEMON", 1); break;
            default: text = ENGLISH_TEXT;
        }
        inputArea.setText(text);
        inputArea.setCaretPosition(0);
        analyze(text);
    }

    private void clear() {
        inputArea.setText("");
        chart.setData(new double[26], EnglishScorer.ENG, false);
        for (JLabel l : new JLabel[] { lettersLabel, iocLabel, verdictLabel, shiftLabel, previewLabel }) {
            l.setText(" ");
        }
        setMessage(" ", false);
    }

    // Public so other tabs (or the demo in Step 27) can push text in
    public void analyze(String text) {
        inputArea.setText(text);
        int[] counts = EnglishScorer.counts(text);
        int n = Arrays.stream(counts).sum();

        if (n == 0) {
            chart.setData(new double[26], EnglishScorer.ENG, false);
            lettersLabel.setText(" ");
            iocLabel.setText(" ");
            verdictLabel.setText(" ");
            shiftLabel.setText(" ");
            previewLabel.setText(" ");
            setMessage("No letters found. Paste some ciphertext first.", true);
            return;
        }
        setMessage(" ", false);

        chart.setData(EnglishScorer.percentages(text), EnglishScorer.ENG, true);

        double ioc = EnglishScorer.indexOfCoincidence(text);
        lettersLabel.setText("Letters analysed: " + n);
        iocLabel.setText(String.format(
            "Index of Coincidence: %.4f      (English / monoalphabetic ~ 0.066,   random / polyalphabetic ~ 0.038)", ioc));
        verdictLabel.setText("Verdict: " + verdict(ioc, n));

        // Suggested Caesar shift: the shift that moves the most common letter onto E
        if (ioc >= 0.055) {
            char common = EnglishScorer.mostCommonLetter(text);
            int shift = (common - 'E' + 26) % 26;
            if (shift == 0) {
                shiftLabel.setText("Most common letter is E: the text already looks like plain English (shift 0).");
                previewLabel.setText(" ");
            } else {
                shiftLabel.setText("Suggested Caesar shift: " + shift + "   (most common letter is "
                        + common + ", which would be E)");
                String preview = CaesarCipher.shift(text, 26 - shift).replaceAll("\\s+", " ").trim();
                if (preview.length() > 70) preview = preview.substring(0, 70) + "...";
                previewLabel.setText("Preview with that shift: " + preview);
            }
        } else {
            shiftLabel.setText("Suggested Caesar shift: not applicable (the histogram is flat, "
                    + "so no single shift will line it up with English).");
            previewLabel.setText(" ");
        }
    }

    // ================= Helpers =================

    private static String verdict(double ioc, int letters) {
        String base;
        if (ioc >= 0.060) {
            base = "close to English. Likely plain text, a monoalphabetic cipher (Caesar, substitution) "
                 + "or a transposition (Rail Fence).";
        } else if (ioc <= 0.046) {
            base = "close to random. Likely a polyalphabetic cipher (Vigenere) or a block cipher "
                 + "(Playfair, Hill).";
        } else {
            base = "in between. Could be Vigenere with a short key, or too little text to tell.";
        }
        if (letters < 30) base += "  (Under 30 letters, so this is unreliable.)";
        return base;
    }

    private void setMessage(String msg, boolean error) {
        messageLabel.setText(msg);
        messageLabel.setForeground(error ? ERROR_FG : defaultFg);
    }
}