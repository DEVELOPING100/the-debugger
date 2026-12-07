package ca.unb.labline.controller.dto;

import java.util.List;

/** SCRUM-12: per-session numbers for the instructor dashboard. */
public record DashboardResponse(String sessionName, int totalRequests, int resolvedCount,
        Double averageWaitMinutes, List<CategoryCount> topCategories) {

    /** averageWaitMinutes is null when no request in the session has been claimed yet. */
    public record CategoryCount(String category, long count) {
    }
}