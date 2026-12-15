package com.tms.service;

import java.io.IOException;
import java.io.OutputStream;
import java.nio.charset.StandardCharsets;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.temporal.ChronoUnit;
import java.util.List;
import java.util.zip.ZipEntry;
import java.util.zip.ZipOutputStream;

/** Small, dependency-free Office Open XML writer for tabular exports. */
public final class ExcelWorkbook {
    public record Sheet(String name, String title, String filters, List<String> headers, List<List<Object>> rows) {}
    public record Currency(Number amount) {}
    public record Percent(Number fraction) {}
    public record Card(String label, Object value) {}
    public record Chart(String title, String kind, String sheet, String labelColumn, String valueColumn,
                        List<String> categories, List<Number> values, int left, int top, int right, int bottom) {}
    public record Dashboard(String name, String title, String period, List<Card> cards, List<Chart> charts) {}
    public record Status(String code, String label) {}
    private static final List<String> PALETTE = List.of("F0F3F8", "DBEAFE", "FEF3C7", "DCFCE7", "FEE2E2",
            "E0E7FF", "CCFBF1", "FAE8FF");
    private static final String NS = "http://schemas.openxmlformats.org/spreadsheetml/2006/main";
    private static final String REL = "http://schemas.openxmlformats.org/officeDocument/2006/relationships";
    private static final String HEADER = "<?xml version=\"1.0\" encoding=\"UTF-8\" standalone=\"yes\"?>";
    private static final LocalDate EPOCH = LocalDate.of(1899, 12, 30);

    private ExcelWorkbook() {}

    public static void write(OutputStream destination, List<Sheet> sheets, boolean rtl,
                             String exported, String countLabel) throws IOException {
        write(destination, sheets, rtl, exported, countLabel, null);
    }

