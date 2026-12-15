package ui.swing;

import javax.swing.AbstractButton;
import javax.swing.BorderFactory;
import javax.swing.JButton;
import javax.swing.JComponent;
import javax.swing.JLabel;
import javax.swing.JPanel;
import javax.swing.JPasswordField;
import javax.swing.JTextField;
import javax.swing.UIManager;
import javax.swing.SwingConstants;
import javax.swing.border.Border;
import javax.swing.border.TitledBorder;
import javax.swing.plaf.basic.BasicButtonUI;
import javax.swing.plaf.basic.BasicGraphicsUtils;
import java.awt.event.FocusAdapter;
import java.awt.event.FocusEvent;
import java.awt.Color;
import java.awt.Cursor;
import java.awt.Dimension;
import java.awt.Font;
import java.awt.FontFormatException;
import java.awt.GradientPaint;
import java.awt.Graphics;
import java.awt.Graphics2D;
import java.awt.GraphicsEnvironment;
import java.awt.LayoutManager;
import java.awt.Rectangle;
import java.awt.RenderingHints;
import java.awt.font.TextAttribute;
import java.io.IOException;
import java.util.Map;

final class SwingStyle {
    static final Color BACKGROUND = new Color(0xF3F5F5);
    static final Color TEXT = new Color(0x172426);
    static final Color MUTED = new Color(0x4C5B5E);
    static final Color BORDER = new Color(0xD6DEDF);
    static final Color PRIMARY = new Color(0x00787B);
    static final Color TINT = new Color(0xE0F3F0);
    static final Color PROBLEM = new Color(0xA1272E);
    static final Color SUCCESS = new Color(0x17643B);
    static final Color INTERMEDIATE = new Color(0x795C00);
    private static final Color DISABLED_BACKGROUND = new Color(0xEEF0F0);
    private static final Color DISABLED_BORDER = new Color(0xDCE2E2);
    private static final Color DISABLED_TEXT = new Color(0x5D6A6D);
    private static Font baseFont = new Font(Font.DIALOG, Font.PLAIN, 16);
    private static final int RADIUS = 8;

    private SwingStyle() {
    }

    static void loadFont() {
        try (var source = SwingStyle.class.getResourceAsStream("/ui/swing/Roboto.ttf")) {
            if (source != null) {
                baseFont = Font.createFont(Font.TRUETYPE_FONT, source);
                GraphicsEnvironment.getLocalGraphicsEnvironment().registerFont(baseFont);
            }
        } catch (IOException | FontFormatException error) {
            System.getLogger(SwingStyle.class.getName()).log(System.Logger.Level.WARNING,
                    "Не удалось загрузить шрифт", error);
        }
        for (String control : new String[]{"Button", "Label", "TextField", "PasswordField",
                "Table", "TableHeader", "OptionPane"}) {
            UIManager.put(control + ".font", font(16, Font.PLAIN));
        }
    }

    static Font font(int size, int weight) {
        return baseFont.deriveFont(weight, (float) size);
    }

    static JLabel label(String value, int size, int weight, Color color) {
        var label = new JLabel(value);
        label.setFont(font(size, weight));
        label.setForeground(color);
        return label;
    }

    static JPanel transparent(LayoutManager layout) {
        var panel = new JPanel(layout);
        panel.setOpaque(false);
        return panel;
    }

    static JPanel card(LayoutManager layout, Color color, int padding) {
        var panel = new JPanel(layout) {
            @Override
            protected void paintComponent(Graphics graphics) {
                var brush = smooth(graphics);
                brush.setColor(color);
                brush.fillRoundRect(0, 0, getWidth(), getHeight(), RADIUS * 2, RADIUS * 2);
                brush.setColor(BORDER);
                brush.drawRoundRect(0, 0, getWidth() - 1, getHeight() - 1, RADIUS * 2, RADIUS * 2);
                brush.dispose();
                super.paintComponent(graphics);
            }
        };
        panel.setOpaque(false);
        panel.setBorder(BorderFactory.createEmptyBorder(padding, padding, padding, padding));
        return panel;
    }

    static JPanel gradient(LayoutManager layout) {
        var panel = new JPanel(layout) {
            @Override
            protected void paintComponent(Graphics graphics) {
                var brush = smooth(graphics);
                brush.setPaint(new GradientPaint(0, 0, new Color(0x004F52),
                        Math.max(1, getWidth()), Math.max(1, getHeight()), new Color(0x00A894)));
                brush.fillRect(0, 0, getWidth(), getHeight());
                brush.dispose();
            }
        };
        panel.setOpaque(true);
        return panel;
    }

