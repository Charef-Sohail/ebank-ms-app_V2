param(
  [Parameter(Mandatory=$true)][string]$ClientId,
  [Guid]$EventId = [Guid]::NewGuid(),
  [Guid]$Reference = [Guid]::NewGuid(),
  [ValidateSet("ACCEPTEE","REFUSEE")][string]$Statut = "ACCEPTEE"
)
$ErrorActionPreference = "Stop"
$event = [ordered]@{
    eventId = $EventId.ToString()
    eventType = "CREDIT_DECIDED"
    reference = $Reference.ToString()
    client = $ClientId
    montant = 15000
    dureeMois = 24
    canal = "ANGULAR"
    statut = $Statut
    motif = "Test local de rejeu"
    occurredAt = [DateTime]::UtcNow.ToString("yyyy-MM-ddTHH:mm:ss.fffZ")
}
$line = $Reference.ToString() + ":" + ($event | ConvertTo-Json -Compress)
$OutputEncoding = [System.Text.UTF8Encoding]::new($false)
@($line, $line) | docker exec -i ebank-kafka /opt/kafka/bin/kafka-console-producer.sh --bootstrap-server kafka:29092 --topic credit.decided --property parse.key=true --property key.separator=:
if ($LASTEXITCODE -ne 0) { throw "Erreur de publication Kafka" }
Write-Host "Deux envois identiques. Une notification attendue. eventId=$EventId reference=$Reference"
