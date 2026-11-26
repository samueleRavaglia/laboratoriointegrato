package it.arcade.realtime;

/**
 * Il contenuto degli eventi del cruscotto: lo stesso di GET /cruscotto/riepilogo e GET /cruscotto/stand.
 *
 * <p>Oggi la implementa {@link ExampleDashboardSnapshots}, con gli esempi del contratto, come i GET dello scheletro.
 * Quando i GET leggeranno le viste mart (F-18), basterà un'altra implementazione: lo stream non cambia.
 */
public interface DashboardSnapshots {

    /** Il corpo di GET /cruscotto/riepilogo per l'edizione (null = edizione in corso). */
    Object summary(Integer edition);

    /** Il corpo di GET /cruscotto/stand per l'edizione (null = edizione in corso). */
    Object topStands(Integer edition);
}
