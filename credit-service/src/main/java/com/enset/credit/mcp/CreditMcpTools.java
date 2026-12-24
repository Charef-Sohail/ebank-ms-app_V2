package com.enset.credit.mcp;

import com.enset.credit.telegram.TelegramDepositService;

import org.springframework.ai.mcp.annotation.McpTool;
import org.springframework.ai.mcp.annotation.McpToolParam;
import org.springframework.stereotype.Service;

@Service
public class CreditMcpTools {

    private final TelegramDepositService depositService;

    public CreditMcpTools(
            TelegramDepositService depositService
    ) {
        this.depositService = depositService;
    }

    @McpTool(
            name = "submitTelegramCredit",
            description = """
                    Dépose une demande de crédit depuis Telegram
                    après confirmation explicite du client.
                    Le compte Telegram doit être associé
                    à une identité E-Bank.
                    Retourne la référence de la demande.
                    """
    )
    public String submitTelegramCredit(

            @McpToolParam(
                    description = "Identifiant Telegram vérifié"
            )
            long telegramId,

            @McpToolParam(
                    description = "Identifiant du message de confirmation"
            )
            long messageId,

            @McpToolParam(
                    description = "Montant demandé en MAD"
            )
            String montant,

            @McpToolParam(
                    description = "Durée de remboursement en mois"
            )
            int dureeMois

    ) {

        return depositService.deposit(
                telegramId,
                messageId,
                montant,
                dureeMois
        );
    }
}