package com.pup.bataan.cosmos.service;

import com.pup.bataan.cosmos.entity.Room;
import com.pup.bataan.cosmos.entity.ScheduleEntry;
import com.pup.bataan.cosmos.repository.RoomRepository;
import com.pup.bataan.cosmos.repository.ScheduleRepository;
import org.apache.pdfbox.Loader;
import org.apache.pdfbox.pdmodel.PDDocument;
import org.apache.pdfbox.text.PDFTextStripper;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.util.List;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class PrintableServiceTest {

    @Mock
    private ScheduleRepository scheduleRepository;

    @Mock
    private RoomRepository roomRepository;

    @InjectMocks
    private PrintableService printableService;

    @Test
    void exportPdfUsesLandscapeColumnsAndRoomCodesOnly() throws Exception {
        ScheduleEntry schedule = ScheduleEntry.builder()
                .id(1L)
                .facultyName("Faculty Member")
                .subjectCode("MATH101")
                .subjectName("Introduction to differential and integral calculus with applications")
                .roomId(3L)
                .roomName("North Wing Work Study Area")
                .day("Monday")
                .startTime("07:30")
                .endTime("08:30")
                .courseCode("BSIT")
                .yearLevel("1st Year")
                .section("Section 1")
                .semester("1st Semester")
                .academicYear("2025-2026")
                .status("Active")
                .build();
        Room room = Room.builder().id(3L).code("BT-202").name("North Wing Work Study Area").build();
        when(scheduleRepository.findAll()).thenReturn(List.of(schedule));
        when(roomRepository.findAll()).thenReturn(List.of(room));
        when(roomRepository.findById(3L)).thenReturn(Optional.of(room));

        byte[] pdfBytes = printableService.buildMultiFacultyPdfBytes(
                "1st Semester", "2025-2026", null, null, null
        );

        try (PDDocument pdf = Loader.loadPDF(pdfBytes)) {
            String text = new PDFTextStripper().getText(pdf).replaceAll("\\s+", " ");
            assertTrue(pdf.getPage(0).getMediaBox().getWidth() > pdf.getPage(0).getMediaBox().getHeight());
            assertTrue(text.contains("BT-202"));
            assertFalse(text.contains("North Wing Work Study Area"));
            assertTrue(text.contains("#"));
            assertTrue(text.indexOf("SECTION") < text.indexOf("SECTION CODE"));
            assertTrue(text.indexOf("SECTION CODE") < text.indexOf("SUBJECT DESCRIPTION"));
            assertTrue(text.indexOf("SUBJECT DESCRIPTION") < text.indexOf("SCHEDULE"));
            assertTrue(text.indexOf("SCHEDULE") < text.indexOf("ROOM"));
            assertTrue(text.contains("BSIT 1-1"));
            assertTrue(text.contains("M 07:30AM-08:30AM"));
            assertTrue(text.contains("1 BSIT 1-1"));
            assertTrue(text.contains("MATH101"));
        }
    }
}
