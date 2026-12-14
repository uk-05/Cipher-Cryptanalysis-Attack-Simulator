package ui;

import db.HistoryDao;
import model.HistoryEntry;

import javax.swing.*;
import javax.swing.table.DefaultTableModel;
import java.awt.*;
import java.awt.event.MouseAdapter;
import java.awt.event.MouseEvent;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.List;
import java.util.function.Consumer;

public class HistoryPanel extends JPanel {

    private static final String ALL = "All";
    private static final String[] CIPHERS = {
        ALL, "Caesar", "Monoalphabetic", "Playfair", "Vigenere", "Hill", "Rail Fence"
    };
    private static final DateTimeFormatter TIME = DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm:ss");
    private static final Color ERROR_FG = new Color(210, 60, 60);

    private final HistoryDao dao = new HistoryDao();
    private final Consumer<HistoryEntry> onReload;           // set by MainFrame

    private final JComboBox<String> filterBox = new JComboBox<>(CIPHERS);
    private final JButton refreshButton = new JButton("Refresh");
    private final JButton deleteButton  = new JButton("Delete selected");
    private final JButton reloadButton  = new JButton("Reload into Encrypt tab");

    private final DefaultTableModel model = new DefaultTableModel(
            new String[] { "ID", "Time", "Cipher", "Operation", "Key", "Input", "Output" }, 0) {
        @Override public boolean isCellEditable(int row, int col) { return false; }
        @Override public Class<?> getColumnClass(int col) {
            return col == 0 ? Integer.class : String.class;     // so the ID column sorts as numbers
        }
    };
    private final JTable table = new JTable(model);
    private final JTextArea detailArea = new JTextArea(5, 40);
    private final JLabel statusLabel = new JLabel(" ");
    private final Color defaultFg = statusLabel.getForeground();

    private List<HistoryEntry> entries = new ArrayList<>();   // same order as the model rows
    private int loadId = 0;                                   // ignores stale loads

    public HistoryPanel(Consumer<HistoryEntry> onReload) {
        this.onReload = onReload;
        setLayout(new BorderLayout(8, 8));
        setBorder(BorderFactory.createEmptyBorder(10, 10, 10, 10));

        add(buildTop(), BorderLayout.NORTH);
        add(buildCenter(), BorderLayout.CENTER);
        add(buildBottom(), BorderLayout.SOUTH);

        filterBox.addActionListener(e -> refresh());
        refreshButton.addActionListener(e -> refresh());
        deleteButton.addActionListener(e -> deleteSelected());
        reloadButton.addActionListener(e -> reloadSelected());
        table.getSelectionModel().addListSelectionListener(e -> {
            if (!e.getValueIsAdjusting()) onSelectionChanged();
        });
        table.addMouseListener(new MouseAdapter() {
            @Override public void mouseClicked(MouseEvent e) {
                if (e.getClickCount() == 2) reloadSelected();
            }
        });

        onSelectionChanged();
        refresh();
    }

    // ================= Layout =================

    private JPanel buildTop() {
        JPanel p = new JPanel(new FlowLayout(FlowLayout.LEFT, 8, 4));
        p.add(new JLabel("Cipher:"));
        p.add(filterBox);
        p.add(refreshButton);
        p.add(deleteButton);
        p.add(reloadButton);
        return p;
    }

    private JSplitPane buildCenter() {
        table.setRowHeight(24);
        table.setFillsViewportHeight(true);
        table.setAutoCreateRowSorter(true);                   // click a header to sort
        table.setSelectionMode(ListSelectionModel.MULTIPLE_INTERVAL_SELECTION);
        int[] widths = { 50, 150, 110, 80, 140, 260, 260 };
        for (int i = 0; i < widths.length; i++) {
            table.getColumnModel().getColumn(i).setPreferredWidth(widths[i]);
        }
        table.getColumnModel().getColumn(0).setMaxWidth(70);
        JScrollPane tableScroll = new JScrollPane(table);
        tableScroll.setBorder(BorderFactory.createTitledBorder("Saved operations"));

        detailArea.setEditable(false);
        detailArea.setLineWrap(true);
        detailArea.setWrapStyleWord(true);
        detailArea.setFont(new Font(Font.MONOSPACED, Font.PLAIN, 13));
        JScrollPane detailScroll = new JScrollPane(detailArea);
        detailScroll.setBorder(BorderFactory.createTitledBorder("Selected entry (full text)"));

        JSplitPane split = new JSplitPane(JSplitPane.VERTICAL_SPLIT, tableScroll, detailScroll);
        split.setResizeWeight(0.75);
        return split;
    }

