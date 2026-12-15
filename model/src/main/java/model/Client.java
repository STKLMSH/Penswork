package model;

import model.metadata.Card;

@Card(title = "Клиент")
public final class Client extends User {
    private final String number;
    private final EmployHistory employHistory = new EmployHistory();

    public Client (long id, String login, String fullName, String number) {
        super (id, login, fullName);
        if (!validPassportNumber(number)) {
            throw new IllegalArgumentException("Некорректный номер паспорта");
        }
        this.number = number;
    }

    public static boolean validPassportNumber(String number) {
        return number != null && number.matches("[A-Z]{2}[0-9]{7}|[0-9A-Z]{14}");
    }

    @Override
    public Role getRole() {
        return Role.CLIENT;
    }

    public String getNumber() {
        return number;
    }

    public EmployHistory getEmployHistory() {
        return employHistory;
    }
}
