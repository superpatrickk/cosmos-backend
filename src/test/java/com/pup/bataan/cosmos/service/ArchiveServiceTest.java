package com.pup.bataan.cosmos.service;

import com.pup.bataan.cosmos.dto.response.ArchiveRecordResponse;
import com.pup.bataan.cosmos.entity.Course;
import com.pup.bataan.cosmos.entity.CourseStatus;
import com.pup.bataan.cosmos.entity.Curriculum;
import com.pup.bataan.cosmos.repository.CourseRepository;
import com.pup.bataan.cosmos.repository.CurriculumRepository;
import com.pup.bataan.cosmos.repository.FacultyMemberRepository;
import com.pup.bataan.cosmos.repository.RoomRepository;
import com.pup.bataan.cosmos.repository.ScheduleRepository;
import com.pup.bataan.cosmos.repository.SubjectRepository;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.util.List;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class ArchiveServiceTest {

    @Mock
    private CourseRepository courseRepository;
    @Mock
    private SubjectRepository subjectRepository;
    @Mock
    private FacultyMemberRepository facultyMemberRepository;
    @Mock
    private RoomRepository roomRepository;
    @Mock
    private CurriculumRepository curriculumRepository;
    @Mock
    private ScheduleRepository scheduleRepository;

    @InjectMocks
    private ArchiveService archiveService;

    @Test
    void archiveProgramPreservesOperationalStatus() {
        Course course = Course.builder()
                .id(1L)
                .code("BSCS")
                .name("Computer Science")
                .status(CourseStatus.ACTIVE)
                .build();
        when(courseRepository.findById(1L)).thenReturn(Optional.of(course));

        archiveService.archive("PROGRAM", 1L);

        assertTrue(course.isArchived());
        assertEquals(CourseStatus.ACTIVE, course.getStatus());
        verify(courseRepository).save(course);
    }

    @Test
    void restoreLegacyArchivedCurriculumMakesItActive() {
        Curriculum curriculum = Curriculum.builder()
                .id(2L)
                .program("BSCS")
                .status("Archived")
                .build();
        when(curriculumRepository.findById(2L)).thenReturn(Optional.of(curriculum));

        archiveService.restore("curriculum", 2L);

        assertFalse(curriculum.isArchived());
        assertEquals("Active", curriculum.getStatus());
        verify(curriculumRepository, org.mockito.Mockito.times(2)).save(any(Curriculum.class));
    }

    @Test
    void archiveDestinationReturnsOnlyArchivedPrograms() {
        Course archived = Course.builder()
                .id(1L)
                .code("BSCS")
                .name("Computer Science")
                .archived(true)
                .build();
        Course active = Course.builder()
                .id(2L)
                .code("BSIT")
                .name("Information Technology")
                .build();
        when(courseRepository.findAll()).thenReturn(List.of(archived, active));
        when(subjectRepository.findAll()).thenReturn(List.of());
        when(facultyMemberRepository.findAll()).thenReturn(List.of());
        when(roomRepository.findAll()).thenReturn(List.of());
        when(curriculumRepository.findAll()).thenReturn(List.of());
        when(scheduleRepository.findAll()).thenReturn(List.of());

        List<ArchiveRecordResponse> records = archiveService.getAll();

        assertEquals(1, records.size());
        assertEquals("Program", records.get(0).getType());
        assertEquals(1L, records.get(0).getId());
    }
}
