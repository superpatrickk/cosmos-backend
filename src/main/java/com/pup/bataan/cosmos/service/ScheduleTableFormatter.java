package com.pup.bataan.cosmos.service;

import com.pup.bataan.cosmos.entity.ScheduleEntry;

import java.time.LocalTime;
import java.time.format.DateTimeFormatter;
import java.time.format.DateTimeParseException;
import java.util.Locale;
import java.util.Objects;

final class ScheduleTableFormatter {

    private ScheduleTableFormatter() {
    }

    static String formatProgramYearSection(ScheduleEntry schedule) {
        String program = Objects.toString(schedule.getCourseCode(), "").trim();
        String year = Objects.toString(schedule.getYearLevel(), "").trim();
        String section = Objects.toString(schedule.getSection(), "").trim();
        String yearNumber = firstNumber(year);
        String sectionNumber = firstNumber(section);

        if (yearNumber != null) {
            year = yearNumber;
        } else {
            year = year.replaceFirst("(?i)\\s*year$", "").trim();
        }

        if (sectionNumber != null) {
            section = sectionNumber;
        } else {
            section = section.replaceFirst("(?i)^section\\s*", "").trim();
        }

        String yearAndSection = !year.isEmpty() && !section.isEmpty()
                ? year + "-" + section
                : year.isEmpty() ? section : year;
        if (program.isEmpty()) {
            return yearAndSection.isEmpty() ? "-" : yearAndSection;
        }
        return yearAndSection.isEmpty() ? program : program + " " + yearAndSection;
    }

    static String formatSchedule(ScheduleEntry schedule) {
        String day = switch (Objects.toString(schedule.getDay(), "").trim().toLowerCase(Locale.ROOT)) {
            case "monday" -> "M";
            case "tuesday" -> "T";
            case "wednesday" -> "W";
            case "thursday" -> "TH";
            case "friday" -> "F";
            case "saturday" -> "SAT";
            case "sunday" -> "SUN";
            default -> Objects.toString(schedule.getDay(), "-");
        };
        return day + " " + formatClockTime(schedule.getStartTime())
                + "-" + formatClockTime(schedule.getEndTime());
    }

    private static String firstNumber(String value) {
        String digits = value.replaceAll("\\D", "");
        return digits.isEmpty() ? null : digits;
    }

    private static String formatClockTime(String time) {
        if (time == null || time.isBlank()) {
            return "-";
        }
        try {
            return LocalTime.parse(time).format(DateTimeFormatter.ofPattern("hh:mma", Locale.US));
        } catch (DateTimeParseException exception) {
            return time;
        }
    }
}
