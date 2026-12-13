package com.pup.bataan.cosmos.entity;

import jakarta.persistence.*;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

@Entity
@Table(
    name = "subjects",
    uniqueConstraints = {
        @UniqueConstraint(name = "uk_subjects_course_code", columnNames = {"course", "code"})
    }
)
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class Subject {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(nullable = false, length = 20)
    private String code;

    @Column(name = "subject_name", length = 255)
    private String name;

    @Column(nullable = false)
    @Builder.Default
    private Integer units = 3;

    @Column(nullable = false)
    @Builder.Default
    private Integer lec = 0;

    @Column(nullable = false)
    @Builder.Default
    private Integer lab = 0;

    @Column(nullable = false, length = 40)
    private String type;

    @Column(nullable = false, length = 120)
    private String prerequisite;

    @Column(nullable = false, length = 20)
    private String course;

    @Column(nullable = false, length = 20)
    private String yearLevel;

    @Column(length = 20)
    private String academicYear;

    @Column(nullable = false, length = 30)
    private String semester;

    @Column(nullable = false, length = 1000)
    private String description;

    @Column(nullable = false, length = 20)
    @Builder.Default
    private String status = "Active";

    @Column(nullable = false, columnDefinition = "BOOLEAN NOT NULL DEFAULT FALSE")
    @Builder.Default
    private boolean archived = false;

    @PrePersist
    @PreUpdate
    private void normalize() {
        if (code != null) code = code.trim().toUpperCase();
        if (name != null) name = name.trim();
        if (type != null) type = type.trim();
        if (prerequisite != null) prerequisite = prerequisite.trim();
        if (course != null) course = course.trim().toUpperCase();
        if (yearLevel != null) yearLevel = yearLevel.trim();
        if (academicYear != null) academicYear = academicYear.trim();
        if (semester != null) semester = semester.trim();
        if (description != null) description = description.trim();
        if (status == null || status.isBlank()) status = "Active";
        if (units == null) units = 3;
        if (lec == null) lec = 0;
        if (lab == null) lab = 0;
    }
}
