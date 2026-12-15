package ui.swing;

import model.Portal.Registration;
import model.Role;

import javax.swing.*;
import java.awt.*;
import java.util.Arrays;
import java.util.function.BiConsumer;

import static ui.swing.SwingStyle.*;

final class AuthPanel extends JPanel {
    private static final String SIGN_IN = "sign-in";
    private static final String ACCOUNT_TYPE = "account-type";
    private static final String PROFILE = "profile";

    private final CardLayout cards = new CardLayout();
    private final JPanel screens = new JPanel(cards);
    private final JTextField email = loginField("Электронная почта");
    private final JPasswordField password = passwordField("Введите пароль");
    private final JButton submit = button("Войти", true);
    private final JButton registrationLink = link("Регистрация", PRIMARY);
    private final JLabel message = label(" ", 15, Font.PLAIN, PROBLEM);

    private final JTextField firstName = loginField("Имя");
    private final JTextField lastName = loginField("Фамилия");
    private final JTextField registrationEmail = loginField("Электронная почта");
    private final JTextField passport = loginField("Номер паспорта");
    private final JTextField organization = loginField("Название организации");
    private final JPasswordField registrationPassword = passwordField("Введите пароль");
    private final JPasswordField confirmation = passwordField("Повторите пароль");
    private final JButton register = button("Зарегистрироваться", true);
    private final JButton back = link("Назад", MUTED);
    private final JLabel registrationMessage = label(" ", 15, Font.PLAIN, PROBLEM);
    private final JPanel organizationRow = transparent(new BorderLayout());
    private Role role;

    AuthPanel(BiConsumer<String, char[]> authenticate, BiConsumer<Registration, char[]> createAccount) {
        super(new BorderLayout());
        screens.add(centered(signInForm(authenticate)), SIGN_IN);
        screens.add(centered(typeForm()), ACCOUNT_TYPE);
        screens.add(centered(registrationForm(createAccount)), PROFILE);
        add(screens);
    }

    private JPanel signInForm(BiConsumer<String, char[]> authenticate) {
        var form = form("Войти");
        addField(form, email);
        addField(form, password);
        addField(form, submit);
        registrationLink.addActionListener(event -> cards.show(screens, ACCOUNT_TYPE));
        form.add(accountLine("Нет аккаунта?", registrationLink));
        message.setAlignmentX(CENTER_ALIGNMENT);
        form.add(message);

        submit.addActionListener(event -> {
            String address = email.getText().strip();
            char[] secret = password.getPassword();
            if (address.isEmpty() || secret.length == 0) {
                Arrays.fill(secret, '\0');
                displayMessage("Введите почту и пароль", PROBLEM);
                return;
            }
            password.setText("");
            displayMessage("Подключаемся к серверу…", MUTED);
            setBusy(true);
            authenticate.accept(address, secret);
        });
        email.addActionListener(event -> submit.doClick());
        password.addActionListener(event -> submit.doClick());
        return form;
    }

    private JPanel typeForm() {
        var form = form("Регистрация");
        var caption = label("Выбери тип аккаунта", 17, Font.PLAIN, MUTED);
        caption.setAlignmentX(CENTER_ALIGNMENT);
        form.add(caption);
        form.add(Box.createVerticalStrut(18));
        var options = transparent(new GridLayout(1, 2, 12, 0));
        options.add(accountType("Физическое лицо", "person.png", Role.CLIENT));
        options.add(accountType("Юридическое лицо", "company.png", Role.EMPLOYER));
        options.setPreferredSize(new Dimension(400, 112));
        addField(form, options);
        var loginLink = link("Войти", PRIMARY);
        loginLink.addActionListener(event -> showLogin());
        form.add(accountLine("Есть аккаунт?", loginLink));
        return form;
    }

    private JButton accountType(String title, String iconFile, Role selectedRole) {
        var choice = button(title, false);
        var icon = AuthPanel.class.getResource(iconFile);
        if (icon != null) {
            choice.setIcon(new ImageIcon(icon));
        }
        choice.setVerticalTextPosition(SwingConstants.BOTTOM);
        choice.setHorizontalTextPosition(SwingConstants.CENTER);
        choice.setIconTextGap(10);
        choice.addActionListener(event -> {
            role = selectedRole;
            organizationRow.setVisible(role == Role.EMPLOYER);
            registrationMessage.setText(" ");
            cards.show(screens, PROFILE);
            SwingUtilities.invokeLater(firstName::requestFocusInWindow);
        });
        return choice;
    }

