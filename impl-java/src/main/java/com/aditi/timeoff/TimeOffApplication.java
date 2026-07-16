package com.aditi.timeoff;

import com.aditi.timeoff.model.Employee;
import com.aditi.timeoff.repository.EmployeeRepository;
import org.springframework.boot.CommandLineRunner;
import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.context.annotation.Bean;

@SpringBootApplication
public class TimeOffApplication {

    public static void main(String[] args) {
        SpringApplication.run(TimeOffApplication.class, args);
    }

    @Bean
    CommandLineRunner seedData(EmployeeRepository employeeRepository) {
        return args -> {
            employeeRepository.save(new Employee("EMP-001", "Alice Johnson", 20));
            employeeRepository.save(new Employee("EMP-002", "Bob Martinez", 20));
            employeeRepository.save(new Employee("EMP-003", "Carol White", 20));
        };
    }
}
