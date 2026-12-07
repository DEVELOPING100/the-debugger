package ca.unb.labline.service;

import ca.unb.labline.controller.dto.DashboardResponse;
import ca.unb.labline.controller.dto.DashboardResponse.CategoryCount;
import ca.unb.labline.model.HelpRequest;
import ca.unb.labline.model.LabSession;
import ca.unb.labline.model.RequestStatus;
import ca.unb.labline.repository.HelpRequestRepository;
import ca.unb.labline.repository.LabSessionRepository;
import java.time.Duration;
import java.util.Comparator;
import java.util.List;
import java.util.Map;
import java.util.NoSuchElementException;
import java.util.function.Function;
import java.util.stream.Collectors;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/** SCRUM-12: average wait and top categories for one lab session. */
@Service
public class DashboardService {

    static final int TOP_CATEGORIES = 5;

    private final HelpRequestRepository helpRequestRepository;
    private final LabSessionRepository labSessionRepository;

    public DashboardService(HelpRequestRepository helpRequestRepository,
            LabSessionRepository labSessionRepository) {
        this.helpRequestRepository = helpRequestRepository;
        this.labSessionRepository = labSessionRepository;
    }

    @Transactional(readOnly = true)
    public DashboardResponse sessionDashboard(Long sessionId) {
        LabSession session = labSessionRepository.findById(sessionId)
                .orElseThrow(() -> new NoSuchElementException("Session not found: " + sessionId));
        List<HelpRequest> requests = helpRequestRepository
                .findBySessionIdAndStatusInOrderByQueueOrderAscIdAsc(
                        sessionId, List.of(RequestStatus.values()));
        return build(session.getName(), requests);
    }

    /** Pure calculation, kept separate so it can be unit tested. */
    static DashboardResponse build(String sessionName, List<HelpRequest> requests) {
        int resolved = (int) requests.stream()
                .filter(request -> request.getStatus() == RequestStatus.RESOLVED)
                .count();

        // Wait = time from joining the queue until a TA claimed the request.
        List<Long> waitSeconds = requests.stream()
                .filter(request -> request.getTimeClaimed() != null)
                .map(request -> Duration.between(
                        request.getTimeJoined(), request.getTimeClaimed()).getSeconds())
                .toList();
        Double averageMinutes = waitSeconds.isEmpty() ? null
                : Math.round(waitSeconds.stream().mapToLong(Long::longValue).average()
                        .orElse(0) / 6.0) / 10.0;

        Map<String, Long> counts = requests.stream()
                .collect(Collectors.groupingBy(
                        request -> request.getCategory().getName(), Collectors.counting()));
        List<CategoryCount> top = counts.entrySet().stream()
                .map(entry -> new CategoryCount(entry.getKey(), entry.getValue()))
                .sorted(Comparator.comparingLong(CategoryCount::count).reversed()
                        .thenComparing(CategoryCount::category))
                .limit(TOP_CATEGORIES)
                .toList();

        return new DashboardResponse(sessionName, requests.size(), resolved, averageMinutes, top);
    }
}
