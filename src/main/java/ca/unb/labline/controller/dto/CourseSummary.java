package ca.unb.labline.controller.dto;

import ca.unb.labline.model.Course;

/** One of an instructor's courses, for the course picker on instructor.html (SCRUM-9). */
public record CourseSummary(Long id, String code, String name) {

    public static CourseSummary from(Course course) {
        return new CourseSummary(course.getId(), course.getCode(), course.getName());
    }
}
