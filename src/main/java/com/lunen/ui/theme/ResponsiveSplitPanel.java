package com.lunen.ui.theme;

import javax.swing.JComponent;
import javax.swing.JPanel;
import java.awt.Dimension;

/**
 * Geniş pencerede iki sütunu oransal yan yana, dar pencerede alt alta dizen responsive panel.
 * GridBagLayout çökmesi olmadan her iki sütunun doğal yüksekliğini korur.
 */
public class ResponsiveSplitPanel extends JPanel {

    private final JComponent leftComponent;
    private final JComponent rightComponent;
    private final double leftWeight;
    private final int breakpointWidth;
    private final int gap;

    public ResponsiveSplitPanel(JComponent leftComponent, JComponent rightComponent,
                                double leftWeight, double rightWeight,
                                int breakpointWidth, int gap) {
        super(null);
        this.leftComponent = leftComponent;
        this.rightComponent = rightComponent;
        double totalWeight = leftWeight + rightWeight;
        this.leftWeight = totalWeight > 0 ? (leftWeight / totalWeight) : 0.5;
        this.breakpointWidth = breakpointWidth;
        this.gap = gap;

        setOpaque(false);
        add(leftComponent);
        add(rightComponent);
    }

    @Override
    public Dimension getPreferredSize() {
        int w = getWidth();
        if (w <= 0 && getParent() != null) {
            w = getParent().getWidth();
        }
        if (w <= 0) {
            w = breakpointWidth + 100;
        }

        boolean stacked = w < breakpointWidth;
        if (stacked) {
            leftComponent.setSize(w, Math.max(leftComponent.getHeight(), 1));
            rightComponent.setSize(w, Math.max(rightComponent.getHeight(), 1));
            int lh = Math.max(leftComponent.getPreferredSize().height, leftComponent.getMinimumSize().height);
            int rh = Math.max(rightComponent.getPreferredSize().height, rightComponent.getMinimumSize().height);
            return new Dimension(w, lh + gap + rh);
        } else {
            int leftW = (int) Math.round((w - gap) * leftWeight);
            int rightW = Math.max(100, w - gap - leftW);
            leftComponent.setSize(leftW, Math.max(leftComponent.getHeight(), 1));
            rightComponent.setSize(rightW, Math.max(rightComponent.getHeight(), 1));
            int lh = Math.max(leftComponent.getPreferredSize().height, leftComponent.getMinimumSize().height);
            int rh = Math.max(rightComponent.getPreferredSize().height, rightComponent.getMinimumSize().height);
            return new Dimension(w, Math.max(lh, rh));
        }
    }

    @Override
    public Dimension getMinimumSize() {
        return getPreferredSize();
    }

    @Override
    public void doLayout() {
        int w = getWidth();
        if (w <= 0) return;

        boolean stacked = w < breakpointWidth;
        if (stacked) {
            leftComponent.setSize(w, Math.max(leftComponent.getHeight(), 1));
            int lh = Math.max(leftComponent.getPreferredSize().height, leftComponent.getMinimumSize().height);
            leftComponent.setBounds(0, 0, w, lh);
            leftComponent.doLayout();

            rightComponent.setSize(w, Math.max(rightComponent.getHeight(), 1));
            int rh = Math.max(rightComponent.getPreferredSize().height, rightComponent.getMinimumSize().height);
            rightComponent.setBounds(0, lh + gap, w, rh);
            rightComponent.doLayout();
        } else {
            int leftW = (int) Math.round((w - gap) * leftWeight);
            int rightW = Math.max(100, w - gap - leftW);

            leftComponent.setSize(leftW, Math.max(leftComponent.getHeight(), 1));
            int lh = Math.max(leftComponent.getPreferredSize().height, leftComponent.getMinimumSize().height);
            leftComponent.setBounds(0, 0, leftW, lh);
            leftComponent.doLayout();

            rightComponent.setSize(rightW, Math.max(rightComponent.getHeight(), 1));
            int rh = Math.max(rightComponent.getPreferredSize().height, rightComponent.getMinimumSize().height);
            rightComponent.setBounds(leftW + gap, 0, rightW, rh);
            rightComponent.doLayout();
        }
    }
}