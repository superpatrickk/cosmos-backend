package com.pup.bataan.cosmos.service;

import com.pup.bataan.cosmos.dto.response.ArchiveRecordResponse;
import com.pup.bataan.cosmos.entity.Course;
import com.pup.bataan.cosmos.entity.Curriculum;
import com.pup.bataan.cosmos.entity.FacultyMember;
import com.pup.bataan.cosmos.entity.Room;
import com.pup.bataan.cosmos.entity.ScheduleEntry;
import com.pup.bataan.cosmos.entity.Subject;
import com.pup.bataan.cosmos.exception.ResourceNotFoundException;
import com.pup.bataan.cosmos.repository.CourseRepository;
import com.pup.bataan.cosmos.repository.CurriculumRepository;
import com.pup.bataan.cosmos.repository.FacultyMemberRepository;
import com.pup.bataan.cosmos.repository.RoomRepository;
import com.pup.bataan.cosmos.repository.ScheduleRepository;
import com.pup.bataan.cosmos.repository.SubjectRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Locale;
import java.util.stream.Collectors;
import java.util.stream.Stream;

@Service
@RequiredArgsConstructor
@Transactional(readOnly = true)
public class ArchiveService {

    private final CourseRepository courseRepository;
    private final SubjectRepository subjectRepository;
    private final FacultyMemberRepository facultyMemberRepository;
    private final RoomRepository roomRepository;
    private final CurriculumRepository curriculumRepository;
    private final ScheduleRepository scheduleRepository;

    public List<ArchiveRecordResponse> getAll() {
        List<ArchiveRecordResponse> records = new ArrayList<>();
        courseRepository.findAll().stream().filter(Course::isArchived)
                .map(course -> record("Program", course.getId(), course.getCode() + " - " + course.getName(),
                        details(course.getDepartment(), course.getDuration())))
                .forEach(records::add);
        subjectRepository.findAll().stream().filter(Subject::isArchived)
                .map(subject -> record("Subject", subject.getId(), subject.getCode(),
                        details(subject.getCourse(), subject.getYearLevel(), subject.getSemester(), subject.getAcademicYear())))
                .forEach(records::add);
        facultyMemberRepository.findAll().stream().filter(FacultyMember::isArchived)
                .map(faculty -> record("Faculty", faculty.getId(), faculty.getName(),
                        details(faculty.getType(), faculty.getDepartment(), faculty.getEmail())))
                .forEach(records::add);
        roomRepository.findAll().stream().filter(Room::isArchived)
                .map(room -> record("Room", room.getId(), room.getCode(),
                        details(room.getName(), room.getBuilding(), room.getFloor())))
                .forEach(records::add);
        curriculumRepository.findAll().stream().filter(this::isArchived)
                .map(curriculum -> record("Curriculum", curriculum.getId(), curriculum.getProgram(),
                        details(curriculum.getYearLevel(), curriculum.getSemester(), curriculum.getAcademicYear())))
                .forEach(records::add);
        scheduleRepository.findAll().stream().filter(ScheduleEntry::isArchived)
                .map(schedule -> record("Schedule", schedule.getId(),
                        schedule.getSubjectCode() + " - " + schedule.getSection(),
                        details(schedule.getDay(), schedule.getStartTime() + "-" + schedule.getEndTime(),
                                schedule.getFacultyName(), schedule.getRoomName())))
                .forEach(records::add);

        return records.stream()
                .sorted(Comparator.comparing(ArchiveRecordResponse::getType)
                        .thenComparing(ArchiveRecordResponse::getTitle, String.CASE_INSENSITIVE_ORDER))
                .toList();
    }

    @Transactional
    public void archive(String type, Long id) {
        switch (normalizeType(type)) {
            case "program" -> setArchived(courseRepository.findById(id)
                    .orElseThrow(() -> notFound("Program", id)), true);
            case "subject" -> setArchived(subjectRepository.findById(id)
                    .orElseThrow(() -> notFound("Subject", id)), true);
            case "faculty" -> setArchived(facultyMemberRepository.findById(id)
                    .orElseThrow(() -> notFound("Faculty member", id)), true);
            case "room" -> setArchived(roomRepository.findById(id)
                    .orElseThrow(() -> notFound("Room", id)), true);
            case "curriculum" -> setArchived(curriculumRepository.findById(id)
                    .orElseThrow(() -> notFound("Curriculum", id)), true);
            case "schedule" -> setArchived(scheduleRepository.findById(id)
                    .orElseThrow(() -> notFound("Schedule", id)), true);
            default -> throw new IllegalArgumentException("Unsupported archive record type.");
        }
    }

    @Transactional
    public void restore(String type, Long id) {
        switch (normalizeType(type)) {
            case "program" -> setArchived(courseRepository.findById(id)
                    .orElseThrow(() -> notFound("Program", id)), false);
            case "subject" -> setArchived(subjectRepository.findById(id)
                    .orElseThrow(() -> notFound("Subject", id)), false);
            case "faculty" -> setArchived(facultyMemberRepository.findById(id)
                    .orElseThrow(() -> notFound("Faculty member", id)), false);
            case "room" -> setArchived(roomRepository.findById(id)
                    .orElseThrow(() -> notFound("Room", id)), false);
            case "curriculum" -> {
                Curriculum curriculum = curriculumRepository.findById(id)
                        .orElseThrow(() -> notFound("Curriculum", id));
                setArchived(curriculum, false);
                if ("Archived".equalsIgnoreCase(curriculum.getStatus())) {
                    curriculum.setStatus("Active");
                }
                curriculumRepository.save(curriculum);
            }
            case "schedule" -> setArchived(scheduleRepository.findById(id)
                    .orElseThrow(() -> notFound("Schedule", id)), false);
            default -> throw new IllegalArgumentException("Unsupported archive record type.");
        }
    }

    private void setArchived(Course course, boolean archived) {
        course.setArchived(archived);
        courseRepository.save(course);
    }

    private void setArchived(Subject subject, boolean archived) {
        subject.setArchived(archived);
        subjectRepository.save(subject);
    }

    private void setArchived(FacultyMember faculty, boolean archived) {
        faculty.setArchived(archived);
        facultyMemberRepository.save(faculty);
    }

    private void setArchived(Room room, boolean archived) {
        room.setArchived(archived);
        roomRepository.save(room);
    }

    private void setArchived(Curriculum curriculum, boolean archived) {
        curriculum.setArchived(archived);
        curriculumRepository.save(curriculum);
    }

    private void setArchived(ScheduleEntry schedule, boolean archived) {
        schedule.setArchived(archived);
        scheduleRepository.save(schedule);
    }

    private boolean isArchived(Curriculum curriculum) {
        return curriculum.isArchived() || "Archived".equalsIgnoreCase(curriculum.getStatus());
    }

    private ArchiveRecordResponse record(String type, Long id, String title, String details) {
        return ArchiveRecordResponse.builder()
                .id(id)
                .type(type)
                .title(title)
                .details(details)
                .build();
    }

    private String details(String... values) {
        return Stream.of(values)
                .filter(value -> value != null && !value.isBlank())
                .collect(Collectors.joining(" | "));
    }

    private String normalizeType(String type) {
        if (type == null || type.isBlank()) {
            throw new IllegalArgumentException("Archive record type is required.");
        }
        return type.trim().toLowerCase(Locale.ROOT);
    }

    private ResourceNotFoundException notFound(String type, Long id) {
        return new ResourceNotFoundException(type + " not found with id: " + id);
    }
}
