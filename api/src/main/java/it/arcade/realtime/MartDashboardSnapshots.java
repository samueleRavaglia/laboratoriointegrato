package it.arcade.realtime;

import org.springframework.stereotype.Component;

import it.arcade.analytics.DashboardService;

/**
 * Il contenuto degli eventi del cruscotto: lo stesso servizio di GET /cruscotto/riepilogo e GET /cruscotto/stand
 * (F-18), quindi le stesse viste mart e lo stesso orologio della fiera. Uno schermo collegato allo stream e uno che
 * legge i GET non possono mostrare numeri diversi.
 */
@Component
public class MartDashboardSnapshots implements DashboardSnapshots {

    /** Come il cruscotto: i tre stand più visitati. */
    static final int TOP_STANDS = 3;

    private final DashboardService dashboard;

    public MartDashboardSnapshots(DashboardService dashboard) {
        this.dashboard = dashboard;
    }

    @Override
    public Object summary(Integer edition) {
        return dashboard.summary(edition, null);
    }

    @Override
    public Object topStands(Integer edition) {
        return dashboard.topStands(edition, TOP_STANDS);
    }
}
