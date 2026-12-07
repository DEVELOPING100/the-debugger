package ca.unb.labline.service;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import ca.unb.labline.model.Category;
import ca.unb.labline.model.Course;
import ca.unb.labline.model.HelpRequest;
import ca.unb.labline.model.LabSession;
import ca.unb.labline.model.RequestStatus;
import ca.unb.labline.model.Role;
import ca.unb.labline.model.User;
import ca.unb.labline.repository.HelpRequestRepository;
import ca.unb.labline.repository.LabSessionRepository;
import ca.unb.labline.repository.UserRepository;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;
import java.util.Set;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.test.util.ReflectionTestUtils;

/** SCRUM-7, 8, 11 and 47 unit tests. All repositories and the AuditLogger are mocks. */
@ExtendWith(MockitoExtension.class)
class TaQueueServiceTest {

    private static final Long SESSION_ID = 20L;
    private static final Long REQUEST_ID = 100L;

    @Mock
    private HelpRequestRepository helpRequestRepository;

    @Mock
    private LabSessionRepository labSessionRepository;

    @Mock
    private UserRepository userRepository;

    @Mock
    private AuditLogger auditLogger;

    private TaQueueService service;
    private User ta;
    private User otherTa;
    private User student;
    private LabSession session;
    private HelpRequest request;

    @BeforeEach
    void setUp() {
        service = new TaQueueService(helpRequestRepository, labSessionRepository,
                userRepository, auditLogger);

        User instructor = withId(new User("test.prof@unb.ca", "Test Prof", "HASH"), 9L);
        instructor.changeRole(Role.INSTRUCTOR);
        ta = withId(new User("test.ta@unb.ca", "Test TA", "HASH"), 5L);
        ta.changeRole(Role.TA);
        otherTa = withId(new User("other.ta@unb.ca", "Other TA", "HASH"), 6L);
        otherTa.changeRole(Role.TA);
        student = withId(new User("test.student@unb.ca", "Test Student", "HASH"), 1L);

        Course course = withId(new Course("CS2043", "Software Engineering I", instructor), 10L);
        session = withId(new LabSession(course, "Lab A", "ITC 315",
                LocalDateTime.now(), LocalDateTime.now().plusHours(2), "TEST01"), SESSION_ID);
        session.assignTa(ta);
        session.assignTa(otherTa);
        Category debugging = withId(new Category(course, "Debugging"), 30L);

        request = withId(new HelpRequest(session, student, debugging,
                "NullPointerException in my loop", "Row 3 Seat 4"), REQUEST_ID);
    }

    // ---- claim next ----

    @Test
    void taClaimsOldestWaitingRequestAndItIsAudited() {
        givenLoggedIn(ta);
        givenSessionExists();
        when(helpRequestRepository.findFirstBySessionIdAndStatusOrderByQueueOrderAscIdAsc(
                SESSION_ID, RequestStatus.WAITING)).thenReturn(Optional.of(request));
        givenSaveReturnsRequest();

        HelpRequest claimed = service.claimNext(SESSION_ID, ta.getEmail());

        assertEquals(RequestStatus.CLAIMED, claimed.getStatus());
        assertEquals(ta, claimed.getClaimedBy());
        assertNotNull(claimed.getTimeClaimed());
        verify(auditLogger).record(request, RequestStatus.WAITING, RequestStatus.CLAIMED,
                ta, "Claimed by TA");
    }

    @Test
    void claimNextOnEmptyQueueIsReportedAndNothingIsAudited() {
        givenLoggedIn(ta);
        givenSessionExists();
        when(helpRequestRepository.findFirstBySessionIdAndStatusOrderByQueueOrderAscIdAsc(
                SESSION_ID, RequestStatus.WAITING)).thenReturn(Optional.empty());

        assertThrows(RequestNotFoundException.class,
                () -> service.claimNext(SESSION_ID, ta.getEmail()));
        verifyNothingAudited();
    }

    @Test
    void studentCannotClaimRequests() {
        givenLoggedIn(student);
        givenSessionExists();

        assertThrows(TaActionNotAllowedException.class,
                () -> service.claimNext(SESSION_ID, student.getEmail()));
        verifyNothingAudited();
    }

