package com.example.promptengineering.component;

import com.example.promptengineering.exception.UserAlreadyExistsException;
import com.example.promptengineering.model.AppRole;
import com.example.promptengineering.service.UserService;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.CommandLineRunner;
import org.springframework.stereotype.Component;

import java.util.List;

@Component
@Slf4j
public class DataInitializer implements CommandLineRunner {
    private final UserService userService;
    private final String adminEmail;
    private final String adminPassword;

    public DataInitializer(UserService userService,
                           @Value("${admin.email}") String adminEmail,
                           @Value("${admin.password}") String adminPassword) {
        this.userService = userService;
        this.adminEmail = adminEmail;
        this.adminPassword = adminPassword;
    }

    @Override
    public void run(String... args) {
        try {
            userService.createUser(adminEmail, adminPassword, List.of(AppRole.ADMIN));
            log.info("Seeded admin user: {}", adminEmail);
        } catch (UserAlreadyExistsException e) {
            log.info("Admin already exists: {}", adminEmail);
        }
    }
}
