package ca.unb.labline.service;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import ca.unb.labline.controller.dto.TrendResponse;
import ca.unb.labline.controller.dto.TrendResponse.TopicRow;
import ca.unb.labline.model.Category;
import ca.unb.labline.model.Course;
import ca.unb.labline.model.HelpRequest;
import ca.unb.labline.model.RequestStatus;
import ca.unb.labline.repository.CourseRepository;
import ca.unb.labline.repository.HelpRequestRepository;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;
import java.util.NoSuchElementException;
import java.util.Optional;
import org.junit.jupiter.api.Test;

/** SCRUM-16 unit tests. Requests are mocks with just a topic and a join time. */
class TrendServiceTest {

    private static final LocalDateTime FALL_2024 = LocalDateTime.of(2024, 10, 16, 14, 30);
    private static final LocalDateTime WINTER_2025 = LocalDateTime.of(2025, 2, 12, 14, 30);
    private static final LocalDateTime FALL_2025 = LocalDateTime.of(2025, 10, 15, 14, 30);

    // ---- the matrix ----

    @Test
    void termsComeOutOldestFirst() {
        TrendResponse result = TrendService.build("CS2043", List.of(
                request("Git", FALL_2025), request("Git", FALL_2024), request("Git", WINTER_2025)));

        assertEquals(List.of("Fall 2024", "Winter 2025", "Fall 2025"), result.terms());
        assertEquals("CS2043", result.courseCode());
    }

    @Test
    void eachCellIsTheTopicsShareOfThatTerm() {
        TrendResponse result = TrendService.build("CS2043", requests(
                "Git", 3, FALL_2024, "Arrays", 1, FALL_2024));

        TopicRow git = row(result, "Git");
        assertEquals(3, git.cells().get(0).count());
        assertEquals(75, git.cells().get(0).percent());
        assertEquals(25, row(result, "Arrays").cells().get(0).percent());
    }

    @Test
    void aTopicNobodyAskedAboutThatTermGetsZero() {
        TrendResponse result = TrendService.build("CS2043", List.of(
                request("Git", FALL_2024), request("Arrays", FALL_2025)));

        TopicRow arrays = row(result, "Arrays");
        assertEquals(0, arrays.cells().get(0).count());
        assertEquals(0, arrays.cells().get(0).percent());
        assertEquals(100, arrays.cells().get(1).percent());
    }

    @Test
    void topicsAreSortedByTotalThenName() {
        TrendResponse result = TrendService.build("CS2043", requests(
                "Setup", 1, FALL_2024, "Git", 2, FALL_2024, "Arrays", 1, FALL_2025));

        List<String> topics = result.topics().stream().map(TopicRow::topic).toList();
        assertEquals(List.of("Git", "Arrays", "Setup"), topics);
    }

    @Test
    void aTopInTwoTermsIsRecurringButATopInOneTermIsNot() {
        // Fall 2024 top 3: Git, Loops, Arrays (Setup is 4th). Fall 2025 top 3: Git, Setup, Loops.
        TrendResponse result = TrendService.build("CS2043", requests(
                "Git", 5, FALL_2024, "Loops", 4, FALL_2024,
                "Arrays", 3, FALL_2024, "Setup", 1, FALL_2024,
                "Git", 6, FALL_2025, "Setup", 5, FALL_2025,
                "Loops", 4, FALL_2025, "Arrays", 1, FALL_2025));

        assertTrue(row(result, "Git").recurring());
        assertTrue(row(result, "Loops").recurring());
        assertFalse(row(result, "Arrays").recurring());
        assertFalse(row(result, "Setup").recurring());
    }

    @Test
    void oneTermIsNeverRecurring() {
        TrendResponse result = TrendService.build("CS2043", requests("Git", 4, FALL_2025));

        assertFalse(row(result, "Git").recurring());
    }

    @Test
    void termsSplitAtTheEndOfAprilAndAugust() {
        TrendResponse result = TrendService.build("CS2043", List.of(
                request("Git", LocalDateTime.of(2026, 4, 30, 9, 0)),
                request("Git", LocalDateTime.of(2026, 5, 1, 9, 0)),
                request("Git", LocalDateTime.of(2026, 9, 1, 9, 0))));

        assertEquals(List.of("Winter 2026", "Summer 2026", "Fall 2026"), result.terms());
    }

    @Test
    void noRequestsGivesAnEmptyMatrix() {
        TrendResponse result = TrendService.build("CS2043", List.of());

        assertTrue(result.terms().isEmpty());
        assertTrue(result.topics().isEmpty());
    }

    // ---- loading a course ----

    @Test
    void everyOfferingOfTheCourseCodeIsUsedAndCancelledRequestsAreLeftOut() {
        HelpRequestRepository helpRequests = mock(HelpRequestRepository.class);
        CourseRepository courses = mock(CourseRepository.class);
        Course course = mock(Course.class);
        when(course.getCode()).thenReturn("CS2043");
        when(courses.findById(3L)).thenReturn(Optional.of(course));
        // Built first: Mockito can't set up one mock in the middle of stubbing another.
        List<HelpRequest> fall2025 = List.of(request("Git", FALL_2025));
        when(helpRequests.findBySession_Course_CodeAndStatusNot("CS2043", RequestStatus.CANCELLED))
                .thenReturn(fall2025);

        TrendResponse result = new TrendService(helpRequests, courses).courseTrends(3L);

        verify(helpRequests)
                .findBySession_Course_CodeAndStatusNot("CS2043", RequestStatus.CANCELLED);
        assertEquals(List.of("Fall 2025"), result.terms());
    }

    @Test
    void unknownCourseIsReported() {
        CourseRepository courses = mock(CourseRepository.class);
        when(courses.findById(99L)).thenReturn(Optional.empty());

        TrendService service = new TrendService(mock(HelpRequestRepository.class), courses);

        assertThrows(NoSuchElementException.class, () -> service.courseTrends(99L));
    }

    // ---- helpers ----

    private static HelpRequest request(String topic, LocalDateTime joined) {
        HelpRequest request = mock(HelpRequest.class);
        Category category = mock(Category.class);
        when(category.getName()).thenReturn(topic);
        when(request.getCategory()).thenReturn(category);
        when(request.getTimeJoined()).thenReturn(joined);
        return request;
    }

    /** requests("Git", 3, FALL_2024, "Arrays", 1, FALL_2024) = 3 Git and 1 Arrays request. */
    private static List<HelpRequest> requests(Object... topicCountTerm) {
        List<HelpRequest> all = new ArrayList<>();
        for (int i = 0; i < topicCountTerm.length; i += 3) {
            for (int n = 0; n < (int) topicCountTerm[i + 1]; n++) {
                all.add(request((String) topicCountTerm[i], (LocalDateTime) topicCountTerm[i + 2]));
            }
        }
        return all;
    }

    private static TopicRow row(TrendResponse result, String topic) {
        return result.topics().stream()
                .filter(row -> row.topic().equals(topic))
                .findFirst()
                .orElseThrow();
    }
}
