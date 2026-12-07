package ca.unb.labline.repository;

import ca.unb.labline.model.HelpRequest;
import ca.unb.labline.model.RequestStatus;
import java.util.Collection;
import java.util.List;
import java.util.Optional;
import org.springframework.data.jpa.repository.JpaRepository;

public interface HelpRequestRepository extends JpaRepository<HelpRequest, Long> {

    /** The queue for a session in line order (first come, first served unless a TA moved someone). */
    List<HelpRequest> findBySessionIdAndStatusInOrderByQueueOrderAscIdAsc(
            Long sessionId, Collection<RequestStatus> statuses);

    /** The first request in line with this status (the next one a TA should take). */
    Optional<HelpRequest> findFirstBySessionIdAndStatusOrderByQueueOrderAscIdAsc(
            Long sessionId, RequestStatus status);

    /** True if the student already has an open request in this session. */
    boolean existsBySessionIdAndStudentIdAndStatusIn(
            Long sessionId, Long studentId, Collection<RequestStatus> statuses);

    /** The student's open request in this session, if they have one. */
    Optional<HelpRequest> findFirstBySessionIdAndStudentIdAndStatusIn(
            Long sessionId, Long studentId, Collection<RequestStatus> statuses);

               /** The student's most recent resolved request that they haven't rated yet (SCRUM-14). */
    Optional<HelpRequest> findFirstBySessionIdAndStudentIdAndStatusAndRatingIsNullOrderByTimeJoinedDesc(
            Long sessionId, Long studentId, RequestStatus status);

     
    /** Past resolved requests for a session (SCRUM-6: used to estimate wait time). */
    List<HelpRequest> findBySessionIdAndStatus(Long sessionId, RequestStatus status);

    /** Every request ever made in any offering of a course code, e.g. CS2043 (SCRUM-16 trends). */
    List<HelpRequest> findBySession_Course_CodeAndStatusNot(
            String courseCode, RequestStatus status);
}
