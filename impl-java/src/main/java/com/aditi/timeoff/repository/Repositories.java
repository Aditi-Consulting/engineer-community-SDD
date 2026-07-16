package com.aditi.timeoff.repository;

import com.aditi.timeoff.model.Employee;
import com.aditi.timeoff.model.TimeOffRequest;
import org.springframework.stereotype.Repository;

import java.util.*;
import java.util.concurrent.ConcurrentHashMap;

public class Repositories {

    public interface EmployeeRepository {
        Optional<Employee> findById(String id);
        Employee save(Employee employee);
        List<Employee> findAll();
    }

    public interface TimeOffRequestRepository {
        Optional<TimeOffRequest> findById(String id);
        TimeOffRequest save(TimeOffRequest request);
        List<TimeOffRequest> findByEmployeeId(String employeeId);
    }

    @Repository
    public static class InMemoryEmployeeRepository implements EmployeeRepository {
        private final Map<String, Employee> store = new ConcurrentHashMap<>();

        @Override
        public Optional<Employee> findById(String id) {
            return Optional.ofNullable(store.get(id));
        }

        @Override
        public Employee save(Employee employee) {
            store.put(employee.getId(), employee);
            return employee;
        }

        @Override
        public List<Employee> findAll() {
            return new ArrayList<>(store.values());
        }
    }

    @Repository
    public static class InMemoryTimeOffRequestRepository implements TimeOffRequestRepository {
        private final Map<String, TimeOffRequest> store = new ConcurrentHashMap<>();

        @Override
        public Optional<TimeOffRequest> findById(String id) {
            return Optional.ofNullable(store.get(id));
        }

        @Override
        public TimeOffRequest save(TimeOffRequest request) {
            store.put(request.getId(), request);
            return request;
        }

        @Override
        public List<TimeOffRequest> findByEmployeeId(String employeeId) {
            return store.values().stream()
                .filter(r -> r.getEmployeeId().equals(employeeId))
                .sorted(Comparator.comparing(TimeOffRequest::getSubmittedAt))
                .toList();
        }
    }
}
