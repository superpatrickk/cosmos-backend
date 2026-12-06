package com.pup.bataan.cosmos.service;

import com.pup.bataan.cosmos.entity.FacultyMember;
import com.pup.bataan.cosmos.entity.ScheduleEntry;
import com.pup.bataan.cosmos.repository.FacultyMemberRepository;
import com.pup.bataan.cosmos.repository.ScheduleRepository;
import jakarta.activation.DataHandler;
import jakarta.mail.MessagingException;
import jakarta.mail.internet.MimeMessage;
import jakarta.mail.util.ByteArrayDataSource;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.apache.pdfbox.pdmodel.PDDocument;
import org.apache.pdfbox.pdmodel.PDPage;
import org.apache.pdfbox.pdmodel.PDPageContentStream;
import org.apache.pdfbox.pdmodel.common.PDRectangle;
import org.apache.pdfbox.pdmodel.font.PDFont;
import org.apache.pdfbox.pdmodel.font.PDType1Font;
import org.apache.pdfbox.pdmodel.font.Standard14Fonts.FontName;
import org.apache.pdfbox.pdmodel.graphics.image.PDImageXObject;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.core.io.ByteArrayResource;
import org.springframework.mail.MailException;
import org.springframework.mail.javamail.JavaMailSender;
import org.springframework.mail.javamail.MimeMessageHelper;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.function.Function;

@Service
@RequiredArgsConstructor
@Slf4j
public class EmailService {

    private final JavaMailSender mailSender;
    private final FacultyMemberRepository facultyMemberRepository;
    private final ScheduleRepository scheduleRepository;

    @Value("${spring.mail.username:}")
    private String fromEmail;

    @Value("${spring.mail.password:}")
    private String mailPassword;

    private static final Map<String, Integer> DAY_ORDER = Map.of(
            "Monday", 1,
            "Tuesday", 2,
            "Wednesday", 3,
            "Thursday", 4,
            "Friday", 5,
            "Saturday", 6,
            "Sunday", 7
    );

    @Transactional(readOnly = true)
    public int sendScheduleToFaculty(Long facultyId) {
        FacultyMember faculty = facultyMemberRepository.findById(facultyId)
                .orElseThrow(() -> new IllegalArgumentException("Faculty member not found."));

        List<ScheduleEntry> schedules = getFacultySchedules(faculty.getName());
        if (schedules.isEmpty()) {
            throw new IllegalArgumentException("No scheduled classes were found for this faculty member.");
        }

        if (faculty.getEmail() == null || faculty.getEmail().isBlank()) {
            throw new IllegalArgumentException("This faculty member has no registered email address.");
        }

        sendHtmlEmail(
                faculty.getEmail(),
                "Your Teaching Schedule",
                buildScheduleEmailBody(faculty, schedules),
                faculty,
                schedules
        );

        return schedules.size();
    }

    @Transactional(readOnly = true)
    public int sendScheduleToAllFaculty() {
        List<FacultyMember> facultyMembers = facultyMemberRepository.findAllByOrderByNameAsc();
        int sentCount = 0;

        for (FacultyMember faculty : facultyMembers) {
            if (faculty.getEmail() == null || faculty.getEmail().isBlank()) {
                continue;
            }

            List<ScheduleEntry> schedules = getFacultySchedules(faculty.getName());
            if (schedules.isEmpty()) {
                continue;
            }

            sendHtmlEmail(
                    faculty.getEmail(),
                    "Your Teaching Schedule",
                    buildScheduleEmailBody(faculty, schedules),
                    faculty,
                    schedules
            );
            sentCount++;
        }

        if (sentCount == 0) {
            throw new IllegalArgumentException("No faculty schedule emails could be sent because no valid faculty schedules were found.");
        }

        return sentCount;
    }

