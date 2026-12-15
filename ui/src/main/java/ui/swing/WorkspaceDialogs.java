package ui.swing;

import model.Portal.EmploymentInput;
import model.Portal.EmploymentType;
import model.Portal.VacancyInput;
import model.Portal.WorkMode;

import javax.swing.*;
import java.awt.Component;
import java.awt.GridLayout;
import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.format.DateTimeParseException;

final class WorkspaceDialogs {
    private WorkspaceDialogs() {
    }

    static EmploymentInput employment(Component parent) {
        var employer = new JTextField(22);
        var position = new JTextField(22);
        var start = new JTextField(12);
        var end = new JTextField(12);
        var salary = new JTextField(12);
        var form = form("Работодатель", employer, "Должность", position,
                "Начало (ГГГГ-ММ-ДД)", start, "Окончание (если есть)", end, "Оклад, BYN", salary);
        while (confirm(parent, form, "Добавить запись")) {
            try {
                var from = LocalDate.parse(start.getText().strip());
                var to = end.getText().isBlank() ? null : LocalDate.parse(end.getText().strip());
                var pay = new BigDecimal(salary.getText().strip().replace(',', '.'));
                return new EmploymentInput(employer.getText(), position.getText(), from, to, pay);
            } catch (DateTimeParseException | NumberFormatException error) {
                JOptionPane.showMessageDialog(parent, "Укажите даты в формате ГГГГ-ММ-ДД и оклад",
                        "Трудовая книжка", JOptionPane.WARNING_MESSAGE);
            }
        }
        return null;
    }

    static VacancyInput vacancy(Component parent) {
        var title = new JTextField(24);
        var city = new JTextField(18);
        var description = new JTextArea(5, 24);
        description.setLineWrap(true);
        description.setWrapStyleWord(true);
        var type = new JComboBox<>(new String[]{"Полная", "Частичная", "Гибкая"});
        var mode = new JComboBox<>(new String[]{"На месте", "Удалённая", "Гибридная"});
        var form = form("Название", title, "Город", city, "Описание", new JScrollPane(description),
                "Занятость", type, "Режим работы", mode);
        if (!confirm(parent, form, "Новая вакансия")) return null;
        return new VacancyInput(title.getText(), city.getText(), description.getText(),
                EmploymentType.values()[type.getSelectedIndex()], WorkMode.values()[mode.getSelectedIndex()]);
    }

    private static JPanel form(Object... items) {
        var form = new JPanel(new GridLayout(0, 2, 12, 12));
        for (int i = 0; i < items.length; i += 2) {
            var label = new JLabel((String) items[i]);
            var field = (Component) items[i + 1];
            label.setLabelFor(field);
            form.add(label);
            form.add(field);
        }
        return form;
    }

    private static boolean confirm(Component parent, JPanel content, String title) {
        return JOptionPane.showConfirmDialog(parent, content, title,
                JOptionPane.OK_CANCEL_OPTION, JOptionPane.PLAIN_MESSAGE) == JOptionPane.OK_OPTION;
    }
}
