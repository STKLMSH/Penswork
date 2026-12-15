package ui.swing;

import calculator.PensForecast;
import model.AppStatus;
import model.PensionType;
import model.Role;

import javax.swing.*;
import javax.swing.table.DefaultTableCellRenderer;
import javax.swing.table.DefaultTableModel;
import java.awt.*;
import java.math.BigDecimal;
import java.text.NumberFormat;
import java.util.EnumMap;
import java.util.List;
import java.util.Locale;
import java.util.function.Consumer;

import static ui.swing.SwingStyle.*;

final class WorkspacePanel extends JPanel {
    enum Page {
        FORECAST("Прогноз пенсии"),
        OWN_APPLICATIONS("Мои заявления"),
        HISTORY("Трудовая книжка"),
        JOBS("Вакансии"),
        EMPLOYER_JOBS("Мои вакансии"),
        RESPONSES("Отклики"),
        ADMIN_HOME("Админ-панель"),
        ALL_APPLICATIONS("Пенсионные заявления"),
        USERS("Пользователи");

        final String title;

        Page(String title) {
            this.title = title;
        }

        static List<Page> forRole(Role role) {
            return switch (role) {
                case CLIENT -> List.of(FORECAST, OWN_APPLICATIONS, HISTORY, JOBS);
                case EMPLOYER -> List.of(EMPLOYER_JOBS, RESPONSES);
                case ADMIN -> List.of(ADMIN_HOME, ALL_APPLICATIONS, USERS);
            };
        }
    }

    private static final Locale BELARUSIAN = Locale.forLanguageTag("ru-BY");
    private final JPanel content = transparent(new BorderLayout(0, 24));
    private final JLabel status = label(" ", 16, Font.PLAIN, MUTED);
    private final JLabel amount = label("—", 51, Font.BOLD, PRIMARY);
    private final JLabel total = label("—", 46, Font.BOLD, PRIMARY);
    private final ApplicationsTable table = new ApplicationsTable();
    private final EnumMap<Page, JButton> menu = new EnumMap<>(Page.class);
    private final Consumer<PensionType> changeType;
    private Page selected;

    WorkspacePanel(TcpSession.Identity identity, Consumer<Page> select, Consumer<PensionType> changeType,
                   Runnable logout) {
        super(new BorderLayout(32, 0));
        this.changeType = changeType;
        setBackground(BACKGROUND);
        setBorder(BorderFactory.createEmptyBorder(32, 40, 32, 40));

        var side = card(new BorderLayout(0, 24), Color.WHITE, 24);
        side.setPreferredSize(new Dimension(280, 0));
        var navigation = transparent(null);
        navigation.setLayout(new BoxLayout(navigation, BoxLayout.Y_AXIS));
        var name = label(identity.login(), 23, Font.BOLD, TEXT);
        name.setToolTipText(identity.login());
        name.setMaximumSize(new Dimension(232, name.getPreferredSize().height));
        navigation.add(name);
        navigation.add(Box.createVerticalStrut(6));
        navigation.add(label(identity.role() == Role.CLIENT ? "Соискатель" : identity.role().getTitle(),
                17, Font.PLAIN, MUTED));
        navigation.add(Box.createVerticalStrut(24));

        for (var page : Page.forRole(identity.role())) {
            var entry = button(page.title, false);
            entry.setHorizontalAlignment(SwingConstants.LEFT);
            entry.setAlignmentX(LEFT_ALIGNMENT);
            entry.setMaximumSize(new Dimension(Integer.MAX_VALUE, 52));
            entry.addActionListener(event -> select.accept(page));
            navigation.add(entry);
            navigation.add(Box.createVerticalStrut(8));
            menu.put(page, entry);
        }
        side.add(navigation, BorderLayout.NORTH);
        var exit = transparent(new BorderLayout());
        exit.setBorder(BorderFactory.createMatteBorder(1, 0, 0, 0, BORDER));
        var exitLink = link("Выйти", MUTED);
        exitLink.addActionListener(event -> logout.run());
        exit.add(exitLink);
        side.add(exit, BorderLayout.SOUTH);
        add(side, BorderLayout.WEST);

        var viewport = new JScrollPane(content);
        viewport.setBorder(null);
        viewport.getViewport().setBackground(BACKGROUND);
        viewport.getVerticalScrollBar().setUnitIncrement(24);
        add(viewport);
    }

    void show(Page page, PensionType type) {
        selected = page;
        menu.forEach((item, button) -> button.setBackground(item == page ? TINT : Color.WHITE));
        content.removeAll();
        content.add(label(page.title, 40, Font.BOLD, TEXT), BorderLayout.NORTH);
        status.setForeground(MUTED);
        status.setText(" ");
        var body = switch (page) {
            case FORECAST -> forecast(type);
            case OWN_APPLICATIONS, ALL_APPLICATIONS -> applications();
            case ADMIN_HOME -> admin();
            case HISTORY, JOBS, EMPLOYER_JOBS, RESPONSES, USERS -> emptyPage();
        };
        content.add(body, BorderLayout.CENTER);
        content.add(status, BorderLayout.SOUTH);
        content.revalidate();
        content.repaint();
    }

    void loading() {
        status.setForeground(MUTED);
        status.setText("Загружаем данные…");
    }

    void showError(String text) {
        status.setForeground(PROBLEM);
        status.setText(text);
    }