    public void sendPasswordResetEmail(String toEmail, String resetUrl) {
        String htmlBody = """
                <html><body style="font-family: Arial, sans-serif; color: #222; line-height: 1.6;">
                  <div style="max-width: 560px; margin: 0 auto; padding: 28px; border: 1px solid #eee; border-radius: 12px;">
                    <h2 style="margin-top: 0; color: #7d1f1f;">COSMOS Password Reset</h2>
                    <p>We received a request to reset the password for your COSMOS account.</p>
                    <p><a href="%s" style="display: inline-block; padding: 12px 20px; border-radius: 8px; background: #7d1f1f; color: #fff; text-decoration: none;">Reset password</a></p>
                    <p>This link expires in 30 minutes and can only be used once. If you did not request a reset, you can ignore this email.</p>
                  </div>
                </body></html>
                """.formatted(org.springframework.web.util.HtmlUtils.htmlEscape(resetUrl));

        try {
            MimeMessage message = mailSender.createMimeMessage();
            MimeMessageHelper helper = new MimeMessageHelper(
                    message, true, StandardCharsets.UTF_8.name()
            );
            helper.setFrom(fromEmail);
            helper.setTo(toEmail);
            helper.setSubject("Reset your COSMOS password");
            helper.setText(
                    "Use this link to reset your COSMOS password. It expires in 30 minutes and can only be used once:\n"
                            + resetUrl
                            + "\n\nIf you did not request a reset, you can ignore this email.",
                    htmlBody
            );
            mailSender.send(message);
        } catch (MailException | MessagingException exception) {
            log.error("Failed to send a password reset email.", exception);
            throw new IllegalStateException(
                    "Unable to send password reset instructions. Please try again later."
            );
        }
    }

    private List<ScheduleEntry> getFacultySchedules(String facultyName) {
        return scheduleRepository.findByFacultyNameContainingIgnoreCase(facultyName)
                .stream()
                .sorted(Comparator
                        .comparingInt((ScheduleEntry schedule) -> DAY_ORDER.getOrDefault(schedule.getDay(), 99))
                        .thenComparing(ScheduleEntry::getStartTime)
                        .thenComparing(ScheduleEntry::getSubjectCode))
                .toList();
    }

    private String buildScheduleEmailBody(FacultyMember faculty, List<ScheduleEntry> schedules) {
        StringBuilder html = new StringBuilder();
        String headerCellStyle = "padding: 9px; border: 1px solid #ddd; text-align: left; overflow-wrap: anywhere; word-break: break-word;";
        String cellStyle = "padding: 9px; border: 1px solid #ddd; vertical-align: top; overflow-wrap: anywhere; word-break: break-word;";
        html.append("<html><body style=\"font-family: Arial, sans-serif; color: #222; line-height: 1.6;\">")
                .append("<div style=\"max-width: 720px; margin: 0 auto; padding: 24px; border: 1px solid #eee; border-radius: 12px;\">")
                .append("<h2 style=\"margin-bottom: 12px; color: #7d1f1f;\">COSMOS Faculty Schedule</h2>")
                .append("<p>Dear <strong>")
                .append(escapeHtml(faculty.getName()))
                .append("</strong>,</p>")
                .append("<p>Your assigned classes for the current semester are listed below.</p>")
                .append("<table style=\"width: 100%; table-layout: fixed; border-collapse: collapse; margin-top: 18px; font-size: 13px;\">")
                .append("<thead><tr style=\"background: #f7f7f7; text-align: left;\">")
                .append("<th style=\"").append(headerCellStyle).append(" width: 11%;\">Day</th>")
                .append("<th style=\"").append(headerCellStyle).append(" width: 13%;\">Subject Code</th>")
                .append("<th style=\"").append(headerCellStyle).append(" width: 24%;\">Subject Description</th>")
                .append("<th style=\"").append(headerCellStyle).append(" width: 17%;\">Time</th>")
                .append("<th style=\"").append(headerCellStyle).append(" width: 17%;\">Room</th>")
                .append("<th style=\"").append(headerCellStyle).append(" width: 18%;\">Program / Year / Section</th>")
                .append("</tr></thead><tbody>");

        for (ScheduleEntry schedule : schedules) {
            html.append("<tr>")
                    .append("<td style=\"").append(cellStyle).append("\">")
                    .append(escapeHtml(Objects.toString(schedule.getDay(), "-")))
                    .append("</td>")
                    .append("<td style=\"").append(cellStyle).append("\"><strong>")
                    .append(escapeHtml(Objects.toString(schedule.getSubjectCode(), "-")))
                    .append("</strong></td>")
                    .append("<td style=\"").append(cellStyle).append("\">")
                    .append(escapeHtml(Objects.toString(schedule.getSubjectName(), "-")))
                    .append("</td>")
                    .append("<td style=\"").append(cellStyle).append("\">")
                    .append(escapeHtml(Objects.toString(schedule.getStartTime(), "-")))
                    .append(" - ")
                    .append(escapeHtml(Objects.toString(schedule.getEndTime(), "-")))
                    .append("</td>")
                    .append("<td style=\"").append(cellStyle).append("\">")
                    .append(escapeHtml(Objects.toString(schedule.getRoomName(), "-")))
                    .append("</td>")
                    .append("<td style=\"").append(cellStyle).append("\">")
                    .append(escapeHtml(formatProgramYearSection(schedule)))
                    .append("</td>")
                    .append("</tr>");
        }

        html.append("</tbody></table>")
                .append("<p style=\"margin-top: 20px;\">Thank you,<br><strong>COSMOS Academic Scheduling Team</strong></p>")
                .append("</div>")
                .append("</body></html>");

        return html.toString();
    }