    @Test
    void taNotAssignedToSessionCannotClaim() {
        User outsideTa = withId(new User("outside.ta@unb.ca", "Outside TA", "HASH"), 7L);
        outsideTa.changeRole(Role.TA);
        givenLoggedIn(outsideTa);
        givenSessionExists();

        assertThrows(TaActionNotAllowedException.class,
                () -> service.claimNext(SESSION_ID, outsideTa.getEmail()));
        verifyNothingAudited();
    }

    // ---- resolve ----

    @Test
    void claimingTaCanResolveAndItIsAudited() {
        givenClaimedBy(ta);
        givenLoggedIn(ta);
        givenRequestExists();
        givenSaveReturnsRequest();

        HelpRequest resolved = service.resolve(REQUEST_ID, ta.getEmail());

        assertEquals(RequestStatus.RESOLVED, resolved.getStatus());
        assertNotNull(resolved.getTimeResolved());
        verify(auditLogger).record(request, RequestStatus.CLAIMED, RequestStatus.RESOLVED,
                ta, "Resolved by TA");
    }

    @Test
    void anotherTaCannotResolveSomeoneElsesClaim() {
        givenClaimedBy(ta);
        givenLoggedIn(otherTa);
        givenRequestExists();

        assertThrows(TaActionNotAllowedException.class,
                () -> service.resolve(REQUEST_ID, otherTa.getEmail()));
        verifyNothingAudited();
    }

    @Test
    void waitingRequestCannotBeResolvedWithoutClaimingFirst() {
        givenLoggedIn(ta);
        givenRequestExists();

        assertThrows(InvalidStatusChangeException.class,
                () -> service.resolve(REQUEST_ID, ta.getEmail()));
        verifyNothingAudited();
    }

    // ---- defer ----

    @Test
    void claimingTaCanDeferWithAReason() {
        givenClaimedBy(ta);
        givenLoggedIn(ta);
        givenRequestExists();
        givenSaveReturnsRequest();

        HelpRequest deferred = service.defer(REQUEST_ID, ta.getEmail(), "  Student not at seat ");

        assertEquals(RequestStatus.DEFERRED, deferred.getStatus());
        verify(auditLogger).record(request, RequestStatus.CLAIMED, RequestStatus.DEFERRED,
                ta, "Student not at seat");
    }

    @Test
    void deferWithoutReasonUsesDefaultReason() {
        givenClaimedBy(ta);
        givenLoggedIn(ta);
        givenRequestExists();
        givenSaveReturnsRequest();

        service.defer(REQUEST_ID, ta.getEmail(), null);

        verify(auditLogger).record(request, RequestStatus.CLAIMED, RequestStatus.DEFERRED,
                ta, "Deferred by TA");
    }

    // ---- return to queue ----

    @Test
    void deferredRequestReturnsToQueueKeepingItsPlace() {
        givenClaimedBy(ta);
        request.changeStatus(RequestStatus.DEFERRED);
        LocalDateTime originalJoinTime = request.getTimeJoined();
        givenLoggedIn(otherTa);
        givenRequestExists();
        givenSaveReturnsRequest();

        HelpRequest returned = service.returnToQueue(REQUEST_ID, otherTa.getEmail(), null);

        assertEquals(RequestStatus.WAITING, returned.getStatus());
        assertNull(returned.getClaimedBy());
        assertEquals(originalJoinTime, returned.getTimeJoined());
        verify(auditLogger).record(request, RequestStatus.DEFERRED, RequestStatus.WAITING,
                otherTa, "Returned to queue by TA");
    }

    @Test
    void resolvedRequestCannotBeReturnedToQueue() {
        givenClaimedBy(ta);
        request.changeStatus(RequestStatus.RESOLVED);
        givenLoggedIn(ta);
        givenRequestExists();

        assertThrows(InvalidStatusChangeException.class,
                () -> service.returnToQueue(REQUEST_ID, ta.getEmail(), null));
        verifyNothingAudited();
    }

    // ---- queue view ----

    @Test
    void taSeesOpenRequestsOfTheSession() {
        givenLoggedIn(ta);
        givenSessionExists();
        when(helpRequestRepository.findBySessionIdAndStatusInOrderByQueueOrderAscIdAsc(
                eq(SESSION_ID), any())).thenReturn(List.of(request));

        List<HelpRequest> queue = service.viewQueue(SESSION_ID, ta.getEmail());

        assertEquals(List.of(request), queue);
    }

