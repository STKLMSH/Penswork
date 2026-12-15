package ui.swing;

import model.AppStatus;

import javax.swing.*;
import javax.swing.table.DefaultTableCellRenderer;
import java.awt.BorderLayout;
import java.awt.Color;
import java.awt.Dimension;
import java.awt.FlowLayout;
import java.awt.Font;
import java.time.format.DateTimeFormatter;
import java.util.List;
import java.util.function.Consumer;

import static ui.swing.SwingStyle.*;

final class PensionCasesPanel extends JPanel {
    private static final DateTimeFormatter DATE = DateTimeFormatter.ofPattern("dd.MM.yyyy");
    private final RecordTable<TcpSession.Application> table;
    private final JButton start = button("Взять на проверку", true);
    private final JButton approve = button("Одобрить", true);
    private final JButton reject = button("Отклонить", false);
    private final JTextArea reason = new JTextArea(2, 30);
    private final JScrollPane reasonScroll = new JScrollPane(reason, ScrollPaneConstants.VERTICAL_SCROLLBAR_AS_NEEDED,
            ScrollPaneConstants.HORIZONTAL_SCROLLBAR_NEVER);

    PensionCasesPanel(boolean admin, Consumer<WorkspaceAction> run) {
        super(new BorderLayout(0, 12));
        setOpaque(false);
        table = new RecordTable<>(admin
                ? new String[]{"Номер", "Соискатель", "Вид пенсии", "Подано", "Статус", "Назначено, BYN"}
                : new String[]{"Номер", "Вид пенсии", "Подано", "Статус", "Назначено, BYN"},
                row -> {
                    String amount = row.assignedAmount() == null ? "—" : ForecastPanel.money(row.assignedAmount());
                    String date = DATE.format(row.createdAt());
                    return admin ? new Object[]{"№" + row.id(), row.applicant(), row.pensionType().getTitle(),
                            date, row.status(), amount}
                            : new Object[]{"№" + row.id(), row.pensionType().getTitle(), date, row.status(), amount};
                });
        table.getColumnModel().getColumn(admin ? 4 : 3).setCellRenderer(new DefaultTableCellRenderer() {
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
        var actions = transparent(new FlowLayout(FlowLayout.LEFT, 8, 0));
        actions.add(table.search());
        if (admin) {
            actions.add(start);
            actions.add(approve);
            actions.add(reject);
            start.addActionListener(event -> runSelected(run, true));
            approve.addActionListener(event -> runSelected(run, false));
            reject.addActionListener(event -> {
                var row = table.selected();
                if (row == null) return;
                String explanation = JOptionPane.showInputDialog(this, "Укажите причину отказа");
                if (explanation != null && !explanation.isBlank()) {
                    run.accept(client -> client.rejectPension(row.id(), explanation));
                }
            });
        }
        add(actions, BorderLayout.NORTH);
        var scroll = new JScrollPane(table);
        scroll.setBorder(null);
        scroll.setPreferredSize(new Dimension(560, 258));
        add(scroll);
        reason.setEditable(false);
        reason.setLineWrap(true);
        reason.setWrapStyleWord(true);
        reason.setFont(font(16, Font.PLAIN));
        reason.setForeground(MUTED);
        reason.setOpaque(false);
        reasonScroll.setBorder(null);
        reasonScroll.setOpaque(false);
        reasonScroll.getViewport().setOpaque(false);
        add(reasonScroll, BorderLayout.SOUTH);
        table.getSelectionModel().addListSelectionListener(event -> updateSelection());
        updateSelection();
    }

    void showCases(List<TcpSession.Application> rows) {
        table.showRecords(rows);
        updateSelection();
    }

    private void runSelected(Consumer<WorkspaceAction> run, boolean begin) {
        var row = table.selected();
        if (row == null) return;
        if (begin) run.accept(client -> client.startReview(row.id()));
        else run.accept(client -> client.approvePension(row.id()));
    }

    private void updateSelection() {
        var selected = table.selected();
        start.setEnabled(selected != null && selected.status() == AppStatus.QUEUED);
        approve.setEnabled(selected != null && selected.status() == AppStatus.CHECK);
        reject.setEnabled(approve.isEnabled());
        reason.setText(selected == null || selected.rejectionReason() == null ? ""
                : "Причина отказа — " + selected.rejectionReason());
        reason.setCaretPosition(0);
        reasonScroll.setVisible(!reason.getText().isEmpty());
    }
}
