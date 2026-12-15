package ui.swing;

import javax.swing.*;
import java.awt.*;
import java.util.Arrays;
import java.util.function.BiConsumer;

import static ui.swing.SwingStyle.*;

final class AuthPanel extends JPanel {
    private final JPanel screens = new JPanel(new CardLayout());
    private final JTextField login = loginField("Введите логин");
    private final JPasswordField password = passwordField("Введите пароль");
    private final JButton submit = button("Войти", true);
    private final JButton registrationLink = link("Регистрация", PRIMARY);
    private final JLabel message = label(" ", 15, Font.PLAIN, PROBLEM);

    AuthPanel(BiConsumer<String, char[]> authenticate) {
        super(new BorderLayout());
        var loginForm = form("Войти");
        addField(loginForm, login);
        addField(loginForm, password);
        addField(loginForm, submit);
        registrationLink.addActionListener(event -> show("registration"));
        loginForm.add(accountLine("Нет аккаунта?", registrationLink));
        message.setAlignmentX(CENTER_ALIGNMENT);
        loginForm.add(message);

        var registrationForm = form("Регистрация");
        addField(registrationForm, loginField("Введите логин"));
        addField(registrationForm, passwordField("Введите пароль"));
        addField(registrationForm, passwordField("Повторите пароль"));
        var register = button("Зарегистрироваться", true);
        register.setEnabled(false);
        addField(registrationForm, register);
        var unavailable = label("Регистрация пока недоступна на сервере", 15, Font.PLAIN, MUTED);
        unavailable.setAlignmentX(CENTER_ALIGNMENT);
        registrationForm.add(unavailable);
        var loginLink = link("Войти", PRIMARY);
        loginLink.addActionListener(event -> show("login"));
        registrationForm.add(accountLine("Есть аккаунт?", loginLink));

        screens.add(centered(loginForm), "login");
        screens.add(centered(registrationForm), "registration");
        add(screens);

        submit.addActionListener(event -> {
            String username = login.getText().strip();
            char[] secret = password.getPassword();
            if (username.isEmpty() || secret.length == 0) {
                Arrays.fill(secret, '\0');
                displayMessage("Введите логин и пароль", PROBLEM);
                return;
            }
            password.setText("");
            displayMessage("Подключаемся к серверу…", MUTED);
            setBusy(true);
            authenticate.accept(username, secret);
        });
        login.addActionListener(event -> submit.doClick());
        password.addActionListener(event -> submit.doClick());
    }

    void reset(String text) {
        password.setText("");
        setBusy(false);
        displayMessage(text, PROBLEM);
        show("login");
    }

    private void setBusy(boolean busy) {
        login.setEnabled(!busy);
        password.setEnabled(!busy);
        submit.setEnabled(!busy);
        registrationLink.setEnabled(!busy);
    }

    private void displayMessage(String text, Color color) {
        message.setText(text == null || text.isBlank() ? " " : text);
        message.setForeground(color);
    }

    private void show(String name) {
        ((CardLayout) screens.getLayout()).show(screens, name);
        if ("login".equals(name)) {
            SwingUtilities.invokeLater(login::requestFocusInWindow);
        }
    }

    private static JPanel centered(JPanel form) {
        var background = gradient(new GridBagLayout());
        background.setBorder(BorderFactory.createEmptyBorder(24, 24, 24, 24));
        background.add(form);
        return background;
    }

    private static JPanel form(String heading) {
        var form = card(null, Color.WHITE, 40);
        form.setLayout(new BoxLayout(form, BoxLayout.Y_AXIS));
        var title = label(heading, 42, Font.BOLD, TEXT);
        title.setAlignmentX(CENTER_ALIGNMENT);
        form.add(title);
        form.add(Box.createVerticalStrut(24));
        return form;
    }

    private static void addField(JPanel form, JComponent field) {
        if (field instanceof JButton) {
            field.setPreferredSize(new Dimension(400, 56));
        }
        fillRow(field);
        form.add(field);
        form.add(Box.createVerticalStrut(16));
    }

    private static JPanel accountLine(String caption, JButton action) {
        var row = transparent(new FlowLayout(FlowLayout.CENTER, 4, 0));
        row.add(label(caption, 16, Font.PLAIN, MUTED));
        row.add(action);
        return row;
    }
}
