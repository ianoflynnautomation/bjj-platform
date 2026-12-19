package com.bjjeire.api.report;

import com.bjjeire.api.report.ReportDtos.ReportDto;
import com.bjjeire.api.report.ReportDtos.ReportRowDto;
import java.io.ByteArrayOutputStream;
import java.nio.charset.StandardCharsets;
import java.util.List;
import java.util.Objects;

/**
 * A report as a spreadsheet file (research R12): CSV in UTF-8 with a byte-order mark, so spreadsheet apps keep accented
 * names. A cell that would start a formula is prefixed with an apostrophe.
 */
final class ReportCsv {
    static final String CONTENT_TYPE = "text/csv; charset=UTF-8";
    private static final byte[] BOM = {(byte) 0xEF, (byte) 0xBB, (byte) 0xBF};
    private static final String HEADER = "metric,dimension,key,label,value,count,base,currency";

    private ReportCsv() {}

    static String filename(ReportDto report) {
        return report.report() + "-" + report.from() + "-" + report.to() + ".csv";
    }

    static byte[] write(ReportDto report) {
        StringBuilder csv = new StringBuilder(HEADER).append("\r\n");
        for (ReportRowDto row : report.rows()) {
            List<String> cells = List.of(
                    row.metric(),
                    text(row.dimension()),
                    text(row.key()),
                    text(row.label()),
                    Long.toString(row.value()),
                    Long.toString(row.count()),
                    row.base() == null ? "" : Long.toString(row.base()),
                    text(row.currency()));
            csv.append(String.join(",", cells.stream().map(ReportCsv::cell).toList()))
                    .append("\r\n");
        }
        ByteArrayOutputStream out = new ByteArrayOutputStream();
        out.writeBytes(BOM);
        out.writeBytes(csv.toString().getBytes(StandardCharsets.UTF_8));
        return out.toByteArray();
    }

    private static String text(String value) {
        return Objects.requireNonNullElse(value, "");
    }

    private static String cell(String value) {
        String safe = !value.isEmpty() && "=+-@\t\r".indexOf(value.charAt(0)) >= 0 && !value.matches("-?\\d+")
                ? "'" + value
                : value;
        if (safe.contains(",") || safe.contains("\"") || safe.contains("\n") || safe.contains("\r")) {
            return "\"" + safe.replace("\"", "\"\"") + "\"";
        }
        return safe;
    }
}
