package it.arcade.security;

import java.util.LinkedHashMap;
import java.util.Map;
import java.util.Optional;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Component;
import org.springframework.util.StringUtils;

/**
 * Gli account dello staff, letti dalla configurazione (arcade.security.users). Gli espositori invece
 * stanno nel database (POR-06, DatabaseUserDirectory): qui un utente ESPOSITORE ferma l'avvio.
 *
 * <p>Tutti gli utenti dello staff hanno la stessa password, presa da ARCADE_DEMO_PASSWORD e tenuta
 * in memoria solo come hash BCrypt. Se la password non è impostata, lo staff non può fare login.
 */
@Component
public class ConfiguredUserDirectory implements UserDirectory {

    private static final Logger LOG = LoggerFactory.getLogger(ConfiguredUserDirectory.class);
    private final Map<String, RegisteredUser> users = new LinkedHashMap<>();

    public ConfiguredUserDirectory(SecurityProperties properties, PasswordEncoder passwordEncoder) {
        if (!StringUtils.hasText(properties.demoPassword())) {
            LOG.warn("Nessun utente dello staff attivo: imposta ARCADE_DEMO_PASSWORD (vedi .env.example) per fare login.");
            return;
        }
        String hash = passwordEncoder.encode(properties.demoPassword());
        for (SecurityProperties.UserEntry entry : properties.users()) {
            check(entry);
            RegisteredUser user = new RegisteredUser(entry.username(), entry.role(), entry.exhibitor(), hash);
            if (users.putIfAbsent(entry.username(), user) != null) {
                throw new IllegalStateException("Utente dello staff ripetuto: " + entry.username());
            }
        }
        LOG.info("Utenti dello staff attivi: {}", users.keySet());
    }

    @Override
    public Optional<RegisteredUser> find(String username) {
        return Optional.ofNullable(users.get(username));
    }

    /** Un errore di configurazione deve fermare l'avvio, non lasciare un account a metà. */
    private static void check(SecurityProperties.UserEntry entry) {
        if (!StringUtils.hasText(entry.username()) || entry.role() == null) {
            throw new IllegalStateException("Ogni utente di prova deve avere username e ruolo");
        }
        if (entry.role() == Role.ESPOSITORE) {
            throw new IllegalStateException("L'utente " + entry.username() + " è ESPOSITORE: gli account espositore"
                    + " stanno nel database (core.account_espositore, POR-06), non in configurazione");
        }
        if (!entry.role().isPerson()) {
            throw new IllegalStateException("L'utente " + entry.username() + " ha il ruolo " + entry.role()
                    + ": i servizi entrano con X-API-Key, non con il login");
        }
        if (entry.exhibitor() != null) {
            throw new IllegalStateException("L'utente " + entry.username() + " è dello staff: non può avere un espositore");
        }
    }
}
