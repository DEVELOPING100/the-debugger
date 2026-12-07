package ca.unb.labline.controller.dto;

import ca.unb.labline.model.HelpRequest;
import ca.unb.labline.model.RequestStatus;
import java.util.Comparator;
import java.util.List;
import java.util.stream.IntStream;

/** SCRUM-13: what the projector shows. Deliberately no student names, seats or descriptions. */
public record ProjectorResponse(int waitingCount, int beingHelpedCount, List<Entry> waiting) {

    public record Entry(int position, String category) {
    }

    public static ProjectorResponse from(List<HelpRequest> requests) {
        List<HelpRequest> waiting = requests.stream()
                .filter(request -> request.getStatus() == RequestStatus.WAITING)
                .sorted(Comparator.comparing(HelpRequest::getTimeJoined))
                .toList();
        int beingHelped = (int) requests.stream()
                .filter(request -> request.getStatus() == RequestStatus.CLAIMED)
                .count();
        List<Entry> entries = IntStream.range(0, waiting.size())
                .mapToObj(index -> new Entry(index + 1, waiting.get(index).getCategory().getName()))
                .toList();
        return new ProjectorResponse(waiting.size(), beingHelped, entries);
    }
}