    private void sendHtmlEmail(String toEmail, String subject, String htmlBody, FacultyMember faculty, List<ScheduleEntry> schedules) {
        if (fromEmail == null || fromEmail.isBlank() || mailPassword == null || mailPassword.isBlank()) {
            throw new IllegalStateException(
                    "SMTP credentials are not configured. Set COSMOS_MAIL_USERNAME and COSMOS_MAIL_PASSWORD before sending emails."
            );
        }

        try {
            byte[] pdfBytes = buildSchedulePdfBytes(faculty, schedules);

            MimeMessage mimeMessage = mailSender.createMimeMessage();
            mimeMessage.setFrom(fromEmail);
            mimeMessage.setRecipients(MimeMessage.RecipientType.TO, toEmail);
            mimeMessage.setSubject(subject, StandardCharsets.UTF_8.name());

            // Build multipart manually so we can set RFC2231 filename for attachments
            jakarta.mail.Multipart multipart = new jakarta.mail.internet.MimeMultipart();

            jakarta.mail.BodyPart htmlPart = new jakarta.mail.internet.MimeBodyPart();
            htmlPart.setContent(htmlBody, "text/html; charset=UTF-8");
            multipart.addBodyPart(htmlPart);

            String safeName = sanitizeForFilename(Objects.toString(faculty.getName(), "faculty"));
            String attachmentName = safeName + " - Schedule.pdf";
            String asciiFallback = attachmentName.replaceAll("[^\\x20-\\x7E]", "_");
            String utf8Enc = java.net.URLEncoder.encode(attachmentName, StandardCharsets.UTF_8);

            jakarta.mail.BodyPart attachPart = new jakarta.mail.internet.MimeBodyPart();
            ByteArrayDataSource ds = new ByteArrayDataSource(pdfBytes, "application/pdf");
            attachPart.setDataHandler(new DataHandler(ds));
            // set a safe fallback filename and a RFC2231 UTF-8 filename*
            attachPart.setFileName(asciiFallback);
            attachPart.setHeader("Content-Disposition", "attachment; filename=\"" + asciiFallback + "\"; filename*=UTF-8''" + utf8Enc);
            multipart.addBodyPart(attachPart);

            mimeMessage.setContent(multipart);
            mailSender.send(mimeMessage);
        } catch (MailException | MessagingException | IOException e) {
            log.error("Failed to send schedule email to {}: {}", toEmail, e.getMessage(), e);
            throw new IllegalStateException(
                    "Unable to send schedule email to " + toEmail + ". Check SMTP credentials and mailbox settings. Root cause: " + e.getMessage(),
                    e
            );
        }
    }

