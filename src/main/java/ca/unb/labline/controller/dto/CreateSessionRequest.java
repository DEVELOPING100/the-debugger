package ca.unb.labline.controller.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import java.time.LocalDateTime;

/** JSON body for POST /api/instructor/courses/{courseId}/sessions (SCRUM-9). */
public record CreateSessionRequest(
        @NotBlank String name,
        String room,
        @NotNull LocalDateTime startTime,
        @NotNull LocalDateTime endTime) {
}
