package ca.unb.labline.service;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.when;

import ca.unb.labline.controller.dto.CourseSummary;
import ca.unb.labline.controller.dto.LabSessionResponse;
import ca.unb.labline.model.Course;
import ca.unb.labline.model.LabSession;
import ca.unb.labline.model.Role;
import ca.unb.labline.model.User;
import ca.unb.labline.repository.CourseRepository;
import ca.unb.labline.repository.LabSessionRepository;
import ca.unb.labline.repository.UserRepository;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.test.util.ReflectionTestUtils;

/** SCRUM-9 unit tests: an instructor creates sessions and assigns TAs. */
@ExtendWith(MockitoExtension.class)
class InstructorSessionServiceTest {

    private static final String INSTRUCTOR_EMAIL = "test.prof@unb.ca";
    private static final String OTHER_INSTRUCTOR_EMAIL = "other.prof@unb.ca";
    private static final String ADMIN_EMAIL = "admin@unb.ca";
    private static final String TA_EMAIL = "ta@unb.ca";
    private static final String STUDENT_EMAIL = "student@unb.ca";

    @Mock
    private CourseRepository courseRepository;

    @Mock
    private LabSessionRepository labSessionRepository;

    @Mock
    private UserRepository userRepository;

    @InjectMocks
    private InstructorSessionService service;

    private User instructor;
    private User otherInstructor;
    private User admin;
    private User ta;
    private User student;
    private Course course;

    @BeforeEach
    void setUp() {
        instructor = withId(new User(INSTRUCTOR_EMAIL, "Test Prof", "HASH"), 1L);
        otherInstructor = withId(new User(OTHER_INSTRUCTOR_EMAIL, "Other Prof", "HASH"), 2L);
        otherInstructor.changeRole(Role.INSTRUCTOR);
        admin = withId(new User(ADMIN_EMAIL, "Admin", "HASH"), 3L);
        admin.changeRole(Role.ADMIN);
        ta = withId(new User(TA_EMAIL, "A TA", "HASH"), 4L);
        ta.changeRole(Role.TA);
        student = withId(new User(STUDENT_EMAIL, "A Student", "HASH"), 5L);
        instructor.changeRole(Role.INSTRUCTOR);
        course = withId(new Course("CS2043", "Software Engineering I", instructor), 10L);
    }

    @Test
    void courseInstructorCanCreateASession() {
        when(userRepository.findByEmail(INSTRUCTOR_EMAIL)).thenReturn(Optional.of(instructor));
        when(courseRepository.findById(10L)).thenReturn(Optional.of(course));
        when(labSessionRepository.existsByJoinCode(anyString())).thenReturn(false);
        when(labSessionRepository.save(any())).thenAnswer(invocation -> invocation.getArgument(0));
        LocalDateTime start = LocalDateTime.now();
        LocalDateTime end = start.plusHours(2);

        LabSession session = service.createSession(10L, INSTRUCTOR_EMAIL, "Lab 7", "ITC 243",
                start, end);

        assertEquals("Lab 7", session.getName());
        assertEquals(6, session.getJoinCode().length());
        assertTrue(session.getJoinCode().chars()
                .allMatch(c -> Character.isUpperCase(c) || Character.isDigit(c)));
    }

    @Test
    void adminCanCreateASessionForAnyCourse() {
        when(userRepository.findByEmail(ADMIN_EMAIL)).thenReturn(Optional.of(admin));
        when(courseRepository.findById(10L)).thenReturn(Optional.of(course));
        when(labSessionRepository.existsByJoinCode(anyString())).thenReturn(false);
        when(labSessionRepository.save(any())).thenAnswer(invocation -> invocation.getArgument(0));
        LocalDateTime start = LocalDateTime.now();

        LabSession session = service.createSession(10L, ADMIN_EMAIL, "Lab 7", "ITC 243",
                start, start.plusHours(1));

        assertEquals("Lab 7", session.getName());
    }

    @Test
    void someoneElsesInstructorCannotCreateASession() {
        when(userRepository.findByEmail(OTHER_INSTRUCTOR_EMAIL))
                .thenReturn(Optional.of(otherInstructor));
        when(courseRepository.findById(10L)).thenReturn(Optional.of(course));
        LocalDateTime start = LocalDateTime.now();

        assertThrows(InstructorActionNotAllowedException.class,
                () -> service.createSession(10L, OTHER_INSTRUCTOR_EMAIL, "Lab 7", "ITC 243",
                        start, start.plusHours(1)));
    }

    @Test
    void endTimeMustBeAfterStartTime() {
        when(userRepository.findByEmail(INSTRUCTOR_EMAIL)).thenReturn(Optional.of(instructor));
        when(courseRepository.findById(10L)).thenReturn(Optional.of(course));
        LocalDateTime start = LocalDateTime.now();

        assertThrows(InvalidRequestException.class,
                () -> service.createSession(10L, INSTRUCTOR_EMAIL, "Lab 7", "ITC 243",
                        start, start.minusMinutes(1)));
    }

