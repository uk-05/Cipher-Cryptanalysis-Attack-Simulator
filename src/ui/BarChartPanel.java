package ui;

import javax.swing.*;
import java.awt.*;
import java.awt.event.MouseEvent;

public class BarChartPanel extends JPanel {

    private static final Color CIPHER_COLOR  = new Color(240, 140, 30);   // orange
    private static final Color ENGLISH_COLOR = new Color(70, 130, 220);   // blue

    private static final int LEFT = 46, RIGHT = 12, TOP = 32, BOTTOM = 26;

    private double[] cipher  = new double[26];
    private double[] english = new double[26];
    private boolean hasData = false;

    public BarChartPanel() {
        setPreferredSize(new Dimension(700, 280));
        setMinimumSize(new Dimension(300, 180));
        setToolTipText("");                       // switches tooltips on for getToolTipText(MouseEvent)
    }

    // Both arrays hold percentages (0-100), index 0 = A ... 25 = Z
    public void setData(double[] cipherPct, double[] englishPct, boolean hasData) {
        this.cipher = cipherPct.clone();
        this.english = englishPct.clone();
        this.hasData = hasData;
        repaint();
    }

    // Round the axis up to the next multiple of 5 above the tallest bar
    private double axisMax() {
        double max = 0;
        for (int i = 0; i < 26; i++) max = Math.max(max, Math.max(cipher[i], english[i]));
        return Math.max(5, Math.ceil(max / 5.0) * 5);
    }

    @Override
    protected void paintComponent(Graphics g) {
        super.paintComponent(g);
        Graphics2D g2 = (Graphics2D) g.create();
        g2.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
        g2.setRenderingHint(RenderingHints.KEY_TEXT_ANTIALIASING, RenderingHints.VALUE_TEXT_ANTIALIAS_ON);

        int w = getWidth(), h = getHeight();
        int plotW = w - LEFT - RIGHT;
        int plotH = h - TOP - BOTTOM;
        if (plotW < 100 || plotH < 60) { g2.dispose(); return; }    // too small to draw

        Color fg = getForeground();
        Color grid = new Color(fg.getRed(), fg.getGreen(), fg.getBlue(), 45);
        double axisMax = axisMax();
        int baseY = TOP + plotH;

        g2.setFont(getFont().deriveFont(11f));
        FontMetrics fm = g2.getFontMetrics();

        // horizontal grid lines and % labels
        for (int v = 0; v <= axisMax; v += 5) {
            int y = baseY - (int) Math.round(v / axisMax * plotH);
            g2.setColor(grid);
            g2.drawLine(LEFT, y, LEFT + plotW, y);
            g2.setColor(fg);
            String label = v + "%";
            g2.drawString(label, LEFT - 6 - fm.stringWidth(label), y + fm.getAscent() / 2 - 1);
        }

        double slot = plotW / 26.0;

        for (int i = 0; i < 26; i++) {
            double x0 = LEFT + i * slot;

            // ciphertext bar (wider, left) and English bar (thinner, right)
            int ch = (int) Math.round(cipher[i]  / axisMax * plotH);
            int eh = (int) Math.round(english[i] / axisMax * plotH);
            int cw = Math.max(2, (int) (slot * 0.44));
            int ew = Math.max(2, (int) (slot * 0.28));
            int cx = (int) (x0 + slot * 0.10);
            int ex = cx + cw + 1;

            if (hasData) {
                g2.setColor(CIPHER_COLOR);
                g2.fillRect(cx, baseY - ch, cw, ch);
            }
            g2.setColor(ENGLISH_COLOR);
            g2.fillRect(ex, baseY - eh, ew, eh);

            // letter label under the slot
            String letter = String.valueOf((char) ('A' + i));
            g2.setColor(fg);
            g2.drawString(letter, (int) (x0 + slot / 2 - fm.stringWidth(letter) / 2.0), baseY + 16);
        }

        // axis line
        g2.setColor(fg);
        g2.drawLine(LEFT, baseY, LEFT + plotW, baseY);

        // legend
        int lx = LEFT + 4;
        g2.setColor(CIPHER_COLOR);
        g2.fillRect(lx, 10, 12, 12);
        g2.setColor(fg);
        g2.drawString("Ciphertext", lx + 18, 21);
        int lx2 = lx + 18 + fm.stringWidth("Ciphertext") + 24;
        g2.setColor(ENGLISH_COLOR);
        g2.fillRect(lx2, 10, 12, 12);
        g2.setColor(fg);
        g2.drawString("English (typical)", lx2 + 18, 21);

        if (!hasData) {
            String msg = "Paste text and press Analyze";
            g2.setFont(getFont().deriveFont(Font.ITALIC, 14f));
            FontMetrics m2 = g2.getFontMetrics();
            g2.drawString(msg, LEFT + (plotW - m2.stringWidth(msg)) / 2, TOP + plotH / 2);
        }
        g2.dispose();
    }

    // Hover over a letter's slot to read exact values
    @Override
    public String getToolTipText(MouseEvent e) {
        int plotW = getWidth() - LEFT - RIGHT;
        if (plotW < 100) return null;
        double slot = plotW / 26.0;
        int i = (int) ((e.getX() - LEFT) / slot);
        if (e.getX() < LEFT || i < 0 || i > 25) return null;
        String letter = String.valueOf((char) ('A' + i));
        return hasData
            ? String.format("%s: ciphertext %.1f%%, English %.1f%%", letter, cipher[i], english[i])
            : String.format("%s: English %.1f%%", letter, english[i]);
    }
}