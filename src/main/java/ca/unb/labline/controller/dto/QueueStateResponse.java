package ca.unb.labline.controller.dto;

import ca.unb.labline.model.LabSession;

/** What the API returns after a TA opens or closes a session's queue (SCRUM-8). */
public record QueueStateResponse(Long sessionId, boolean queueOpen) {

    public static QueueStateResponse from(LabSession session) {
        return new QueueStateResponse(session.getId(), session.isQueueOpen());
    }
}