    // ---- broadcast answer (SCRUM-11) ----

    @Test
    void broadcastResolvesEveryRequestInTheClusterAndAuditsEach() {
        HelpRequest second = anotherRequest(101L, session);
        givenLoggedIn(ta);
        givenSessionExists();
        givenRequestsExist(request, second);
        givenSaveReturnsWhatIsSaved();

        List<HelpRequest> answered = service.broadcastAnswer(SESSION_ID, List.of(REQUEST_ID, 101L),
                "  Create the object with new before calling getName()  ", ta.getEmail());

        assertEquals(List.of(request, second), answered);
        for (HelpRequest each : answered) {
            assertEquals(RequestStatus.RESOLVED, each.getStatus());
            assertEquals(ta, each.getClaimedBy());
            assertNotNull(each.getTimeResolved());
            verify(auditLogger).record(each, RequestStatus.WAITING, RequestStatus.RESOLVED, ta,
                    "Broadcast answer: Create the object with new before calling getName()");
        }
    }

    @Test
    void broadcastCanIncludeARequestThisTaAlreadyClaimed() {
        givenClaimedBy(ta);
        HelpRequest second = anotherRequest(101L, session);
        givenLoggedIn(ta);
        givenSessionExists();
        givenRequestsExist(request, second);
        givenSaveReturnsWhatIsSaved();

        service.broadcastAnswer(SESSION_ID, List.of(REQUEST_ID, 101L), "Same fix", ta.getEmail());

        verify(auditLogger).record(request, RequestStatus.CLAIMED, RequestStatus.RESOLVED, ta,
                "Broadcast answer: Same fix");
        verify(auditLogger).record(second, RequestStatus.WAITING, RequestStatus.RESOLVED, ta,
                "Broadcast answer: Same fix");
    }

    @Test
    void broadcastIncludingAnotherTasClaimChangesNothing() {
        HelpRequest othersClaim = anotherRequest(101L, session);
        othersClaim.markClaimed(otherTa);
        othersClaim.changeStatus(RequestStatus.CLAIMED);
        givenLoggedIn(ta);
        givenSessionExists();
        givenRequestsExist(request, othersClaim);

        assertThrows(InvalidStatusChangeException.class, () -> service.broadcastAnswer(
                SESSION_ID, List.of(REQUEST_ID, 101L), "Same fix", ta.getEmail()));
        assertEquals(RequestStatus.WAITING, request.getStatus());
        verify(helpRequestRepository, never()).save(any());
        verifyNothingAudited();
    }

    @Test
    void broadcastCannotIncludeARequestFromAnotherSession() {
        LabSession otherSession = withId(new LabSession(session.getCourse(), "Lab B", "ITC 317",
                LocalDateTime.now(), LocalDateTime.now().plusHours(2), "TEST02"), 21L);
        HelpRequest fromOtherLab = anotherRequest(101L, otherSession);
        givenLoggedIn(ta);
        givenSessionExists();
        givenRequestsExist(request, fromOtherLab);

        assertThrows(InvalidRequestException.class, () -> service.broadcastAnswer(
                SESSION_ID, List.of(REQUEST_ID, 101L), "Same fix", ta.getEmail()));
        verifyNothingAudited();
    }

    @Test
    void broadcastNeedsAnAnswerAndAtLeastOneRequest() {
        givenLoggedIn(ta);
        givenSessionExists();

        assertThrows(InvalidRequestException.class, () -> service.broadcastAnswer(
                SESSION_ID, List.of(REQUEST_ID), "   ", ta.getEmail()));
        assertThrows(InvalidRequestException.class, () -> service.broadcastAnswer(
                SESSION_ID, List.of(), "Same fix", ta.getEmail()));
        verifyNothingAudited();
    }

    // ---- open and close the queue (SCRUM-8) ----

    @Test
    void taOpensAClosedQueueAndItIsSaved() {
        givenLoggedIn(ta);
        givenSessionExists();
        givenSessionSaveReturnsSession();

        LabSession opened = service.openQueue(SESSION_ID, ta.getEmail());

        assertTrue(opened.isQueueOpen());
        verify(labSessionRepository).save(session);
    }

