package com.enset.customerservice.service;

import com.enset.customerservice.entities.Customer;
import com.enset.customerservice.repository.CustomerRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.ai.mcp.annotation.McpTool;
import org.springframework.ai.mcp.annotation.McpToolParam;
import org.springframework.stereotype.Service;

import java.util.List;
import org.springframework.http.HttpStatus;
import org.springframework.web.server.ResponseStatusException;

@Service
@RequiredArgsConstructor
public class CustomerService {
    private final CustomerRepository customerRepository;

    @McpTool(description = "Get All customers")
    public List<Customer> getAllCustomers() {
        return customerRepository.findAll();
    }

    @McpTool(description = "Find a customer by their ID")
    public Customer getCustomerById(@McpToolParam(description = "The ID of the customer") Long id) {
        return customerRepository.findById(id)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Client introuvable"));
    }

    @McpTool(description = "Save a new customer")
    public Customer saveCustomer(@McpToolParam(description = "The customer to save") Customer customer) {

        if (customer.getId() != null || customer.getName() == null || customer.getName().isBlank()
                || customer.getName().length() > 100 || customer.getEmail() == null
                || customer.getEmail().length() > 200 || !customer.getEmail().matches("[^ @]+@[^ @]+[.][^ @]+")) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Identité ou adresse invalide");
        }
        customer.setName(customer.getName().strip());
        return customerRepository.save(customer);
    }
}
