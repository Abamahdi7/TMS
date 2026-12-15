package com.tms.service;

import com.tms.dao.AnalyticsExportDAO.*;
import org.junit.jupiter.api.Test;

import java.io.*;
import java.math.BigDecimal;
import java.nio.charset.StandardCharsets;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.List;
import java.util.HashMap;
import java.util.zip.ZipInputStream;
import javax.xml.parsers.DocumentBuilderFactory;

import static org.junit.jupiter.api.Assertions.*;

class AnalyticsDashboardReportTest {
    @Test
    void writesFiveSheetsAndChartsThatReferenceEditableCells() throws Exception {
        var date = LocalDateTime.of(2026, 12, 15, 13, 0);
        var period = new Period(date.toLocalDate().minusMonths(1), date.toLocalDate());
        var rows = List.of(new Entry("PAYMENT",1,5,null,date,"Client",null,"CONFIRMED",new BigDecimal("100.25"),null,null),
                new Entry("EXPENSE",2,5,4,date,"Client","Péage",null,new BigDecimal("20.10"),null,null),
                new Entry("REQUEST",5,5,null,date,"Échantillon","=ABC","VALIDATED",null,5,new BigDecimal("5")));
        var dataset = new Dataset(period, rows);
        var bytes = new ByteArrayOutputStream();
        AnalyticsDashboardReport.write(bytes,dataset,date,false);
        var parts = new HashMap<String,String>();
        var parser = DocumentBuilderFactory.newInstance();
        parser.setNamespaceAware(true);
        try (var zip = new ZipInputStream(new ByteArrayInputStream(bytes.toByteArray()))) {
            for (var entry = zip.getNextEntry(); entry != null; entry = zip.getNextEntry()) {
                var raw = zip.readAllBytes();
                if (entry.getName().endsWith(".xml") || entry.getName().endsWith(".rels")) {
                    parser.newDocumentBuilder().parse(new ByteArrayInputStream(raw));
                    parts.put(entry.getName(),new String(raw,StandardCharsets.UTF_8));
                }
            }
        }
        for (String sheet : List.of("Tableau de bord","Analyse des demandes","Analyse des missions","Analyse financière","Données détaillées")) {
            assertTrue(parts.get("xl/workbook.xml").contains("name=\"" + sheet + "\""));
        }
        assertTrue(parts.get("xl/charts/chart1.xml").contains("Analyse des demandes&apos;!$B$7:$B$10"));
        assertTrue(parts.get("xl/charts/chart2.xml").contains("<c:lineChart>"));
        assertTrue(parts.get("xl/charts/chart3.xml").contains("<c:v>80.15</c:v>"));
        assertTrue(parts.get("xl/worksheets/sheet1.xml").contains("<v>80.15</v>"));
        assertTrue(parts.get("xl/worksheets/sheet5.xml").contains("=ABC"));
        assertFalse(parts.get("xl/worksheets/sheet5.xml").contains("<f>"));
        assertEquals(new BigDecimal("80.15"),AnalyticsDashboardReport.snapshot(dataset).getNetCash());
    }

    @Test
    void emptyPeriodHasZeroKpisAndKeepsEveryMonth() {
        var snapshot = AnalyticsDashboardReport.snapshot(new Dataset(
                new Period(LocalDate.of(2026,1,15),LocalDate.of(2026,3,1)),List.of()));
        assertEquals(0,snapshot.getTotalRequests());
        assertEquals(3,snapshot.getMonthlyRequests().size());
        assertEquals(BigDecimal.ZERO,snapshot.getNetCash());
    }
}