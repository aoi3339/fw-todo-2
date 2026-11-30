package com.example.todoapp;

import java.io.ByteArrayInputStream;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.LocalDate;
import java.util.List;
import java.util.stream.IntStream;

import org.apache.poi.ss.usermodel.CellType;
import org.apache.poi.xssf.usermodel.XSSFWorkbook;
import org.junit.jupiter.api.Test;

import com.itextpdf.kernel.pdf.PdfDocument;
import com.itextpdf.kernel.pdf.PdfReader;
import com.itextpdf.kernel.pdf.canvas.parser.PdfTextExtractor;

import static org.junit.jupiter.api.Assertions.*;

class TodoExportServiceTests {
    private final TodoExportService service = new TodoExportService();

    @Test
    void excelKeepsJapaneseDatesAndFormulaLikeTitlesAsText() throws Exception {
        Todo first = todo("=1+1 日本語の課題", false);
        Todo second = todo("完了した課題", true);
        second.setDueDate(null);
        byte[] bytes = service.exportExcel(List.of(first, second));
        try (var workbook = new XSSFWorkbook(new ByteArrayInputStream(bytes))) {
            var sheet = workbook.getSheetAt(0);
            assertEquals("やること", sheet.getRow(0).getCell(0).getStringCellValue());
            assertEquals(first.getTitle(), sheet.getRow(1).getCell(0).getStringCellValue());
            assertEquals(CellType.STRING, sheet.getRow(1).getCell(0).getCellType());
            assertEquals(first.getDueDate(), sheet.getRow(1).getCell(3).getLocalDateTimeCellValue().toLocalDate());
            assertEquals("yyyy-mm-dd", sheet.getRow(1).getCell(3).getCellStyle().getDataFormatString());
            assertEquals("未完了", sheet.getRow(1).getCell(4).getStringCellValue());
            assertEquals("", sheet.getRow(2).getCell(3).getStringCellValue());
            assertEquals("完了", sheet.getRow(2).getCell(4).getStringCellValue());
            assertTrue(sheet.getRow(0).getCell(0).getCellStyle().getFont().getBold());
        }
    }

    @Test
    void pdfEmbedsJapaneseFontAndKeepsAllRowsAcrossPages() throws Exception {
        var todos = IntStream.rangeClosed(1, 80)
                .mapToObj(index -> todo("課題" + index + "：日本語の長いタイトルを折り返して確認します。".repeat(5), index % 2 == 0))
                .toList();
        byte[] bytes = service.exportPdf(todos);
        try (var pdf = new PdfDocument(new PdfReader(new ByteArrayInputStream(bytes)))) {
            assertTrue(pdf.getNumberOfPages() > 1);
            StringBuilder text = new StringBuilder();
            for (int page = 1; page <= pdf.getNumberOfPages(); page++) {
                String pageText = PdfTextExtractor.getTextFromPage(pdf.getPage(page));
                assertTrue(pageText.contains("ジャンル"), "Table header must repeat on page " + page);
                text.append(pageText);
            }
            assertTrue(text.toString().contains("やること一覧"));
            assertTrue(text.toString().contains("課題1："));
            assertTrue(text.toString().contains("課題80："));
        }
        Path directory = Path.of("target", "test-exports");
        Files.createDirectories(directory);
        Files.write(directory.resolve("todos-multipage.pdf"), bytes);
        Files.write(directory.resolve("todos-sample.pdf"), service.exportPdf(todos.subList(0, 3)));
        Files.write(directory.resolve("todos-sample.xlsx"), service.exportExcel(todos.subList(0, 3)));
    }

    @Test
    void emptyResultsStillProduceValidFiles() throws Exception {
        try (var workbook = new XSSFWorkbook(new ByteArrayInputStream(service.exportExcel(List.of())))) {
            assertEquals(0, workbook.getSheetAt(0).getLastRowNum());
        }
        try (var pdf = new PdfDocument(new PdfReader(new ByteArrayInputStream(service.exportPdf(List.of()))))) {
            assertTrue(PdfTextExtractor.getTextFromPage(pdf.getPage(1)).contains("条件に一致するやることはありません。"));
        }
    }

    private Todo todo(String title, boolean completed) {
        var todo = new Todo();
        todo.setTitle(title);
        todo.setCategory("プログラミング");
        todo.setPriority(1);
        todo.setDueDate(LocalDate.of(2026, 12, 15));
        todo.setCompleted(completed);
        return todo;
    }
}
