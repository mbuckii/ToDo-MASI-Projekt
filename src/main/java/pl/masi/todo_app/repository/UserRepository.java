package pl.masi.todo_app.repository;


import org.springframework.data.jpa.repository.JpaRepository;
import pl.masi.todo_app.obiects.User;

import java.util.Optional;

public interface UserRepository extends JpaRepository<User, Long> {

    Optional<User> findByUsername(String username);

    boolean existsByUsername(String username);
}
