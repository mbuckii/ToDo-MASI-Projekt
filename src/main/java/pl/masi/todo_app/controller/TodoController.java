package pl.masi.todo_app.controller;

import jakarta.validation.Valid;
import org.springframework.security.core.Authentication;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.validation.BindingResult;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.servlet.mvc.support.RedirectAttributes;
import pl.masi.todo_app.exception.ResourceNotFoundException;
import pl.masi.todo_app.obiects.Category;
import pl.masi.todo_app.obiects.Priority;
import pl.masi.todo_app.obiects.Task;
import pl.masi.todo_app.obiects.User;
import pl.masi.todo_app.repository.CategoryRepository;
import pl.masi.todo_app.repository.TaskRepository;
import pl.masi.todo_app.repository.UserRepository;

import java.util.Comparator;
import java.util.List;

@Controller
@RequestMapping("/todos")
public class TodoController {

    private final TaskRepository taskRepository;
    private final CategoryRepository categoryRepository;
    private final UserRepository userRepository;

    public TodoController(TaskRepository taskRepository,
                          CategoryRepository categoryRepository,
                          UserRepository userRepository) {
        this.taskRepository = taskRepository;
        this.categoryRepository = categoryRepository;
        this.userRepository = userRepository;
    }

    private User getCurrentUser(Authentication authentication) {
        return userRepository.findByLogin(authentication.getName())
                .orElseThrow(() -> new IllegalStateException("Nie znaleziono zalogowanego użytkownika"));
    }

    @GetMapping
    public String todosPage(Authentication authentication,
                            @RequestParam(name = "categoryId", required = false) Long categoryId,
                            @RequestParam(name = "priority", required = false) Priority priority,
                            @RequestParam(name = "status", required = false) String status,
                            @RequestParam(name = "sort", required = false, defaultValue = "createdDesc") String sort,
                            Model model) {
        User currentUser = getCurrentUser(authentication);

        Comparator<Task> comparator = switch (sort) {
            case "dueDateAsc" -> Comparator.comparing(Task::getDueDate, Comparator.nullsLast(Comparator.naturalOrder()));
            case "dueDateDesc" -> Comparator.comparing(Task::getDueDate, Comparator.nullsLast(Comparator.reverseOrder()));
            case "priorityDesc" -> Comparator.comparingInt((Task t) -> priorityRank(t.getPriority())).reversed();
            case "priorityAsc" -> Comparator.comparingInt((Task t) -> priorityRank(t.getPriority()));
            default -> Comparator.comparing(Task::getCreatedAt, Comparator.nullsLast(Comparator.reverseOrder()));
        };

        List<Task> tasks = taskRepository.findByUserOrderByCreatedAtDesc(currentUser).stream()
                .filter(task -> categoryId == null ||
                        (task.getCategory() != null && categoryId.equals(task.getCategory().getId())))
                .filter(task -> priority == null || task.getPriority() == priority)
                .filter(task -> {
                    if ("done".equalsIgnoreCase(status)) {
                        return task.isDone();
                    }
                    if ("todo".equalsIgnoreCase(status)) {
                        return !task.isDone();
                    }
                    return true;
                })
                .sorted(comparator)
                .toList();

        Task newTask = new Task();
        newTask.setPriority(Priority.MEDIUM);

        model.addAttribute("username", currentUser.getLogin());
        model.addAttribute("tasks", tasks);
        model.addAttribute("categories", categoryRepository.findByUserOrderByNameAsc(currentUser));
        model.addAttribute("priorities", Priority.values());
        model.addAttribute("selectedCategoryId", categoryId);
        model.addAttribute("selectedPriority", priority);
        model.addAttribute("selectedStatus", status != null ? status : "all");
        model.addAttribute("selectedSort", sort);
        model.addAttribute("newTask", newTask);
        model.addAttribute("newCategory", new Category());

        return "todos";
    }

    private int priorityRank(Priority priority) {
        if (priority == null) {
            return 0;
        }
        return switch (priority) {
            case LOW -> 1;
            case MEDIUM -> 2;
            case HIGH -> 3;
        };
    }



    @PostMapping("/add")
    public String addTask(Authentication authentication,
                          @Valid @ModelAttribute("newTask") Task newTask,
                          BindingResult bindingResult,
                          @RequestParam(name = "categoryId", required = false) Long categoryId,
                          Model model) {
        User currentUser = getCurrentUser(authentication);

        if (bindingResult.hasErrors()) {
            model.addAttribute("username", currentUser.getLogin());
            model.addAttribute("tasks", taskRepository.findByUserOrderByCreatedAtDesc(currentUser));
            model.addAttribute("categories", categoryRepository.findByUserOrderByNameAsc(currentUser));
            model.addAttribute("priorities", Priority.values());
            model.addAttribute("newCategory", new Category());
            return "todos";
        }

        newTask.setUser(currentUser);

        if (categoryId != null) {
            Category category = categoryRepository.findByIdAndUser(categoryId, currentUser).orElse(null);
            newTask.setCategory(category);
        } else {
            newTask.setCategory(null);
        }

        taskRepository.save(newTask);
        return "redirect:/todos";
    }

