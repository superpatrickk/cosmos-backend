package com.pup.bataan.cosmos.service;

import com.pup.bataan.cosmos.dto.request.CreateScheduleRequest;
import com.pup.bataan.cosmos.entity.ScheduleEntry;
import com.pup.bataan.cosmos.repository.ScheduleRepository;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class ScheduleServiceTest {

    @Mock
    private ScheduleRepository scheduleRepository;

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
}
