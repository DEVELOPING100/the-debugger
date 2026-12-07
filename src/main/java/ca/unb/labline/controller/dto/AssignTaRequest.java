package ca.unb.labline.controller.dto;

import jakarta.validation.constraints.NotBlank;

/** JSON body for POST /api/instructor/sessions/{sessionId}/tas (SCRUM-9). */
public record AssignTaRequest(@NotBlank String taEmail) {
}