    private byte[] buildSchedulePdfBytes(FacultyMember faculty, List<ScheduleEntry> schedules) throws IOException {
        try (PDDocument document = new PDDocument(); ByteArrayOutputStream outputStream = new ByteArrayOutputStream()) {
            PDRectangle pageSize = new PDRectangle(PDRectangle.LETTER.getHeight(), PDRectangle.LETTER.getWidth());
            float margin = 36f;
            float[] columnWidths = {58f, 80f, 176f, 98f, 135f, 173f};
            float tableWidth = pageSize.getWidth() - margin * 2;
            float lineHeight = 11.5f;
            float pageBottomLimit = margin + 30f;
            PDFont regularFont = new PDType1Font(FontName.HELVETICA);
            PDFont boldFont = new PDType1Font(FontName.HELVETICA_BOLD);

            PDPage page = new PDPage(pageSize);
            document.addPage(page);
            PDPageContentStream content = new PDPageContentStream(document, page);
            try {
                float y = drawSchedulePdfPageHeader(
                        document, page, content, faculty, schedules, margin, tableWidth, columnWidths,
                        regularFont, boldFont
                );
                for (ScheduleEntry schedule : schedules) {
                    List<String> cellValues = List.of(
                            Objects.toString(schedule.getDay(), "-"),
                            Objects.toString(schedule.getSubjectCode(), "-"),
                            Objects.toString(schedule.getSubjectName(), "-"),
                            Objects.toString(schedule.getStartTime(), "-") + " - "
                                    + Objects.toString(schedule.getEndTime(), "-"),
                            Objects.toString(schedule.getRoomName(), "-"),
                            formatProgramYearSection(schedule)
                    );
                    List<List<String>> wrappedCells = new ArrayList<>();
                    int maxLines = 1;
                    for (int i = 0; i < cellValues.size(); i++) {
                        List<String> lines = wrapPdfText(
                                regularFont, 9f, cellValues.get(i), columnWidths[i] - 10f
                        );
                        wrappedCells.add(lines);
                        maxLines = Math.max(maxLines, lines.size());
                    }

                    float rowHeight = Math.max(26f, maxLines * lineHeight + 10f);
                    if (y - rowHeight < pageBottomLimit) {
                        drawSchedulePdfFooter(content, margin);
                        content.close();

                        page = new PDPage(pageSize);
                        document.addPage(page);
                        content = new PDPageContentStream(document, page);
                        y = drawSchedulePdfPageHeader(
                                document, page, content, faculty, schedules, margin, tableWidth,
                                columnWidths, regularFont, boldFont
                        );
                    }

                    float rowBottom = y - rowHeight;
                    content.setLineWidth(0.5f);
                    content.setStrokingColor(190f / 255f, 190f / 255f, 190f / 255f);
                    content.addRect(margin, rowBottom, tableWidth, rowHeight);
                    content.stroke();

                    float columnX = margin;
                    for (int i = 0; i < columnWidths.length - 1; i++) {
                        columnX += columnWidths[i];
                        content.moveTo(columnX, rowBottom);
                        content.lineTo(columnX, y);
                        content.stroke();
                    }

                    columnX = margin;
                    for (int i = 0; i < wrappedCells.size(); i++) {
                        drawWrappedPdfText(
                                content, regularFont, 9f, wrappedCells.get(i), columnX + 5f,
                                y - 12f, lineHeight
                        );
                        columnX += columnWidths[i];
                    }
                    y = rowBottom;
                }

                drawSchedulePdfFooter(content, margin);
            } finally {
                content.close();
            }

            document.save(outputStream);
            return outputStream.toByteArray();
        }
    }

