package it.arcade.gates;

/**
 * Evento interno dell'applicazione: POST /varchi/letture ha appena registrato nuove letture (transazione già confermata).
 * Lo ascolta il cruscotto in diretta (it.arcade.realtime.DashboardStream) per mandare un riepilogo aggiornato.
 *
 * @param registered quante letture nuove sono entrate in core.ingresso (di qualsiasi stato)
 */
public record GateReadingsRegistered(int registered) {
}
