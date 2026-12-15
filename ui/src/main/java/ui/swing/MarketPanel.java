package ui.swing;

import model.Portal.Publication;
import model.Portal.ResponseStatus;
import model.Portal.Vacancy;
import model.Portal.VacancyResponse;
import model.Portal.WorkMode;
import model.Role;

import javax.swing.*;
import java.awt.BorderLayout;
import java.awt.Color;
import java.awt.Dimension;
import java.awt.FlowLayout;
import java.util.List;
import java.util.function.Consumer;

import static ui.swing.SwingStyle.*;

final class MarketPanel {
    private final RecordTable<Vacancy> jobs = new RecordTable<>(
            new String[]{"Название", "Организация", "Город", "Статус", "Отклики"}, vacancy ->
            new Object[]{vacancy.title(), vacancy.organization(), vacancy.city(), publication(vacancy.publication()),
                    vacancy.myResponse() == null ? vacancy.responses() : response(vacancy.myResponse())});
    private final RecordTable<VacancyResponse> responses = new RecordTable<>(
            new String[]{"Соискатель", "Вакансия", "Статус"}, reply ->
            new Object[]{reply.applicant(), reply.vacancy(), response(reply.status())});
    private final JTextArea details = new JTextArea(5, 24);
    private final JButton create = button("Добавить вакансию", true);
    private final JButton publish = button("На модерацию", true);
    private final JButton hide = button("Скрыть", false);
    private final JButton approveVacancy = button("Одобрить", true);
    private final JButton rejectVacancy = button("Отклонить", false);
    private final JButton apply = button("Откликнуться", true);
    private final JButton accept = button("Принять", true);
    private final JButton reject = button("Отклонить", false);
    private final JTextField jobSearch = jobs.search();
    private final JTextField responseSearch = responses.search();
    private final JComboBox<String> workModes = new JComboBox<>(
            new String[]{"Любой режим", "На месте", "Удалённо", "Гибридно"});
    private final JComboBox<String> responseStates = new JComboBox<>(
            new String[]{"Все статусы", "Отправлен", "Принят", "Отклонён"});

    MarketPanel(Consumer<WorkspaceAction> run) {
        workModes.addActionListener(event -> {
            int index = workModes.getSelectedIndex();
            jobs.filterBy(row -> index == 0 || row.workMode() == WorkMode.values()[index - 1]);
        });
        responseStates.addActionListener(event -> {
            int index = responseStates.getSelectedIndex();
            responses.filterBy(row -> index == 0 || row.status() == ResponseStatus.values()[index - 1]);
        });
        details.setEditable(false);
        details.setLineWrap(true);
        details.setWrapStyleWord(true);
        details.setFont(font(17, java.awt.Font.PLAIN));
        details.setForeground(TEXT);
        details.setBorder(BorderFactory.createEmptyBorder(8, 8, 8, 8));
        create.addActionListener(event -> {
            var input = WorkspaceDialogs.vacancy(create);
            if (input != null) run.accept(client -> client.createVacancy(input));
        });
        publish.addActionListener(event -> onVacancy(run, true));
        hide.addActionListener(event -> onVacancy(run, false));
        approveVacancy.addActionListener(event -> {
            var vacancy = jobs.selected();
            if (vacancy != null) run.accept(client -> client.approveVacancy(vacancy.id()));
        });
        rejectVacancy.addActionListener(event -> {
            var vacancy = jobs.selected();
            if (vacancy == null) return;
            String reason = JOptionPane.showInputDialog(rejectVacancy, "Укажите причину отказа");
            if (reason != null && !reason.isBlank()) {
                run.accept(client -> client.rejectVacancy(vacancy.id(), reason));
            }
        });
        apply.addActionListener(event -> {
            var value = jobs.selected();
            if (value != null) run.accept(client -> client.applyForVacancy(value.id()));
        });
        accept.addActionListener(event -> onReply(run, true));
        reject.addActionListener(event -> onReply(run, false));
        jobs.getSelectionModel().addListSelectionListener(event -> updateVacancySelection());
        responses.getSelectionModel().addListSelectionListener(event -> updateReplySelection());
        updateVacancySelection();
        updateReplySelection();
    }

