package com.lunen.ui.theme;

import javax.swing.BorderFactory;
import javax.swing.Box;
import javax.swing.BoxLayout;
import javax.swing.Icon;
import javax.swing.JButton;
import javax.swing.JLabel;
import javax.swing.JPanel;
import javax.swing.JSeparator;
import java.awt.BorderLayout;
import java.awt.Cursor;
import java.awt.GridBagConstraints;
import java.awt.GridBagLayout;
import java.awt.GridLayout;
import java.awt.Insets;
import java.awt.event.ComponentAdapter;
import java.awt.event.ComponentEvent;
import java.awt.event.MouseAdapter;
import java.awt.event.MouseEvent;

/**
 * Tüm müşteri sayfalarının en altında ortak kullanılan responsive LUNEN footer bileşeni.
 */
public class LunenFooter extends JPanel {

    private final JPanel columnsPanel;
    private int currentCols = 4;

    private Runnable onHomeClick;
    private Runnable onPcBuilderClick;
    private Runnable onCartClick;
    private Runnable onProfileClick;
    private Runnable onContactClick;

    public LunenFooter() {
        super(new GridBagLayout());
        setBackground(LunenTheme.BG_CARD);
        setBorder(BorderFactory.createMatteBorder(1, 0, 0, 0, LunenTheme.BORDER));

        JPanel inner = new JPanel(new BorderLayout(0, 22));
        inner.setOpaque(false);
        inner.setBorder(BorderFactory.createEmptyBorder(32, 24, 22, 24));

        columnsPanel = new JPanel(new GridLayout(1, 4, 28, 20));
        columnsPanel.setOpaque(false);

        columnsPanel.add(buildBrandColumn());
        columnsPanel.add(buildQuickLinksColumn());
        columnsPanel.add(buildShoppingInfoColumn());
        columnsPanel.add(buildContactColumn());

        // Alt telif şeridi
        JPanel bottomStrip = new JPanel(new BorderLayout(0, 14));
        bottomStrip.setOpaque(false);

        JSeparator sep = new JSeparator();
        sep.setForeground(LunenTheme.BORDER);

        JPanel metaRow = new JPanel(new BorderLayout());
        metaRow.setOpaque(false);

        JLabel copyLbl = new JLabel("© 2026 LUNEN — Gaming Donanım & Özel Sistem Toplama");
        copyLbl.setFont(LunenTheme.FONT_SMALL);
        copyLbl.setForeground(LunenTheme.TEXT_MUTED);

        JLabel payLbl = new JLabel("Güvenli Ödeme: Kredi / Banka Kartı · Havale / EFT (IBAN)");
        payLbl.setFont(LunenTheme.FONT_SMALL);
        payLbl.setForeground(LunenTheme.TEXT_MUTED);

        metaRow.add(copyLbl, BorderLayout.WEST);
        metaRow.add(payLbl, BorderLayout.EAST);

        bottomStrip.add(sep, BorderLayout.NORTH);
        bottomStrip.add(metaRow, BorderLayout.SOUTH);

        inner.add(columnsPanel, BorderLayout.CENTER);
        inner.add(bottomStrip, BorderLayout.SOUTH);

        GridBagConstraints gbc = new GridBagConstraints();
        gbc.gridx = 0;
        gbc.gridy = 0;
        gbc.weightx = 1.0;
        gbc.fill = GridBagConstraints.HORIZONTAL;
        gbc.insets = new Insets(0, 24, 0, 24);
        add(inner, gbc);

        // Responsive kolon kırılımı + max 1280px ortalama
        addComponentListener(new ComponentAdapter() {
            @Override
            public void componentResized(ComponentEvent e) {
                int w = getWidth();
                int targetW = Math.max(320, Math.min(w - 48, 1280));
                int sidePad = Math.max(16, (w - targetW) / 2);

                GridBagLayout layout = (GridBagLayout) getLayout();
                GridBagConstraints c = layout.getConstraints(inner);
                if (c.insets.left != sidePad || c.insets.right != sidePad) {
                    c.insets = new Insets(0, sidePad, 0, sidePad);
                    layout.setConstraints(inner, c);
                }

                int desiredCols = w >= 920 ? 4 : (w >= 580 ? 2 : 1);
                if (desiredCols != currentCols) {
                    currentCols = desiredCols;
                    columnsPanel.setLayout(new GridLayout(0, desiredCols, 28, 20));
                }
                revalidate();
            }
        });
    }