    private float drawSchedulePdfPageHeader(
            PDDocument document,
            PDPage page,
            PDPageContentStream content,
            FacultyMember faculty,
            List<ScheduleEntry> schedules,
            float margin,
            float tableWidth,
            float[] columnWidths,
            PDFont regularFont,
            PDFont boldFont
    ) throws IOException {
        float pageWidth = page.getMediaBox().getWidth();
        float pageHeight = page.getMediaBox().getHeight();
        content.setLineWidth(1f);
        content.addRect(margin / 2f, margin / 2f, pageWidth - margin, pageHeight - margin);
        content.stroke();

        float top = pageHeight - margin;
        float logoSize = 48f;
        PDImageXObject logoImage = PDImageXObject.createFromFile(
                "src/main/resources/static/campus-logo.png", document
        );
        content.drawImage(logoImage, margin, top - logoSize, logoSize, logoSize);
        drawPdfText(content, boldFont, 17f, margin + logoSize + 14f, top - 20f,
                "POLYTECHNIC UNIVERSITY OF THE PHILIPPINES");
        drawPdfText(content, regularFont, 10f, margin + logoSize + 14f, top - 37f, "Bataan Campus");

        float y = top - logoSize - 14f;
        String facultyLine = "Faculty: " + Objects.toString(faculty.getName(), "-")
                + "    Term: " + summarizeScheduleValue(schedules, ScheduleEntry::getSemester, "Not specified");
        y = drawWrappedPdfText(content, regularFont, 9.5f, facultyLine, margin, y, tableWidth, 12f) - 2f;

        String departmentLine = "Department: " + Objects.toString(faculty.getDepartment(), "Academic Affairs")
                + "    Academic Year: "
                + summarizeScheduleValue(schedules, ScheduleEntry::getAcademicYear, "Not specified");
        y = drawWrappedPdfText(content, regularFont, 9.5f, departmentLine, margin, y, tableWidth, 12f);

        float dividerY = y - 3f;
        content.moveTo(margin, dividerY);
        content.lineTo(pageWidth - margin, dividerY);
        content.stroke();

        float headerTop = dividerY - 10f;
        float headerHeight = 25f;
        content.setNonStrokingColor(240f / 255f, 240f / 255f, 240f / 255f);
        content.addRect(margin, headerTop - headerHeight, tableWidth, headerHeight);
        content.fill();
        content.setNonStrokingColor(0f, 0f, 0f);

        String[] headers = {"DAY", "SUBJECT CODE", "SUBJECT DESCRIPTION", "TIME", "ROOM", "PROGRAM / YEAR / SECTION"};
        float columnX = margin;
        for (int i = 0; i < headers.length; i++) {
            drawPdfText(content, boldFont, 8.5f, columnX + 5f, headerTop - 16f, headers[i]);
            columnX += columnWidths[i];
            if (i < headers.length - 1) {
                content.moveTo(columnX, headerTop - headerHeight);
                content.lineTo(columnX, headerTop);
                content.stroke();
            }
        }
        content.setLineWidth(0.5f);
        content.addRect(margin, headerTop - headerHeight, tableWidth, headerHeight);
        content.stroke();
        return headerTop - headerHeight;
    }

    private void drawSchedulePdfFooter(PDPageContentStream content, float margin) throws IOException {
        drawPdfText(content, new PDType1Font(FontName.HELVETICA_OBLIQUE), 8f, margin, margin + 9f,
                "Generated by COSMOS. This document contains schedule-related details only.");
    }

    private String summarizeScheduleValue(
            List<ScheduleEntry> schedules,
            Function<ScheduleEntry, String> valueGetter,
            String fallback
    ) {
        List<String> values = schedules.stream()
                .map(valueGetter)
                .filter(Objects::nonNull)
                .map(String::trim)
                .filter(value -> !value.isEmpty())
                .distinct()
                .toList();
        if (values.isEmpty()) {
            return fallback;
        }
        return values.size() == 1 ? values.get(0) : "Multiple";
    }

