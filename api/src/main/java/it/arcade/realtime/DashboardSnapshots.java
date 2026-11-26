package it.arcade.realtime;

/**
 * Il contenuto degli eventi del cruscotto: lo stesso di GET /cruscotto/riepilogo e GET /cruscotto/stand.
 *
 * <p>La implementa {@link MartDashboardSnapshots}, con lo stesso servizio dei GET (viste mart, F-18).
 */
public interface DashboardSnapshots {

    /** Il corpo di GET /cruscotto/riepilogo per l'edizione (null = edizione in corso). */
    Object summary(Integer edition);

    /** Il corpo di GET /cruscotto/stand per l'edizione (null = edizione in corso). */
    Object topStands(Integer edition);
}
