package com.pup.bataan.cosmos.service;

import com.pup.bataan.cosmos.dto.response.DashboardScheduleItemResponse;
import com.pup.bataan.cosmos.entity.Room;
import com.pup.bataan.cosmos.entity.ScheduleEntry;
import com.pup.bataan.cosmos.repository.RoomRepository;
import com.pup.bataan.cosmos.repository.ScheduleRepository;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class DashboardServiceTest {

    @Mock
    private RoomRepository roomRepository;

    @Mock
    private ScheduleRepository scheduleRepository;

    @InjectMocks
    private DashboardService dashboardService;

    @Test
    void getScheduleByDayReturnsRoomCodeInsteadOfRoomName() {
        Room room = Room.builder()
                .id(1L)
                .code("BSA 1-2")
                .build();
        ScheduleEntry schedule = ScheduleEntry.builder()
                .id(10L)
                .roomId(1L)
                .roomName("Computer Laboratory")
                .day("Tuesday")
                .yearLevel("2nd Year")
                .status("Active")
                .build();

        when(roomRepository.findAll()).thenReturn(List.of(room));
        when(scheduleRepository.findByDayIgnoreCaseAndStatusIgnoreCaseAndArchivedFalseOrderByStartTimeAsc("Tuesday", "Active"))
                .thenReturn(List.of(schedule));

        List<DashboardScheduleItemResponse> result = dashboardService.getScheduleByDay("Tuesday");

        assertEquals(1, result.size());
        assertEquals("BSA 1-2", result.get(0).getRoom());
        assertEquals("2nd Year", result.get(0).getYearLevel());
    }
}