    void showForecast(PensForecast value) {
        amount.setText(value.eligible() ? money(value.monthlyAmount()) + " BYN" : "—");
        status.setText(value.eligible() ? " " : "Пока недостаточно стажа для расчёта этой пенсии.");
    }

    void showApplications(List<TcpSession.Application> rows) {
        table.replace(rows);
        total.setText(Integer.toString(rows.size()));
        status.setText(rows.isEmpty() ? "Заявлений пока нет." : " ");
    }

    private JPanel forecast(PensionType type) {
        amount.setText("—");
        var forecast = transparent(new BorderLayout(24, 24));
        var parameters = column(Color.WHITE, 24);
        parameters.add(label("Вид пенсии", 24, Font.BOLD, TEXT));
        parameters.add(Box.createVerticalStrut(16));
        var types = transparent(new FlowLayout(FlowLayout.LEFT, 12, 0));
        for (var candidate : PensionType.values()) {
            var option = button(candidate.getTitle(), candidate == type);
            option.addActionListener(event -> changeType.accept(candidate));
            types.add(option);
        }
        parameters.add(types);

        var result = column(TINT, 24);
        result.setPreferredSize(new Dimension(340, 140));
        result.add(label("Расчётная пенсия", 19, Font.PLAIN, PRIMARY));
        result.add(Box.createVerticalStrut(16));
        result.add(amount);

        forecast.add(parameters);
        forecast.add(result, BorderLayout.EAST);
        return atTop(forecast);
    }

    private JPanel admin() {
        total.setText("—");
        var summaries = transparent(new GridLayout(1, 3, 24, 0));
        summaries.add(stat("Пользователи", label("—", 46, Font.BOLD, PRIMARY), Color.WHITE));
        summaries.add(stat("Пенсионные заявления", total, TINT));
        summaries.add(stat("Вакансии", label("—", 46, Font.BOLD, PRIMARY), Color.WHITE));
        var body = transparent(new BorderLayout(0, 24));
        body.add(summaries, BorderLayout.NORTH);
        body.add(applications());
        return atTop(body);
    }

    private JPanel applications() {
        table.replace(List.of());
        var wrapper = card(new BorderLayout(0, 16), Color.WHITE, 24);
        String title = selected == Page.ADMIN_HOME ? "Пенсионные заявления" : "Список заявлений";
        wrapper.add(label(title, 24, Font.BOLD, TEXT), BorderLayout.NORTH);
        var scroll = new JScrollPane(table);
        scroll.setBorder(null);
        scroll.setPreferredSize(new Dimension(640, 274));
        wrapper.add(scroll);
        return wrapper;
    }

    private static JPanel stat(String title, JLabel value, Color background) {
        var tile = column(background, 24);
        tile.add(label(title, 18, Font.BOLD, TEXT));
        tile.add(Box.createVerticalStrut(14));
        tile.add(value);
        return tile;
    }

    private static JPanel emptyPage() {
        var tile = card(new BorderLayout(), Color.WHITE, 24);
        tile.add(label("Раздел пока недоступен на сервере", 18, Font.PLAIN, MUTED));
        return atTop(tile);
    }

    private static JPanel column(Color color, int padding) {
        var panel = card(null, color, padding);
        panel.setLayout(new BoxLayout(panel, BoxLayout.Y_AXIS));
        return panel;
    }

    private static JPanel atTop(JPanel panel) {
        var wrapper = transparent(new BorderLayout());
        wrapper.add(panel, BorderLayout.NORTH);
        return wrapper;
    }

    private static String money(BigDecimal amount) {
        var format = NumberFormat.getNumberInstance(BELARUSIAN);
        format.setMinimumFractionDigits(2);
        format.setMaximumFractionDigits(2);
        return format.format(amount);
    }

    private static final class ApplicationsTable extends JTable {
        private final DefaultTableModel rows = new DefaultTableModel(
                new String[]{"Номер", "Вид пенсии", "Статус", "Назначено, BYN"}, 0) {
            @Override
            public boolean isCellEditable(int row, int column) {
                return false;
            }
        };

        ApplicationsTable() {
            setModel(rows);
            setRowHeight(40);
            setFillsViewportHeight(true);
            setSelectionBackground(TINT);
            setSelectionForeground(TEXT);
            setShowVerticalLines(false);
            setGridColor(BORDER);
            getTableHeader().setReorderingAllowed(false);
            getColumnModel().getColumn(2).setCellRenderer(new DefaultTableCellRenderer() {
                @Override
                protected void setValue(Object value) {
                    if (value instanceof AppStatus state) {
                        setText(state == AppStatus.CHECK ? "На проверке" : state.getTitle());
                        setForeground(switch (state) {
                            case APPROVED -> SUCCESS;
                            case REJECTED -> PROBLEM;
                            case QUEUED, CHECK -> INTERMEDIATE;
                            case CLOSED -> MUTED;
                        });
                    } else {
                        super.setValue(value);
                    }
                }
            });
        }

        void replace(List<TcpSession.Application> applications) {
            rows.setRowCount(0);
            for (var app : applications) {
                rows.addRow(new Object[]{"№" + app.id(), app.pensionType().getTitle(), app.status(),
                        app.assignedAmount() == null ? "—" : money(app.assignedAmount())});
            }
        }
    }
}
