package ru.mivlgu.terekhov.autoparts.shop;

import java.io.*;
import java.nio.file.*;
import java.util.ArrayList;
import java.util.List;
import java.util.stream.Stream;
import org.apache.pdfbox.pdmodel.*;
import org.apache.pdfbox.pdmodel.common.PDRectangle;
import org.apache.pdfbox.pdmodel.font.PDType0Font;
import org.apache.poi.ss.usermodel.*;
import org.apache.poi.xssf.usermodel.XSSFWorkbook;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;

@Component
class ReportExporter {
    private final String customFont;

    ReportExporter(@Value("${shop.pdf-font:}") String customFont) {
        this.customFont = customFont;
    }

    byte[] xlsx(ReportService.Report report) throws IOException {
        try (var book = new XSSFWorkbook(); var bytes = new ByteArrayOutputStream()) {
            CellStyle heading = book.createCellStyle();
            Font font = book.createFont();
            font.setBold(true);
            heading.setFont(font);
            CellStyle moneyStyle = book.createCellStyle();
            moneyStyle.setDataFormat(book.createDataFormat().getFormat("#,##0.00"));
            for (var table : report.tables()) {
                var sheet = book.createSheet(table.title());
                sheet.createRow(0).createCell(0).setCellValue(summary(report));
                var header = sheet.createRow(2);
                List<String> columnNames = columns(table);
                for (int i = 0; i < columnNames.size(); i++) {
                    var cell = header.createCell(i);
                    cell.setCellValue(columnNames.get(i));
                    cell.setCellStyle(heading);
                }
                int index = 3;
                for (var row : table.rows()) {
                    var line = sheet.createRow(index++);
                    line.createCell(0).setCellValue(row.sku());
                    line.createCell(1).setCellValue(row.name() + (row.archived() ? " (архив)" : ""));
                    line.createCell(2).setCellValue(row.quantity());
                    if (table.showAmount()) {
                        var money = line.createCell(3);
                        money.setCellValue(row.amount().doubleValue());
                        money.setCellStyle(moneyStyle);
                    }
                }
                sheet.setColumnWidth(0, 20 * 256);
                sheet.setColumnWidth(1, 65 * 256);
                sheet.setColumnWidth(2, 14 * 256);
                sheet.setColumnWidth(3, 19 * 256);
                sheet.createFreezePane(0, 3);
            }
            book.write(bytes);
            return bytes.toByteArray();
        }
    }

    byte[] pdf(ReportService.Report report) throws IOException {
        try (var document = new PDDocument(); var bytes = new ByteArrayOutputStream()) {
            PDType0Font font = PDType0Font.load(document, locateFont().toFile());
            for (var table : report.tables()) {
                writeTable(document, font, report, table);
            }
            document.save(bytes);
            return bytes.toByteArray();
        }
    }

    private void writeTable(PDDocument doc, PDType0Font font, ReportService.Report report,
                            ReportService.Table table) throws IOException {
        List<List<String>> wrapped = new ArrayList<>();
        for (var row : table.rows()) {
            wrapped.add(wrap(font, row.name() + (row.archived() ? " (архив)" : ""), 240));
        }
        int index = 0;
        do {
            PDPage page = new PDPage(PDRectangle.A4);
            doc.addPage(page);
            try (var content = new PDPageContentStream(doc, page)) {
                line(content, font, 36, 795, table.title(), 18);
                line(content, font, 36, 773, summary(report), 8);
                writeColumns(content, font, columns(table), 746);
                line(content, font, 528, 32, Integer.toString(doc.getNumberOfPages()), 9);
                float y = 723;
                if (table.rows().isEmpty()) {
                    line(content, font, 36, y, "По выбранным параметрам данных нет", 10);
                }
                while (index < table.rows().size()) {
                    List<String> names = wrapped.get(index);
                    float height = Math.max(19, names.size() * 12 + 5);
                    if (y - height < 55) {
                        break;
                    }
                    var row = table.rows().get(index++);
                    line(content, font, 36, y, row.sku(), 9);
                    for (int i = 0; i < names.size(); i++) {
                        line(content, font, 172, y - i * 12, names.get(i), 9);
                    }
                    line(content, font, 418, y, Long.toString(row.quantity()), 9);
                    if (table.showAmount()) {
                        line(content, font, 475, y, row.amount().toPlainString(), 9);
                    }
                    y -= height;
                }
            }
        } while (index < table.rows().size());
    }

    private void writeColumns(PDPageContentStream content, PDType0Font font, List<String> names, float y)
            throws IOException {
        int[] positions = {36, 172, 418, 475};
        for (int i = 0; i < names.size(); i++) {
            line(content, font, positions[i], y, names.get(i), 9);
        }
    }

    private List<String> columns(ReportService.Table table) {
        return table.showAmount() ? List.of("Артикул", "Товар", "Кол-во", "Сумма, ₽")
                : List.of("Артикул", "Товар", "Кол-во");
    }

    private List<String> wrap(PDType0Font font, String input, float width) throws IOException {
        String safe = printable(font, input);
        List<String> lines = new ArrayList<>();
        while (font.getStringWidth(safe) * 9 / 1000 > width) {
            int end = safe.offsetByCodePoints(safe.length(), -1);
            while (font.getStringWidth(safe.substring(0, end)) * 9 / 1000 > width) {
                end = safe.offsetByCodePoints(end, -1);
            }
            int space = safe.lastIndexOf(' ', end);
            int split = space > 0 ? space : end;
            lines.add(safe.substring(0, split));
            safe = safe.substring(split).stripLeading();
        }
        lines.add(safe);
        return lines;
    }

    private String printable(PDType0Font font, String value) {
        StringBuilder text = new StringBuilder();
        value.codePoints().forEach(cp -> {
            String glyph = new String(Character.toChars(cp));
            try {
                font.getStringWidth(glyph);
                text.append(glyph);
            } catch (IllegalArgumentException | IOException e) {
                text.append('?');
            }
        });
        return text.toString();
    }

    private void line(PDPageContentStream stream, PDType0Font font, float x, float y, String value, int size)
            throws IOException {
        stream.beginText();
        stream.setFont(font, size);
        stream.newLineAtOffset(x, y);
        stream.showText(printable(font, value));
        stream.endText();
    }

    private Path locateFont() throws IOException {
        if (!customFont.isBlank()) {
            Path font = Path.of(customFont);
            if (!Files.isRegularFile(font)) {
                throw new IOException("Файл шрифта SHOP_PDF_FONT не найден");
            }
            return font;
        }
        Path windows = Path.of(System.getenv().getOrDefault("WINDIR", "C:/Windows"), "Fonts", "arial.ttf");
        return Stream.of(windows, Path.of("/usr/share/fonts/truetype/dejavu/DejaVuSans.ttf"),
                        Path.of("/System/Library/Fonts/Supplemental/Arial.ttf"))
                .filter(Files::isRegularFile).findFirst()
                .orElseThrow(() -> new IOException("Укажите TTF-шрифт с кириллицей в SHOP_PDF_FONT"));
    }

    private String summary(ReportService.Report report) {
        var f = report.filters();
        return "Продажи: %s — %s. Остатки на: %s. Время: Москва".formatted(f.from(), f.to(), f.asOf());
    }
}

