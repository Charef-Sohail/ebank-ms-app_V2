package com.enset.ebankbot.telegram;

import java.time.Instant;
import java.time.ZoneId;
import java.time.format.DateTimeFormatter;
import java.util.function.BiFunction;
import java.util.regex.Pattern;

final class CreditStatusCommand {

    private static final Pattern COMMAND = Pattern.compile(
            "(?i)/statut\\s+([0-9a-f]{8}-[0-9a-f]{4}-[0-9a-f]{4}-[0-9a-f]{4}-[0-9a-f]{12})");
    private static final DateTimeFormatter DATE = DateTimeFormatter
            .ofPattern("dd/MM/yyyy HH:mm").withZone(ZoneId.of("Africa/Casablanca"));

    static boolean matches(String text) {
        return text.matches("(?is)/statut(\\s.*)?");
    }

    static String reply(long user, String text, BiFunction<Long, String, String> lookup) {
        var command = COMMAND.matcher(text);
        if (!command.matches()) return "⚠️ Format : /statut REFERENCE";
        String reference = command.group(1).toLowerCase();
        try {
            String result = lookup.apply(user, reference);
            if (result.equals("NON_ASSOCIE"))
                return "Compte non associé. Générez un code dans Angular (Crédits → Telegram), puis envoyez /link CODE.";
            if (result.equals("INTROUVABLE")) return "Demande introuvable.";
            String[] parts = result.split(";", -1);
            String label = switch (parts[0]) {
                case "EN_ATTENTE" -> "En attente";
                case "ACCEPTEE" -> "Acceptée";
                case "REFUSEE" -> "Refusée";
                default -> throw new IllegalStateException("Statut inconnu");
            };
            String treated = parts[1].isEmpty() ? "" : "\nTraitée le : " + DATE.format(Instant.parse(parts[1]));
            return "Référence : " + reference + "\nStatut : " + label + treated;
        } catch (RuntimeException e) {
            return "⚠️ Impossible de vérifier le statut pour le moment.";
        }
    }
}
