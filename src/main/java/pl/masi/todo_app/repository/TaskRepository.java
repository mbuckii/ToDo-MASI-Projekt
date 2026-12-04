package pl.masi.todo_app.repository;

import org.springframework.data.jpa.repository.JpaRepository;
import pl.masi.todo_app.obiects.Task;
import pl.masi.todo_app.obiects.User;

import java.util.List;
import java.util.Optional;

public interface TaskRepository extends JpaRepository<Task, Long> {

    List<Task> findByUserOrderByCreatedAtDesc(User user);

    Optional<Task> findByIdAndUser(Long id, User user);
}
