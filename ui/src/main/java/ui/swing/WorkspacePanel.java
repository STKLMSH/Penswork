package ui.swing;

import calculator.ForecastTimeline;
import model.EmploymentHistoryView;
import model.PensionType;
import model.Portal.PensionNotice;
import model.Portal.PensionStats;
import model.Portal.UserProfile;
import model.Portal.Vacancy;
import model.Portal.VacancyResponse;
import model.Role;

import javax.swing.*;
import java.awt.*;
import java.time.ZoneId;
import java.time.format.DateTimeFormatter;
import java.util.EnumMap;
import java.util.List;
import java.util.function.Consumer;

import static ui.swing.SwingStyle.*;

final class WorkspacePanel extends JPanel {
    private static final int SIDEBAR_WIDTH = 280;
    private static final int SIDEBAR_PADDING = 24;

    enum Page {
        FORECAST("Прогноз пенсии"),
        OWN_APPLICATIONS("Мои заявления"),
        HISTORY("Трудовая книжка"),
        NOTICES("Уведомления"),
        JOBS("Вакансии"),
        EMPLOYER_JOBS("Мои вакансии"),
        RESPONSES("Отклики"),
        ADMIN_HOME("Админ-панель"),
        ALL_APPLICATIONS("Пенсионные заявления"),
        MODERATION("Модерация вакансий"),
        USERS("Пользователи");

        final String title;

        Page(String title) {
            this.title = title;
        }

        static List<Page> forRole(Role role) {
            return switch (role) {
                case CLIENT -> List.of(FORECAST, OWN_APPLICATIONS, HISTORY, JOBS, NOTICES);
                case EMPLOYER -> List.of(EMPLOYER_JOBS, RESPONSES);
                case ADMIN -> List.of(ADMIN_HOME, ALL_APPLICATIONS, MODERATION, USERS);
            };
        }
    }

    private final JPanel content = transparent(new BorderLayout(0, 24));
    private final JLabel status = label(" ", 16, Font.PLAIN, MUTED);
    private final JLabel usersCount = label("—", 46, Font.BOLD, PRIMARY);
    private final JLabel pensionsCount = label("—", 46, Font.BOLD, PRIMARY);
    private final JLabel vacanciesCount = label("—", 46, Font.BOLD, PRIMARY);
    private final EmploymentPanel employment = new EmploymentPanel();
    private final ForecastPanel forecast;
    private final PensionCasesPanel cases;
    private final MarketPanel market;
    private final RecordTable<UserProfile> users = new RecordTable<>(new String[]{"Почта", "Имя", "Роль", "Статус"},
            row -> new Object[]{row.login(), row.fullName(), roleTitle(row.role()),
                    row.deleted() ? "Удалена" : "Активна"});
    private final JButton deleteUser = button("Удалить аккаунт", false);
    private static final DateTimeFormatter NOTICE_DATE = DateTimeFormatter.ofPattern("dd.MM.yyyy HH:mm")
            .withZone(ZoneId.systemDefault());
    private final RecordTable<PensionNotice> notices = new RecordTable<>(
            new String[]{"Получено", "Заявление", "Решение", "Подробности"},
            row -> new Object[]{NOTICE_DATE.format(row.changedAt()), "№" + row.applicationId(),
                    row.status().getTitle(), row.amount() == null ? row.reason() : ForecastPanel.money(row.amount()) + " BYN"});
    private final JTextField usersSearch = users.search();
    private final EnumMap<Page, JButton> menu = new EnumMap<>(Page.class);
    private final Consumer<WorkspaceAction> run;
    private final Runnable statistics;

