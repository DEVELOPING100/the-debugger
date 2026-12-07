package ca.unb.labline.service;

import ca.unb.labline.controller.dto.TrendResponse;
import ca.unb.labline.controller.dto.TrendResponse.TopicRow;
import ca.unb.labline.controller.dto.TrendResponse.TrendCell;
import ca.unb.labline.model.Course;
import ca.unb.labline.model.HelpRequest;
import ca.unb.labline.model.RequestStatus;
import ca.unb.labline.repository.CourseRepository;
import ca.unb.labline.repository.HelpRequestRepository;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.NoSuchElementException;
import java.util.TreeMap;
import java.util.stream.Collectors;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * SCRUM-16: the multi-year Topic Deficiency Trend matrix.
 * Rows are topics (category names), columns are terms, and each cell is that topic's share
 * of the term's help requests. Every offering of a course (CS2043 in 2024, 2025, ...) is its
 * own course row with its own categories, so topics are matched by name across offerings.
 */
@Service
public class TrendService {

    /** A topic in a term's top 3 was a struggle that term... */
    static final int TOP_PER_TERM = 3;
    /** ...and a struggle in at least 2 terms is flagged as recurring. */
    static final int RECURRING_TERMS = 2;

    private final HelpRequestRepository helpRequestRepository;
    private final CourseRepository courseRepository;

    public TrendService(HelpRequestRepository helpRequestRepository,
            CourseRepository courseRepository) {
        this.helpRequestRepository = helpRequestRepository;
        this.courseRepository = courseRepository;
    }

    @Transactional(readOnly = true)
    public TrendResponse courseTrends(Long courseId) {
        Course course = courseRepository.findById(courseId)
                .orElseThrow(() -> new NoSuchElementException("Course not found: " + courseId));
        // Cancelled requests never needed help, so they don't count as a struggle.
        List<HelpRequest> requests = helpRequestRepository
                .findBySession_Course_CodeAndStatusNot(course.getCode(), RequestStatus.CANCELLED);
        return build(course.getCode(), requests);
    }

    /** Pure calculation, kept separate so it can be unit tested. */
    static TrendResponse build(String courseCode, List<HelpRequest> requests) {
        Map<Term, Map<String, Long>> countsByTerm = requests.stream()
                .collect(Collectors.groupingBy(request -> Term.of(request.getTimeJoined()),
                        TreeMap::new,
                        Collectors.groupingBy(TrendService::topicOf, Collectors.counting())));

        List<String> topics = mostAskedFirst(requests.stream()
                .collect(Collectors.groupingBy(TrendService::topicOf, Collectors.counting())));
        Map<String, Integer> termsAsStruggle = struggleTermsPerTopic(countsByTerm);

        List<TopicRow> rows = new ArrayList<>();
        for (String topic : topics) {
            List<TrendCell> cells = countsByTerm.values().stream()
                    .map(termCounts -> cellFor(topic, termCounts))
                    .toList();
            boolean recurring = termsAsStruggle.getOrDefault(topic, 0) >= RECURRING_TERMS;
            rows.add(new TopicRow(topic, cells, recurring));
        }
        List<String> terms = countsByTerm.keySet().stream().map(Term::label).toList();
        return new TrendResponse(courseCode, terms, rows);
    }

    /** For each topic, how many terms it was in that term's top TOP_PER_TERM. */
    private static Map<String, Integer> struggleTermsPerTopic(
            Map<Term, Map<String, Long>> countsByTerm) {
        Map<String, Integer> terms = new HashMap<>();
        for (Map<String, Long> termCounts : countsByTerm.values()) {
            mostAskedFirst(termCounts).stream()
                    .limit(TOP_PER_TERM)
                    .forEach(topic -> terms.merge(topic, 1, Integer::sum));
        }
        return terms;
    }

    private static TrendCell cellFor(String topic, Map<String, Long> termCounts) {
        long total = termCounts.values().stream().mapToLong(Long::longValue).sum();
        long count = termCounts.getOrDefault(topic, 0L);
        return new TrendCell(count, (int) Math.round(count * 100.0 / total));
    }

    /** Topics by count, highest first; ties in alphabetical order so the result is stable. */
    private static List<String> mostAskedFirst(Map<String, Long> counts) {
        return counts.entrySet().stream()
                .sorted(Map.Entry.<String, Long>comparingByValue().reversed()
                        .thenComparing(Map.Entry.<String, Long>comparingByKey()))
                .map(Map.Entry::getKey)
                .toList();
    }

    private static String topicOf(HelpRequest request) {
        return request.getCategory().getName();
    }

    /** A UNB term: Winter (Jan–Apr), Summer (May–Aug) or Fall (Sep–Dec). */
    record Term(int year, int season) implements Comparable<Term> {

        private static final String[] SEASONS = {"Winter", "Summer", "Fall"};
        private static final Comparator<Term> ORDER =
                Comparator.comparingInt(Term::year).thenComparingInt(Term::season);

        static Term of(LocalDateTime time) {
            return new Term(time.getYear(), (time.getMonthValue() - 1) / 4);
        }

        String label() {
            return SEASONS[season] + " " + year;
        }

        @Override
        public int compareTo(Term other) {
            return ORDER.compare(this, other);
        }
    }
}
