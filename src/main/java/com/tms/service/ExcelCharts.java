package com.tms.service;

import java.util.List;

final class ExcelCharts {
    private static final String BLUE = "0844C6";
    private static final String NAVY = "152447";
    private ExcelCharts() {}

    static String xml(ExcelWorkbook.Chart chart, int number) {
        boolean line = chart.kind().equals("line");
        boolean distribution = number == 1;
        var xml = new StringBuilder("""
                <c:chartSpace xmlns:c="http://schemas.openxmlformats.org/drawingml/2006/chart"
                  xmlns:a="http://schemas.openxmlformats.org/drawingml/2006/main">
                  <c:lang val="fr-FR"/><c:chart>
                """);
        xml.append("<c:title><c:tx><c:rich><a:bodyPr/><a:lstStyle/><a:p><a:r><a:rPr sz=\"1200\" b=\"1\">")
                .append(color(NAVY)).append("</a:rPr><a:t>").append(ExcelWorkbook.escape(chart.title()))
                .append("</a:t></a:r></a:p></c:rich></c:tx><c:overlay val=\"0\"/></c:title><c:plotArea><c:layout/>");
        xml.append(line ? "<c:lineChart><c:grouping val=\"standard\"/>"
                : "<c:barChart><c:barDir val=\"col\"/><c:grouping val=\"clustered\"/>");
        xml.append("<c:varyColors val=\"0\"/><c:ser><c:idx val=\"0\"/><c:order val=\"0\"/><c:tx><c:v>")
                .append(ExcelWorkbook.escape(distribution || line ? "Demandes" : "MAD")).append("</c:v></c:tx>");
        if (line) {
            xml.append("<c:spPr><a:ln w=\"30000\">").append(color(BLUE))
                    .append("</a:ln></c:spPr><c:marker><c:symbol val=\"circle\"/><c:size val=\"5\"/></c:marker>");
        } else {
            xml.append("<c:spPr>").append(color(BLUE)).append("</c:spPr>");
            List<String> points = distribution ? List.of("B8C4D8","417AE0","30966B","D66373")
                    : List.of("0844C6","D99435","30966B");
            for(int i=0;i<points.size();i++) xml.append("<c:dPt><c:idx val=\"").append(i)
                    .append("\"/><c:spPr>").append(color(points.get(i))).append("</c:spPr></c:dPt>");
        }
        String sheet = "'" + chart.sheet().replace("'", "''") + "'!";
        int end = 6 + chart.categories().size();
        xml.append("<c:cat><c:strRef><c:f>").append(ExcelWorkbook.escape(sheet + "$" + chart.labelColumn() + "$7:$" + chart.labelColumn() + "$" + end))
                .append("</c:f><c:strCache><c:ptCount val=\"").append(chart.categories().size()).append("\"/>");
        for(int i=0;i<chart.categories().size();i++) point(xml,i,chart.categories().get(i));
        xml.append("</c:strCache></c:strRef></c:cat><c:val><c:numRef><c:f>")
                .append(ExcelWorkbook.escape(sheet + "$" + chart.valueColumn() + "$7:$" + chart.valueColumn() + "$" + end))
                .append("</c:f><c:numCache><c:formatCode>General</c:formatCode><c:ptCount val=\"").append(chart.values().size()).append("\"/>");
        for(int i=0;i<chart.values().size();i++) point(xml,i,chart.values().get(i).toString());
        xml.append("</c:numCache></c:numRef></c:val>");
        if (line) xml.append("<c:smooth val=\"0\"/>");
        xml.append("</c:ser>");
        if (!line) xml.append("<c:gapWidth val=\"95\"/>");
        xml.append("<c:axId val=\"101\"/><c:axId val=\"102\"/>").append(line ? "</c:lineChart>" : "</c:barChart>");
        xml.append("""
                <c:catAx><c:axId val="101"/><c:scaling><c:orientation val="minMax"/></c:scaling>
                  <c:axPos val="b"/><c:majorTickMark val="none"/><c:tickLblPos val="nextTo"/>
                  <c:crossAx val="102"/><c:crosses val="autoZero"/><c:auto val="1"/><c:lblAlgn val="ctr"/><c:lblOffset val="100"/>
                </c:catAx>
                <c:valAx><c:axId val="102"/><c:scaling><c:orientation val="minMax"/></c:scaling>
                  <c:axPos val="l"/><c:majorGridlines/><c:numFmt formatCode="#,##0.##" sourceLinked="0"/>
                  <c:majorTickMark val="none"/><c:tickLblPos val="nextTo"/><c:crossAx val="101"/>
                  <c:crosses val="autoZero"/><c:crossBetween val="between"/>
                </c:valAx></c:plotArea>
                <c:legend><c:legendPos val="b"/><c:overlay val="0"/></c:legend>
                <c:plotVisOnly val="1"/><c:dispBlanksAs val="gap"/></c:chart>
                <c:spPr><a:solidFill><a:srgbClr val="FFFFFF"/></a:solidFill>
                  <a:ln><a:solidFill><a:srgbClr val="D7E3F7"/></a:solidFill></a:ln>
                </c:spPr></c:chartSpace>
                """);
        return xml.toString();
    }

    private static void point(StringBuilder xml, int index, String text) {
        xml.append("<c:pt idx=\"").append(index).append("\"><c:v>").append(ExcelWorkbook.escape(text)).append("</c:v></c:pt>");
    }

    private static String color(String hex) {
        return "<a:solidFill><a:srgbClr val=\"" + hex + "\"/></a:solidFill>";
    }

    static String anchor(ExcelWorkbook.Chart chart, int index) {
        return "<xdr:twoCellAnchor>" + marker("from", chart.left(), chart.top())
                + marker("to", chart.right(), chart.bottom())
                + "<xdr:graphicFrame macro=\"\"><xdr:nvGraphicFramePr><xdr:cNvPr id=\"" + (index+1)
                + "\" name=\"Chart " + index + "\"/><xdr:cNvGraphicFramePr/></xdr:nvGraphicFramePr>"
                + "<xdr:xfrm><a:off x=\"0\" y=\"0\"/><a:ext cx=\"0\" cy=\"0\"/></xdr:xfrm>"
                + "<a:graphic><a:graphicData uri=\"http://schemas.openxmlformats.org/drawingml/2006/chart\">"
                + "<c:chart xmlns:c=\"http://schemas.openxmlformats.org/drawingml/2006/chart\" r:id=\"rId" + (index+1)
                + "\"/></a:graphicData></a:graphic></xdr:graphicFrame><xdr:clientData/></xdr:twoCellAnchor>";
    }

    private static String marker(String name,int col,int row) {
        return "<xdr:" + name + "><xdr:col>" + col + "</xdr:col><xdr:colOff>0</xdr:colOff><xdr:row>" + row
                + "</xdr:row><xdr:rowOff>0</xdr:rowOff></xdr:" + name + ">";
    }
}