import data.EmploymentJson;
import data.EmploymentXml;
import model.Client;
import org.xml.sax.SAXException;
import org.xml.sax.SAXParseException;
import javax.xml.parsers.ParserConfigurationException;
import javax.xml.transform.TransformerException;
import java.io.IOException;
import java.math.BigDecimal;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;

public final class WatchDemo {
    public static void main(String[] args) {
        try {
            run();
        }
        catch (IOException | SAXException | ParserConfigurationException
               | TransformerException | IllegalArgumentException e) {
            System.err.println("Не удалось обработать историю трудовой деятельности " + e.getMessage());
            System.exit(1);
        }
    }

    private static void run()
            throws IOException, SAXException, ParserConfigurationException,
            TransformerException {
        Path directory = Files.createDirectories(Path.of("target"));
        Path source = copyResource("employment.xml", directory);
        Path schema = copyResource("employment.xsd", directory);
        Path stylesheet = copyResource("employment-report.xsl", directory);
        var xml = new EmploymentXml(schema);

        // SAX читает записи и проверяет их по XSD
        var original = xml.read(source);
        System.out.printf("Загружено записей трудовой истории - %d.%n", original.size());

        String employer = "ООО Вектор";
        var summary = xml.summarize(source, employer);
        System.out.printf("Для «%s» найдено %d записей. Сумма месячных окладов — %s BYN.%n",
                employer, summary.count(), summary.total().toPlainString());

        var missing = xml.summarize(source, "Нет такого работодателя");
        System.out.printf(
                "Для отсутствующего работодателя найдено записей — %d, сумма окладов — %s BYN.%n",
                missing.count(), missing.total().toPlainString());

        // Jackson записывает список в JSON и восстанавливает его для сравнения
        Path jsonPath = directory.resolve("employment.json");
        var json = new EmploymentJson();
        json.write(jsonPath, original);
        var restored = json.read(jsonPath);
        if (!original.equals(restored)) {
            throw new IllegalArgumentException("Данные после чтения JSON отличаются от исходных");
        }

        var client = new Client(1, "lab4", "Демонстрационный клиент", "LAB40000000001");
        var history = client.getEmployHistory();
        restored.forEach(r -> history.addRecord(r.employer(), r.position(),
                r.startDate(), r.endDate(), r.monthlySalary()));
        System.out.printf("Из файла %s восстановлено записей — %d. Данные совпадают с исходными.%n",
                jsonPath, history.getRecords().size());

        // DOM меняет оклад в копии XML
        Path updated = directory.resolve("employment-updated.xml");
        xml.updateSalary(source, updated, 1, new BigDecimal("1150.00"));
        var changed = xml.read(updated).stream()
                .filter(r -> r.id() == 1)
                .findFirst()
                .orElseThrow();
        System.out.printf("Оклад в записи №1 изменён на %s BYN. Изменения сохранены в %s.%n",
                changed.monthlySalary().toPlainString(), updated);

        // XSLT преобразует обновлённый XML в HTML-отчёт
        Path report = directory.resolve("employment-report.html");
        xml.writeReport(updated, stylesheet, report);
        System.out.println("Отчёт о трудовой истории сохранён в " + report);

        // Отдельный файл с нулевым окладом для проверки ограничений XSD
        Path invalid = directory.resolve("employment-invalid.xml");
        String badXml = Files.readString(source)
                .replace("monthlySalary=\"900.00\"", "monthlySalary=\"0.00\"");
        Files.writeString(invalid, badXml);

        try {
            xml.validate(invalid);
            throw new IllegalArgumentException("Проверка не отклонила запись с нулевым окладом");
        } catch (SAXParseException expected) {
            System.out.printf("Запись с нулевым окладом отклонена. Строка %d.%n",
                    expected.getLineNumber());
        }
    }

    private static Path copyResource(String name, Path directory) throws IOException {
        String resourcePath = "/" + name;
        Path target = directory.resolve(name);

        try (var source = WatchDemo.class.getResourceAsStream(resourcePath)) {
            if (source == null) {
                throw new IOException("Файл " + name + " не найден");
            }

            Files.copy(source, target, StandardCopyOption.REPLACE_EXISTING);
        }

        return target;
    }
}