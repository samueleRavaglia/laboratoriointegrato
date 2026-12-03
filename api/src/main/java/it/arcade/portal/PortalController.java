package it.arcade.portal;

import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

/**
 * GET /portale/* (POR-07, riepilogo POR-10), solo per il ruolo ESPOSITORE (SecurityConfig). L'unico parametro è
 * l'edizione: l'espositore viene dal token. L'export dei contatti (POR-09) sta in it.arcade.contacts.
 */
@RestController
public class PortalController {

    private final PortalService service;

    public PortalController(PortalService service) {
        this.service = service;
    }

    @GetMapping("/portale/stand")
    public PortalViews.MyStand myStand(@RequestParam(name = "edizione", required = false) Integer edition) {
        return service.myStand(edition);
    }

    @GetMapping("/portale/visite")
    public PortalViews.Visits visits(@RequestParam(name = "edizione", required = false) Integer edition) {
        return service.visits(edition);
    }

    @GetMapping("/portale/confronto-padiglione")
    public PortalViews.Comparison comparison(@RequestParam(name = "edizione", required = false) Integer edition) {
        return service.comparison(edition);
    }

    @GetMapping("/portale/contatti")
    public PortalViews.Contacts contacts(@RequestParam(name = "edizione", required = false) Integer edition) {
        return service.contacts(edition);
    }

    @GetMapping("/portale/riepilogo")
    public PortalViews.Summary summary(@RequestParam(name = "edizione", required = false) Integer edition) {
        return service.summary(edition);
    }
}
