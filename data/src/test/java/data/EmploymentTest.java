package data;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.xml.sax.SAXParseException;
import java.math.BigDecimal;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Objects;

import static org.junit.jupiter.api.Assertions.*;

class EmploymentTest {
    @TempDir
    Path directory;

    @Test
    void preservesXmlRecordsAfterJsonRoundTrip() throws Exception {
        var xml = new EmploymentXml(copyResource("employment.xsd"));
        var original = xml.read(copyResource("employment.xml"));
        var json = new EmploymentJson();
        Path file = directory.resolve("employment.json");
        json.write(file, original);
        var restored = json.read(file);
        assertEquals(15, restored.size());
        assertEquals(original, restored);
        assertNull(restored.getLast().endDate());
    }

    @Test
    void updatesSalaryInCopyAndBuildsReport() throws Exception {
        int recordId = 1;
        var salary = new BigDecimal("1150.00");
        var xml = new EmploymentXml(copyResource("employment.xsd"));
        Path original = copyResource("employment.xml");
        Path updated = directory.resolve("employment-updated.xml");
        Path report = directory.resolve("employment-report.html");

        xml.updateSalary(original, updated, recordId, salary);
        xml.writeReport(updated, copyResource("employment-report.xsl"), report);

        var before = xml.read(original);
        var after = xml.read(updated);
        var changed = after.stream().filter(record -> record.id() == recordId)
                .findFirst().orElseThrow();
        assertEquals(new BigDecimal("900.00"), before.getFirst().monthlySalary());
        assertEquals(salary, changed.monthlySalary());
        assertEquals(before.subList(1, before.size()), after.subList(1, after.size()));
        assertTrue(Files.readString(report).contains(salary.toPlainString()));
    }

    @ParameterizedTest
    @CsvSource(value = {
            "monthlySalary=\"900.00\"|monthlySalary=\"0.00\"",
            "id=\"2\"|id=\"1\""
    }, delimiter = '|')
    void rejectsInvalidXml(String before, String after) throws Exception {
        var xml = new EmploymentXml(copyResource("employment.xsd"));
        var original = Files.readString(copyResource("employment.xml"));
        Path invalid = directory.resolve("employment-invalid.xml");
        Files.writeString(invalid, original.replace(before, after));

        assertThrows(SAXParseException.class, () -> xml.validate(invalid));
    }

    private Path copyResource(String name) throws Exception {
        Path file = directory.resolve(name);
        try (var source = getClass().getResourceAsStream("/" + name)) {
            Files.copy(Objects.requireNonNull(source, name), file);
        }
        return file;
    }
}
