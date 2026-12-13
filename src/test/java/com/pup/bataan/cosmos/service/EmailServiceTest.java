package com.pup.bataan.cosmos.service;

import com.pup.bataan.cosmos.entity.FacultyMember;
import com.pup.bataan.cosmos.entity.Room;
import com.pup.bataan.cosmos.entity.ScheduleEntry;
import com.pup.bataan.cosmos.exception.ApiExceptionHandler;
import com.pup.bataan.cosmos.repository.FacultyMemberRepository;
import com.pup.bataan.cosmos.repository.RoomRepository;
import com.pup.bataan.cosmos.repository.ScheduleRepository;
import jakarta.mail.Multipart;
import jakarta.mail.Session;
import jakarta.mail.internet.MimeMessage;
import jakarta.servlet.http.HttpServletRequest;
import org.apache.pdfbox.Loader;
import org.apache.pdfbox.pdmodel.PDDocument;
import org.apache.pdfbox.text.PDFTextStripper;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.mock.web.MockHttpServletRequest;
import org.springframework.test.util.ReflectionTestUtils;

import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.Properties;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class EmailServiceTest {

    @Mock
    private FacultyMemberRepository facultyMemberRepository;

    @Mock
    private ScheduleRepository scheduleRepository;

    @Mock
    private RoomRepository roomRepository;

    @Mock
    private org.springframework.mail.javamail.JavaMailSender javaMailSender;

    @InjectMocks
    private EmailService emailService;

    @BeforeEach
    void configureMailCredentials() {
        ReflectionTestUtils.setField(emailService, "fromEmail", "cosmos@example.com");
        ReflectionTestUtils.setField(emailService, "mailPassword", "test-password");
    }

    @Test
    void sendScheduleToFaculty_shouldSendEmail_whenFacultyHasSchedule() {
        FacultyMember faculty = FacultyMember.builder()
                .id(1L)
                .name("Dr. Jane Doe")
                .department("Computer Science")
                .email("jane.doe@example.com")
                .phone("09123456789")
                .build();

        ScheduleEntry schedule = ScheduleEntry.builder()
                .id(1L)
                .facultyName("Dr. Jane Doe")
                .subjectCode("CS101")
                .subjectName("Introduction to Programming")
                .roomName("Room 101")
                .day("Monday")
                .startTime("08:00")
                .endTime("10:00")
                .courseCode("BSCS")
                .yearLevel("2nd Year")
                .section("Section 2")
                .semester("First Semester")
                .academicYear("2025-2026")
                .build();

        MimeMessage mimeMessage = mock(MimeMessage.class);
        when(facultyMemberRepository.findById(1L)).thenReturn(Optional.of(faculty));
        when(scheduleRepository.findByFacultyNameContainingIgnoreCase("Dr. Jane Doe")).thenReturn(List.of(schedule));
        when(javaMailSender.createMimeMessage()).thenReturn(mimeMessage);

        int sentCount = emailService.sendScheduleToFaculty(1L);

        assertEquals(1, sentCount);
        verify(javaMailSender).send(mimeMessage);
    }

    @Test
    void sendScheduleToFaculty_shouldIncludeSubjectCodeAndWrappedScheduleDetails() throws Exception {
        FacultyMember faculty = FacultyMember.builder()
                .id(1L)
                .name("Dr. Jane Doe")
                .department("Computer Science")
                .email("jane.doe@example.com")
                .build();
        ScheduleEntry schedule = ScheduleEntry.builder()
                .id(1L)
                .facultyName("Dr. Jane Doe")
                .subjectCode("CS101")
                .subjectName("Introduction to Programming")
                .roomId(11L)
                .roomName("Computer Laboratory Building Room 101")
                .day("Monday")
                .startTime("08:00")
                .endTime("10:00")
                .courseCode("BSCS")
                .yearLevel("2nd Year")
                .section("Section 2")
                .semester("First Semester")
                .academicYear("2025-2026")
                .build();
        List<ScheduleEntry> schedules = new ArrayList<>();
        schedules.add(schedule);
        for (int index = 2; index <= 20; index++) {
            schedules.add(ScheduleEntry.builder()
                    .id((long) index)
                    .facultyName("Dr. Jane Doe")
                    .subjectCode("CS" + index)
                    .subjectName("Programming Subject " + index)
                    .roomName("Room " + index)
                    .day("Monday")
                    .startTime("08:00")
                    .endTime("10:00")
                    .courseCode("BSCS")
                    .yearLevel("2nd Year")
                    .section("Section 2")
                    .semester("First Semester")
                    .academicYear("2025-2026")
                    .build());
        }
        MimeMessage mimeMessage = new MimeMessage(Session.getInstance(new Properties()));
        when(facultyMemberRepository.findById(1L)).thenReturn(Optional.of(faculty));
        when(roomRepository.findById(11L)).thenReturn(Optional.of(Room.builder().id(11L).code("BT-202").build()));
        when(scheduleRepository.findByFacultyNameContainingIgnoreCase("Dr. Jane Doe")).thenReturn(schedules);
        when(javaMailSender.createMimeMessage()).thenReturn(mimeMessage);

        assertEquals(20, emailService.sendScheduleToFaculty(1L));

        Multipart multipart = (Multipart) mimeMessage.getContent();
        String htmlBody = (String) multipart.getBodyPart(0).getContent();
        assertTrue(htmlBody.contains(">1</strong></td>"));
        assertTrue(htmlBody.contains("Section Code"));
        assertTrue(htmlBody.contains("Subject Description"));
        assertTrue(htmlBody.contains("M 08:00AM-10:00AM"));
        assertTrue(htmlBody.contains("CS101"));
        assertTrue(htmlBody.contains("BT-202"));
        assertTrue(!htmlBody.contains("Computer Laboratory Building Room 101"));
        assertTrue(htmlBody.contains("BSCS 2-2"));
        assertTrue(htmlBody.indexOf(">Section</th>") < htmlBody.indexOf(">Section Code</th>"));
        assertTrue(htmlBody.indexOf(">Section Code</th>") < htmlBody.indexOf(">Subject Description</th>"));
        assertTrue(htmlBody.indexOf(">Subject Description</th>") < htmlBody.indexOf(">Schedule</th>"));

        byte[] pdfBytes = multipart.getBodyPart(1).getInputStream().readAllBytes();
        try (PDDocument pdf = Loader.loadPDF(pdfBytes)) {
            String pdfText = new PDFTextStripper().getText(pdf).replaceAll("\\s+", " ");
            assertTrue(pdfText.contains("SECTION CODE"));
            assertTrue(pdfText.contains("SUBJECT DESCRIPTION"));
            assertTrue(pdfText.contains("SCHEDULE"));
            assertTrue(pdfText.contains("ROOM"));
            assertTrue(pdfText.contains("M 08:00AM-10:00AM"));
            assertTrue(pdfText.contains("CS101"));
            assertTrue(pdfText.contains("Introduction to Programming"));
            assertTrue(pdfText.contains("BT-202"));
            assertTrue(!pdfText.contains("Computer Laboratory Building Room 101"));
            assertTrue(pdfText.contains("BSCS 2-2"));
            assertTrue(pdfText.contains("CS20"));
            assertTrue(pdf.getNumberOfPages() > 1);
            assertTrue(pdf.getPage(0).getMediaBox().getWidth() > pdf.getPage(0).getMediaBox().getHeight());
        }
    }

    @Test
    void apiExceptionHandler_shouldReturnMailErrorDetails_whenEmailSendFails() {
        ApiExceptionHandler exceptionHandler = new ApiExceptionHandler();
        HttpServletRequest request = new MockHttpServletRequest("POST", "/api/email/send-schedule/1");

        ResponseEntity<java.util.Map<String, Object>> response = exceptionHandler.handleMailFailure(
                new IllegalStateException("SMTP credentials are not configured. Set COSMOS_MAIL_USERNAME and COSMOS_MAIL_PASSWORD."),
                request
        );

        assertNotNull(response);
        assertEquals(HttpStatus.INTERNAL_SERVER_ERROR, response.getStatusCode());
        assertEquals("SMTP credentials are not configured. Set COSMOS_MAIL_USERNAME and COSMOS_MAIL_PASSWORD.",
                response.getBody().get("message"));
    }
}
