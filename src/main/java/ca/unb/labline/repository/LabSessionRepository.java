package ca.unb.labline.repository;

import ca.unb.labline.model.LabSession;
import java.util.List;
import java.util.Optional;
import org.springframework.data.jpa.repository.JpaRepository;

public interface LabSessionRepository extends JpaRepository<LabSession, Long> {

    Optional<LabSession> findByJoinCode(String joinCode);

    boolean existsByJoinCode(String joinCode);

    /** A course's labs, newest first (SCRUM-9 instructor page). */
    List<LabSession> findByCourseIdOrderByStartTimeDesc(Long courseId);
}
