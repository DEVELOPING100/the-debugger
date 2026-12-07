package ca.unb.labline.controller;

import ca.unb.labline.controller.dto.DashboardResponse;
import ca.unb.labline.service.DashboardService;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/** SCRUM-12: instructor dashboard. SecurityConfig limits /api/instructor/** to INSTRUCTOR and ADMIN. */
@RestController
@RequestMapping("/api/instructor")
public class InstructorDashboardController {

    private final DashboardService dashboardService;

    public InstructorDashboardController(DashboardService dashboardService) {
        this.dashboardService = dashboardService;
    }

    @GetMapping("/sessions/{sessionId}/dashboard")
    public DashboardResponse dashboard(@PathVariable Long sessionId) {
        return dashboardService.sessionDashboard(sessionId);
    }
}