package com.pup.bataan.cosmos.service;

import com.pup.bataan.cosmos.entity.ScheduleEntry;
import com.pup.bataan.cosmos.repository.RoomRepository;
import com.pup.bataan.cosmos.repository.ScheduleRepository;
import lombok.RequiredArgsConstructor;
import org.apache.pdfbox.pdmodel.PDDocument;
import org.apache.pdfbox.pdmodel.PDPage;
import org.apache.pdfbox.pdmodel.PDPageContentStream;
import org.apache.pdfbox.pdmodel.PDPageContentStream.AppendMode;
import org.apache.pdfbox.pdmodel.common.PDRectangle;
import org.apache.pdfbox.pdmodel.font.PDType1Font;
import org.apache.pdfbox.pdmodel.font.PDType0Font;
import org.apache.pdfbox.pdmodel.font.PDFont;
import org.apache.pdfbox.pdmodel.font.Standard14Fonts.FontName;
import java.io.InputStream;
import org.apache.pdfbox.pdmodel.graphics.image.PDImageXObject;
import org.springframework.stereotype.Service;

import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.util.*;
import java.util.stream.Collectors;

@Service
@RequiredArgsConstructor
public class PrintableService {

    private final ScheduleRepository scheduleRepository;
    private final RoomRepository roomRepository;

    public List<ScheduleEntry> getPrintableSchedules(String semester, String academicYear, String course, String faculty, String room) {
        List<ScheduleEntry> all = scheduleRepository.findAll();
        Map<Long, String> roomCodes = roomRepository.findAll().stream()
                .collect(Collectors.toMap(
                        roomEntity -> roomEntity.getId(),
                        roomEntity -> roomEntity.getCode(),
                        (first, second) -> first
                ));
        return all.stream()
                .filter(s -> !s.isArchived())
                .filter(s -> semester == null || semester.isBlank() || semester.equals(s.getSemester()))
                .filter(s -> academicYear == null || academicYear.isBlank() || academicYear.equals(s.getAcademicYear()))
                .filter(s -> s.getStatus() == null || s.getStatus().isBlank() || "Active".equalsIgnoreCase(s.getStatus()))
                .filter(s -> course == null || course.isBlank() || course.equals("All Programs") || course.equals("All Courses") || course.equals(s.getCourseCode()))
                .filter(s -> faculty == null || faculty.isBlank() || faculty.equals("All Faculty") || faculty.equals(s.getFacultyName()))
                .filter(s -> room == null || room.isBlank() || room.equals("All Rooms")
                        || room.equals(roomCodes.get(s.getRoomId())))
                .sorted(Comparator.comparing(ScheduleEntry::getFacultyName, Comparator.nullsLast(String::compareToIgnoreCase))
                        .thenComparing(ScheduleEntry::getDay, Comparator.nullsLast(String::compareToIgnoreCase))
                        .thenComparing(ScheduleEntry::getStartTime, Comparator.nullsLast(String::compareTo)))
                .collect(Collectors.toList());
    }

    public byte[] buildMultiFacultyPdfBytes(String semester, String academicYear, String course, String faculty, String room) throws IOException {
        List<ScheduleEntry> filtered = getPrintableSchedules(semester, academicYear, course, faculty, room);
        if (filtered.isEmpty()) return new byte[0];

        Map<String, List<ScheduleEntry>> byFaculty = filtered.stream()
                .collect(Collectors.groupingBy(ScheduleEntry::getFacultyName, LinkedHashMap::new, Collectors.toList()));

        try (PDDocument document = new PDDocument(); ByteArrayOutputStream out = new ByteArrayOutputStream()) {
            for (Map.Entry<String, List<ScheduleEntry>> e : byFaculty.entrySet()) {
                addFacultyPages(document, e.getKey(), e.getValue(), semester, academicYear);
            }
            document.save(out);
            return out.toByteArray();
        }
    }

