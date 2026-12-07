package ca.unb.labline.service;

import ca.unb.labline.model.RequestStatus;

/**
 * A student's open request as shown on their page.
 * position is their place in line while WAITING (1 = next), 0 while a TA is
 * helping them (CLAIMED), and null while DEFERRED.
 * estimatedWaitMinutes (SCRUM-6) follows position's same null/0 rule: null
 * while DEFERRED, 0 while CLAIMED, otherwise a rough number of minutes.
 */
public record MyRequestStatus(Long requestId, RequestStatus status, Long categoryId,
        String categoryName, String description, String seat, Integer position,
        int waitingCount, Integer estimatedWaitMinutes) {
}