    @Test
    void courseInstructorCanAssignATa() {
        LabSession session = withId(new LabSession(course, "Lab 7", "ITC 243",
                LocalDateTime.now(), LocalDateTime.now().plusHours(2), "ABC123"), 20L);
        when(userRepository.findByEmail(INSTRUCTOR_EMAIL)).thenReturn(Optional.of(instructor));
        when(labSessionRepository.findById(20L)).thenReturn(Optional.of(session));
        when(userRepository.findByEmail(TA_EMAIL)).thenReturn(Optional.of(ta));
        when(labSessionRepository.save(any())).thenAnswer(invocation -> invocation.getArgument(0));

        LabSession updated = service.assignTa(20L, INSTRUCTOR_EMAIL, TA_EMAIL);

        assertTrue(updated.getTas().contains(ta));
    }

    @Test
    void cannotAssignAStudentAsIfTheyWereATa() {
        LabSession session = withId(new LabSession(course, "Lab 7", "ITC 243",
                LocalDateTime.now(), LocalDateTime.now().plusHours(2), "ABC123"), 20L);
        when(userRepository.findByEmail(INSTRUCTOR_EMAIL)).thenReturn(Optional.of(instructor));
        when(labSessionRepository.findById(20L)).thenReturn(Optional.of(session));
        when(userRepository.findByEmail(STUDENT_EMAIL)).thenReturn(Optional.of(student));

        assertThrows(InvalidRequestException.class,
                () -> service.assignTa(20L, INSTRUCTOR_EMAIL, STUDENT_EMAIL));
    }

    @Test
    void someoneElsesInstructorCannotAssignATa() {
        LabSession session = withId(new LabSession(course, "Lab 7", "ITC 243",
                LocalDateTime.now(), LocalDateTime.now().plusHours(2), "ABC123"), 20L);
        when(userRepository.findByEmail(OTHER_INSTRUCTOR_EMAIL))
                .thenReturn(Optional.of(otherInstructor));
        when(labSessionRepository.findById(20L)).thenReturn(Optional.of(session));

        assertThrows(InstructorActionNotAllowedException.class,
                () -> service.assignTa(20L, OTHER_INSTRUCTOR_EMAIL, TA_EMAIL));
    }

    // ---- the instructor page's lists ----

    @Test
    void instructorSeesOnlyTheirOwnCourses() {
        when(userRepository.findByEmail(INSTRUCTOR_EMAIL)).thenReturn(Optional.of(instructor));
        when(courseRepository.findByInstructorIdOrderByCodeAsc(1L)).thenReturn(List.of(course));

        List<CourseSummary> courses = service.myCourses(INSTRUCTOR_EMAIL);

        assertEquals(List.of(new CourseSummary(10L, "CS2043", "Software Engineering I")), courses);
    }

    @Test
    void adminSeesEveryCourse() {
        Course other = withId(new Course("CS1073", "Intro to Programming", otherInstructor), 11L);
        when(userRepository.findByEmail(ADMIN_EMAIL)).thenReturn(Optional.of(admin));
        when(courseRepository.findAllByOrderByCodeAsc()).thenReturn(List.of(other, course));

        assertEquals(2, service.myCourses(ADMIN_EMAIL).size());
    }

    @Test
    void courseInstructorSeesTheCoursesLabsWithJoinCodes() {
        LabSession session = withId(new LabSession(course, "Lab 7", "ITC 243",
                LocalDateTime.now(), LocalDateTime.now().plusHours(2), "ABC123"), 20L);
        session.assignTa(ta);
        when(userRepository.findByEmail(INSTRUCTOR_EMAIL)).thenReturn(Optional.of(instructor));
        when(courseRepository.findById(10L)).thenReturn(Optional.of(course));
        when(labSessionRepository.findByCourseIdOrderByStartTimeDesc(10L))
                .thenReturn(List.of(session));

        List<LabSessionResponse> labs = service.sessionsFor(10L, INSTRUCTOR_EMAIL);

        assertEquals(1, labs.size());
        assertEquals("ABC123", labs.get(0).joinCode());
        assertEquals(1, labs.get(0).taCount());
    }

    @Test
    void someoneElsesInstructorCannotListTheCoursesLabs() {
        when(userRepository.findByEmail(OTHER_INSTRUCTOR_EMAIL))
                .thenReturn(Optional.of(otherInstructor));
        when(courseRepository.findById(10L)).thenReturn(Optional.of(course));

        assertThrows(InstructorActionNotAllowedException.class,
                () -> service.sessionsFor(10L, OTHER_INSTRUCTOR_EMAIL));
    }

    /** Entities only get ids from the database, so tests set them directly. */
    private static <T> T withId(T entity, Long id) {
        ReflectionTestUtils.setField(entity, "id", id);
        return entity;
    }
}
