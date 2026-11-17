package it.arcade.security;

import java.util.Optional;

/**
 * Dove l'API cerca gli account di staff ed espositori al momento del login.
 *
 * <p>Oggi l'implementazione è {@link ConfiguredUserDirectory} (utenti di prova dalla configurazione).
 * Con POR-06 gli account espositore nasceranno dai contratti nel database: basterà una nuova
 * implementazione di questa interfaccia, senza toccare login, token e regole.
 */
public interface UserDirectory {

    /** Un account: la password è presente solo come hash BCrypt. */
    record RegisteredUser(String username, Role role, SecurityProperties.Exhibitor exhibitor, String passwordHash) {
    }

    Optional<RegisteredUser> find(String username);
}