    @Test
    void openingAnOpenQueueIsRejected() {
        session.openQueue();
        givenLoggedIn(ta);
        givenSessionExists();

        assertThrows(InvalidStatusChangeException.class,
                () -> service.openQueue(SESSION_ID, ta.getEmail()));
        verify(labSessionRepository, never()).save(any());
    }

    @Test
    void closingKeepsWaitingStudentsInLineAndAuditsEachOne() {
        session.openQueue();
        givenLoggedIn(ta);
        givenSessionExists();
        givenSessionSaveReturnsSession();
        when(helpRequestRepository.findBySessionIdAndStatusInOrderByQueueOrderAscIdAsc(
                SESSION_ID, Set.of(RequestStatus.WAITING))).thenReturn(List.of(request));

        LabSession closed = service.closeQueue(SESSION_ID, ta.getEmail());

        assertFalse(closed.isQueueOpen());
        assertEquals(RequestStatus.WAITING, request.getStatus());
        verify(helpRequestRepository, never()).save(any());
        verify(auditLogger).record(request, RequestStatus.WAITING, RequestStatus.WAITING,
                ta, "Queue closed by TA; still in line");
    }

    @Test
    void closingAClosedQueueIsRejectedAndNothingIsAudited() {
        givenLoggedIn(ta);
        givenSessionExists();

        assertThrows(InvalidStatusChangeException.class,
                () -> service.closeQueue(SESSION_ID, ta.getEmail()));
        verify(labSessionRepository, never()).save(any());
        verifyNothingAudited();
    }

    @Test
    void studentCannotOpenOrCloseTheQueue() {
        givenLoggedIn(student);
        givenSessionExists();

        assertThrows(TaActionNotAllowedException.class,
                () -> service.openQueue(SESSION_ID, student.getEmail()));
        session.openQueue();
        assertThrows(TaActionNotAllowedException.class,
                () -> service.closeQueue(SESSION_ID, student.getEmail()));
        assertTrue(session.isQueueOpen());
        verify(labSessionRepository, never()).save(any());
        verifyNothingAudited();
    }

    // ---- move up or down in line (SCRUM-47) ----

    @Test
    void taMovesARequestUpAndItIsAudited() {
        HelpRequest first = inLine(anotherRequest(101L, session), 1);
        inLine(request, 2);
        givenLoggedIn(ta);
        givenRequestExists();
        givenWaitingLine(first, request);

        HelpRequest moved = service.moveUp(REQUEST_ID, ta.getEmail());

        assertTrue(moved.getQueueOrder().isBefore(first.getQueueOrder()));
        assertEquals(RequestStatus.WAITING, moved.getStatus());
        verify(helpRequestRepository).saveAll(List.of(first, request));
        verify(auditLogger).record(request, RequestStatus.WAITING, RequestStatus.WAITING,
                ta, "Moved by TA from place 2 to 1 in line");
    }

    @Test
    void taMovesARequestDownAndItIsAudited() {
        inLine(request, 1);
        HelpRequest second = inLine(anotherRequest(102L, session), 2);
        givenLoggedIn(otherTa);
        givenRequestExists();
        givenWaitingLine(request, second);

        HelpRequest moved = service.moveDown(REQUEST_ID, otherTa.getEmail());

        assertTrue(moved.getQueueOrder().isAfter(second.getQueueOrder()));
        verify(auditLogger).record(request, RequestStatus.WAITING, RequestStatus.WAITING,
                otherTa, "Moved by TA from place 1 to 2 in line");
    }

    @Test
    void requestsThatJoinedTogetherCanStillBeMoved() {
        HelpRequest first = inLine(anotherRequest(101L, session), 1);
        HelpRequest second = inLine(anotherRequest(102L, session), 1);
        inLine(request, 1); // all three share one place, like seed data
        givenLoggedIn(ta);
        givenRequestExists();
        givenWaitingLine(first, second, request);

        HelpRequest moved = service.moveUp(REQUEST_ID, ta.getEmail());

        // The line is now first, request, second, with every place distinct
        assertTrue(first.getQueueOrder().isBefore(moved.getQueueOrder()));
        assertTrue(moved.getQueueOrder().isBefore(second.getQueueOrder()));
    }

