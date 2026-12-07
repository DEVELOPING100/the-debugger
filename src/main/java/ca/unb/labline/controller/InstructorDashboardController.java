package ca.unb.labline.controller;

import ca.unb.labline.controller.dto.DashboardResponse;
import ca.unb.labline.controller.dto.TrendResponse;
import ca.unb.labline.service.DashboardService;
import ca.unb.labline.service.TrendService;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/**
 * SCRUM-12: instructor dashboard. SCRUM-16: multi-year topic trends.
 * SecurityConfig limits /api/instructor/** to INSTRUCTOR and ADMIN.
 */
@RestController
@RequestMapping("/api/instructor")
public class InstructorDashboardController {

    private final DashboardService dashboardService;
    private final TrendService trendService;

    public InstructorDashboardController(DashboardService dashboardService,
            TrendService trendService) {
        this.dashboardService = dashboardService;
        this.trendService = trendService;
    }

    @GetMapping("/sessions/{sessionId}/dashboard")
    public DashboardResponse dashboard(@PathVariable Long sessionId) {
        return dashboardService.sessionDashboard(sessionId);
    }

    @GetMapping("/courses/{courseId}/trends")
    public TrendResponse trends(@PathVariable Long courseId) {
        return trendService.courseTrends(courseId);
    }
}
