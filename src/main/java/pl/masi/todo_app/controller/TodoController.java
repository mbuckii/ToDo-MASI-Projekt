package pl.masi.todo_app.controller;

import org.springframework.security.core.Authentication;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.GetMapping;

@Controller
public class TodoController {

    @GetMapping("/todos")
    public String todosPage(Authentication authentication, Model model){
        if(authentication != null){
            model.addAttribute("username", authentication.getName());
        }
        return "todos";
    }
}
