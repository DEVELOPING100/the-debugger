package ca.unb.labline.repository;

import ca.unb.labline.model.Course;
import java.util.List;
import org.springframework.data.jpa.repository.JpaRepository;

public interface CourseRepository extends JpaRepository<Course, Long> {

    /** The courses an instructor teaches (SCRUM-9 instructor page). */
    List<Course> findByInstructorIdOrderByCodeAsc(Long instructorId);

    /** Every course, for an administrator. */
    List<Course> findAllByOrderByCodeAsc();
}
