package metadata;

import model.Admin;
import model.Client;
import model.PensApp;
import model.PensionType;
import model.metadata.Card;
import model.metadata.CardField;
import org.junit.jupiter.api.Test;

import java.math.BigDecimal;
import java.time.LocalDate;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

public class CardRenderTest {
    private final CardRender renderer = new CardRender();
    private final Client client =
            new Client(1, "demo", "Демонстрационный клиент", "DEMO0000000001");

    @Test
    void rendersClientUsingInheritedGetters() {
        assertEquals("Клиент\nФИО: Демонстрационный клиент\nЛогин: demo",
                renderer.render(client));
    }

    @Test
    void rendersEmploymentInOrderWithOpenEndDate() {
        var record = client.getEmployHistory().addRecord("Demo", "Инженер",
                LocalDate.of(2001, 1, 1), null, new BigDecimal("1000.00"));
        assertEquals("""
         Трудовая запись
         Работодатель: Demo
         Должность: Инженер
         Дата увольнения: —
         Оклад: 1000.00""", renderer.render(record));
    }

    @Test
    void readsActualApplicationStateOnEachRender() {
        var app = new PensApp(1, client, PensionType.STANDARD);
        assertEquals("Пенсионное заявление\nСтатус: QUEUED\nПенсия: —",
                renderer.render(app));
        app.startReview(new Admin(2, "admin", "Демонстрационный администратор"));
        app.approve(new BigDecimal("550.00"));
        assertEquals("Пенсионное заявление\nСтатус: APPROVED\nПенсия: 550.00",
                renderer.render(app));
    }

    @Test
    void rejectsUnannotatedType() {
        var error = assertThrows(IllegalArgumentException.class, () -> renderer.render("текст"));
        assertEquals("Нет @Card у String", error.getMessage());
    }

    @Test
    void rejectsMethodWithParameter() {
        var error = assertThrows(IllegalArgumentException.class,
                () -> renderer.render(new InvalidMethod()));
        assertTrue(error.getMessage().contains("Неверная сигнатура @CardField"));
    }

    @Test
    void rejectsDuplicateFieldOrder() {
        var error = assertThrows(IllegalArgumentException.class,
                () -> renderer.render(new DuplicateOrder()));
        assertEquals("Повторяется порядок поля: 1", error.getMessage());
    }

    @Test
    void preservesCauseWhenGetterFails() {
        var error = assertThrows(IllegalStateException.class,
                () -> renderer.render(new BrokenGetter()));
        assertEquals("Не удалось прочитать value", error.getMessage());
        assertEquals("Источник недоступен", error.getCause().getMessage());
    }

    @Card(title = "Ошибочный метод")
    public static class InvalidMethod {
        @CardField(label = "Значение", order = 1)
        public String value(String argument) {
            return argument;
        }
    }

    @Card(title = "Повтор порядка")
    public static class DuplicateOrder {
        @CardField(label = "Первое", order = 1)
        public String first() {
            return "A";
        }
        @CardField(label = "Второе", order = 1)
        public String second() {
            return "B";
        }
    }

    @Card(title = "Ошибка чтения")
    public static class BrokenGetter {
        @CardField(label = "Значение", order = 1)
        public String value() {
            throw new IllegalArgumentException("Источник недоступен");
        }
    }
}


