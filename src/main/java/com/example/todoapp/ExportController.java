package com.example.todoapp;

import java.io.IOException;
import java.time.LocalDate;
import java.time.ZoneId;

import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

@RestController
public class ExportController {
    private final TodoService todoService;
    private final TodoExportService exportService;

    public ExportController(TodoService todoService, TodoExportService exportService) {
        this.todoService = todoService;
        this.exportService = exportService;
    }

    @GetMapping("/export/excel")
    public ResponseEntity<byte[]> excel(
            @RequestParam(defaultValue = "") String keyword,
            @RequestParam(defaultValue = "") String category,
            @RequestParam(defaultValue = "asc") String order,
            @RequestParam(defaultValue = "false") boolean showCompleted) throws IOException {
        byte[] bytes = exportService.exportExcel(todoService.searchForExport(keyword, category, order, showCompleted));
        return download(bytes, "xlsx", "application/vnd.openxmlformats-officedocument.spreadsheetml.sheet");
    }

    @GetMapping("/export/pdf")
    public ResponseEntity<byte[]> pdf(
            @RequestParam(defaultValue = "") String keyword,
            @RequestParam(defaultValue = "") String category,
            @RequestParam(defaultValue = "asc") String order,
            @RequestParam(defaultValue = "false") boolean showCompleted) throws IOException {
        byte[] bytes = exportService.exportPdf(todoService.searchForExport(keyword, category, order, showCompleted));
        return download(bytes, "pdf", "application/pdf");
    }

    private ResponseEntity<byte[]> download(byte[] bytes, String extension, String contentType) {
        String filename = "todos_" + LocalDate.now(ZoneId.of("Asia/Tokyo")) + "." + extension;
        return ResponseEntity.ok()
                .header(HttpHeaders.CONTENT_DISPOSITION, "attachment; filename=\"" + filename + "\"")
                .header(HttpHeaders.CACHE_CONTROL, "no-store")
                .contentType(MediaType.parseMediaType(contentType))
                .body(bytes);
    }
}
