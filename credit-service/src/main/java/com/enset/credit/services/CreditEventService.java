package com.enset.credit.services;

import com.enset.credit.entities.Credit;
import com.enset.credit.entities.CreditOutbox;
import com.enset.credit.events.CreditEvent;
import com.enset.credit.repositories.CreditOutboxRepository;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;

import tools.jackson.databind.json.JsonMapper;

@Service
public class CreditEventService {

    private final CreditOutboxRepository outboxRepository;

    private final JsonMapper jsonMapper;

    private final String createdTopic;

    private final String decidedTopic;

    public CreditEventService(

            CreditOutboxRepository outboxRepository,

            JsonMapper jsonMapper,

            @Value("${ebank.kafka.topics.created}")
            String createdTopic,

            @Value("${ebank.kafka.topics.decided}")
            String decidedTopic

    ) {

        this.outboxRepository = outboxRepository;
        this.jsonMapper = jsonMapper;
        this.createdTopic = createdTopic;
        this.decidedTopic = decidedTopic;
    }

    @Transactional(propagation = Propagation.MANDATORY)
    public void creditCreated(Credit credit) {

        CreditEvent event = CreditEvent.created(credit);

        saveEvent(event, createdTopic);
    }

    @Transactional(propagation = Propagation.MANDATORY)
    public void creditDecided(Credit credit) {

        CreditEvent event = CreditEvent.decided(credit);

        saveEvent(event, decidedTopic);
    }

    private void saveEvent(
            CreditEvent event,
            String topic
    ) {

        String payload = jsonMapper.writeValueAsString(event);

        CreditOutbox outbox = new CreditOutbox(
                event.eventId(),
                topic,
                event.reference().toString(),
                payload
        );

        outboxRepository.save(outbox);
    }
}