    @PostMapping("/{id}/toggle")
    public String toggleTask(@PathVariable Long id, Authentication authentication) {
        User currentUser = getCurrentUser(authentication);
        taskRepository.findByIdAndUser(id, currentUser).ifPresent(task -> {
            task.setDone(!task.isDone());
            taskRepository.save(task);
        });
        return "redirect:/todos";
    }

    @PostMapping("/{id}/delete")
    public String deleteTask(@PathVariable Long id, Authentication authentication) {
        User currentUser = getCurrentUser(authentication);
        taskRepository.findByIdAndUser(id, currentUser).ifPresent(taskRepository::delete);
        return "redirect:/todos";
    }

    @PostMapping("/categories/add")
    public String addCategory(Authentication authentication,
                              @Valid @ModelAttribute("newCategory") Category newCategory,
                              BindingResult bindingResult,
                              RedirectAttributes redirectAttributes) {
        User currentUser = getCurrentUser(authentication);
        String cleanName = newCategory.getName() != null ? newCategory.getName().trim() : "";

        if (cleanName.isEmpty()) {
            redirectAttributes.addFlashAttribute("categoryError", "Nazwa kategorii nie może być pusta.");
            return "redirect:/todos";
        }

        if (categoryRepository.existsByNameIgnoreCaseAndUser(cleanName, currentUser)) {
            redirectAttributes.addFlashAttribute("categoryError", "Masz już kategorię o tej nazwie.");
            return "redirect:/todos";
        }

        newCategory.setName(cleanName);
        newCategory.setUser(currentUser);
        categoryRepository.save(newCategory);
        redirectAttributes.addFlashAttribute("categorySuccess", "Dodano kategorię.");

        return "redirect:/todos";
    }


    @GetMapping("/edit/{id}")
    public String editTaskPage(@PathVariable Long id, Authentication authentication, Model model) {
        User currentUser = getCurrentUser(authentication);

        Task task = taskRepository.findByIdAndUser(id, currentUser)
                .orElseThrow(() -> new ResourceNotFoundException("Nie znaleziono zadania lub nie należy ono do Twojego konta."));



        model.addAttribute("username", currentUser.getLogin());
        model.addAttribute("task", task);
        model.addAttribute("categories", categoryRepository.findByUserOrderByNameAsc(currentUser));
        model.addAttribute("priorities", Priority.values());

        return "edit-task";
    }

    @PostMapping("/edit/{id}")
    public String updateTask(@PathVariable Long id,
                             Authentication authentication,
                             @Valid @ModelAttribute("task") Task formTask,
                             BindingResult bindingResult,
                             @RequestParam(name = "categoryId", required = false) Long categoryId,
                             Model model) {
        User currentUser = getCurrentUser(authentication);

        Task existingTask = taskRepository.findByIdAndUser(id, currentUser)
                .orElseThrow(() -> new IllegalArgumentException("Nie znaleziono zadania o ID: " + id));

        if (bindingResult.hasErrors()) {
            formTask.setId(id);
            model.addAttribute("username", currentUser.getLogin());
            model.addAttribute("categories", categoryRepository.findByUserOrderByNameAsc(currentUser));
            model.addAttribute("priorities", Priority.values());
            return "edit-task";
        }

        existingTask.setTitle(formTask.getTitle());
        existingTask.setDescription(formTask.getDescription());
        existingTask.setDueDate(formTask.getDueDate());
        existingTask.setPriority(formTask.getPriority());
        existingTask.setDone(formTask.isDone());

        if (categoryId != null) {
            Category category = categoryRepository.findByIdAndUser(categoryId, currentUser).orElse(null);
            existingTask.setCategory(category);
        } else {
            existingTask.setCategory(null);
        }

        taskRepository.save(existingTask);
        return "redirect:/todos";
    }

    @PostMapping("/categories/{id}/delete")
    public String deleteCategory(@PathVariable Long id, Authentication authentication) {
        User currentUser = getCurrentUser(authentication);

        categoryRepository.findByIdAndUser(id, currentUser).ifPresent(category -> {
            List<Task> categoryTasks = taskRepository.findByUserOrderByCreatedAtDesc(currentUser).stream()
                    .filter(task -> task.getCategory() != null && id.equals(task.getCategory().getId()))
                    .toList();

            for (Task task : categoryTasks) {
                task.setCategory(null);
            }
            taskRepository.saveAll(categoryTasks);

            category.getTasks().clear();
            categoryRepository.delete(category);
        });

        return "redirect:/todos";
    }

}
