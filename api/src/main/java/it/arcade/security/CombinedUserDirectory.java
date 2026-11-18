package it.arcade.security;

import java.util.Optional;

import org.springframework.context.annotation.Primary;
import org.springframework.stereotype.Component;

/**
 * L'archivio usato dal login: prima lo staff in configurazione, poi gli espositori nel database.
 *
 * <p>È {@code @Primary}: chi chiede un UserDirectory (AuthController) riceve questo, che mette insieme
 * le due fonti. Login, token e regole non sanno da dove arriva un account.
 */
@Primary
@Component
public class CombinedUserDirectory implements UserDirectory {

    private final ConfiguredUserDirectory staff;
    private final DatabaseUserDirectory exhibitors;

    public CombinedUserDirectory(ConfiguredUserDirectory staff, DatabaseUserDirectory exhibitors) {
        this.staff = staff;
        this.exhibitors = exhibitors;
    }

    @Override
    public Optional<RegisteredUser> find(String username) {
        Optional<RegisteredUser> user = staff.find(username);
        return user.isPresent() ? user : exhibitors.find(username);
    }
}
