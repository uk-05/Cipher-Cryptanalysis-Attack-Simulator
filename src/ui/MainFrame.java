package ui;

import db.DBConnection;

import javax.swing.*;
import java.awt.*;
import java.sql.Connection;

public class MainFrame extends JFrame {

    private final JLabel status = new JLabel(" DB: checking...");

    public MainFrame() {
        super("Cipher Cryptanalysis & Attack Simulator");
        setDefaultCloseOperation(EXIT_ON_CLOSE);
        setSize(1000, 650);
        setMinimumSize(new Dimension(800, 500));
        setLocationRelativeTo(null);

        final JTabbedPane tabs = new JTabbedPane();

        final CipherPanel cipherPanel = new CipherPanel();
        final HistoryPanel historyPanel = new HistoryPanel(entry -> {
            cipherPanel.load(entry.getCipherName(), entry.getKeyUsed(),
                             entry.getInputText(), entry.getOutputText());
            tabs.setSelectedIndex(0);                 // jump to the Encrypt / Decrypt tab
        });

        tabs.addTab("Encrypt / Decrypt",  cipherPanel);
        tabs.addTab("Attack Simulator",   new AttackPanel());
        tabs.addTab("Frequency Analysis", new FrequencyPanel());
        tabs.addTab("Comparison",         new ComparisonPanel());
        tabs.addTab("History",            historyPanel);

        // reload the history table every time the History tab is opened
        tabs.addChangeListener(e -> {
            if (tabs.getSelectedComponent() == historyPanel) historyPanel.refresh();
        });

        status.setBorder(BorderFactory.createEmptyBorder(4, 8, 4, 8));

        add(tabs, BorderLayout.CENTER);
        add(status, BorderLayout.SOUTH);

        checkDatabase();
    }

    // Runs off the UI thread so a stopped SQL Server never freezes the window
    private void checkDatabase() {
        new SwingWorker<Boolean, Void>() {
            @Override
            protected Boolean doInBackground() {
                try (Connection c = DBConnection.get()) {
                    return true;
                } catch (Exception e) {
                    return false;
                }
            }

            @Override
            protected void done() {
                boolean ok;
                try { ok = get(); } catch (Exception e) { ok = false; }
                status.setText(ok ? " DB: connected" : " DB: offline (ciphers still work)");
                status.setForeground(ok ? new Color(0, 140, 60) : new Color(200, 60, 60));
            }
        }.execute();
    }

    public static void main(String[] args) {

    	try {
            Class.forName("com.formdev.flatlaf.FlatDarkLaf")
                 .getMethod("setup").invoke(null);
        } catch (Exception e) {
            System.out.println("FlatLaf not found, using the default look.");
        }
        SwingUtilities.invokeLater(() -> new MainFrame().setVisible(true));
    }
}