package com.enset.ebankservice.services;

import com.enset.ebankservice.entities.BankAccount;
import com.enset.ebankservice.feign.CustomerRestClient;
import com.enset.ebankservice.model.Customer;
import com.enset.ebankservice.repository.BankAccountRepository;
import org.springframework.ai.mcp.annotation.McpTool;
import org.springframework.ai.mcp.annotation.McpToolParam;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;


import org.springframework.http.HttpStatus;
import org.springframework.web.server.ResponseStatusException;
import feign.FeignException;
import java.util.Set;
import java.util.Date;
import java.util.List;
import java.util.UUID;

@Service
public class EBankService {
    @Autowired
    private BankAccountRepository bankAccountRepository;
    @Autowired
    private CustomerRestClient customerRestClient;

    @McpTool(description = "Get all of bank accounts")
    public List<BankAccount> getAllBankAccounts() {
        return bankAccountRepository.findAll();
    }

    @McpTool(description = "Get a bank account by id")
    public BankAccount getBankAccountById(@McpToolParam(description = "The bank account id") String id) {
        BankAccount bankAccount = bankAccountRepository.findById(id)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Compte introuvable"));
        Customer customer = customerRestClient.getCustomerById(bankAccount.getCustomerId());
        bankAccount.setCustomer(customer);

        return bankAccount;
    }


    @McpTool(description = "Save a new bank Account")
    public BankAccount saveBankAccount(@McpToolParam(description = "The bank account to save(balance, type, customer)") BankAccount bankAccount) {
        Long id = bankAccount.getCustomerId();
        if (id == null || id < 1 || !Double.isFinite(bankAccount.getBalance())
                || bankAccount.getBalance() < 0 || bankAccount.getType() == null
                || !Set.of("SAVING_ACCOUNT", "CURRENT_ACCOUNT").contains(bankAccount.getType())) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Données du compte invalides");
        }
        try {
            Customer owner = customerRestClient.verifyCustomer(id);
            if (owner == null || !id.equals(owner.getId())) {
                throw new ResponseStatusException(HttpStatus.SERVICE_UNAVAILABLE);
            }
        } catch (FeignException.NotFound ex) {
            throw new ResponseStatusException(HttpStatus.NOT_FOUND, "Client introuvable");
        } catch (FeignException ex) {
            throw new ResponseStatusException(HttpStatus.SERVICE_UNAVAILABLE, "Vérification impossible");
        }
        bankAccount.setCustomer(null);
        bankAccount.setId(UUID.randomUUID().toString());
        bankAccount.setCreatedAt(new Date());
        return bankAccountRepository.save(bankAccount);
    }
}
