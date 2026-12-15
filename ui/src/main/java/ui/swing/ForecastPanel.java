package ui.swing;

import calculator.ForecastTimeline;
import model.PensionType;

import javax.swing.*;
import java.awt.BorderLayout;
import java.awt.Color;
import java.awt.Dimension;
import java.awt.FlowLayout;
import java.awt.Font;
import java.math.BigDecimal;
import java.math.RoundingMode;
import java.text.NumberFormat;
import java.util.EnumMap;
import java.util.Locale;
import java.util.function.Consumer;

import static ui.swing.SwingStyle.*;

final class ForecastPanel extends JPanel {
    private final PensionChart chart = new PensionChart();
    private final JLabel current = label("—", 47, Font.BOLD, PRIMARY);
    private final JLabel blue = label("—", 25, Font.BOLD, PensionChart.BLUE);
    private final JLabel pink = label("—", 25, Font.BOLD, PensionChart.PINK);
    private final JButton submit = button("Подать заявление", true);
    private final EnumMap<PensionType, JButton> types = new EnumMap<>(PensionType.class);
    private PensionType type;

    ForecastPanel(Consumer<PensionType> changeType, Consumer<WorkspaceAction> run) {
        super(new BorderLayout(24, 0));
        setOpaque(false);
        var picker = card(new BorderLayout(0, 16), Color.WHITE, 24);
        picker.add(label("Вид пенсии", 24, Font.BOLD, TEXT), BorderLayout.NORTH);
        var options = transparent(new FlowLayout(FlowLayout.LEFT, 12, 0));
        for (var option : PensionType.values()) {
            var button = button(option.getTitle(), false);
            button.addActionListener(event -> changeType.accept(option));
            options.add(button);
            types.put(option, button);
        }
        picker.add(options);

        var plot = card(new BorderLayout(0, 12), Color.WHITE, 24);
        var legend = transparent(new FlowLayout(FlowLayout.LEFT, 16, 0));
        legend.add(label("Работа с текущим окладом", 15, Font.PLAIN, PensionChart.BLUE));
        legend.add(label("Рост оклада на 5% в год", 15, Font.PLAIN, PensionChart.PINK));
        plot.add(legend, BorderLayout.NORTH);
        plot.add(chart);
        var left = transparent(new BorderLayout(0, 24));
        left.add(picker, BorderLayout.NORTH);
        left.add(plot);
        add(left);

        var right = transparent(null);
        right.setLayout(new BoxLayout(right, BoxLayout.Y_AXIS));
        right.add(resultCard("Расчётная пенсия", TINT, current));
        right.add(Box.createVerticalStrut(24));
        right.add(resultCard("Через 5 лет", Color.WHITE, blue, pink));
        right.add(Box.createVerticalStrut(24));
        var submission = card(new BorderLayout(0, 16), Color.WHITE, 24);
        submission.add(label("Пенсионное заявление", 19, Font.BOLD, PRIMARY), BorderLayout.NORTH);
        var actions = transparent(new FlowLayout(FlowLayout.CENTER, 0, 0));
        submit.setPreferredSize(new Dimension(250, submit.getPreferredSize().height));
        actions.add(submit);
        submission.add(actions, BorderLayout.SOUTH);
        submission.setAlignmentX(LEFT_ALIGNMENT);
        submit.setEnabled(false);
        submit.addActionListener(event -> {
            var selected = type;
            if (JOptionPane.showConfirmDialog(this, "Подать пенсионное заявление?",
                    "Пенсионное заявление", JOptionPane.YES_NO_OPTION) == JOptionPane.YES_OPTION) {
                run.accept(client -> client.submitPension(selected));
            }
        });
        right.add(submission);
        right.add(Box.createVerticalGlue());
        var summary = transparent(new BorderLayout());
        summary.add(Box.createHorizontalStrut(354), BorderLayout.NORTH);
        summary.add(right);
        add(summary, BorderLayout.EAST);
    }

    void reset(PensionType selected) {
        type = selected;
        types.forEach((value, button) -> {
            button.setBackground(value == selected ? PRIMARY : Color.WHITE);
            button.setForeground(value == selected ? Color.WHITE : TEXT);
        });
        current.setText("—");
        blue.setText("—");
        pink.setText("—");
        submit.setEnabled(false);
        chart.showTimeline(null);
    }

    void showTimeline(ForecastTimeline timeline) {
        var estimate = timeline.current();
        current.setText(estimate.eligible() ? money(estimate.monthlyAmount()) + " BYN" : "—");
        chart.showTimeline(timeline);
        if (!timeline.fixedSalary().isEmpty()) {
            blue.setText(result(timeline.fixedSalary().getLast().amount(), estimate.monthlyAmount()));
            pink.setText(result(timeline.risingSalary().getLast().amount(), estimate.monthlyAmount()));
            submit.setEnabled(true);
        }
    }

    private static JPanel resultCard(String title, Color fill, JLabel... values) {
        var panel = card(null, fill, 24);
        panel.setLayout(new BoxLayout(panel, BoxLayout.Y_AXIS));
        panel.setAlignmentX(LEFT_ALIGNMENT);
        var caption = label(title, 19, Font.BOLD, PRIMARY);
        caption.setAlignmentX(LEFT_ALIGNMENT);
        panel.add(caption);
        panel.add(Box.createVerticalStrut(16));
        for (var value : values) {
            value.setAlignmentX(LEFT_ALIGNMENT);
            panel.add(value);
            panel.add(Box.createVerticalStrut(6));
        }
        panel.setMaximumSize(new Dimension(Integer.MAX_VALUE, Integer.MAX_VALUE));
        return panel;
    }

    private static String result(BigDecimal amount, BigDecimal current) {
        if (current.signum() == 0) return money(amount);
        BigDecimal change = amount.subtract(current).movePointRight(2).divide(current, 1, RoundingMode.HALF_UP);
        var format = NumberFormat.getNumberInstance(Locale.forLanguageTag("ru-BY"));
        format.setMinimumFractionDigits(1);
        format.setMaximumFractionDigits(1);
        return money(amount) + " (" + (change.signum() > 0 ? "+" : "") + format.format(change) + "%)";
    }

    static String money(BigDecimal amount) {
        var format = NumberFormat.getNumberInstance(Locale.forLanguageTag("ru-BY"));
        format.setMinimumFractionDigits(2);
        format.setMaximumFractionDigits(2);
        return format.format(amount);
    }
}