    private void addFacultyPages(PDDocument document, String facultyName, List<ScheduleEntry> schedules, String semester, String academicYear) throws IOException {
        final float margin = 36f;
        final float footerHeight = 24f;
        PDFont headerFont;
        PDFont normalFont;
        PDFont smallFont;
        InputStream ttf = getClass().getClassLoader().getResourceAsStream("fonts/DejaVuSans.ttf");
        if (ttf != null) {
            try {
                PDType0Font loaded = PDType0Font.load(document, ttf, true);
                headerFont = loaded;
                normalFont = loaded;
                smallFont = loaded;
            } catch (Exception ex) {
                headerFont = new PDType1Font(FontName.HELVETICA_BOLD);
                normalFont = new PDType1Font(FontName.HELVETICA);
                smallFont = new PDType1Font(FontName.HELVETICA_OBLIQUE);
            }
        } else {
            headerFont = new PDType1Font(FontName.HELVETICA_BOLD);
            normalFont = new PDType1Font(FontName.HELVETICA);
            smallFont = new PDType1Font(FontName.HELVETICA_OBLIQUE);
        }

        PDRectangle media = new PDRectangle(PDRectangle.LETTER.getHeight(), PDRectangle.LETTER.getWidth());
        float pageWidth = media.getWidth();
        float pageHeight = media.getHeight();
        float tableWidth = pageWidth - margin * 2;
        float[] columnWidths = {28f, 118f, 85f, 220f, 145f, 124f};
        String[] headers = {"#", "SECTION", "SECTION CODE", "SUBJECT DESCRIPTION", "SCHEDULE", "ROOM"};

        int pageIndex = 0;
        PDPageContentStream content = null;
        try {
            float y = 0;
            for (int index = 0; index < schedules.size(); index++) {
                ScheduleEntry schedule = schedules.get(index);
                List<String> values = List.of(
                        Integer.toString(index + 1),
                        ScheduleTableFormatter.formatProgramYearSection(schedule),
                        Objects.toString(schedule.getSubjectCode(), "-"),
                        Objects.toString(schedule.getSubjectName(), "-"),
                        ScheduleTableFormatter.formatSchedule(schedule),
                        roomCode(schedule.getRoomId())
                );
                List<List<String>> wrappedCells = new ArrayList<>();
                int maxLines = 1;
                for (int i = 0; i < values.size(); i++) {
                    List<String> lines = wrapText(normalFont, 9f, values.get(i), columnWidths[i] - 10f);
                    wrappedCells.add(lines);
                    maxLines = Math.max(maxLines, lines.size());
                }
                float lineHeight = 11f;
                float rowHeight = Math.max(26f, maxLines * lineHeight + 10f);

                if (content == null || y - rowHeight < margin + footerHeight) {
                    if (content != null) {
                        drawPrintableFooter(content, smallFont, margin, pageWidth, pageIndex);
                        content.close();
                    }
                    PDPage page = new PDPage(media);
                    document.addPage(page);
                    pageIndex++;
                    content = new PDPageContentStream(document, page, AppendMode.OVERWRITE, true);
                    drawPrintablePageHeader(
                            document, content, headerFont, normalFont, facultyName, semester,
                            academicYear, margin, pageWidth, pageHeight, tableWidth, columnWidths, headers
                    );
                    y = pageHeight - margin - 112f;
                }

                float rowBottom = y - rowHeight;
                content.setLineWidth(0.5f);
                content.setStrokingColor(190f / 255f, 190f / 255f, 190f / 255f);
                content.addRect(margin, rowBottom, tableWidth, rowHeight);
                content.stroke();
                float columnX = margin;
                for (int i = 0; i < wrappedCells.size(); i++) {
                    drawWrappedText(content, normalFont, 9f, wrappedCells.get(i), columnX + 5f, y - 12f, lineHeight);
                    columnX += columnWidths[i];
                    if (i < wrappedCells.size() - 1) {
                        content.moveTo(columnX, rowBottom);
                        content.lineTo(columnX, y);
                        content.stroke();
                    }
                }
                y = rowBottom;
            }
            if (content != null) {
                drawPrintableFooter(content, smallFont, margin, pageWidth, pageIndex);
                content.close();
            }
        } finally {
            if (content != null) content.close();
        }
    }

