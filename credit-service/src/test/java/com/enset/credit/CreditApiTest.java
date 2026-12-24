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

@SpringBootTest(webEnvironment=SpringBootTest.WebEnvironment.RANDOM_PORT,
        properties={"spring.datasource.url=jdbc:h2:mem:testcredit","eureka.client.enabled=false"})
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
}