package com.example.todoapp;

import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.util.List;

import org.apache.poi.ss.usermodel.BorderStyle;
import org.apache.poi.ss.usermodel.FillPatternType;
import org.apache.poi.ss.usermodel.VerticalAlignment;
import org.apache.poi.ss.util.CellRangeAddress;
import org.apache.poi.xssf.usermodel.XSSFCellStyle;
import org.apache.poi.xssf.usermodel.XSSFColor;
import org.apache.poi.xssf.usermodel.XSSFWorkbook;
import org.springframework.core.io.ClassPathResource;
import org.springframework.stereotype.Service;

import com.itextpdf.io.font.PdfEncodings;
import com.itextpdf.kernel.colors.DeviceRgb;
import com.itextpdf.kernel.font.PdfFont;
import com.itextpdf.kernel.font.PdfFontFactory;
import com.itextpdf.kernel.geom.PageSize;
import com.itextpdf.kernel.pdf.PdfDocument;
import com.itextpdf.kernel.pdf.PdfWriter;
import com.itextpdf.layout.Document;
import com.itextpdf.layout.borders.SolidBorder;
import com.itextpdf.layout.element.Cell;
import com.itextpdf.layout.element.Paragraph;
import com.itextpdf.layout.element.Table;
import com.itextpdf.layout.properties.UnitValue;

@Service
public class TodoExportService {
    private static final String[] HEADERS = {"やること", "ジャンル", "優先度", "期限", "状態"};
    private static final String FONT_PATH = "static/fonts/zen-maru-gothic/ZenMaruGothic-Regular.ttf";
    private static final DeviceRgb PLUM = new DeviceRgb(80, 53, 81);
    private static final DeviceRgb LAVENDER = new DeviceRgb(233, 217, 242);
    private static final DeviceRgb SAGE = new DeviceRgb(241, 244, 235);
    private static final DeviceRgb LINE = new DeviceRgb(223, 210, 227);

    public byte[] exportExcel(List<Todo> todos) throws IOException {
        try (var workbook = new XSSFWorkbook(); var output = new ByteArrayOutputStream()) {
            var sheet = workbook.createSheet("やること一覧");
            var font = workbook.createFont();
            font.setFontName("Meiryo");
            font.setFontHeightInPoints((short) 11);
            var bodyStyle = workbook.createCellStyle();
            bodyStyle.setFont(font);
            bodyStyle.setWrapText(true);
            bodyStyle.setVerticalAlignment(VerticalAlignment.TOP);
            bodyStyle.setBorderBottom(BorderStyle.HAIR);
            var headerStyle = workbook.createCellStyle();
            headerStyle.cloneStyleFrom(bodyStyle);
            var headerFont = workbook.createFont();
            headerFont.setFontName("Meiryo");
            headerFont.setFontHeightInPoints((short) 11);
            headerFont.setBold(true);
            headerStyle.setFont(headerFont);
            headerStyle.setFillForegroundColor(new XSSFColor(new byte[] {(byte) 233, (byte) 217, (byte) 242}, null));
            headerStyle.setFillPattern(FillPatternType.SOLID_FOREGROUND);
            XSSFCellStyle dateStyle = workbook.createCellStyle();
            dateStyle.cloneStyleFrom(bodyStyle);
            dateStyle.setDataFormat(workbook.createDataFormat().getFormat("yyyy-mm-dd"));

            // Calculate widths without AWT so exporting also works in the headless Docker image.
            int titleWidth = Math.max(32, Math.min(60, todos.stream()
                    .mapToInt(todo -> displayWidth(text(todo.getTitle()))).max().orElse(0) + 2));
            int[] widths = {titleWidth, 24, 10, 16, 12};
            for (int col = 0; col < HEADERS.length; col++) {
                sheet.setColumnWidth(col, widths[col] * 256);
            }
            var header = sheet.createRow(0);
            header.setHeightInPoints(28);
            for (int col = 0; col < HEADERS.length; col++) {
                var cell = header.createCell(col);
                cell.setCellValue(HEADERS[col]);
                cell.setCellStyle(headerStyle);
            }
            for (Todo todo : todos) {
                var row = sheet.createRow(sheet.getLastRowNum() + 1);
                String[] values = values(todo);
                int lines = 1;
                for (int col = 0; col < values.length; col++) {
                    var cell = row.createCell(col);
                    cell.setCellStyle(bodyStyle);
                    // Values are text, never executable spreadsheet formulas.
                    cell.setCellValue(values[col]);
                    if (col == 3 && todo.getDueDate() != null) {
                        cell.setCellValue(todo.getDueDate().atStartOfDay());
                        cell.setCellStyle(dateStyle);
                    }
                    lines = Math.max(lines, wrappedLines(values[col], widths[col] - 2));
                }
                row.setHeightInPoints(Math.min(409, lines * 18 + 8));
            }
            sheet.createFreezePane(0, 1);
            sheet.setAutoFilter(new CellRangeAddress(0, sheet.getLastRowNum(), 0, HEADERS.length - 1));
            sheet.setRepeatingRows(new CellRangeAddress(0, 0, -1, -1));
            sheet.getPrintSetup().setLandscape(true);
            sheet.setFitToPage(true);
            sheet.getPrintSetup().setFitWidth((short) 1);
            sheet.getPrintSetup().setFitHeight((short) 0);
            workbook.write(output);
            return output.toByteArray();
        }
    }