    static JButton button(String text, boolean primary) {
        var button = flatButton(text);
        button.setBackground(primary ? PRIMARY : Color.WHITE);
        button.setForeground(primary ? Color.WHITE : TEXT);
        var normalBorder = buttonBorder(primary ? PRIMARY : BORDER);
        var focusBorder = buttonBorder(primary ? TEXT : PRIMARY);
        var disabledBorder = buttonBorder(DISABLED_BORDER);
        Runnable updateBorder = () -> button.setBorder(!button.isEnabled() ? disabledBorder
                : button.isFocusOwner() ? focusBorder : normalBorder);
        updateBorder.run();
        button.setPreferredSize(new Dimension(button.getPreferredSize().width, 52));
        button.addPropertyChangeListener("enabled", event -> updateBorder.run());
        button.addFocusListener(new FocusAdapter() {
            @Override
            public void focusGained(FocusEvent event) {
                updateBorder.run();
            }

            @Override
            public void focusLost(FocusEvent event) {
                updateBorder.run();
            }
        });
        return button;
    }

    static JButton navigationButton(String text) {
        var button = flatButton(text);
        button.setBorder(BorderFactory.createEmptyBorder(0, 16, 0, 16));
        button.setHorizontalAlignment(SwingConstants.LEFT);
        button.setBackground(Color.WHITE);
        button.setPreferredSize(new Dimension(button.getPreferredSize().width, 52));
        button.getModel().addChangeListener(event -> {
            var model = button.getModel();
            button.setBackground(model.isSelected() || model.isRollover() ? TINT : Color.WHITE);
        });
        return button;
    }

    private static JButton flatButton(String text) {
        var button = new JButton(text) {
            @Override
            public Dimension getPreferredSize() {
                var preferred = super.getPreferredSize();
                var ui = getUI();
                var natural = ui == null ? null : ui.getPreferredSize(this);
                if (natural == null) return preferred;
                // Allow a few pixels for fractional glyph metrics at different display scales.
                return new Dimension(Math.max(preferred.width, natural.width + 4),
                        Math.max(preferred.height, natural.height));
            }
        };
        button.setUI(new FlatButtonUI());
        button.setOpaque(true);
        button.setFont(font(14, Font.BOLD));
        button.setFocusPainted(false);
        button.setRolloverEnabled(true);
        return button;
    }

    private static Border buttonBorder(Color color) {
        return BorderFactory.createCompoundBorder(BorderFactory.createLineBorder(color),
                BorderFactory.createEmptyBorder(0, 16, 0, 16));
    }

    static JButton link(String text, Color color) {
        var button = flatButton(text);
        button.setFont(font(17, Font.BOLD).deriveFont(Map.of(TextAttribute.UNDERLINE, TextAttribute.UNDERLINE_ON)));
        button.setForeground(color);
        button.setCursor(Cursor.getPredefinedCursor(Cursor.HAND_CURSOR));
        button.setContentAreaFilled(false);
        button.setOpaque(false);
        button.setBorderPainted(false);
        button.setPreferredSize(new Dimension(button.getPreferredSize().width, 48));
        return button;
    }

    private static final class FlatButtonUI extends BasicButtonUI {
        @Override
        public void update(Graphics graphics, JComponent component) {
            if (component.isEnabled() || !component.isOpaque()) {
                super.update(graphics, component);
                return;
            }
            graphics.setColor(DISABLED_BACKGROUND);
            graphics.fillRect(0, 0, component.getWidth(), component.getHeight());
            paint(graphics, component);
        }

        @Override
        protected void paintText(Graphics graphics, AbstractButton button, Rectangle textRect, String text) {
            if (button.isEnabled()) {
                super.paintText(graphics, button, textRect, text);
                return;
            }
            var brush = smooth(graphics);
            brush.setColor(DISABLED_TEXT);
            int baseline = textRect.y + brush.getFontMetrics().getAscent();
            BasicGraphicsUtils.drawStringUnderlineCharAt(button, brush, text, button.getDisplayedMnemonicIndex(),
                    textRect.x, baseline);
            brush.dispose();
        }
    }

    static JTextField loginField(String hint) {
        return styleField(new JTextField(), hint);
    }

    static JPasswordField passwordField(String hint) {
        return styleField(new JPasswordField(), hint);
    }

    private static <T extends JTextField> T styleField(T field, String hint) {
        field.getAccessibleContext().setAccessibleName(hint);
        field.setFont(font(18, Font.PLAIN));
        var outline = BorderFactory.createTitledBorder(BorderFactory.createLineBorder(BORDER), hint,
                TitledBorder.LEADING, TitledBorder.TOP, font(13, Font.PLAIN), MUTED);
        field.setBorder(BorderFactory.createCompoundBorder(outline,
                BorderFactory.createEmptyBorder(0, 10, 0, 10)));
        field.setPreferredSize(new Dimension(500, 56));
        field.setMaximumSize(new Dimension(Integer.MAX_VALUE, 56));
        return field;
    }

    static void fillRow(JComponent component) {
        component.setMaximumSize(new Dimension(Integer.MAX_VALUE, component.getPreferredSize().height));
        component.setAlignmentX(JComponent.CENTER_ALIGNMENT);
    }

    private static Graphics2D smooth(Graphics graphics) {
        var brush = (Graphics2D) graphics.create();
        brush.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
        brush.setRenderingHint(RenderingHints.KEY_TEXT_ANTIALIASING, RenderingHints.VALUE_TEXT_ANTIALIAS_ON);
        return brush;
    }
}
