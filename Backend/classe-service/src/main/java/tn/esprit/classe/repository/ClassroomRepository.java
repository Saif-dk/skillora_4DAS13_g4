package tn.esprit.classe.repository;

import org.springframework.data.jpa.repository.JpaRepository;
import tn.esprit.classe.model.Classroom;

import java.util.List;

public interface ClassroomRepository extends JpaRepository<Classroom, Long> {

    List<Classroom> findByCourseId(String courseId);

    List<Classroom> findByInstructorId(String instructorId);

    List<Classroom> findByCourseIdAndInstructorId(String courseId, String instructorId);
}