    public static void write(OutputStream destination, List<Sheet> sheets, boolean rtl,
                             String exported, String countLabel, Dashboard dashboard) throws IOException {
        if (sheets.isEmpty()) throw new IllegalArgumentException("At least one worksheet is required.");
        try (ZipOutputStream zip = new ZipOutputStream(destination, StandardCharsets.UTF_8)) {
            StringBuilder types = new StringBuilder("""
                    <Types xmlns="http://schemas.openxmlformats.org/package/2006/content-types">
                    <Default Extension="rels" ContentType="application/vnd.openxmlformats-package.relationships+xml"/>
                    <Default Extension="xml" ContentType="application/xml"/>
                    <Default Extension="png" ContentType="image/png"/>
                    <Override PartName="/xl/workbook.xml" ContentType="application/vnd.openxmlformats-officedocument.spreadsheetml.sheet.main+xml"/>
                    <Override PartName="/xl/styles.xml" ContentType="application/vnd.openxmlformats-officedocument.spreadsheetml.styles+xml"/>
                    """);
            StringBuilder book = new StringBuilder("<workbook xmlns=\"" + NS + "\" xmlns:r=\"" + REL + "\"><sheets>");
            StringBuilder links = new StringBuilder(rels());
            StringBuilder print = new StringBuilder("<definedNames>");
            int offset = dashboard == null ? 0 : 1;
            if (dashboard != null) {
                book.append("<sheet name=\"").append(escape(dashboard.name())).append("\" sheetId=\"1\" r:id=\"rId1\"/>");
                links.append(link(1, "worksheet", "worksheets/sheet1.xml"));
                types.append("<Override PartName=\"/xl/worksheets/sheet1.xml\" ContentType=\"application/vnd.openxmlformats-officedocument.spreadsheetml.worksheet+xml\"/>")
                        .append("<Override PartName=\"/xl/drawings/drawing1.xml\" ContentType=\"application/vnd.openxmlformats-officedocument.drawing+xml\"/>");
                put(zip, "xl/worksheets/sheet1.xml", dashboard(dashboard, rtl, exported));
                put(zip, "xl/worksheets/_rels/sheet1.xml.rels",
                        rels() + link(1, "drawing", "../drawings/drawing1.xml") + "</Relationships>");
                StringBuilder drawing = new StringBuilder(drawing().replace("</xdr:wsDr>", ""));
                StringBuilder drawingLinks = new StringBuilder(rels()).append(link(1, "image", "../media/logo.png"));
                for (int index = 1; index <= dashboard.charts().size(); index++) {
                    Chart chart = dashboard.charts().get(index-1);
                    types.append("<Override PartName=\"/xl/charts/chart").append(index)
                            .append(".xml\" ContentType=\"application/vnd.openxmlformats-officedocument.drawingml.chart+xml\"/>");
                    put(zip, "xl/charts/chart" + index + ".xml", ExcelCharts.xml(chart, index));
                    drawing.append(ExcelCharts.anchor(chart, index));
                    drawingLinks.append(link(index+1, "chart", "../charts/chart" + index + ".xml"));
                }
                put(zip, "xl/drawings/drawing1.xml", drawing + "</xdr:wsDr>");
                put(zip, "xl/drawings/_rels/drawing1.xml.rels", drawingLinks + "</Relationships>");
                print.append("<definedName name=\"_xlnm.Print_Area\" localSheetId=\"0\">'")
                        .append(escape(dashboard.name())).append("'!$A$1:$M$39</definedName>");
            }
            for (int i = 0; i < sheets.size(); i++) {
                int id = i + 1 + offset;
                Sheet sheet = sheets.get(i);
                String sheetName = name(sheet.name());
                book.append("<sheet name=\"").append(escape(sheetName)).append("\" sheetId=\"").append(id)
                        .append("\" r:id=\"rId").append(id).append("\"/>");
                print.append("<definedName name=\"_xlnm.Print_Titles\" localSheetId=\"").append(i + offset)
                        .append("\">'").append(escape(sheetName.replace("'", "''"))).append("'!$6:$6</definedName>");
                links.append(link(id, "worksheet", "worksheets/sheet" + id + ".xml"));
                types.append("<Override PartName=\"/xl/worksheets/sheet").append(id)
                        .append(".xml\" ContentType=\"application/vnd.openxmlformats-officedocument.spreadsheetml.worksheet+xml\"/>");
                types.append("<Override PartName=\"/xl/drawings/drawing").append(id)
                        .append(".xml\" ContentType=\"application/vnd.openxmlformats-officedocument.drawing+xml\"/>");
                put(zip, "xl/worksheets/sheet" + id + ".xml", worksheet(sheet, rtl, exported, countLabel));
                put(zip, "xl/worksheets/_rels/sheet" + id + ".xml.rels",
                        rels() + link(1, "drawing", "../drawings/drawing" + id + ".xml") + "</Relationships>");
                put(zip, "xl/drawings/drawing" + id + ".xml", drawing());
                put(zip, "xl/drawings/_rels/drawing" + id + ".xml.rels",
                        rels() + link(1, "image", "../media/logo.png") + "</Relationships>");
            }
            put(zip, "[Content_Types].xml", types + "</Types>");
            put(zip, "_rels/.rels", rels() + link(1, "officeDocument", "xl/workbook.xml") + "</Relationships>");
            put(zip, "xl/workbook.xml", book + "</sheets>" + print + "</definedNames></workbook>");
            put(zip, "xl/_rels/workbook.xml.rels",
                    links + link(sheets.size() + 1 + offset, "styles", "styles.xml") + "</Relationships>");
            put(zip, "xl/styles.xml", styles());
            try (var logo = ExcelWorkbook.class.getResourceAsStream("/com/tms/view/branding/tms-logo.png")) {
                if (logo == null) throw new IOException("Missing TMS branding");
                zip.putNextEntry(new ZipEntry("xl/media/logo.png"));
                logo.transferTo(zip);
                zip.closeEntry();
            }
        }
    }

    private static String name(String value) {
        String safe = value.replaceAll("[\\\\/:*?\\[\\]]", " ").strip().replaceAll("^'+|'+$", "");
        if (safe.isBlank()) return "TMS";
        int length = Math.min(31, safe.codePointCount(0, safe.length()));
        return safe.substring(0, safe.offsetByCodePoints(0, length));
    }

