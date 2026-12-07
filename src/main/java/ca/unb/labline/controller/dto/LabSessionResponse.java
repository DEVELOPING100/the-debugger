package ca.unb.labline.controller.dto;

import ca.unb.labline.model.LabSession;
import java.time.LocalDateTime;

/** What the API returns after an instructor creates a session or assigns a TA (SCRUM-9). */
public record LabSessionResponse(Long id, String name, String room, LocalDateTime startTime,
        LocalDateTime endTime, String joinCode, boolean queueOpen, int taCount) {

    public static LabSessionResponse from(LabSession session) {
        return new LabSessionResponse(session.getId(), session.getName(), session.getRoom(),
                session.getStartTime(), session.getEndTime(), session.getJoinCode(),
                session.isQueueOpen(), session.getTas().size());
    }
}
