package com.enset.credit;

import java.net.URI;
import java.net.http.*;
import java.util.*;
import org.junit.jupiter.api.Test;
import org.springframework.boot.test.context.*;
import org.springframework.boot.test.web.server.LocalServerPort;
import org.springframework.context.annotation.Bean;
import org.springframework.security.oauth2.jwt.*;
import tools.jackson.databind.json.JsonMapper;
import static org.junit.jupiter.api.Assertions.*;

@SpringBootTest(
        webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT,
        properties = {
                "TELEGRAM_LINK_SECRET=01234567890123456789012345678901",
                "spring.datasource.url=jdbc:h2:mem:testcredit",
                "eureka.client.enabled=false",
                "ebank.kafka.outbox.enabled=false"
        }
)
class CreditApiTest {
    @TestConfiguration
    static class Identities {
        @Bean JwtDecoder decoder() {
            return token -> Jwt.withTokenValue(token).header("alg","test").subject(token)
                    .claim("realm_access", Map.of("roles",List.of(token.equals("agent")?"CONSEILLER":"CLIENT")))
                    .build();
        }
    }


    @LocalServerPort int port;
    private final HttpClient client = HttpClient.newHttpClient();
    private final JsonMapper mapper = new JsonMapper();

    String request(String identity, String path, String body, int status) throws Exception {
        var builder = HttpRequest.newBuilder(URI.create("http://127.0.0.1:"+port+"/credits"+path));
        if (identity != null) builder.header("Authorization","Bearer "+identity);
        if (body != null) builder.header("Content-Type","application/json").POST(HttpRequest.BodyPublishers.ofString(body));
        var response = client.send(builder.build(),HttpResponse.BodyHandlers.ofString());
        assertEquals(status,response.statusCode(),response.body());
        return response.body();
    }

    @Test void permissions() throws Exception {
        request(null,"/moi",null,401);
        request("a","/conseiller/dashboard",null,403);
        request("agent","/moi",null,403);
        request("a","/conseiller/"+UUID.randomUUID()+"/decision","{}",403);
    }

    @Test void invalidRequests() throws Exception {
        request("a","","{\"montant\":0,\"dureeMois\":12}",400);
        request("a","","{\"montant\":100,\"dureeMois\":0}",400);
        request("agent","/conseiller/dashboard?debut=2026-02-01&fin=2026-01-01",null,400);
    }

    @Test void lifecycle() throws Exception {
        var row = mapper.readTree(request("a","","{\"montant\":10000,\"dureeMois\":24}",201));
        assertEquals("EN_ATTENTE",row.get("statut").asString());
        String ref = row.get("reference").asString();
        request("a","/moi/"+ref,null,200);
        request("b","/moi/"+ref,null,404);
        assertEquals("[]",request("b","/moi",null,200));
        String endpoint = "/conseiller/"+ref+"/decision";
        request("agent",endpoint,"{\"statut\":\"ACCEPTEE\",\"motif\":\" \"}",400);
        request("agent",endpoint,"{\"statut\":\"ACCEPTEE\",\"motif\":\"Dossier complet\"}",200);
        request("agent",endpoint,"{\"statut\":\"REFUSEE\",\"motif\":\"Autre\"}",409);
        var stats = mapper.readTree(request("agent","/conseiller/dashboard",null,200));
        assertEquals(1,stats.get("acceptees").asInt());
        assertTrue(stats.get("delaiMoyenSecondes").isNumber());
    }

    @Test
    void telegramCode() throws Exception {

        String path = "/moi/telegram/code";

        // Utilisateur non authentifié
        request(null, path, "{}", 401);

        // Conseiller non autorisé
        request("agent", path, "{}", 403);

        // Première génération
        var first = mapper.readTree(
                request("alice", path, "{}", 200)
        );

        // Renouvellement
        var second = mapper.readTree(
                request("alice", path, "{}", 200)
        );

        // Vérification du format du code
        assertTrue(
                first.get("code")
                        .asString()
                        .matches("[a-f0-9]{32}")
        );

        // Les deux codes doivent être différents
        assertNotEquals(
                first.get("code"),
                second.get("code")
        );

        // Présence de la date d'expiration
        assertTrue(first.has("expiration"));
    }

    @org.springframework.beans.factory.annotation.Autowired
    org.springframework.jdbc.core.JdbcTemplate db;

    String issue(String user) throws Exception {

        return mapper.readTree(
                        request(
                                user,
                                "/moi/telegram/code",
                                "{}",
                                200
                        )
                )
                .get("code")
                .asString();
    }

    int link(long id, String code) throws Exception {

        var req = HttpRequest.newBuilder(
                        URI.create(
                                "http://127.0.0.1:"
                                        + port
                                        + "/internal/telegram/link"
                        )
                )
                .header("Content-Type", "application/json")
                .header(
                        "X-Bot-Secret",
                        "01234567890123456789012345678901"
                )
                .POST(
                        HttpRequest.BodyPublishers.ofString(
                                mapper.writeValueAsString(
                                        Map.of(
                                                "telegramId", id,
                                                "code", code
                                        )
                                )
                        )
                )
                .build();

        return client.send(
                req,
                HttpResponse.BodyHandlers.discarding()
        ).statusCode();
    }

    @Test
    void linkOnce() throws Exception {

        // Génération d'un code
        String code = issue("bob");

        // Association réussie
        assertEquals(204, link(42, code));

        // Réutilisation interdite
        assertEquals(400, link(43, code));

        // Telegram déjà associé
        assertEquals(409, link(42, issue("eve")));

        // Client déjà associé
        assertEquals(409, link(43, issue("bob")));

        // Simulation d'un code expiré
        String expired = issue("tom");

        db.update(
                """
                update telegram_code
                set expiration = current_timestamp
                where client = ?
                """,
                "tom"
        );

        assertEquals(400, link(44, expired));
    }

    @org.springframework.beans.factory.annotation.Autowired
    com.enset.credit.telegram.TelegramDepositService deposits;
    @Test
    void telegramDeposit() throws Exception {

        // Compte Telegram non associé
        assertThrows(
                IllegalStateException.class,
                () -> deposits.deposit(
                        98,
                        1,
                        "5000",
                        12
                )
        );

        // Association du client
        assertEquals(
                204,
                link(99, issue("sara"))
        );

        // Première demande
        String reference = deposits.deposit(
                99,
                7,
                "5000.50",
                12
        );

        assertNotNull(reference);

        // Rejeu de la même confirmation
        String secondReference = deposits.deposit(
                99,
                7,
                "5000.50",
                12
        );

        assertEquals(reference, secondReference);

        // Consultation depuis l'API Angular
        var demandes = mapper.readTree(
                request("sara", "/moi", null, 200)
        );

        // Une seule demande enregistrée
        assertEquals(1, demandes.size());

        assertEquals(
                reference,
                demandes.get(0).get("reference").asString()
        );

        assertEquals(
                "TELEGRAM",
                demandes.get(0).get("canal").asString()
        );

        assertEquals(
                "EN_ATTENTE",
                demandes.get(0).get("statut").asString()
        );
    }
}