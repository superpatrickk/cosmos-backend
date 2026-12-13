package com.pup.bataan.cosmos.service;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.pup.bataan.cosmos.dto.request.CreateCurriculumRequest;
import com.pup.bataan.cosmos.dto.request.UpdateCurriculumRequest;
import com.pup.bataan.cosmos.dto.response.CurriculumResponse;
import com.pup.bataan.cosmos.entity.Curriculum;
import com.pup.bataan.cosmos.exception.ResourceNotFoundException;
import com.pup.bataan.cosmos.repository.CurriculumRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.ArrayList;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

@Service
@RequiredArgsConstructor
@Transactional(readOnly = true)
public class CurriculumService {

    private final CurriculumRepository curriculumRepository;
    private final ObjectMapper objectMapper;

    public List<CurriculumResponse> getAll() {
        return curriculumRepository.findAllByOrderByProgramAscYearLevelAscSemesterAsc()
                .stream()
                .filter(curriculum -> !isArchived(curriculum))
                .map(this::toResponse)
                .toList();
    }

    public CurriculumResponse getById(Long id) {
        return toResponse(findEntityById(id));
    }

    public List<CurriculumResponse> getByProgram(String program) {
        return curriculumRepository.findByProgram(program)
                .stream()
                .filter(curriculum -> !isArchived(curriculum))
                .map(this::toResponse)
                .toList();
    }

    public List<CurriculumResponse> getByAcademicYear(String academicYear) {
        return curriculumRepository.findByAcademicYear(academicYear)
                .stream()
                .filter(curriculum -> !isArchived(curriculum))
                .map(this::toResponse)
                .toList();
    }

    @Transactional
    public CurriculumResponse create(CreateCurriculumRequest request) {
        validateAcademicYear(request.getAcademicYear());
        Curriculum curriculum = Curriculum.builder()
                .program(request.getProgram().trim())
                .yearLevel(serializeYearLevels(request.getYearLevels(), request.getYearLevel()))
                .semester(request.getSemester().trim())
                .academicYear(request.getAcademicYear().trim())
                .status(request.getStatus() != null ? request.getStatus() : "Active")
                .description(request.getDescription() != null ? request.getDescription().trim() : "")
                .subjectsJson(serializeSubjects(request.getSubjects()))
                .build();

        return toResponse(curriculumRepository.save(curriculum));
    }

    @Transactional
    public CurriculumResponse update(Long id, UpdateCurriculumRequest request) {
        Curriculum curriculum = findEntityById(id);
        if (request.getAcademicYear() != null && !request.getAcademicYear().isBlank()) {
            validateAcademicYear(request.getAcademicYear());
        }

        if (request.getProgram() != null && !request.getProgram().isBlank()) {
            curriculum.setProgram(request.getProgram().trim());
        }
        if ((request.getYearLevels() != null && !request.getYearLevels().isEmpty())
                || (request.getYearLevel() != null && !request.getYearLevel().isBlank())) {
            curriculum.setYearLevel(serializeYearLevels(request.getYearLevels(), request.getYearLevel()));
        }
        if (request.getSemester() != null && !request.getSemester().isBlank()) {
            curriculum.setSemester(request.getSemester().trim());
        }
        if (request.getAcademicYear() != null && !request.getAcademicYear().isBlank()) {
            curriculum.setAcademicYear(request.getAcademicYear().trim());
        }
        if (request.getStatus() != null && !request.getStatus().isBlank()) {
            curriculum.setStatus(request.getStatus().trim());
        }
        if (request.getDescription() != null && !request.getDescription().isBlank()) {
            curriculum.setDescription(request.getDescription().trim());
        }
        if (request.getSubjects() != null && !request.getSubjects().isEmpty()) {
            curriculum.setSubjectsJson(serializeSubjects(request.getSubjects()));
        }

        return toResponse(curriculumRepository.save(curriculum));
    }

    private boolean isArchived(Curriculum curriculum) {
        return curriculum.isArchived() || "Archived".equalsIgnoreCase(curriculum.getStatus());
    }

    private Curriculum findEntityById(Long id) {
        return curriculumRepository.findById(id)
                .filter(curriculum -> !isArchived(curriculum))
                .orElseThrow(() -> new ResourceNotFoundException("Curriculum not found with id: " + id));
    }

    private void validateAcademicYear(String academicYear) {
        if (academicYear == null
                || !academicYear.matches("\\d{4}-\\d{4}")) {
            throw new IllegalArgumentException("Academic year must use the format YYYY-YYYY.");
        }
        String[] years = academicYear.trim().split("-");
        int first = Integer.parseInt(years[0]);
        int second = Integer.parseInt(years[1]);
        if (second != first + 1) {
            throw new IllegalArgumentException("Academic year must span exactly one consecutive year.");
        }
    }

    private String serializeSubjects(List<Map<String, Object>> subjects) {
        try {
            return objectMapper.writeValueAsString(subjects != null ? subjects : List.of());
        } catch (Exception e) {
            return "[]";
        }
    }

    private String serializeYearLevels(List<String> yearLevels, String legacyYearLevel) {
        List<String> values = yearLevels != null && !yearLevels.isEmpty()
                ? yearLevels
                : parseYearLevels(legacyYearLevel);
        return String.join(", ", values);
    }

    private List<String> parseYearLevels(String value) {
        if (value == null || value.isBlank()) {
            return List.of();
        }

        Set<String> normalized = new LinkedHashSet<>();
        for (String part : value.split("(?i)\\s*(?:,|&|\\band\\b)\\s*")) {
            String year = part.trim();
            if (!year.isEmpty()) {
                normalized.add(year);
            }
        }
        return new ArrayList<>(normalized);
    }

    private List<Map<String, Object>> deserializeSubjects(String subjectsJson) {
        if (subjectsJson == null || subjectsJson.isBlank()) {
            return List.of();
        }
        try {
            return objectMapper.readValue(subjectsJson, List.class);
        } catch (Exception e) {
            return List.of();
        }
    }

    private Integer calculateTotalUnits(List<Map<String, Object>> subjects) {
        if (subjects == null || subjects.isEmpty()) {
            return 0;
        }
        return subjects.stream()
                .mapToInt(subject -> {
                    Object units = subject.get("units");
                    if (units instanceof Number) {
                        return ((Number) units).intValue();
                    }
                    return 0;
                })
                .sum();
    }

    private CurriculumResponse toResponse(Curriculum curriculum) {
        List<Map<String, Object>> subjects = deserializeSubjects(curriculum.getSubjectsJson());
        Integer totalUnits = calculateTotalUnits(subjects);

        return CurriculumResponse.builder()
                .id(curriculum.getId())
                .program(curriculum.getProgram())
                .yearLevel(curriculum.getYearLevel())
                .yearLevels(parseYearLevels(curriculum.getYearLevel()))
                .semester(curriculum.getSemester())
                .academicYear(curriculum.getAcademicYear())
                .status(curriculum.getStatus())
                .description(curriculum.getDescription())
                .subjects(subjects)
                .totalSubjects(subjects.size())
                .totalUnits(totalUnits)
                .build();
    }
}