    public byte[] exportPdf(List<Todo> todos) throws IOException {
        byte[] fontBytes;
        try (var stream = new ClassPathResource(FONT_PATH).getInputStream()) {
            fontBytes = stream.readAllBytes();
        }
        var output = new ByteArrayOutputStream();
        try (var pdf = new PdfDocument(new PdfWriter(output));
                var document = new Document(pdf, PageSize.A4)) {
            PdfFont font = PdfFontFactory.createFont(fontBytes, PdfEncodings.IDENTITY_H,
                    PdfFontFactory.EmbeddingStrategy.FORCE_EMBEDDED);
            document.setFont(font).setFontSize(10).setFontColor(PLUM);
            document.setMargins(32, 32, 32, 32);
            document.add(new Paragraph("やること一覧").setFontSize(20).setMarginBottom(6));
            document.add(new Paragraph(todos.size() + "件").setMarginBottom(16));
            var table = new Table(UnitValue.createPercentArray(new float[] {42, 23, 9, 16, 10}))
                    .useAllAvailableWidth().setFixedLayout();
            for (String header : HEADERS) {
                table.addHeaderCell(new Cell().add(new Paragraph(header))
                        .setBackgroundColor(LAVENDER).setPadding(7).setBorder(new SolidBorder(LINE, 0.5f)));
            }
            for (int index = 0; index < todos.size(); index++) {
                for (String value : values(todos.get(index))) {
                    Cell cell = new Cell().add(new Paragraph(value)).setPadding(7)
                            .setKeepTogether(true).setBorder(new SolidBorder(LINE, 0.5f));
                    if (index % 2 == 1) cell.setBackgroundColor(SAGE);
                    table.addCell(cell);
                }
            }
            document.add(table);
            if (todos.isEmpty()) {
                document.add(new Paragraph("条件に一致するやることはありません。"));
            }
        }
        return output.toByteArray();
    }

    private static String[] values(Todo todo) {
        return new String[] {text(todo.getTitle()), text(todo.getCategory()),
                Integer.valueOf(1).equals(todo.getPriority()) ? "高"
                        : (Integer.valueOf(2).equals(todo.getPriority()) ? "中" : "低"),
                todo.getDueDate() == null ? "" : todo.getDueDate().toString(),
                Boolean.TRUE.equals(todo.getCompleted()) ? "完了" : "未完了"};
    }

    private static String text(String value) {
        return value == null ? "" : value;
    }

    private static int displayWidth(String value) {
        return value.codePoints().map(code -> code < 128 ? 1 : 2).sum();
    }

    private static int wrappedLines(String value, int width) {
        return value.lines().mapToInt(line -> Math.max(1,
                (displayWidth(line) + width - 1) / width)).sum();
    }
}
