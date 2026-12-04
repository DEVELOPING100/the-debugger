
package ca.unb.labline.service;

/** A resolved request the student can still rate (SCRUM-14). */
public record RateableRequest(Long requestId, String categoryName, String description) {
}