    private static String dashboard(Dashboard dashboard, boolean rtl, String exported) {
        StringBuilder out = new StringBuilder("<worksheet xmlns=\"" + NS + "\" xmlns:r=\"" + REL + "\">");
        out.append("<sheetPr><pageSetUpPr fitToPage=\"1\"/></sheetPr><sheetViews><sheetView workbookViewId=\"0\" showGridLines=\"0\" rightToLeft=\"")
                .append(rtl ? 1 : 0).append("\"/></sheetViews><sheetFormatPr defaultRowHeight=\"20\"/>")
                .append("<cols><col min=\"1\" max=\"13\" width=\"13\" customWidth=\"1\"/></cols><sheetData>");
        out.append("<row r=\"1\" ht=\"32\" customHeight=\"1\">");
        cell(out, "B1", dashboard.title(), 1);
        out.append("</row><row r=\"2\">");
        cell(out, "B2", dashboard.period() + "   |   " + exported, 0);
        out.append("</row>");
        StringBuilder merges = new StringBuilder("<mergeCells count=\"14\"><mergeCell ref=\"B1:M1\"/><mergeCell ref=\"B2:M2\"/>");
        for (int line = 0; line < 4; line++) {
            int row = line < 2 ? 3 + line : 4 + line;
            boolean labels = line % 2 == 0;
            out.append("<row r=\"").append(row).append("\" ht=\"").append(labels ? 21 : 35).append("\" customHeight=\"1\">");
            for (int card = 0; card < 3; card++) {
                Card entry = dashboard.cards().get((line/2)*3 + card);
                String start = column(1 + card*4);
                String end = column(card == 2 ? 12 : 3 + card*4);
                cell(out, start + row, labels ? entry.label() : entry.value(),
                        labels ? 21 : entry.value() instanceof Currency ? 23 : 22);
                merges.append("<mergeCell ref=\"").append(start).append(row).append(':').append(end).append(row).append("\"/>");
            }
            out.append("</row>");
        }
        return out.append("</sheetData>").append(merges).append("</mergeCells>")
                .append("<printOptions horizontalCentered=\"1\"/><pageMargins left=\"0.25\" right=\"0.25\" top=\"0.35\" bottom=\"0.35\" header=\"0.2\" footer=\"0.2\"/>")
                .append("<pageSetup orientation=\"landscape\" fitToWidth=\"1\" fitToHeight=\"1\"/><drawing r:id=\"rId1\"/></worksheet>").toString();
    }

    private static String worksheet(Sheet sheet, boolean rtl, String exported, String countLabel) {
        int size = sheet.headers().size();
        String last = column(Math.max(1, size - 1));
        int[] widths = new int[size];
        for (int i = 0; i < size; i++) widths[i] = Math.max(15, sheet.headers().get(i).length() + 4);
        for (var row : sheet.rows()) {
            for (int i = 0; i < size; i++) widths[i] = Math.max(widths[i], Math.min(64, display(row.get(i)).length() + 3));
        }
        StringBuilder out = new StringBuilder("<worksheet xmlns=\"" + NS + "\" xmlns:r=\"" + REL + "\">");
        out.append("<sheetPr><pageSetUpPr fitToPage=\"1\"/></sheetPr>");
        out.append("<sheetViews><sheetView workbookViewId=\"0\" showGridLines=\"0\" rightToLeft=\"")
                .append(rtl ? 1 : 0).append("\"><pane ySplit=\"6\" topLeftCell=\"A7\" activePane=\"bottomLeft\" state=\"frozen\"/></sheetView></sheetViews>");
        out.append("<sheetFormatPr defaultRowHeight=\"19\"/><cols>");
        for (int i = 0; i < size; i++) out.append("<col min=\"").append(i + 1).append("\" max=\"").append(i + 1)
                .append("\" width=\"").append(widths[i]).append("\" customWidth=\"1\"/>");
        out.append("</cols><sheetData>");
        meta(out, 1, sheet.title(), 1);
        meta(out, 2, exported, 0);
        meta(out, 3, sheet.filters(), 0);
        meta(out, 4, countLabel + " " + sheet.rows().size(), 0);
        out.append("<row r=\"6\" ht=\"27\" customHeight=\"1\">");
        for (int i = 0; i < size; i++) cell(out, column(i) + "6", sheet.headers().get(i), 2);
        out.append("</row>");
        int rowNumber = 7;
        for (var row : sheet.rows()) {
            int lines = 1;
            for (int i = 0; i < size; i++) {
                int width = Math.max(10, widths[i] - 4);
                int lineCount = 0;
                for (String line : display(row.get(i)).split("\\R", -1)) lineCount += Math.max(1, (line.length() + width - 1) / width);
                lines = Math.max(lines, lineCount);
            }
            out.append("<row r=\"").append(rowNumber).append("\" ht=\"").append(Math.min(390, 6 + 15 * lines))
                    .append("\" customHeight=\"1\">");
            int stripe = (rowNumber - 7) % 2;
            for (int i = 0; i < size; i++) {
                Object value = row.get(i);
                int style = value instanceof Status status ? 11 + statusColor(status.code())
                        : value instanceof LocalDate ? 5 + stripe
                        : value instanceof LocalDateTime ? 7 + stripe
                        : value instanceof Currency ? 9 + stripe : value instanceof Percent ? 19 + stripe : 3 + stripe;
                cell(out, column(i) + rowNumber, value, style);
            }
            out.append("</row>");
            rowNumber++;
        }
        out.append("</sheetData><autoFilter ref=\"A6:").append(last).append(Math.max(6, rowNumber - 1)).append("\"/>");
        if (size >= 3) {
            out.append("<mergeCells count=\"4\">");
            for (int i = 1; i <= 4; i++) out.append("<mergeCell ref=\"B").append(i).append(':').append(last).append(i).append("\"/>");
            out.append("</mergeCells>");
        }
        return out.append("<printOptions horizontalCentered=\"1\"/><pageMargins left=\"0.35\" right=\"0.35\" top=\"0.5\" bottom=\"0.5\" header=\"0.2\" footer=\"0.2\"/>")
                .append("<pageSetup orientation=\"landscape\" fitToWidth=\"1\" fitToHeight=\"0\"/><drawing r:id=\"rId1\"/></worksheet>").toString();
    }