    private JPanel buildBrandColumn() {
        JPanel col = createColumnBox();
        Icon brandIcon = LunenIcons.brandLogo(28);
        JLabel logo;
        if (brandIcon != null) {
            logo = new JLabel(brandIcon, JLabel.LEFT);
        } else {
            logo = new JLabel("LUNEN", LunenIcons.logo(20, LunenTheme.PRIMARY), JLabel.LEFT);
            logo.setFont(LunenTheme.FONT_BRAND);
            logo.setForeground(LunenTheme.PRIMARY);
            logo.setIconTextGap(8);
        }
        logo.setAlignmentX(LEFT_ALIGNMENT);

        JLabel desc = new JLabel("<html><body style='width:220px'>Rekabetçi oyuncu ekipmanları, dinamik ürün varyantları ve 6 bileşenli özel PC toplama deneyimi.</body></html>");
        desc.setFont(LunenTheme.FONT_SMALL);
        desc.setForeground(LunenTheme.TEXT_SECONDARY);
        desc.setAlignmentX(LEFT_ALIGNMENT);

        col.add(logo);
        col.add(Box.createVerticalStrut(10));
        col.add(desc);
        return col;
    }

    private JPanel buildQuickLinksColumn() {
        JPanel col = createColumnBox();
        col.add(createColHeading("Hızlı Bağlantılar"));
        col.add(Box.createVerticalStrut(8));
        col.add(createFooterLink("Anasayfa", () -> runIfSet(onHomeClick)));
        col.add(createFooterLink("Kendi PC'ni Topla", () -> runIfSet(onPcBuilderClick)));
        col.add(createFooterLink("Sepetim", () -> runIfSet(onCartClick)));
        col.add(createFooterLink("Hesabım & Siparişlerim", () -> runIfSet(onProfileClick)));
        return col;
    }

    private JPanel buildShoppingInfoColumn() {
        JPanel col = createColumnBox();
        col.add(createColHeading("Alışveriş Avantajları"));
        col.add(Box.createVerticalStrut(8));
        col.add(createInfoLine("1.500 TL ve üzeri ücretsiz kargo"));
        col.add(createInfoLine("Altı siparişlerde sabit 79,90 TL kargo"));
        col.add(createInfoLine("Doğrulanmış alıcı yıldız ve yorumları"));
        col.add(createInfoLine("Kayıtlı çoklu teslimat adresi desteği"));
        return col;
    }

    private JPanel buildContactColumn() {
        JPanel col = createColumnBox();
        col.add(createColHeading("İletişim"));
        col.add(Box.createVerticalStrut(8));
        col.add(createInfoLine("E-posta: destek@lunen.com"));
        col.add(createInfoLine("Telefon: 0 (288) 000 00 00"));
        col.add(createInfoLine("Konum: Kırklareli, Türkiye"));
        col.add(Box.createVerticalStrut(4));
        col.add(createFooterLink("Bize Ulaşın →", () -> runIfSet(onContactClick)));
        return col;
    }

    private JPanel createColumnBox() {
        JPanel p = new JPanel();
        p.setOpaque(false);
        p.setLayout(new BoxLayout(p, BoxLayout.Y_AXIS));
        return p;
    }

    private JLabel createColHeading(String text) {
        JLabel lbl = new JLabel(text);
        lbl.setFont(LunenTheme.FONT_BODY_BOLD);
        lbl.setForeground(LunenTheme.TEXT_PRIMARY);
        lbl.setAlignmentX(LEFT_ALIGNMENT);
        return lbl;
    }

    private JLabel createInfoLine(String text) {
        JLabel lbl = new JLabel(text);
        lbl.setFont(LunenTheme.FONT_SMALL);
        lbl.setForeground(LunenTheme.TEXT_SECONDARY);
        lbl.setBorder(BorderFactory.createEmptyBorder(3, 0, 3, 0));
        lbl.setAlignmentX(LEFT_ALIGNMENT);
        return lbl;
    }

    private JButton createFooterLink(String text, Runnable action) {
        JButton btn = new JButton(text);
        btn.setFont(LunenTheme.FONT_SMALL);
        btn.setForeground(LunenTheme.TEXT_SECONDARY);
        btn.setContentAreaFilled(false);
        btn.setBorderPainted(false);
        btn.setFocusPainted(false);
        btn.setCursor(Cursor.getPredefinedCursor(Cursor.HAND_CURSOR));
        btn.setBorder(BorderFactory.createEmptyBorder(3, 0, 3, 0));
        btn.setAlignmentX(LEFT_ALIGNMENT);
        btn.addActionListener(e -> action.run());
        btn.addMouseListener(new MouseAdapter() {
            @Override public void mouseEntered(MouseEvent e) { btn.setForeground(LunenTheme.PRIMARY); }
            @Override public void mouseExited(MouseEvent e) { btn.setForeground(LunenTheme.TEXT_SECONDARY); }
        });
        return btn;
    }

    private void runIfSet(Runnable r) {
        if (r != null) r.run();
    }

    public void setOnHomeClick(Runnable onHomeClick) { this.onHomeClick = onHomeClick; }
    public void setOnPcBuilderClick(Runnable onPcBuilderClick) { this.onPcBuilderClick = onPcBuilderClick; }
    public void setOnCartClick(Runnable onCartClick) { this.onCartClick = onCartClick; }
    public void setOnProfileClick(Runnable onProfileClick) { this.onProfileClick = onProfileClick; }
    public void setOnContactClick(Runnable onContactClick) { this.onContactClick = onContactClick; }
}