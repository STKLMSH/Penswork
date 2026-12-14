package server;

import repository.jdbc.JdbcAccounts;

import java.util.Arrays;

public final class AccountSetupMain {

    private AccountSetupMain() {
    }

    public static void main(String[] args) {
        String login = ServerMain.required("PENSWORK_SETUP_LOGIN");
        char[] password = ServerMain.required("PENSWORK_SETUP_PASSWORD").toCharArray();
        try {
            if (password.length < 12) {
                throw new IllegalArgumentException("Укажите пароль длиной от 12 символов");
            }
            var accounts = new JdbcAccounts(ServerMain.database());
            if (!accounts.setPasswordHash(login, PasswordHashes.create(password))) {
                throw new IllegalArgumentException("Учётная запись не найдена: " + login);
            }
            System.out.println("Пароль сохранён для " + login);
        } finally {
            Arrays.fill(password, '\0');
        }
    }
}