package bootstrap;

import model.Admin;
import model.Client;

import java.math.BigDecimal;
import java.time.LocalDate;

record DemoUsers(Client client, Admin admin) {
    static DemoUsers create() {
        var client = new Client(1, "@sunboy", "Геннадий Герасимович", "3010160A001PB1");
        client.getEmployHistory().addRecord("ООО Тмыв", "Продавец-консультант",
                LocalDate.of(1999, 5, 24), LocalDate.of(2009, 6, 7),
                new BigDecimal("1000"));
        client.getEmployHistory().addRecord("ООО Греб", "Старший продавец-консультант",
                LocalDate.of(2009, 9, 11), null, new BigDecimal("2000.00"));
        var admin = new Admin(100, "admin", "Владимир Владимирович");
        return new DemoUsers(client, admin);
    }
}