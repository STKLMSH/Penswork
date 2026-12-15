package ui.swing;

import javax.swing.BorderFactory;
import javax.swing.JButton;
import javax.swing.JComponent;
import javax.swing.JLabel;
import javax.swing.JPanel;
import javax.swing.JPasswordField;
import javax.swing.JTextField;
import javax.swing.UIManager;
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
        var button = new JButton(text) {
            @Override
            protected void paintComponent(Graphics graphics) {
                var brush = smooth(graphics);
                var fill = isEnabled() ? getBackground() : BACKGROUND;
                brush.setColor(getModel().isRollover() && isEnabled() ? fill.darker() : fill);
                brush.fillRoundRect(0, 0, getWidth(), getHeight(), RADIUS * 2, RADIUS * 2);
                brush.setColor(hasFocus() ? PRIMARY : BORDER);
                brush.drawRoundRect(0, 0, getWidth() - 1, getHeight() - 1, RADIUS * 2, RADIUS * 2);
                brush.dispose();
                super.paintComponent(graphics);
            }
        };
        button.setFont(font(16, Font.BOLD));
        button.setBackground(primary ? PRIMARY : Color.WHITE);
        button.setForeground(primary ? Color.WHITE : TEXT);
        button.setContentAreaFilled(false);
        button.setBorder(BorderFactory.createEmptyBorder(0, 16, 0, 16));
        button.setFocusPainted(false);
        button.setPreferredSize(new Dimension(button.getPreferredSize().width, 52));
        return button;
    }

    static JButton link(String text, Color color) {
        var button = new JButton(text);
        button.setFont(font(17, Font.BOLD).deriveFont(Map.of(TextAttribute.UNDERLINE, TextAttribute.UNDERLINE_ON)));
        button.setForeground(color);
        button.setCursor(Cursor.getPredefinedCursor(Cursor.HAND_CURSOR));
        button.setContentAreaFilled(false);
        button.setBorderPainted(false);
        button.setPreferredSize(new Dimension(button.getPreferredSize().width, 48));
        return button;
    }

    static JTextField loginField(String hint) {
        var field = new JTextField() {
            @Override
            protected void paintComponent(Graphics graphics) {
                super.paintComponent(graphics);
                paintHint(this, graphics, hint);
            }
        };
        return styleField(field, hint);
    }

    static JPasswordField passwordField(String hint) {
        var field = new JPasswordField() {
            @Override
            protected void paintComponent(Graphics graphics) {
                super.paintComponent(graphics);
                paintHint(this, graphics, hint);
            }
        };
        return styleField(field, hint);
    }

    private static <T extends JTextField> T styleField(T field, String hint) {
        field.getAccessibleContext().setAccessibleName(hint);
        field.setFont(font(18, Font.PLAIN));
        field.setBorder(BorderFactory.createCompoundBorder(BorderFactory.createLineBorder(BORDER, 1, true),
                BorderFactory.createEmptyBorder(0, 14, 0, 14)));
        field.setPreferredSize(new Dimension(400, 56));
        field.setMaximumSize(new Dimension(Integer.MAX_VALUE, 56));
        return field;
    }

    private static void paintHint(JTextField field, Graphics graphics, String hint) {
        if (field.getDocument().getLength() != 0) {
            return;
        }
        var brush = smooth(graphics);
        brush.setFont(field.getFont());
        brush.setColor(MUTED);
        var metrics = brush.getFontMetrics();
        int baseline = (field.getHeight() - metrics.getHeight()) / 2 + metrics.getAscent();
        brush.drawString(hint, field.getInsets().left, baseline);
        brush.dispose();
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
