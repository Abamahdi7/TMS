package com.tms.service;

import org.junit.jupiter.api.Test;
import java.io.*;
import java.math.BigDecimal;
import java.nio.charset.StandardCharsets;
import java.time.LocalDate;
import java.util.*;
import java.util.zip.ZipInputStream;
import javax.xml.parsers.DocumentBuilderFactory;

import static org.junit.jupiter.api.Assertions.*;

class ExcelWorkbookTest {
    @Test
    void writesTypedCellsAndKeepsFormulaLikeInputAsText() throws Exception {
        var bytes = new ByteArrayOutputStream();
        var rows = List.of(List.<Object>of("=1+1", LocalDate.of(2026, 12, 15),
                new ExcelWorkbook.Currency(new BigDecimal("123.45")),
                new ExcelWorkbook.Status("DONE", "Terminée العربية")));
        ExcelWorkbook.write(bytes, List.of(new ExcelWorkbook.Sheet("Missions", "TMS", "Rabat",
                List.of("Description", "Date", "Total", "État"), rows)), true, "2026-12-15", "Records");
        Map<String, byte[]> parts = new HashMap<>();
        try (var zip = new ZipInputStream(new ByteArrayInputStream(bytes.toByteArray()))) {
            for (var entry = zip.getNextEntry(); entry != null; entry = zip.getNextEntry()) {
                parts.put(entry.getName(), zip.readAllBytes());
            }
        }
        var parser = DocumentBuilderFactory.newInstance();
        parser.setNamespaceAware(true);
        for (var part : parts.entrySet()) {
            if (part.getKey().endsWith(".xml") || part.getKey().endsWith(".rels")) {
                parser.newDocumentBuilder().parse(new ByteArrayInputStream(part.getValue()));
            }
        }
        String sheet = new String(parts.get("xl/worksheets/sheet1.xml"), StandardCharsets.UTF_8);
        assertTrue(sheet.contains("rightToLeft=\"1\""));
        assertTrue(sheet.contains("=1+1"));
        assertFalse(sheet.contains("<f>"));
        assertTrue(sheet.contains("r=\"A7\" s=\"3\" t=\"inlineStr\""));
        assertTrue(sheet.contains("<v>123.45</v>"));
        assertTrue(sheet.contains("ySplit=\"6\""));
        assertTrue(sheet.contains("autoFilter"));
        assertTrue(parts.containsKey("xl/media/logo.png"));
        String styles = new String(parts.get("xl/styles.xml"), StandardCharsets.UTF_8);
        assertTrue(styles.contains("&quot;MAD&quot;"));
        assertTrue(sheet.contains("Terminée العربية"));
    }
}