    @Test
    void firstInLineCannotMoveUp() {
        inLine(request, 1);
        givenLoggedIn(ta);
        givenRequestExists();
        givenWaitingLine(request, inLine(anotherRequest(102L, session), 2));

        assertThrows(InvalidRequestException.class,
                () -> service.moveUp(REQUEST_ID, ta.getEmail()));
        verify(helpRequestRepository, never()).saveAll(any());
        verifyNothingAudited();
    }

    @Test
    void lastInLineCannotMoveDown() {
        HelpRequest first = inLine(anotherRequest(101L, session), 1);
        inLine(request, 2);
        givenLoggedIn(ta);
        givenRequestExists();
        givenWaitingLine(first, request);

        assertThrows(InvalidRequestException.class,
                () -> service.moveDown(REQUEST_ID, ta.getEmail()));
        verifyNothingAudited();
    }

    @Test
    void onlyWaitingRequestsCanBeMoved() {
        givenClaimedBy(ta);
        givenLoggedIn(ta);
        givenRequestExists();

        assertThrows(InvalidStatusChangeException.class,
                () -> service.moveUp(REQUEST_ID, ta.getEmail()));
        verifyNothingAudited();
    }

    @Test
    void studentCannotMoveRequests() {
        givenLoggedIn(student);
        givenRequestExists();

        assertThrows(TaActionNotAllowedException.class,
                () -> service.moveUp(REQUEST_ID, student.getEmail()));
        verify(helpRequestRepository, never()).saveAll(any());
        verifyNothingAudited();
    }

    // ---- helpers ----

    private void givenLoggedIn(User user) {
        when(userRepository.findByEmail(user.getEmail())).thenReturn(Optional.of(user));
    }

    private void givenSessionExists() {
        when(labSessionRepository.findById(SESSION_ID)).thenReturn(Optional.of(session));
    }

    private void givenSessionSaveReturnsSession() {
        when(labSessionRepository.save(session)).thenReturn(session);
    }

    private void givenRequestExists() {
        when(helpRequestRepository.findById(REQUEST_ID)).thenReturn(Optional.of(request));
    }

    private void givenSaveReturnsRequest() {
        when(helpRequestRepository.save(request)).thenReturn(request);
    }

    private void givenClaimedBy(User claimer) {
        request.markClaimed(claimer);
        request.changeStatus(RequestStatus.CLAIMED);
    }

    private void givenRequestsExist(HelpRequest... requests) {
        for (HelpRequest each : requests) {
            when(helpRequestRepository.findById(each.getId())).thenReturn(Optional.of(each));
        }
    }

    private void givenSaveReturnsWhatIsSaved() {
        when(helpRequestRepository.save(any(HelpRequest.class)))
                .thenAnswer(invocation -> invocation.getArgument(0));
    }

    /** A waiting request from a different student, so a cluster can hold several. */
    private HelpRequest anotherRequest(Long id, LabSession inSession) {
        User otherStudent = withId(new User("student" + id + "@unb.ca", "Student " + id, "HASH"), id);
        return withId(new HelpRequest(inSession, otherStudent, request.getCategory(),
                "My object is null when I call getName()", "Row 5 Seat 1"), id);
    }

    private void givenWaitingLine(HelpRequest... line) {
        when(helpRequestRepository.findBySessionIdAndStatusInOrderByQueueOrderAscIdAsc(
                SESSION_ID, Set.of(RequestStatus.WAITING))).thenReturn(List.of(line));
    }

    /** Requests made in one test share a join time, so each gets its own place in line. */
    private static HelpRequest inLine(HelpRequest request, int place) {
        ReflectionTestUtils.setField(request, "queueOrder",
                LocalDateTime.of(2026, 12, 1, 14, 0).plusMinutes(place));
        return request;
    }

    private void verifyNothingAudited() {
        verify(auditLogger, never()).record(any(), any(), any(), any(), any());
    }

    /** Entities only get ids from the database, so tests set them directly. */
    private static <T> T withId(T entity, Long id) {
        ReflectionTestUtils.setField(entity, "id", id);
        return entity;
    }
}
