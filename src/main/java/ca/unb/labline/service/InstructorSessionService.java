package ca.unb.labline.service;

import ca.unb.labline.controller.dto.CourseSummary;
import ca.unb.labline.controller.dto.LabSessionResponse;
import ca.unb.labline.model.Course;
import ca.unb.labline.model.LabSession;
import ca.unb.labline.model.Role;
import ca.unb.labline.model.User;
import ca.unb.labline.repository.CourseRepository;
import ca.unb.labline.repository.LabSessionRepository;
import ca.unb.labline.repository.UserRepository;
import java.security.SecureRandom;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Locale;
import java.util.Objects;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * SCRUM-9: an instructor creates lab sessions for their own course and
 * assigns TAs to them. Only the course's own instructor, or an administrator,
 * may do either. The join code is generated here so every session gets a
 * fresh, unique one without the instructor having to think of it.
 * The instructor page also lists the instructor's courses and each course's labs.
 */
@Service
public class InstructorSessionService {

    private static final String CODE_CHARS = "ABCDEFGHIJKLMNOPQRSTUVWXYZ0123456789";
    private static final int CODE_LENGTH = 6;
    private static final int MAX_CODE_ATTEMPTS = 20;

    private final CourseRepository courseRepository;
    private final LabSessionRepository labSessionRepository;
    private final UserRepository userRepository;
    private final SecureRandom random = new SecureRandom();

    public InstructorSessionService(CourseRepository courseRepository,
            LabSessionRepository labSessionRepository, UserRepository userRepository) {
        this.courseRepository = courseRepository;
        this.labSessionRepository = labSessionRepository;
        this.userRepository = userRepository;
    }

    /** The courses this instructor teaches; an administrator sees every course. */
    @Transactional(readOnly = true)
    public List<CourseSummary> myCourses(String instructorEmail) {
        User user = findUser(instructorEmail);
        List<Course> courses = user.getRole() == Role.ADMIN
                ? courseRepository.findAllByOrderByCodeAsc()
                : courseRepository.findByInstructorIdOrderByCodeAsc(user.getId());
        return courses.stream().map(CourseSummary::from).toList();
    }

    /**
     * A course's labs, newest first. Built into responses here, inside the
     * transaction, because each one counts its TAs (a lazily loaded list).
     */
    @Transactional(readOnly = true)
    public List<LabSessionResponse> sessionsFor(Long courseId, String instructorEmail) {
        User instructor = findUser(instructorEmail);
        Course course = findCourse(courseId);
        requireInstructorOf(course, instructor);
        return labSessionRepository.findByCourseIdOrderByStartTimeDesc(courseId).stream()
                .map(LabSessionResponse::from)
                .toList();
    }

    @Transactional
    public LabSession createSession(Long courseId, String instructorEmail, String name,
            String room, LocalDateTime startTime, LocalDateTime endTime) {
        User instructor = findUser(instructorEmail);
        Course course = findCourse(courseId);
        requireInstructorOf(course, instructor);
        requireValidTimes(startTime, endTime);

        LabSession session = new LabSession(course, name, room, startTime, endTime,
                generateUniqueJoinCode());
        return labSessionRepository.save(session);
    }

    @Transactional
    public LabSession assignTa(Long sessionId, String instructorEmail, String taEmail) {
        User instructor = findUser(instructorEmail);
        LabSession session = findSession(sessionId);
        requireInstructorOf(session.getCourse(), instructor);

        User ta = findUser(taEmail);
        requireIsTa(ta);

        session.assignTa(ta);
        return labSessionRepository.save(session);
    }

    private String generateUniqueJoinCode() {
        for (int attempt = 0; attempt < MAX_CODE_ATTEMPTS; attempt++) {
            String code = randomCode();
            if (!labSessionRepository.existsByJoinCode(code)) {
                return code;
            }
        }
        throw new IllegalStateException("Could not generate a unique join code; try again");
    }

    private String randomCode() {
        StringBuilder code = new StringBuilder(CODE_LENGTH);
        for (int i = 0; i < CODE_LENGTH; i++) {
            code.append(CODE_CHARS.charAt(random.nextInt(CODE_CHARS.length())));
        }
        return code.toString();
    }

    /** Only the course's own instructor, or an administrator, may act on it. */
    private void requireInstructorOf(Course course, User user) {
        boolean owner = Objects.equals(course.getInstructor().getId(), user.getId());
        if (user.getRole() != Role.ADMIN && !owner) {
            throw new InstructorActionNotAllowedException(
                    "You are not the instructor for this course");
        }
    }

    private void requireIsTa(User user) {
        if (user.getRole() != Role.TA) {
            throw new InvalidRequestException(user.getEmail() + " is not registered as a TA");
        }
    }

    private void requireValidTimes(LocalDateTime startTime, LocalDateTime endTime) {
        if (startTime == null || endTime == null || !endTime.isAfter(startTime)) {
            throw new InvalidRequestException("End time must be after start time");
        }
    }

    private User findUser(String email) {
        String normalized = email == null ? "" : email.trim().toLowerCase(Locale.ROOT);
        return userRepository.findByEmail(normalized)
                .orElseThrow(() -> new UserNotFoundException("No account for " + email));
    }

    private Course findCourse(Long courseId) {
        return courseRepository.findById(courseId)
                .orElseThrow(() -> new RequestNotFoundException("No course with id " + courseId));
    }

    private LabSession findSession(Long sessionId) {
        return labSessionRepository.findById(sessionId)
                .orElseThrow(() -> new RequestNotFoundException("No session with id " + sessionId));
    }
}