    private JPanel buildBottom() {
        statusLabel.setBorder(BorderFactory.createEmptyBorder(2, 6, 2, 6));
        JPanel p = new JPanel(new BorderLayout());
        p.add(statusLabel, BorderLayout.CENTER);
        return p;
    }

    // ================= Loading =================

    // Public: MainFrame calls this whenever the History tab is opened
    public void refresh() {
        final String choice = (String) filterBox.getSelectedItem();
        final int myLoad = ++loadId;
        setStatus("Loading...", false);

        new SwingWorker<List<HistoryEntry>, Void>() {
            @Override
            protected List<HistoryEntry> doInBackground() {
                return dao.listByCipher(choice);              // "All" returns everything
            }

            @Override
            protected void done() {
                if (myLoad != loadId) return;                 // a newer load is already running
                try {
                    fill(get());
                } catch (Exception ex) {
                    setStatus("Could not load history: " + ex.getMessage(), true);
                }
            }
        }.execute();
    }

    private void fill(List<HistoryEntry> list) {
        entries = list;
        model.setRowCount(0);
        for (HistoryEntry h : list) {
            model.addRow(new Object[] {
                h.getId(),
                h.getCreatedAt() == null ? "" : h.getCreatedAt().format(TIME),
                h.getCipherName(),
                h.getOperation(),
                h.getKeyUsed() == null ? "" : h.getKeyUsed(),
                preview(h.getInputText()),
                preview(h.getOutputText())
            });
        }
        detailArea.setText("");
        onSelectionChanged();

        if (list.isEmpty()) {
            setStatus("No history yet. If you expected rows, check the status bar: "
                    + "the database may be offline.", false);
        } else {
            setStatus(list.size() + " row(s).", false);
        }
    }

    // ================= Actions =================

    // Rows selected in the view, converted to positions in `entries`
    private List<HistoryEntry> selectedEntries() {
        List<HistoryEntry> out = new ArrayList<>();
        for (int viewRow : table.getSelectedRows()) {
            int modelRow = table.convertRowIndexToModel(viewRow);   // needed because of sorting
            if (modelRow >= 0 && modelRow < entries.size()) out.add(entries.get(modelRow));
        }
        return out;
    }

    private void onSelectionChanged() {
        List<HistoryEntry> sel = selectedEntries();
        deleteButton.setEnabled(!sel.isEmpty());
        reloadButton.setEnabled(sel.size() == 1);

        if (sel.size() == 1) {
            HistoryEntry h = sel.get(0);
            detailArea.setText("Cipher: " + h.getCipherName() + "     Operation: " + h.getOperation()
                    + "     Key: " + (h.getKeyUsed() == null ? "" : h.getKeyUsed())
                    + "\n\nINPUT\n" + h.getInputText() + "\n\nOUTPUT\n" + h.getOutputText());
            detailArea.setCaretPosition(0);
        } else if (sel.size() > 1) {
            detailArea.setText(sel.size() + " rows selected.");
        }
    }

    private void reloadSelected() {
        List<HistoryEntry> sel = selectedEntries();
        if (sel.size() != 1) return;
        onReload.accept(sel.get(0));                          // MainFrame fills the Encrypt tab
    }

    private void deleteSelected() {
        final List<HistoryEntry> sel = selectedEntries();
        if (sel.isEmpty()) return;

        int answer = JOptionPane.showConfirmDialog(this,
                "Delete " + sel.size() + " selected row(s)? This cannot be undone.",
                "Delete history", JOptionPane.YES_NO_OPTION, JOptionPane.WARNING_MESSAGE);
        if (answer != JOptionPane.YES_OPTION) return;

        setStatus("Deleting...", false);
        new SwingWorker<Integer, Void>() {
            @Override
            protected Integer doInBackground() {
                int deleted = 0;
                for (HistoryEntry h : sel) if (dao.delete(h.getId())) deleted++;
                return deleted;
            }

            @Override
            protected void done() {
                int deleted;
                try { deleted = get(); } catch (Exception e) { deleted = 0; }
                refresh();                                    // reload from the database
                if (deleted < sel.size()) {
                    setStatus("Deleted " + deleted + " of " + sel.size()
                            + " row(s). The rest failed (database offline?).", true);
                }
            }
        }.execute();
    }

    // ================= Helpers =================

    private void setStatus(String msg, boolean error) {
        statusLabel.setText(msg);
        statusLabel.setForeground(error ? ERROR_FG : defaultFg);
    }

    private static String preview(String s) {
        if (s == null) return "";
        String t = s.replace('\n', ' ');
        return t.length() > 60 ? t.substring(0, 60) + "..." : t;
    }
}