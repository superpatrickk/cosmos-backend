package com.pup.bataan.cosmos.service;

import com.pup.bataan.cosmos.dto.response.DashboardScheduleItemResponse;
import com.pup.bataan.cosmos.dto.response.DashboardStatsResponse;
import com.pup.bataan.cosmos.entity.Room;
import com.pup.bataan.cosmos.entity.RoomStatus;
import com.pup.bataan.cosmos.entity.ScheduleEntry;
import com.pup.bataan.cosmos.repository.RoomRepository;
import com.pup.bataan.cosmos.repository.ScheduleRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDate;
import java.time.format.TextStyle;
import java.util.Map;
import java.util.List;
import java.util.Locale;
import java.util.stream.Collectors;

@Service
@RequiredArgsConstructor
@Transactional(readOnly = true)
public class DashboardService {

    private final RoomRepository roomRepository;
    private final ScheduleRepository scheduleRepository;

    public DashboardStatsResponse getStats() {
        int totalRooms = Math.toIntExact(roomRepository.countByArchivedFalse());
        int availableRooms = Math.toIntExact(roomRepository.countByStatusAndArchivedFalse(RoomStatus.AVAILABLE));
        int occupiedRooms = Math.toIntExact(roomRepository.countByStatusAndArchivedFalse(RoomStatus.OCCUPIED));
        int underMaintenance = Math.toIntExact(roomRepository.countByStatusAndArchivedFalse(RoomStatus.MAINTENANCE));

        return DashboardStatsResponse.builder()
                .totalRooms(totalRooms)
                .availableRooms(availableRooms)
                .occupiedRooms(occupiedRooms)
                .underMaintenance(underMaintenance)
                .build();
    }

    public List<DashboardScheduleItemResponse> getScheduleByDay(String day) {
        String normalizedDay = normalizeDay(day);
        Map<Long, String> roomCodes = roomRepository.findAll().stream()
                .collect(Collectors.toMap(Room::getId, Room::getCode));
        return scheduleRepository.findByDayIgnoreCaseAndStatusIgnoreCaseAndArchivedFalseOrderByStartTimeAsc(normalizedDay, "Active")
                .stream()
                .map(schedule -> toScheduleItem(schedule, roomCodes))
                .toList();
    }

    private String normalizeDay(String day) {
        if (day == null || day.isBlank()) {
            return getTodayName();
        }
        return day.trim();
    }

    private String getTodayName() {
        return LocalDate.now().getDayOfWeek().getDisplayName(TextStyle.FULL, Locale.ENGLISH);
    }

    private DashboardScheduleItemResponse toScheduleItem(ScheduleEntry entry, Map<Long, String> roomCodes) {
        return DashboardScheduleItemResponse.builder()
                .id(entry.getId())
                .code(entry.getSubjectCode())
                .subjectName(entry.getSubjectName())
                .faculty(entry.getFacultyName())
                .courseCode(entry.getCourseCode())
                .yearLevel(entry.getYearLevel())
                .section(entry.getSection())
                .startTime(entry.getStartTime())
                .endTime(entry.getEndTime())
                .room(roomCodes.getOrDefault(entry.getRoomId(), ""))
                .build();
    }
}