    JPanel vacancies(Role role) {
        jobSearch.setText("");
        workModes.setSelectedIndex(0);
        jobs.showRecords(List.of());
        updateVacancySelection();
        var actions = transparent(new FlowLayout(FlowLayout.LEFT, 8, 0));
        actions.add(jobSearch);
        switch (role) {
            case EMPLOYER -> {
                actions.add(create);
                actions.add(publish);
                actions.add(hide);
            }
            case CLIENT -> {
                actions.add(workModes);
                actions.add(apply);
            }
            case ADMIN -> {
                actions.add(approveVacancy);
                actions.add(rejectVacancy);
            }
        }
        var result = display(jobs, actions);
        var detailScroll = new JScrollPane(details);
        detailScroll.setBorder(BorderFactory.createLineBorder(BORDER));
        detailScroll.setPreferredSize(new Dimension(275, 300));
        result.add(detailScroll, BorderLayout.EAST);
        return result;
    }

    JPanel responses() {
        responseSearch.setText("");
        responseStates.setSelectedIndex(0);
        responses.showRecords(List.of());
        updateReplySelection();
        var actions = transparent(new FlowLayout(FlowLayout.LEFT, 8, 0));
        actions.add(responseSearch);
        actions.add(responseStates);
        actions.add(accept);
        actions.add(reject);
        return display(responses, actions);
    }

    void showVacancies(List<Vacancy> vacancies) {
        jobs.showRecords(vacancies);
        updateVacancySelection();
    }

    void showResponses(List<VacancyResponse> data) {
        responses.showRecords(data);
        updateReplySelection();
    }

    private static JPanel display(JTable table, JPanel tools) {
        var result = card(new BorderLayout(18, 18), Color.WHITE, 24);
        var scroll = new JScrollPane(table);
        scroll.setBorder(null);
        scroll.setPreferredSize(new Dimension(550, 300));
        result.add(tools, BorderLayout.NORTH);
        result.add(scroll);
        return result;
    }

    private void updateVacancySelection() {
        var vacancy = jobs.selected();
        var state = vacancy == null ? null : vacancy.publication();
        publish.setEnabled(state == Publication.DRAFT || state == Publication.HIDDEN || state == Publication.REJECTED);
        hide.setEnabled(state == Publication.PUBLISHED || state == Publication.PENDING);
        approveVacancy.setEnabled(state == Publication.PENDING);
        rejectVacancy.setEnabled(state == Publication.PENDING);
        apply.setEnabled(vacancy != null && vacancy.myResponse() == null);
        String description = vacancy == null ? "" : vacancy.title() + "\n"
                + workModes.getItemAt(vacancy.workMode().ordinal() + 1)
                + " · " + employmentType(vacancy) + "\n\n" + vacancy.description();
        if (vacancy != null && vacancy.rejectionReason() != null) {
            description += "\n\nПричина отказа — " + vacancy.rejectionReason();
        }
        details.setText(description);
        details.setCaretPosition(0);
    }

    private void updateReplySelection() {
        var reply = responses.selected();
        boolean available = reply != null && reply.status() == ResponseStatus.SUBMITTED;
        accept.setEnabled(available);
        reject.setEnabled(available);
    }

    private void onVacancy(Consumer<WorkspaceAction> run, boolean makePublic) {
        var selected = jobs.selected();
        if (selected != null) run.accept(client -> client.setPublication(selected.id(), makePublic));
    }

    private void onReply(Consumer<WorkspaceAction> run, boolean accepted) {
        var selected = responses.selected();
        if (selected != null) run.accept(client -> client.decideResponse(selected.id(), accepted));
    }

    private static String employmentType(Vacancy vacancy) {
        return switch (vacancy.employmentType()) {
            case FULL_TIME -> "Полная занятость";
            case PART_TIME -> "Частичная занятость";
            case FLEXIBLE -> "Гибкая занятость";
        };
    }

    private static String publication(Publication state) {
        return switch (state) {
            case DRAFT -> "Черновик";
            case PENDING -> "На модерации";
            case PUBLISHED -> "Опубликована";
            case HIDDEN -> "Скрыта";
            case REJECTED -> "Отклонена";
        };
    }

    private static String response(ResponseStatus state) {
        return switch (state) {
            case SUBMITTED -> "Отправлен";
            case ACCEPTED -> "Принят";
            case REJECTED -> "Отклонён";
        };
    }
}
