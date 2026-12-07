package com.lunen.ui.theme;

import javax.swing.JComponent;
import javax.swing.JPanel;
import java.awt.GridBagConstraints;
import java.awt.GridBagLayout;
import java.awt.Insets;
import java.awt.event.ComponentAdapter;
import java.awt.event.ComponentEvent;

/**
 * Geniş pencerede iki sütunu oransal yan yana, dar pencerede alt alta dizen responsive panel.
 * Bileşenleri dikeyde gereksiz yere uzatmaz; doğal yüksekliklerini korur.
 */
public class ResponsiveSplitPanel extends JPanel {

    private final JComponent leftComponent;
    private final JComponent rightComponent;
    private final double leftWeight;
    private final double rightWeight;
    private final int breakpointWidth;
    private final int gap;
    private boolean stacked = false;

    public ResponsiveSplitPanel(JComponent leftComponent, JComponent rightComponent,
                                double leftWeight, double rightWeight,
                                int breakpointWidth, int gap) {
        super(new GridBagLayout());
        this.leftComponent = leftComponent;
        this.rightComponent = rightComponent;
        this.leftWeight = leftWeight;
        this.rightWeight = rightWeight;
        this.breakpointWidth = breakpointWidth;
        this.gap = gap;

        setOpaque(false);
        rebuildLayout(false);

        addComponentListener(new ComponentAdapter() {
            @Override
            public void componentResized(ComponentEvent e) {
                int w = getWidth();
                if (w > 0) {
                    boolean shouldStack = w < breakpointWidth;
                    if (shouldStack != stacked) {
                        rebuildLayout(shouldStack);
                    }
                }
            }
        });
    }

    private void rebuildLayout(boolean stackVertically) {
        this.stacked = stackVertically;
        removeAll();

        GridBagConstraints gbc = new GridBagConstraints();
        gbc.fill = GridBagConstraints.HORIZONTAL;
        gbc.anchor = GridBagConstraints.NORTH;
        gbc.weighty = 0.0;

        if (!stackVertically) {
            gbc.gridx = 0;
            gbc.gridy = 0;
            gbc.weightx = leftWeight;
            gbc.insets = new Insets(0, 0, 0, gap / 2);
            add(leftComponent, gbc);

            gbc.gridx = 1;
            gbc.gridy = 0;
            gbc.weightx = rightWeight;
            gbc.insets = new Insets(0, gap / 2, 0, 0);
            add(rightComponent, gbc);
        } else {
            gbc.gridx = 0;
            gbc.gridy = 0;
            gbc.weightx = 1.0;
            gbc.insets = new Insets(0, 0, gap, 0);
            add(leftComponent, gbc);

            gbc.gridx = 0;
            gbc.gridy = 1;
            gbc.weightx = 1.0;
            gbc.insets = new Insets(0, 0, 0, 0);
            add(rightComponent, gbc);
        }

        revalidate();
        repaint();
    }
}