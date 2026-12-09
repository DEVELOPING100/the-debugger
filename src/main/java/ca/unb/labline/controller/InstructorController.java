package ca.unb.labline.controller;

import ca.unb.labline.controller.dto.AssignTaRequest;
import ca.unb.labline.controller.dto.CourseSummary;
import ca.unb.labline.controller.dto.CreateSessionRequest;
import ca.unb.labline.controller.dto.LabSessionResponse;
import ca.unb.labline.service.InstructorSessionService;
import jakarta.validation.Valid;
import java.util.List;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/**
 * SCRUM-9: an instructor creates lab sessions for their course and assigns
 * TAs to them, and lists their courses and labs for instructor.html.
 * Under /api/instructor, so SecurityConfig only lets instructors and
 * administrators in.
 */
@RestController
@RequestMapping("/api/instructor")
public class InstructorController {

    private final InstructorSessionService instructorSessionService;

    public InstructorController(InstructorSessionService instructorSessionService) {
        this.instructorSessionService = instructorSessionService;
    }

    @GetMapping("/courses")
    public List<CourseSummary> myCourses(Authentication authentication) {
        return instructorSessionService.myCourses(authentication.getName());
    }

    @GetMapping("/courses/{courseId}/sessions")
    public List<LabSessionResponse> sessions(@PathVariable Long courseId,
            Authentication authentication) {
        return instructorSessionService.sessionsFor(courseId, authentication.getName());
    }

    @PostMapping("/courses/{courseId}/sessions")
    public LabSessionResponse createSession(@PathVariable Long courseId,
            @Valid @RequestBody CreateSessionRequest request, Authentication authentication) {
        return LabSessionResponse.from(instructorSessionService.createSession(courseId,
                authentication.getName(), request.name(), request.room(),
                request.startTime(), request.endTime()));
    }

    @PostMapping("/sessions/{sessionId}/tas")
    public LabSessionResponse assignTa(@PathVariable Long sessionId,
            @Valid @RequestBody AssignTaRequest request, Authentication authentication) {
        return LabSessionResponse.from(instructorSessionService.assignTa(sessionId,
                authentication.getName(), request.taEmail()));
    }
}
