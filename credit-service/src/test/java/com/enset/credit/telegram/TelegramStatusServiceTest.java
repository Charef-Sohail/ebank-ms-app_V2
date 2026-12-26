package com.enset.credit.telegram;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.mockito.Mockito.*;

import com.enset.credit.entities.Credit;
import com.enset.credit.repositories.CreditRepository;
import jakarta.persistence.EntityManager;
import java.math.BigDecimal;
import java.util.Optional;
import java.util.UUID;
import org.junit.jupiter.api.Test;
import org.springframework.test.util.ReflectionTestUtils;

class TelegramStatusServiceTest {
    private final EntityManager em = mock(EntityManager.class);
    private final CreditRepository repository = mock(CreditRepository.class);

    private TelegramStatusService service() {
        var service = new TelegramStatusService(repository);
        ReflectionTestUtils.setField(service, "em", em);
        return service;
    }

    @Test
    void unlinkedAccount() {
        assertEquals("NON_ASSOCIE", service().status(1, UUID.randomUUID().toString()));
        verifyNoInteractions(repository);
    }

    @Test
    void ownAndForeignCredits() {
        when(em.find(TelegramLink.class, 1L)).thenReturn(new TelegramLink(1, "client-a"));
        var credit = Credit.deposer("client-a", BigDecimal.TEN, 12, Credit.Canal.ANGULAR);
        UUID own = credit.vue().reference();
        UUID foreign = UUID.randomUUID();
        when(repository.findByReferenceAndClient(own, "client-a")).thenReturn(Optional.of(credit));

        assertEquals("EN_ATTENTE;", service().status(1, own.toString()));
        assertEquals("INTROUVABLE", service().status(1, foreign.toString()));
        verify(repository, never()).save(any());
        verify(em, never()).persist(any());
    }
}