    private JPanel registrationForm(BiConsumer<Registration, char[]> createAccount) {
        var form = form("Регистрация");
        var names = transparent(new GridLayout(1, 2, 12, 0));
        names.add(firstName);
        names.add(lastName);
        names.setPreferredSize(new Dimension(400, 56));
        addField(form, names);
        addField(form, registrationEmail);
        addField(form, passport);
        organizationRow.add(organization, BorderLayout.CENTER);
        organizationRow.add(Box.createVerticalStrut(16), BorderLayout.SOUTH);
        fillRow(organizationRow);
        form.add(organizationRow);
        addField(form, registrationPassword);
        addField(form, confirmation);
        addField(form, register);
        registrationMessage.setAlignmentX(CENTER_ALIGNMENT);
        form.add(registrationMessage);
        back.addActionListener(event -> {
            clearRegistrationPasswords();
            cards.show(screens, ACCOUNT_TYPE);
        });
        form.add(accountLine("", back));
        register.addActionListener(event -> createAccount(createAccount));
        return form;
    }

    private void createAccount(BiConsumer<Registration, char[]> createAccount) {
        char[] secret = registrationPassword.getPassword();
        char[] repeated = confirmation.getPassword();
        boolean equal = Arrays.equals(secret, repeated);
        Arrays.fill(repeated, '\0');
        clearRegistrationPasswords();
        if (!equal || secret.length < Registration.MIN_PASSWORD_LENGTH
                || secret.length > Registration.MAX_PASSWORD_LENGTH) {
            Arrays.fill(secret, '\0');
            registrationError(equal ? "Пароль должен содержать от 12 до 100 символов" : "Пароли различаются");
            return;
        }
        register.setEnabled(false);
        back.setEnabled(false);
        registrationMessage.setForeground(MUTED);
        registrationMessage.setText("Создаём аккаунт…");
        createAccount.accept(new Registration(registrationEmail.getText(), firstName.getText(), lastName.getText(),
                role, passport.getText(), role == Role.EMPLOYER ? organization.getText() : null), secret);
    }

    private void clearRegistrationPasswords() {
        registrationPassword.setText("");
        confirmation.setText("");
    }

    void registrationError(String text) {
        register.setEnabled(true);
        back.setEnabled(true);
        registrationMessage.setForeground(PROBLEM);
        registrationMessage.setText(text);
    }

    void registered(String address) {
        for (var field : new JTextField[]{firstName, lastName, registrationEmail, passport, organization}) {
            field.setText("");
        }
        registrationError(" ");
        email.setText(address.strip());
        reset(null);
        displayMessage("Аккаунт создан. Войдите в систему.", SUCCESS);
    }

    void reset(String text) {
        password.setText("");
        setBusy(false);
        displayMessage(text, PROBLEM);
        showLogin();
    }

    private void setBusy(boolean busy) {
        email.setEnabled(!busy);
        password.setEnabled(!busy);
        submit.setEnabled(!busy);
        registrationLink.setEnabled(!busy);
    }

    private void displayMessage(String text, Color color) {
        message.setText(text == null || text.isBlank() ? " " : text);
        message.setForeground(color);
    }

    private void showLogin() {
        cards.show(screens, SIGN_IN);
        SwingUtilities.invokeLater(email::requestFocusInWindow);
    }

    private static JScrollPane centered(JPanel form) {
        var background = gradient(new GridBagLayout());
        background.setBorder(BorderFactory.createEmptyBorder(24, 24, 24, 24));
        background.add(form);
        var scroll = new JScrollPane(background);
        scroll.setBorder(null);
        scroll.getVerticalScrollBar().setUnitIncrement(24);
        return scroll;
    }

    private static JPanel form(String heading) {
        var form = card(null, Color.WHITE, 32);
        form.setLayout(new BoxLayout(form, BoxLayout.Y_AXIS));
        var title = label(heading, 40, Font.BOLD, TEXT);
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
        if (!caption.isBlank()) row.add(label(caption, 16, Font.PLAIN, MUTED));
        row.add(action);
        return row;
    }
}