    WorkspacePanel(TcpSession.Identity identity, Consumer<Page> select, Consumer<PensionType> changeType,
                   Runnable logout, Consumer<WorkspaceAction> run, Runnable statistics) {
        super(new BorderLayout(32, 0));
        this.run = run;
        this.statistics = statistics;
        forecast = new ForecastPanel(changeType, run);
        cases = new PensionCasesPanel(identity.role() == Role.ADMIN, run);
        market = new MarketPanel(run);
        deleteUser.setEnabled(false);
        users.getSelectionModel().addListSelectionListener(event -> {
            var row = users.selected();
            deleteUser.setEnabled(row != null && !row.deleted() && row.role() != Role.ADMIN);
        });
        deleteUser.addActionListener(event -> {
            var row = users.selected();
            if (row == null || row.deleted() || row.role() == Role.ADMIN) return;
            var prompt = new JTextArea("Удалить учётную запись " + row.login()
                    + "? Вход станет недоступен. История заявлений и откликов сохранится.");
            prompt.setEditable(false);
            prompt.setLineWrap(true);
            prompt.setWrapStyleWord(true);
            prompt.setOpaque(false);
            prompt.setColumns(36);
            if (JOptionPane.showConfirmDialog(this, prompt, "Удаление учётной записи",
                    JOptionPane.OK_CANCEL_OPTION, JOptionPane.WARNING_MESSAGE) == JOptionPane.OK_OPTION) {
                run.accept(client -> client.deleteUser(row.id()));
            }
        });
        setBackground(BACKGROUND);
        setBorder(BorderFactory.createEmptyBorder(32, 40, 32, 40));

        var side = card(new BorderLayout(0, 24), Color.WHITE, SIDEBAR_PADDING);
        var navigation = transparent(null);
        navigation.setLayout(new BoxLayout(navigation, BoxLayout.Y_AXIS));
        var name = new JTextArea(identity.fullName());
        name.setEditable(false);
        name.setFocusable(false);
        name.setOpaque(false);
        name.setLineWrap(true);
        name.setWrapStyleWord(true);
        name.setFont(font(23, Font.BOLD));
        name.setForeground(TEXT);
        name.setBorder(null);
        name.setAlignmentX(LEFT_ALIGNMENT);
        int nameWidth = SIDEBAR_WIDTH - 2 * SIDEBAR_PADDING;
        name.setSize(nameWidth, Short.MAX_VALUE);
        var nameSize = new Dimension(nameWidth, name.getPreferredSize().height);
        name.setPreferredSize(nameSize);
        name.setMaximumSize(nameSize);
        navigation.add(name);
        navigation.add(Box.createVerticalStrut(6));
        navigation.add(label(roleTitle(identity.role()), 17, Font.PLAIN, MUTED));
        navigation.add(Box.createVerticalStrut(24));

        for (var page : Page.forRole(identity.role())) {
            var entry = navigationButton(page.title);
            entry.setAlignmentX(LEFT_ALIGNMENT);
            entry.setMaximumSize(new Dimension(Integer.MAX_VALUE, entry.getPreferredSize().height));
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
        menu.forEach((item, button) -> button.setSelected(item == page));
        content.removeAll();
        content.add(heading(page), BorderLayout.NORTH);
        status.setForeground(MUTED);
        status.setText(" ");
        var body = switch (page) {
            case FORECAST -> {
                forecast.reset(type);
                yield forecast;
            }
            case OWN_APPLICATIONS -> applicationCard("Список заявлений", false);
            case ALL_APPLICATIONS -> applicationCard("Список заявлений", true);
            case ADMIN_HOME -> admin();
            case HISTORY -> employment;
            case NOTICES -> noticeCard();
            case JOBS -> market.vacancies(Role.CLIENT);
            case EMPLOYER_JOBS -> market.vacancies(Role.EMPLOYER);
            case MODERATION -> market.vacancies(Role.ADMIN);
            case RESPONSES -> market.responses();
            case USERS -> accounts();
        };
        var top = transparent(new BorderLayout());
        top.add(body, BorderLayout.NORTH);
        content.add(top);
        content.add(status, BorderLayout.SOUTH);
        content.revalidate();
        content.repaint();
    }

    private JComponent heading(Page page) {
        var title = label(page.title, 40, Font.BOLD, TEXT);
        if (page != Page.HISTORY) return title;
        employment.reset();
        var heading = transparent(new BorderLayout(16, 0));
        var actions = transparent(new FlowLayout(FlowLayout.RIGHT, 8, 0));
        var add = button("Добавить запись", false);
        add.addActionListener(event -> {
            var input = WorkspaceDialogs.employment(add);
            if (input != null) run.accept(client -> client.addEmployment(input));
        });
        actions.add(add);
        actions.add(employment.downloadButton());
        heading.add(title);
        heading.add(actions, BorderLayout.EAST);
        return heading;
    }

    void loading() {
        status.setForeground(MUTED);
        status.setText("Загружаем данные…");
    }

    void saving() {
        status.setForeground(MUTED);
        status.setText("Сохраняем изменения…");
    }

    void showError(String text) {
        status.setForeground(PROBLEM);
        status.setText(text);
    }

    void showForecast(ForecastTimeline data) {
        forecast.showTimeline(data);
        status.setText(data.current().eligible() ? " " : "Пока недостаточно стажа для расчёта этой пенсии.");
    }

    void showEmploymentHistory(EmploymentHistoryView history) {
        employment.showHistory(history);
        status.setText(history.records().isEmpty() ? "Записей о работе пока нет." : " ");
    }

    void showApplications(List<TcpSession.Application> applications) {
        cases.showCases(applications);
        status.setText(applications.isEmpty() ? "Заявлений пока нет." : " ");
    }

    void showDashboard(TcpSession.AdminOverview data) {
        usersCount.setText(Long.toString(data.counts().users()));
        pensionsCount.setText(Long.toString(data.counts().applications()));
        vacanciesCount.setText(Long.toString(data.counts().vacancies()));
        showApplications(data.cases());
    }

    void showVacancies(List<Vacancy> vacancies) {
        market.showVacancies(vacancies);
        status.setText(vacancies.isEmpty() ? "Вакансий пока нет." : " ");
    }

    void showModerationQueue(List<Vacancy> vacancies) {
        market.showVacancies(vacancies);
        status.setText(vacancies.isEmpty() ? "Вакансий на модерации пока нет." : " ");
    }

    void showResponses(List<VacancyResponse> responses) {
        market.showResponses(responses);
        status.setText(responses.isEmpty() ? "Откликов пока нет." : " ");
    }

    void showStatistics(List<PensionStats> rows) {
        status.setText(rows.isEmpty() ? "Заявлений пока нет." : " ");
        if (rows.isEmpty()) return;
        var table = new RecordTable<PensionStats>(new String[]{"Вид пенсии", "Статус", "Заявлений"},
                row -> new Object[]{row.pensionType().getTitle(), row.status().getTitle(), row.count()});
        table.showRecords(rows);
        var scroll = new JScrollPane(table);
        scroll.setPreferredSize(new Dimension(560, 260));
        JOptionPane.showMessageDialog(this, scroll, "Сводка по заявлениям", JOptionPane.PLAIN_MESSAGE);
    }

    void showNotices(List<PensionNotice> decisions) {
        notices.showRecords(decisions);
        status.setText(decisions.isEmpty() ? "Уведомлений пока нет." : " ");
    }

    private JPanel noticeCard() {
        notices.showRecords(List.of());
        var result = card(new BorderLayout(), Color.WHITE, 24);
        var scroll = new JScrollPane(notices);
        scroll.setBorder(null);
        scroll.setPreferredSize(new Dimension(560, 310));
        result.add(scroll);
        return result;
    }

    void showUsers(List<UserProfile> profiles) {
        users.showRecords(profiles);
        status.setText(" ");
    }

    private JPanel admin() {
        usersCount.setText("—");
        pensionsCount.setText("—");
        vacanciesCount.setText("—");
        var summaries = transparent(new GridLayout(1, 3, 24, 0));
        summaries.add(stat("Пользователи", usersCount, Color.WHITE));
        summaries.add(stat("Пенсионные заявления", pensionsCount, TINT));
        summaries.add(stat("Вакансии", vacanciesCount, Color.WHITE));
        var body = transparent(new BorderLayout(0, 24));
        body.add(summaries, BorderLayout.NORTH);
        body.add(applicationCard("Пенсионные заявления", false));
        return body;
    }

    private JPanel applicationCard(String title, boolean showStatistics) {
        cases.showCases(List.of());
        var wrapper = card(new BorderLayout(0, 16), Color.WHITE, 24);
        var heading = transparent(new BorderLayout(8, 0));
        heading.add(label(title, 24, Font.BOLD, TEXT));
        if (showStatistics) {
            var summary = button("Сводка", false);
            summary.addActionListener(event -> statistics.run());
            heading.add(summary, BorderLayout.EAST);
        }
        wrapper.add(heading, BorderLayout.NORTH);
        wrapper.add(cases);
        return wrapper;
    }

    private JPanel accounts() {
        usersSearch.setText("");
        users.showRecords(List.of());
        var result = card(new BorderLayout(0, 16), Color.WHITE, 24);
        var controls = transparent(new FlowLayout(FlowLayout.LEFT, 8, 0));
        controls.add(usersSearch);
        controls.add(deleteUser);
        result.add(controls, BorderLayout.NORTH);
        var scroll = new JScrollPane(users);
        scroll.setBorder(null);
        scroll.setPreferredSize(new Dimension(560, 310));
        result.add(scroll);
        return result;
    }

    private static JPanel stat(String title, JLabel value, Color background) {
        var tile = card(null, background, 24);
        tile.setLayout(new BoxLayout(tile, BoxLayout.Y_AXIS));
        tile.add(label(title, 18, Font.BOLD, TEXT));
        tile.add(Box.createVerticalStrut(14));
        tile.add(value);
        return tile;
    }

    private static String roleTitle(Role role) {
        return role == Role.CLIENT ? "Соискатель" : role.getTitle();
    }
}
