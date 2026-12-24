package com.enset.credit.controllers;

import java.math.BigDecimal;
import java.time.*;
import java.util.*;

import com.enset.credit.entities.Credit;
import com.enset.credit.repositories.CreditRepository;
import org.springframework.http.HttpStatus;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.server.ResponseStatusException;
import com.enset.credit.services.CreditEventService;

@RestController
@RequestMapping("/credits")
public class CreditController {
    private final CreditRepository repository;

    private final CreditEventService creditEventService;

    CreditController(
            CreditRepository repository,
            CreditEventService creditEventService
    ) {
        this.repository = repository;
        this.creditEventService = creditEventService;
    }
    public record Depot(BigDecimal montant, int dureeMois) {}
    public record Decision(Credit.Statut statut, String motif) {}
    public record Indicateurs(long enAttente, long acceptees, long refusees, Double delaiMoyenSecondes) {}

    private String sujet(Jwt jwt) {
        if (jwt == null || jwt.getSubject() == null || jwt.getSubject().isBlank())
            throw new ResponseStatusException(HttpStatus.UNAUTHORIZED);
        return jwt.getSubject();
    }

    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    @Transactional
    public Credit.Vue deposer(
            @AuthenticationPrincipal Jwt jwt,
            @RequestBody Depot demande
    ) {

        Credit credit = Credit.deposer(
                sujet(jwt),
                demande.montant(),
                demande.dureeMois(),
                Credit.Canal.ANGULAR
        );

        Credit savedCredit = repository.save(credit);

        // Enregistrement de l'événement de création
        creditEventService.creditCreated(savedCredit);

        return savedCredit.vue();
    }

    @GetMapping("/moi")
    public List<Credit.Vue> mesDemandes(@AuthenticationPrincipal Jwt jwt) {
        return repository.findByClientOrderByDeposeLeDesc(sujet(jwt)).stream().map(Credit::vue).toList();
    }

    @GetMapping("/moi/{reference}")
    public Credit.Vue detail(@AuthenticationPrincipal Jwt jwt, @PathVariable UUID reference) {
        return repository.findByReferenceAndClient(reference, sujet(jwt))
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND)).vue();
    }

    @GetMapping("/conseiller")
    public List<Credit.Vue> demandes() {
        return repository.findAllByOrderByDeposeLeDesc().stream().map(Credit::vue).toList();
    }

    @PostMapping("/conseiller/{reference}/decision")
    @Transactional
    public Credit.Vue decider(
            @AuthenticationPrincipal Jwt jwt,
            @PathVariable UUID reference,
            @RequestBody Decision decision
    ) {

        Credit credit = repository.findByReference(reference)
                .orElseThrow(() ->
                        new ResponseStatusException(
                                HttpStatus.NOT_FOUND
                        )
                );

        credit.decider(
                decision.statut(),
                decision.motif(),
                sujet(jwt)
        );

        // Enregistrement de l'événement de décision
        creditEventService.creditDecided(credit);

        return credit.vue();
    }

    @GetMapping("/conseiller/dashboard")
    public Indicateurs dashboard(@RequestParam(required=false) LocalDate debut,
                                 @RequestParam(required=false) LocalDate fin) {
        if (debut != null && fin != null && debut.isAfter(fin))
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST);
        long attente = 0, oui = 0, non = 0;
        var delais = new DoubleSummaryStatistics();
        for (var c : repository.findAll()) {
            LocalDate date = c.deposeLe.atZone(ZoneId.of("Africa/Casablanca")).toLocalDate();
            if ((debut != null && date.isBefore(debut)) || (fin != null && date.isAfter(fin))) continue;
            switch (c.statut) {
                case EN_ATTENTE -> attente++;
                case ACCEPTEE -> oui++;
                case REFUSEE -> non++;
            }
            if (c.traiteLe != null) delais.accept(Duration.between(c.deposeLe, c.traiteLe).toMillis()/1000d);
        }
        return new Indicateurs(attente, oui, non, delais.getCount()==0 ? null : delais.getAverage());
    }
}