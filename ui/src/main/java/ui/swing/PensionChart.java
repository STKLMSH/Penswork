package ui.swing;

import calculator.ForecastTimeline;
import calculator.ForecastTimeline.Point;

import javax.swing.JPanel;
import java.awt.BasicStroke;
import java.awt.Color;
import java.awt.Dimension;
import java.awt.Font;
import java.awt.Graphics;
import java.awt.Graphics2D;
import java.awt.RenderingHints;
import java.awt.geom.Line2D;
import java.util.ArrayList;
import java.util.List;

import static ui.swing.SwingStyle.*;

final class PensionChart extends JPanel {
    static final Color BLUE = new Color(0x2457B5);
    static final Color PINK = new Color(0xB32970);
    private ForecastTimeline data;

    PensionChart() {
        setOpaque(false);
        setPreferredSize(new Dimension(560, 310));
        getAccessibleContext().setAccessibleName("Прогноз месячной пенсии на пять лет");
    }

    void showTimeline(ForecastTimeline timeline) {
        data = timeline;
        repaint();
    }

    @Override
    protected void paintComponent(Graphics graphics) {
        super.paintComponent(graphics);
        var brush = (Graphics2D) graphics.create();
        try {
            brush.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
            brush.setFont(font(14, Font.PLAIN));
            brush.setColor(MUTED);
            if (data == null || data.fixedSalary().isEmpty()) {
                brush.drawString(data == null ? "Загрузка прогноза…" : "Добавьте запись о работе для прогноза", 0, 24);
                return;
            }
            if (getWidth() < 135 || getHeight() < 120) return;
            drawPlot(brush);
        } finally {
            brush.dispose();
        }
    }

    private void drawPlot(Graphics2D brush) {
        var blue = new ArrayList<>(data.past());
        blue.addAll(data.fixedSalary());
        var pink = data.risingSalary();
        var values = new ArrayList<>(blue);
        values.addAll(pink);
        double low = values.stream().mapToDouble(point -> point.amount().doubleValue()).min().orElse(0);
        double high = values.stream().mapToDouble(point -> point.amount().doubleValue()).max().orElse(0);
        double roughStep = Math.max(50, (high - low) / 5);
        double unit = Math.pow(10, Math.floor(Math.log10(roughStep)));
        double step = Math.ceil(roughStep / unit) * unit;
        double min = Math.floor(low / step) * step;
        double max = Math.max(min + step, Math.ceil(high / step) * step);
        int left = Math.max(62, brush.getFontMetrics().stringWidth(Long.toString(Math.round(max))) + 16);
        int right = getWidth() - 24;
        int top = 36;
        int bottom = getHeight() - 60;
        int first = blue.getFirst().offset();
        int last = blue.getLast().offset();
        var plot = new Plot(left, right, top, bottom, first, last, min, max);
        brush.setColor(MUTED);
        brush.drawString("BYN", 0, 19);
        for (double value = min; value <= max + step / 2; value += step) {
            int y = plot.y(value);
            brush.setColor(BORDER);
            brush.drawLine(left, y, right, y);
            brush.setColor(MUTED);
            String label = Long.toString(Math.round(value));
            brush.drawString(label, left - 12 - brush.getFontMetrics().stringWidth(label), y + 5);
        }
        for (int year = first; year <= last; year++) {
            if (right - left < 255 && year % 2 != 0 && year != first && year != last) continue;
            String label = year > 0 ? "+" + year : Integer.toString(year);
            brush.drawString(label, plot.x(year) - brush.getFontMetrics().stringWidth(label) / 2, bottom + 26);
        }
        brush.drawString("Год", right - 22, bottom + 48);
        brush.setColor(BORDER);
        brush.drawLine(plot.x(0), top, plot.x(0), bottom);
        series(brush, plot, blue, BLUE, false);
        series(brush, plot, pink, PINK, true);
    }

    private static void series(Graphics2D brush, Plot plot, List<Point> points, Color color, boolean dashed) {
        brush.setColor(color);
        brush.setStroke(dashed ? new BasicStroke(2.6f, BasicStroke.CAP_ROUND, BasicStroke.JOIN_ROUND,
                1, new float[]{7, 5}, 0) : new BasicStroke(2.6f));
        for (int i = 1; i < points.size(); i++) {
            var from = points.get(i - 1);
            var to = points.get(i);
            brush.draw(new Line2D.Double(plot.x(from.offset()), plot.y(from.amount().doubleValue()),
                    plot.x(to.offset()), plot.y(to.amount().doubleValue())));
        }
        for (var point : points) {
            if (dashed && point.offset() == 0) continue;
            brush.fillOval(plot.x(point.offset()) - 3, plot.y(point.amount().doubleValue()) - 3, 6, 6);
        }
    }

    private record Plot(int left, int right, int top, int bottom, int first, int last, double min, double max) {
        int x(int year) {
            return left + (right - left) * (year - first) / (last - first);
        }

        int y(double value) {
            return bottom - (int) Math.round((bottom - top) * (value - min) / (max - min));
        }
    }
}
