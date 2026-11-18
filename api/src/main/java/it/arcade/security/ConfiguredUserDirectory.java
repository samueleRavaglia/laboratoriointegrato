package it.arcade.security;

import java.util.LinkedHashMap;
import java.util.Map;
import java.util.Optional;
import java.util.regex.Pattern;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Component;
import org.springframework.util.StringUtils;

/**
 * Utenti di prova letti dalla configurazione (arcade.security.users), in attesa degli account
 * nel database (POR-06).
 *
 * <p>Tutti gli utenti di prova hanno la stessa password, presa da ARCADE_DEMO_PASSWORD e tenuta
 * in memoria solo come hash BCrypt. Se la password non è impostata, nessuno può fare login.
 */
@Component
public class ConfiguredUserDirectory implements UserDirectory {

    private static final Logger LOG = LoggerFactory.getLogger(ConfiguredUserDirectory.class);
    private static final Pattern EXHIBITOR_CODE = Pattern.compile("^ESP[0-9]{3,}$");

    private final Map<String, RegisteredUser> users = new LinkedHashMap<>();

    public ConfiguredUserDirectory(SecurityProperties properties, PasswordEncoder passwordEncoder) {
        if (!StringUtils.hasText(properties.demoPassword())) {
            LOG.warn("Nessun utente di prova attivo: imposta ARCADE_DEMO_PASSWORD (vedi .env.example) per fare login.");
            return;
        }
        String hash = passwordEncoder.encode(properties.demoPassword());
        for (SecurityProperties.UserEntry entry : properties.users()) {
            check(entry);
            RegisteredUser user = new RegisteredUser(entry.username(), entry.role(), entry.exhibitor(), hash);
            if (users.putIfAbsent(entry.username(), user) != null) {
                throw new IllegalStateException("Utente di prova ripetuto: " + entry.username());
            }
        }
        LOG.info("Utenti di prova attivi: {}", users.keySet());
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
        if (!entry.role().isPerson()) {
            throw new IllegalStateException("L'utente " + entry.username() + " ha il ruolo " + entry.role()
                    + ": i servizi entrano con X-API-Key, non con il login");
        }
        boolean isExhibitor = entry.role() == Role.ESPOSITORE;
        boolean hasExhibitor = entry.exhibitor() != null && StringUtils.hasText(entry.exhibitor().code());
        if (isExhibitor && (!hasExhibitor || !EXHIBITOR_CODE.matcher(entry.exhibitor().code()).matches())) {
            throw new IllegalStateException("L'utente " + entry.username() + " è ESPOSITORE: serve un codice espositore ESP…");
        }
        if (!isExhibitor && entry.exhibitor() != null) {
            throw new IllegalStateException("L'utente " + entry.username() + " non è ESPOSITORE: non può avere un espositore");
        }
    }
}
