package ui.swing;

import com.lowagie.text.pdf.PdfReader;
import com.lowagie.text.pdf.parser.PdfTextExtractor;
import model.EmploymentHistoryView;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.nio.file.FileAlreadyExistsException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.LocalDate;
import java.util.List;
import java.util.stream.IntStream;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

class EmploymentPdfTest {
    @TempDir
    Path directory;

    @Test
    void exportsCyrillicRecordsAndContinuesOnFollowingPages() throws Exception {
        var records = IntStream.rangeClosed(1, 52)
                .mapToObj(index -> new EmploymentHistoryView.Entry("ООО «Меридиан» " + index, "Инженер",
                        LocalDate.of(1990 + index / 2, 1, 1), null))
                .toList();
        var file = directory.resolve("Трудовая книжка.pdf");
        EmploymentPdf.save(file, new EmploymentHistoryView(326, records), false);

        var reader = new PdfReader(Files.readAllBytes(file));
        try {
            var extraction = new PdfTextExtractor(reader);
            assertTrue(reader.getNumberOfPages() > 1);
            String first = extraction.getTextFromPage(1);
            assertTrue(first.contains("Трудовая книжка"));
            assertTrue(first.contains("27 лет 2 месяца"));
            assertTrue(first.contains("ООО «Меридиан» 1"));
            String last = extraction.getTextFromPage(reader.getNumberOfPages());
            assertTrue(last.contains("Работодатель"));
            assertTrue(last.contains("ООО «Меридиан» 52"));
            assertTrue(last.contains("По настоящее время"));
        } finally {
            reader.close();
        }
    }

    @Test
    void preservesAnExistingFileWithoutOverwriteApproval() throws Exception {
        var file = directory.resolve("employment.pdf");
        Files.writeString(file, "Исходный файл");
        var empty = new EmploymentHistoryView(0, List.of());

        assertThrows(FileAlreadyExistsException.class, () -> EmploymentPdf.save(file, empty, false));
        assertEquals("Исходный файл", Files.readString(file));
        try (var contents = Files.list(directory)) {
            assertEquals(List.of(file), contents.toList());
        }
    }
}
