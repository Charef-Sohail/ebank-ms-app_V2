package com.enset.ebankservice;

import com.enset.ebankservice.entities.BankAccount;
import com.enset.ebankservice.repository.BankAccountRepository;
import java.util.Date;
import java.util.UUID;
import org.springframework.boot.CommandLineRunner;
import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.cloud.openfeign.EnableFeignClients;
import org.springframework.context.annotation.Bean;

@SpringBootApplication
@EnableFeignClients
public class EbankServiceApplication {

    public static void main(String[] args) {
        SpringApplication.run(EbankServiceApplication.class, args);
    }
    @Bean
    CommandLineRunner commandLineRunner(BankAccountRepository accounts) {
        return args -> {
            for (int i = 1; i <= 3; i++) {
                for (int j = 1; j <= 5; j++) {
                    // Local fixtures only. Real account requests go through EBankService.
                    accounts.save(BankAccount.builder()
                            .id(UUID.randomUUID().toString())
                            .createdAt(new Date())
                            .customerId((long) i)
                            .balance((i * 2100 + j * 925) + i * j * 64.50)
                            .type((i + j) % 2 == 0 ? "CURRENT_ACCOUNT" : "SAVING_ACCOUNT")
                            .build());
                }
            }
        };
    }
}
