package com.pup.bataan.cosmos.service;

import com.pup.bataan.cosmos.dto.request.CreateScheduleRequest;
import com.pup.bataan.cosmos.entity.Room;
import com.pup.bataan.cosmos.entity.ScheduleEntry;
import com.pup.bataan.cosmos.repository.RoomRepository;
import com.pup.bataan.cosmos.repository.ScheduleRepository;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.util.List;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class ScheduleServiceTest {

    @Mock
    private ScheduleRepository scheduleRepository;

    @Mock
    private RoomRepository roomRepository;

    @InjectMocks
    private ScheduleService scheduleService;

    @Test
    void createAllowsLectLabMeetingsOnSameDayAtDifferentTimes() {
        when(scheduleRepository.save(any(ScheduleEntry.class)))
                .thenAnswer(invocation -> invocation.getArgument(0));

        CreateScheduleRequest request = CreateScheduleRequest.builder()
                .subjectCode("CS101")
                .subjectName("Introduction to Programming")
                .facultyName("Faculty Member")
                .roomName("Room 1")
                .roomId(1L)
                .day("Monday")
                .startTime("07:00")
                .endTime("08:00")
                .type("Lec/Lab")
                .day2("Monday")
                .startTime2("08:00")
                .endTime2("10:00")
                .courseCode("BSCS")
                .yearLevel("1st Year")
                .section("Section 1")
                .semester("1st Semester")
                .academicYear("2025-2026")
                .build();

        scheduleService.create(request);

        ArgumentCaptor<ScheduleEntry> scheduleCaptor = ArgumentCaptor.forClass(ScheduleEntry.class);
        verify(scheduleRepository, times(2)).save(scheduleCaptor.capture());
        assertEquals("Monday", scheduleCaptor.getAllValues().get(0).getDay());
        assertEquals("Monday", scheduleCaptor.getAllValues().get(1).getDay());
        assertEquals("07:00", scheduleCaptor.getAllValues().get(0).getStartTime());
        assertEquals("08:00", scheduleCaptor.getAllValues().get(1).getStartTime());
    }

    @Test
    void checkConflictsIgnoresSameRoomDescriptionWhenRoomIdsDiffer() {
        when(scheduleRepository.findAll()).thenReturn(List.of(existingSchedule(2L, "Faculty B", "BSIE")));

        var result = scheduleService.checkConflicts(request(1L, "Faculty A", "BSIT"));

        assertFalse(result.isHasConflict());
    }

    @Test
    void checkConflictsIgnoresRoomWhenLabRoomHasNotBeenSelected() {
        when(scheduleRepository.findAll()).thenReturn(List.of(existingSchedule(2L, "Faculty B", "BSIE")));

        var result = scheduleService.checkConflicts(request(null, "Faculty A", "BSIT"));

        assertFalse(result.isHasConflict());
    }

    @Test
    void checkConflictsReportsMatchingFacultyAndRoomCode() {
        when(scheduleRepository.findAll()).thenReturn(List.of(existingSchedule(2L, "Faculty A", "BSIE")));
        when(roomRepository.findById(2L)).thenReturn(Optional.of(Room.builder().id(2L).code("BT-202").build()));

        var result = scheduleService.checkConflicts(request(1L, "Faculty A", "BSIT"));

        assertEquals(1, result.getConflicts().size());
        assertEquals(List.of("Faculty"), result.getConflicts().get(0).getConflictReasons());
        assertEquals("BT-202", result.getConflicts().get(0).getRoom());
    }

    private ScheduleEntry existingSchedule(Long roomId, String faculty, String courseCode) {
        return ScheduleEntry.builder()
                .id(10L)
                .subjectCode("CS101")
                .subjectName("Programming")
                .facultyName(faculty)
                .roomId(roomId)
                .roomName("Lecture Hall")
                .day("Monday")
                .startTime("09:00")
                .endTime("10:00")
                .courseCode(courseCode)
                .yearLevel("1st Year")
                .section("Section 1")
                .semester("1st Semester")
                .academicYear("2025-2026")
                .status("Active")
                .build();
    }

    private CreateScheduleRequest request(Long roomId, String faculty, String courseCode) {
        return CreateScheduleRequest.builder()
                .subjectCode("IT101")
                .subjectName("Computer Science")
                .facultyName(faculty)
                .roomName("Lecture Hall")
                .roomId(roomId)
                .day("Monday")
                .startTime("09:00")
                .endTime("10:00")
                .courseCode(courseCode)
                .yearLevel("1st Year")
                .section("Section 1")
                .semester("1st Semester")
                .academicYear("2025-2026")
                .status("Active")
                .build();
    }
}