    private String formatProgramYearSection(ScheduleEntry schedule) {
        String program = Objects.toString(schedule.getCourseCode(), "").trim();
        String year = Objects.toString(schedule.getYearLevel(), "").trim();
        String section = Objects.toString(schedule.getSection(), "").trim();
        String yearNumber = firstNumber(year);
        String sectionNumber = firstNumber(section);

        if (yearNumber != null) {
            year = yearNumber;
        } else {
            year = year.replaceFirst("(?i)\\s*year$", "").trim();
        }
        if (sectionNumber != null) {
            section = sectionNumber;
        } else {
            section = section.replaceFirst("(?i)^section\\s*", "").trim();
        }

        String levelAndSection;
        if (!year.isEmpty() && !section.isEmpty()) {
            levelAndSection = year + "-" + section;
        } else {
            levelAndSection = year.isEmpty() ? section : year;
        }
        if (program.isEmpty()) {
            return levelAndSection.isEmpty() ? "-" : levelAndSection;
        }
        return levelAndSection.isEmpty() ? program : program + " " + levelAndSection;
    }

    private String firstNumber(String value) {
        String digits = value.replaceAll("\\D", "");
        return digits.isEmpty() ? null : digits;
    }

    private List<String> wrapPdfText(PDFont font, float fontSize, String text, float maxWidth) throws IOException {
        String value = text == null || text.isBlank() ? "-" : text.trim();
        List<String> lines = new ArrayList<>();
        StringBuilder line = new StringBuilder();

        for (String word : value.split("\\s+")) {
            String candidate = line.isEmpty() ? word : line + " " + word;
            if (font.getStringWidth(candidate) * fontSize / 1000f <= maxWidth) {
                line.setLength(0);
                line.append(candidate);
                continue;
            }
            if (!line.isEmpty()) {
                lines.add(line.toString());
                line.setLength(0);
            }
            if (font.getStringWidth(word) * fontSize / 1000f <= maxWidth) {
                line.append(word);
                continue;
            }
            for (char character : word.toCharArray()) {
                if (!line.isEmpty()
                        && font.getStringWidth(line.toString() + character) * fontSize / 1000f > maxWidth) {
                    lines.add(line.toString());
                    line.setLength(0);
                }
                line.append(character);
            }
        }

        if (!line.isEmpty()) {
            lines.add(line.toString());
        }
        return lines.isEmpty() ? List.of("-") : lines;
    }

    private float drawWrappedPdfText(
            PDPageContentStream content,
            PDFont font,
            float fontSize,
            String text,
            float x,
            float y,
            float maxWidth,
            float lineHeight
    ) throws IOException {
        List<String> lines = wrapPdfText(font, fontSize, text, maxWidth);
        drawWrappedPdfText(content, font, fontSize, lines, x, y, lineHeight);
        return y - lines.size() * lineHeight;
    }

    private void drawWrappedPdfText(
            PDPageContentStream content,
            PDFont font,
            float fontSize,
            List<String> lines,
            float x,
            float y,
            float lineHeight
    ) throws IOException {
        for (String line : lines) {
            drawPdfText(content, font, fontSize, x, y, line);
            y -= lineHeight;
        }
    }

    private void drawPdfText(
            PDPageContentStream content,
            PDFont font,
            float fontSize,
            float x,
            float y,
            String text
    ) throws IOException {
        content.setFont(font, fontSize);
        content.beginText();
        content.newLineAtOffset(x, y);
        content.showText(text);
        content.endText();
    }

    private String sanitizeForFilename(String input) {
        if (input == null) return "faculty";
        // Replace characters that are unsafe in filenames with underscore
        String sanitized = input.replaceAll("[\\\\/:*?\"<>|\\s]+", "_").trim();
        if (sanitized.isEmpty()) return "faculty";
        // Limit length to avoid overly long filenames
        return sanitized.length() > 100 ? sanitized.substring(0, 100) : sanitized;
    }

    private String escapeHtml(String value) {
        if (value == null) {
            return "";
        }

        return value
                .replace("&", "&amp;")
                .replace("<", "&lt;")
                .replace(">", "&gt;")
                .replace("\"", "&quot;")
                .replace("'", "&#39;");
    }
}
