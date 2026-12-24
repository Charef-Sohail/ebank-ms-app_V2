package com.enset.notification;

import java.net.URI;
import java.net.http.*;
import java.util.*;
import org.apache.kafka.clients.consumer.ConsumerRecord;
import org.junit.jupiter.api.*;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.*;
import org.springframework.boot.test.web.server.LocalServerPort;
import org.springframework.context.annotation.Bean;
import org.springframework.security.oauth2.jwt.*;
import static org.junit.jupiter.api.Assertions.*;

@SpringBootTest(webEnvironment=SpringBootTest.WebEnvironment.RANDOM_PORT, properties={
        "spring.datasource.url=jdbc:h2:mem:notiftest","spring.jpa.hibernate.ddl-auto=create-drop",
        "eureka.client.enabled=false","spring.kafka.listener.auto-startup=false"})
class NotificationServiceTest {
    @TestConfiguration
    static class TestIdentity {
        @Bean JwtDecoder testDecoder() {
            return token -> Jwt.withTokenValue(token).header("alg","test").subject(token)
                    .claim("realm_access", Map.of("roles", List.of(
                            "agent".equals(token) ? "CONSEILLER" : "CLIENT"))).build();
        }
    }
    @Autowired DecisionListener listener;
    @Autowired NotificationRepository repository;
    @LocalServerPort int port;
    private final HttpClient http = HttpClient.newHttpClient();
    private final UUID id = UUID.randomUUID();
    private final UUID ref = UUID.randomUUID();

    @BeforeEach void clean() { repository.deleteAll(); }

    private void send(String key, String type, String status) {
        String json = """
            {"eventId":"%s","eventType":"%s","reference":"%s","client":"alice",
             "montant":12000,"dureeMois":24,"canal":"TELEGRAM","statut":"%s",
             "motif":"Exemple","occurredAt":"2026-12-24T12:00:00Z"}
            """.formatted(id, type, ref, status);
        listener.receive(new ConsumerRecord<>("credit.decided", 0, 1L, key, json));
    }

    private String call(String who, String path, int status) throws Exception {
        var request = HttpRequest.newBuilder(URI.create("http://127.0.0.1:" + port + "/notifications/moi" + path));
        if (who != null) request.header("Authorization","Bearer " + who);
        if (path.endsWith("/lue")) request.method("PATCH",HttpRequest.BodyPublishers.noBody());
        var response = http.send(request.build(),HttpResponse.BodyHandlers.ofString());
        assertEquals(status, response.statusCode(), response.body());
        return response.body();
    }

    @Test void replayPreservesReadStatus() throws Exception {
        send(ref.toString(),"CREDIT_DECIDED","ACCEPTEE");
        assertTrue(call("alice","",200).contains(id.toString()));
        assertEquals("{\"count\":1}",call("alice","/non-lues",200));
        call("alice","/"+id+"/lue",200);
        send(ref.toString(),"CREDIT_DECIDED","ACCEPTEE");
        assertEquals(1, repository.count());
        assertEquals("{\"count\":0}",call("alice","/non-lues",200));
    }

    @Test void isolation() throws Exception {
        send(ref.toString(),"CREDIT_DECIDED","REFUSEE");
        assertTrue(call("alice","",200).contains("REFUSEE"));
        assertEquals("[]",call("bob","",200));
        call("bob","/"+id+"/lue",404);
        assertEquals(1,repository.countByClientAndLueFalse("alice"));
    }

    @Test void permissions() throws Exception {
        call(null,"",401);
        call("agent","",403);
    }

    @Test void rejectInvalidMessages() {
        listener.receive(new ConsumerRecord<>("credit.decided",0,0L,"oops","{"));
        send("wrong-key","CREDIT_DECIDED","ACCEPTEE");
        send(ref.toString(),"CREDIT_CREATED","EN_ATTENTE");
        send(ref.toString(),"CREDIT_DECIDED","EN_ATTENTE");
        assertEquals(0, repository.count());
    }
}