    private static void meta(StringBuilder out, int row, String message, int style) {
        out.append("<row r=\"").append(row).append("\">");
        cell(out, "B" + row, message, style);
        out.append("</row>");
    }

    private static void cell(StringBuilder out, String reference, Object value, int style) {
        out.append("<c r=\"").append(reference).append("\" s=\"").append(style).append('"');
        if (value instanceof Currency currency) value = currency.amount();
        if (value instanceof Percent percentage) value = percentage.fraction();
        if (value instanceof LocalDate date) value = ChronoUnit.DAYS.between(EPOCH, date);
        if (value instanceof LocalDateTime date) {
            value = ChronoUnit.DAYS.between(EPOCH, date.toLocalDate()) + date.toLocalTime().toSecondOfDay() / 86400.0;
        }
        if (value instanceof Number number) out.append("><v>").append(number).append("</v></c>");
        else out.append(" t=\"inlineStr\"><is><t xml:space=\"preserve\">").append(escape(display(value))).append("</t></is></c>");
    }

    private static String display(Object value) {
        if (value instanceof Status status) return status.label();
        if (value instanceof Currency currency) return currency.amount() + " MAD";
        if (value instanceof Percent) return "100.0%";
        return value == null ? "" : value.toString();
    }

    private static int statusColor(String code) {
        return switch (code) {
            case "VALIDATED", "PLANNED", "ANNOUNCED" -> 1;
            case "WAITING", "PENDING" -> 2;
            case "CLOSED", "DONE", "CONFIRMED" -> 3;
            case "CANCELLED", "REJECTED" -> 4;
            case "IN_PROGRESS" -> 5;
            case "ARRIVED" -> 6;
            case "UNLOADING" -> 7;
            default -> 0;
        };
    }

    private static String styles() {
        StringBuilder out = new StringBuilder("<styleSheet xmlns=\"" + NS + "\">");
        out.append("""
                <numFmts count="4">
                <numFmt numFmtId="164" formatCode="dd/mm/yyyy"/>
                <numFmt numFmtId="165" formatCode="dd/mm/yyyy hh:mm"/>
                <numFmt numFmtId="166" formatCode="#,##0.00 &quot;MAD&quot;"/>
                <numFmt numFmtId="167" formatCode="0.0%"/>
                </numFmts>
                <fonts count="5">
                <font><sz val="11"/><color rgb="FF172554"/><name val="Calibri"/></font>
                <font><b/><sz val="20"/><color rgb="FF12377C"/><name val="Calibri"/></font>
                <font><b/><sz val="11"/><color rgb="FFFFFFFF"/><name val="Calibri"/></font>
                <font><b/><sz val="22"/><color rgb="FF0844C6"/><name val="Calibri"/></font>
                <font><b/><sz val="11"/><color rgb="FF3F536F"/><name val="Calibri"/></font>
                </fonts>
                <fills count="12"><fill><patternFill patternType="none"/></fill>
                <fill><patternFill patternType="gray125"/></fill>
                """);
        for (String color : List.of("0844C6", "F4F7FC")) fill(out, color);
        PALETTE.forEach(color -> fill(out, color));
        out.append("""
                </fills><borders count="2">
                <border><left/><right/><top/><bottom/><diagonal/></border>
                <border><left/><right/><top/><bottom style="thin"><color rgb="FFE3EAF5"/></bottom><diagonal/></border>
                </borders><cellStyleXfs count="1"><xf numFmtId="0" fontId="0" fillId="0" borderId="0"/></cellStyleXfs>
                <cellXfs count="24">
                """);
        xf(out, 0, 0, 0, 0);
        xf(out, 1, 0, 0, 0);
        xf(out, 2, 2, 0, 0);
        for (int format : new int[]{0, 164, 165, 166}) for (int fill : new int[]{0, 3}) xf(out, 0, fill, 1, format);
        for (int i = 0; i < PALETTE.size(); i++) xf(out, 0, 4 + i, 1, 0);
        xf(out, 0, 0, 1, 167);
        xf(out, 0, 3, 1, 167);
        xf(out, 4, 3, 0, 0);
        xf(out, 3, 3, 1, 0);
        xf(out, 3, 3, 1, 166);
        return out.append("</cellXfs><cellStyles count=\"1\"><cellStyle name=\"Normal\" xfId=\"0\" builtinId=\"0\"/></cellStyles></styleSheet>").toString();
    }