    private void drawPrintablePageHeader(
            PDDocument document,
            PDPageContentStream content,
            PDFont headerFont,
            PDFont normalFont,
            String facultyName,
            String semester,
            String academicYear,
            float margin,
            float pageWidth,
            float pageHeight,
            float tableWidth,
            float[] columnWidths,
            String[] headers
    ) throws IOException {
        content.setLineWidth(0.8f);
        content.addRect(margin / 2f, margin / 2f, pageWidth - margin, pageHeight - margin);
        content.stroke();

        float top = pageHeight - margin;
        try {
            PDImageXObject logoImage = PDImageXObject.createFromFile(
                    "src/main/resources/static/campus-logo.png", document
            );
            content.drawImage(logoImage, margin, top - 48f, 48f, 48f);
        } catch (IOException ignored) {
            // The schedule remains printable when the optional logo asset is missing.
        }

        drawText(content, headerFont, 15f, margin + 60f, top - 18f,
                "POLYTECHNIC UNIVERSITY OF THE PHILIPPINES");
        drawText(content, normalFont, 9.5f, margin + 60f, top - 34f, "Bataan Campus");
        drawText(content, headerFont, 10f, margin, top - 64f,
                "Faculty: " + Objects.toString(facultyName, "-"));
        drawText(content, normalFont, 9.5f, margin + tableWidth - 180f, top - 64f,
                Objects.toString(semester, "") + "  " + Objects.toString(academicYear, ""));

        float headerTop = top - 82f;
        float headerHeight = 24f;
        content.setNonStrokingColor(240f / 255f, 240f / 255f, 240f / 255f);
        content.addRect(margin, headerTop - headerHeight, tableWidth, headerHeight);
        content.fill();
        content.setNonStrokingColor(0f, 0f, 0f);
        content.setLineWidth(0.5f);
        float columnX = margin;
        for (int i = 0; i < headers.length; i++) {
            drawText(content, headerFont, 8.5f, columnX + 5f, headerTop - 15f, headers[i]);
            columnX += columnWidths[i];
            if (i < headers.length - 1) {
                content.moveTo(columnX, headerTop - headerHeight);
                content.lineTo(columnX, headerTop);
                content.stroke();
            }
        }
        content.addRect(margin, headerTop - headerHeight, tableWidth, headerHeight);
        content.stroke();
    }

    private void drawPrintableFooter(
            PDPageContentStream content,
            PDFont font,
            float margin,
            float pageWidth,
            int pageIndex
    ) throws IOException {
        drawText(content, font, 8f, margin, margin - 2f, "Generated by COSMOS");
        drawText(content, font, 8f, pageWidth - margin - 40f, margin - 2f, "Page " + pageIndex);
    }

    private void drawText(PDPageContentStream content, PDFont font, float fontSize, float x, float y, String text)
            throws IOException {
        content.beginText();
        content.setFont(font, fontSize);
        content.newLineAtOffset(x, y);
        content.showText(text);
        content.endText();
    }

    private void drawWrappedText(
            PDPageContentStream content,
            PDFont font,
            float fontSize,
            List<String> lines,
            float x,
            float y,
            float lineHeight
    ) throws IOException {
        for (String line : lines) {
            drawText(content, font, fontSize, x, y, line);
            y -= lineHeight;
        }
    }

    private String roomCode(Long roomId) {
        if (roomId == null) {
            return "-";
        }
        return roomRepository.findById(roomId).map(room -> Objects.toString(room.getCode(), "-")).orElse("-");
    }

    private List<String> wrapText(PDFont font, float fontSize, String text, float maxWidth) throws IOException {
        List<String> lines = new ArrayList<>();
        if (text == null || text.isBlank()) {
            lines.add("");
            return lines;
        }
        String[] words = text.split("\\s+");
        StringBuilder line = new StringBuilder();
        for (String w : words) {
            String candidate = line.length() == 0 ? w : line + " " + w;
            float wWidth = font.getStringWidth(candidate) / 1000 * fontSize;
            if (wWidth <= maxWidth) {
                if (line.length() > 0) line.append(' ');
                line.append(w);
            } else {
                if (line.length() > 0) {
                    lines.add(line.toString());
                    line = new StringBuilder(w);
                } else {
                    // single word too long: force split
                    String part = w;
                    while (font.getStringWidth(part) / 1000 * fontSize > maxWidth && part.length() > 1) {
                        part = part.substring(0, part.length() - 1);
                    }
                    lines.add(part + "-");
                    String rest = w.substring(part.length());
                    line = new StringBuilder(rest);
                }
            }
        }
        if (line.length() > 0) lines.add(line.toString());
        return lines;
    }
}
