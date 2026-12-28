package com.pms.performance_management_system.appraisal.controller;
import com.pms.performance_management_system.common.exception_handling.BusinessRuleException;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.io.UncheckedIOException;
import java.util.ArrayList;
import java.util.List;
import java.util.function.Consumer;
import org.apache.poi.ss.usermodel.DataFormatter;
import org.apache.poi.ss.usermodel.Row;
import org.apache.poi.ss.usermodel.Sheet;
import org.apache.poi.ss.usermodel.Workbook;
import org.apache.poi.xssf.streaming.SXSSFWorkbook;
import org.apache.poi.xssf.usermodel.XSSFWorkbook;
import org.springframework.http.ContentDisposition;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.web.multipart.MultipartFile;
import org.springframework.web.servlet.mvc.method.annotation.StreamingResponseBody;

/** Minimal Excel read/write. Text is written as string cells, so it is never run as a formula. */
final class Xlsx {

    private static final long MAX_BYTES = 2L * 1024 * 1024;
    private static final int MAX_ROWS = 5000;

    private Xlsx() {
    }

    static ResponseEntity<byte[]> download(String filename, List<String> headers, List<List<Object>> rows) {
        try (Workbook book = new XSSFWorkbook(); ByteArrayOutputStream out = new ByteArrayOutputStream()) {
            Sheet sheet = book.createSheet("Data");
            Row head = sheet.createRow(0);
            writeValues(head, headers);
            for (int r = 0; r < rows.size(); r++) {
                writeValues(sheet.createRow(r + 1), rows.get(r));
            }
            book.write(out);
            return ResponseEntity.ok()
                    .header(HttpHeaders.CONTENT_DISPOSITION,
                            ContentDisposition.attachment().filename(filename).build().toString())
                    .contentType(MediaType.parseMediaType(
                            "application/vnd.openxmlformats-officedocument.spreadsheetml.sheet"))
                    .body(out.toByteArray());
        } catch (IOException ex) {
            throw new UncheckedIOException(ex);
        }
    }

    static ResponseEntity<StreamingResponseBody> streamingDownload(
            String filename, List<String> headers, Consumer<Sheet> writer) {
        StreamingResponseBody body = output -> {
            try (SXSSFWorkbook book = new SXSSFWorkbook(100)) {
                book.setCompressTempFiles(true);
                Sheet sheet = book.createSheet("Data");
                writeValues(sheet.createRow(0), headers);
                writer.accept(sheet);
                book.write(output);
            }
        };
        return ResponseEntity.ok()
                .header(HttpHeaders.CONTENT_DISPOSITION,
                        ContentDisposition.attachment().filename(filename).build().toString())
                .contentType(MediaType.parseMediaType(
                        "application/vnd.openxmlformats-officedocument.spreadsheetml.sheet"))
                .body(body);
    }

    static void writeValues(Row row, Iterable<?> values) {
        int column = 0;
        for (Object value : values) {
            if (value instanceof Number number) {
                row.createCell(column++).setCellValue(number.doubleValue());
            } else if (value != null) {
                row.createCell(column++).setCellValue(value.toString());
            } else {
                column++;
            }
        }
    }

    /** Returns the data rows (header skipped), each with exactly the given number of columns. */
    static List<List<String>> read(MultipartFile file, int columns) {
        if (file.isEmpty() || file.getSize() > MAX_BYTES) {
            throw new BusinessRuleException("Upload an .xlsx file of at most 2 MB");
        }
        try (InputStream in = file.getInputStream(); Workbook book = new XSSFWorkbook(in)) {
            Sheet sheet = book.getSheetAt(0);
            if (sheet.getLastRowNum() > MAX_ROWS) {
                throw new BusinessRuleException("The file has too many rows");
            }
            DataFormatter format = new DataFormatter();
            List<List<String>> result = new ArrayList<>();
            for (Row row : sheet) {
                if (row.getRowNum() == 0) {
                    continue;
                }
                List<String> values = new ArrayList<>();
                for (int c = 0; c < columns; c++) {
                    values.add(format.formatCellValue(row.getCell(c)).strip());
                }
                if (values.stream().anyMatch(v -> !v.isEmpty())) {
                    result.add(values);
                }
            }
            return result;
        } catch (IOException | IllegalArgumentException
                 | org.apache.poi.ooxml.POIXMLException ex) {
            throw new BusinessRuleException("The file is not a readable .xlsx workbook");
        }
    }
}