    private static void fill(StringBuilder out, String color) {
        out.append("<fill><patternFill patternType=\"solid\"><fgColor rgb=\"FF").append(color)
                .append("\"/><bgColor indexed=\"64\"/></patternFill></fill>");
    }

    private static void xf(StringBuilder out, int font, int fill, int border, int format) {
        out.append("<xf xfId=\"0\" fontId=\"").append(font).append("\" fillId=\"").append(fill)
                .append("\" borderId=\"").append(border).append("\" numFmtId=\"").append(format)
                .append("\" applyAlignment=\"1\" applyFont=\"1\" applyFill=\"1\" applyBorder=\"1\" applyNumberFormat=\"1\">")
                .append("<alignment vertical=\"center\" wrapText=\"1\"/></xf>");
    }

    private static String drawing() {
        return """
                <xdr:wsDr xmlns:xdr="http://schemas.openxmlformats.org/drawingml/2006/spreadsheetDrawing"
                xmlns:a="http://schemas.openxmlformats.org/drawingml/2006/main"
                xmlns:r="http://schemas.openxmlformats.org/officeDocument/2006/relationships">
                <xdr:oneCellAnchor><xdr:from><xdr:col>0</xdr:col><xdr:colOff>43000</xdr:colOff>
                <xdr:row>0</xdr:row><xdr:rowOff>38000</xdr:rowOff></xdr:from><xdr:ext cx="560000" cy="560000"/>
                <xdr:pic><xdr:nvPicPr><xdr:cNvPr id="1" name="TMS"/><xdr:cNvPicPr/></xdr:nvPicPr>
                <xdr:blipFill><a:blip r:embed="rId1"/><a:stretch><a:fillRect/></a:stretch></xdr:blipFill>
                <xdr:spPr><a:xfrm><a:off x="0" y="0"/><a:ext cx="560000" cy="560000"/></a:xfrm>
                <a:prstGeom prst="rect"><a:avLst/></a:prstGeom></xdr:spPr></xdr:pic>
                <xdr:clientData/></xdr:oneCellAnchor></xdr:wsDr>
                """;
    }

    private static String column(int index) {
        StringBuilder result = new StringBuilder();
        for (int n = index + 1; n > 0; n = (n - 1) / 26) result.insert(0, (char) ('A' + (n - 1) % 26));
        return result.toString();
    }

    private static String rels() { return "<Relationships xmlns=\"http://schemas.openxmlformats.org/package/2006/relationships\">"; }
    private static String link(int id, String type, String target) {
        return "<Relationship Id=\"rId" + id + "\" Type=\"" + REL + "/" + type + "\" Target=\"" + target + "\"/>";
    }

    private static void put(ZipOutputStream zip, String entry, String xml) throws IOException {
        zip.putNextEntry(new ZipEntry(entry));
        zip.write((HEADER + xml.strip()).getBytes(StandardCharsets.UTF_8));
        zip.closeEntry();
    }

    static String escape(String value) {
        if (value == null) return "";
        return value.replaceAll("[^\\x09\\x0A\\x0D\\x20-\\uD7FF\\uE000-\\uFFFD\\x{10000}-\\x{10FFFF}]", "")
                .replace("&", "&amp;").replace("<", "&lt;").replace(">", "&gt;").replace("\"", "&quot;").replace("'", "&apos;");
    }
}