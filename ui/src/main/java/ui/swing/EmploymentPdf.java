package ui.swing;

import com.lowagie.text.Document;
import com.lowagie.text.DocumentException;
import com.lowagie.text.Font;
import com.lowagie.text.PageSize;
import com.lowagie.text.Paragraph;
import com.lowagie.text.Phrase;
import com.lowagie.text.pdf.BaseFont;
import com.lowagie.text.pdf.PdfPCell;
import com.lowagie.text.pdf.PdfPTable;
import com.lowagie.text.pdf.PdfWriter;
import model.EmploymentHistoryView;

import java.awt.Color;
import java.io.IOException;
import java.io.OutputStream;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;

final class EmploymentPdf {
    private EmploymentPdf() {
    }

    static void save(Path destination, EmploymentHistoryView history, boolean overwrite) throws IOException {
        Path target = destination.toAbsolutePath();
        Path temporary = Files.createTempFile(target.getParent(), ".penswork-", ".pdf");
        try {
            try (var output = Files.newOutputStream(temporary)) {
                write(output, history);
            }
            if (overwrite) {
                Files.move(temporary, target, StandardCopyOption.REPLACE_EXISTING);
            } else {
                Files.move(temporary, target);
            }
        } finally {
            Files.deleteIfExists(temporary);
        }
    }

    private static void write(OutputStream output, EmploymentHistoryView history) throws IOException {
        try (var source = EmploymentPdf.class.getResourceAsStream("/ui/swing/Roboto.ttf")) {
            if (source == null) {
                throw new IOException("Шрифт недоступен");
            }
            var roboto = BaseFont.createFont("Roboto.ttf", BaseFont.IDENTITY_H, BaseFont.EMBEDDED,
                    false, source.readAllBytes(), null);
            var body = new Font(roboto, 11, Font.NORMAL, SwingStyle.TEXT);
            var heading = new Font(roboto, 23, Font.BOLD, SwingStyle.TEXT);
            var header = new Font(roboto, 11, Font.BOLD, Color.WHITE);
            var document = new Document(PageSize.A4, 42, 42, 46, 46);
            var writer = PdfWriter.getInstance(document, output);
            writer.setCloseStream(false);
            document.addTitle("Трудовая книжка");
            document.open();
            try {
                document.add(new Paragraph("Трудовая книжка", heading));
                var duration = new Paragraph(
                        "Страховой стаж — " + EmploymentPresentation.duration(history.insuranceMonths()), body);
                duration.setSpacingAfter(16);
                document.add(duration);

                if (history.records().isEmpty()) {
                    document.add(new Paragraph("Записей о работе пока нет", body));
                    return;
                }

                var table = new PdfPTable(new float[]{1.1f, 1.4f, .8f, 1.1f});
                table.setWidthPercentage(100);
                table.setHeaderRows(1);
                table.setSplitLate(false);
                for (String column : EmploymentPresentation.HEADERS) {
                    table.addCell(cell(column, header, SwingStyle.PRIMARY));
                }
                for (var entry : history.records()) {
                    for (String value : EmploymentPresentation.columns(entry)) {
                        table.addCell(cell(value, body, Color.WHITE));
                    }
                }
                document.add(table);
            } finally {
                document.close();
            }
        } catch (DocumentException error) {
            throw new IOException("Не удалось сформировать PDF", error);
        }
    }

    private static PdfPCell cell(String text, Font font, Color background) {
        var cell = new PdfPCell(new Phrase(text, font));
        cell.setPadding(9);
        cell.setBackgroundColor(background);
        cell.setBorderColor(SwingStyle.BORDER);
        cell.setBorderWidth(.5f);
        return cell;
    }
}
