package com.lunen.ui.theme;

import com.formdev.flatlaf.FlatLightLaf;

import javax.swing.UIManager;
import java.awt.Color;
import java.awt.Font;
import java.text.NumberFormat;
import java.util.Locale;

/**
 * LUNEN tasarım sisteminin merkezi renk, tipografi, köşe yuvarlaklığı ve fiyat biçimlendirme sabitleri.
 */
public final class LunenTheme {

    // Zemin ve Kart Yüzeyleri (Modern Minimal Light)
    public static final Color BG_PAGE = new Color(0xF8, 0xF9, 0xFA);       // #F8F9FA açık gri zemin
    public static final Color BG_CARD = Color.WHITE;                       // #FFFFFF temiz beyaz kart
    public static final Color BG_SUBTLE = new Color(0xF1, 0xF3, 0xF5);     // #F1F3F5 hafif yüzey / kapsül sol taraf
    public static final Color BG_HOVER = new Color(0xEC, 0xEE, 0xF1);

    // Ana Aksiyon ve Vurgu Renkleri
    public static final Color PRIMARY = new Color(0x18, 0x18, 0x1B);       // #18181B koyu antrasit buton
    public static final Color PRIMARY_HOVER = new Color(0x27, 0x27, 0x2A); // Hover koyu gri
    public static final Color ACCENT = new Color(0x4F, 0x46, 0xE5);        // #4F46E5 hafif indigo vurgu (seçili göstergeler)

    // Metin Renkleri
    public static final Color TEXT_PRIMARY = new Color(0x11, 0x18, 0x27);
    public static final Color TEXT_SECONDARY = new Color(0x6B, 0x72, 0x80);
    public static final Color TEXT_MUTED = new Color(0x9C, 0xA3, 0xAF);

    // Kenarlıklar
    public static final Color BORDER = new Color(0xE4, 0xE4, 0xE7);
    public static final Color BORDER_STRONG = new Color(0xD4, 0xD4, 0xD8);

    // Durum ve Uyarı Renkleri
    public static final Color DANGER = new Color(0xDC, 0x26, 0x26);        // Kritik stok (<10) & İptal
    public static final Color DANGER_SOFT = new Color(0xFE, 0xE2, 0xE2);
    public static final Color SUCCESS = new Color(0x05, 0x96, 0x69);       // Teslim edildi / Ücretsiz kargo
    public static final Color SUCCESS_SOFT = new Color(0xEC, 0xFD, 0xF5);
    public static final Color WARNING = new Color(0xD9, 0x77, 0x06);       // Hazırlanıyor / Yıldız
    public static final Color WARNING_SOFT = new Color(0xFF, 0xFB, 0xEB);
    public static final Color INFO = new Color(0x25, 0x63, 0xEB);          // Kargoda / Onaylandı
    public static final Color INFO_SOFT = new Color(0xEF, 0xF6, 0xFF);
    public static final Color STAR_GOLD = new Color(0xF5, 0x9E, 0x0B);     // 5.0 yıldız rengi

    // Köşe Yuvarlaklıkları ve Boşluklar
    public static final int RADIUS_SM = 8;
    public static final int RADIUS_MD = 14;
    public static final int RADIUS_LG = 18;
    public static final int MAX_CONTENT_WIDTH = 1360;

    // Tipografi
    private static final String FONT_FAMILY = "Segoe UI";
    public static final Font FONT_BRAND = new Font(FONT_FAMILY, Font.BOLD, 20);
    public static final Font FONT_H1 = new Font(FONT_FAMILY, Font.BOLD, 24);
    public static final Font FONT_H2 = new Font(FONT_FAMILY, Font.BOLD, 18);
    public static final Font FONT_H3 = new Font(FONT_FAMILY, Font.BOLD, 15);
    public static final Font FONT_BODY = new Font(FONT_FAMILY, Font.PLAIN, 13);
    public static final Font FONT_BODY_BOLD = new Font(FONT_FAMILY, Font.BOLD, 13);
    public static final Font FONT_SMALL = new Font(FONT_FAMILY, Font.PLAIN, 12);
    public static final Font FONT_SMALL_BOLD = new Font(FONT_FAMILY, Font.BOLD, 12);
    public static final Font FONT_PRICE = new Font(FONT_FAMILY, Font.BOLD, 16);

    private static final NumberFormat TR_PRICE_FORMAT;
    static {
        TR_PRICE_FORMAT = NumberFormat.getNumberInstance(Locale.of("tr", "TR"));
        TR_PRICE_FORMAT.setMinimumFractionDigits(2);
        TR_PRICE_FORMAT.setMaximumFractionDigits(2);
    }

    private LunenTheme() {
    }

    public static void apply() {
        FlatLightLaf.setup();
        UIManager.put("defaultFont", FONT_BODY);
        UIManager.put("Button.arc", RADIUS_SM);
        UIManager.put("Component.arc", RADIUS_SM);
        UIManager.put("TextComponent.arc", RADIUS_SM);
        UIManager.put("CheckBox.arc", 5);
        UIManager.put("ScrollBar.thumbArc", 999);
        UIManager.put("ScrollBar.width", 8);
        UIManager.put("ScrollBar.track", BG_PAGE);
        UIManager.put("Component.focusWidth", 1);
        UIManager.put("Component.focusColor", PRIMARY);
        UIManager.put("Panel.background", BG_PAGE);
    }

    public static String formatPrice(double price) {
        return TR_PRICE_FORMAT.format(price) + " TL";
    }
}