import metadata.CardRender;
import model.Admin;
import model.Client;
import model.PensApp;
import model.PensionType;

import java.math.BigDecimal;
import java.time.LocalDate;

public final class CardDemo {
    public static void main(String[] args) {
        var client = new Client(1, "demo", "Демонстрационный клиент", "DEMO0000000001");
        var record = client.getEmployHistory().addRecord("Demo", "Инженер",
                LocalDate.of(2001, 1, 1), null, new BigDecimal("1000.00"));
        var application = new PensApp(1, client, PensionType.STANDARD);
        var renderer = new CardRender();
        String clientCard = renderer.render(client);
        System.out.println(clientCard);
        System.out.println();
        System.out.println(renderer.render(record));
        System.out.println();
        application.startReview(new Admin(2, "admin", "Демонстрационный администратор"));
        application.approve(new BigDecimal("550.00"));
        System.out.println(renderer.render(application));
        System.out.println();
        String direct = directClientCard(client);
        System.out.println("Прямые вызовы дают тот же результат: "
                + (clientCard.equals(direct) ? "да" : "нет"));
    }

    private static String directClientCard(Client client) {
        return "Клиент\nФИО: " + client.getFullName() + "\nЛогин: " + client.getLogin();
    }
}
