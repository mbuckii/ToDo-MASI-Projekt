package pl.masi.todo_app.repository;

import org.springframework.data.jpa.repository.JpaRepository;
import pl.masi.todo_app.obiects.Category;
import pl.masi.todo_app.obiects.User;

import java.util.List;
import java.util.Optional;

public interface CategoryRepository extends JpaRepository<Category, Long> {

    List<Category> findByUserOrderByNameAsc(User user);

    Optional<Category> findByIdAndUser(Long id, User user);

    boolean existsByNameIgnoreCaseAndUser(String name, User user);

}
