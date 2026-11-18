package it.arcade.security;

import java.util.Locale;
import java.util.Optional;
import java.util.regex.Pattern;

import org.springframework.stereotype.Component;

/**
 * Gli espositori entrano con il loro codice (per esempio ESP042) e la password impostata dallo staff:
 * gli account stanno nel database (POR-06), creati dai contratti arrivati con POST /contratti.
 *
 * <p>Si interroga il database solo se lo username ha la forma di un codice espositore: un nome qualsiasi
 * non costa una query, e lo staff (in configurazione) entra anche a database spento.
 */
@Component
public class DatabaseUserDirectory implements UserDirectory {

    private static final Pattern EXHIBITOR_CODE = Pattern.compile("^ESP[0-9]{3,}$");

    private final ExhibitorAccountRepository accounts;

    public DatabaseUserDirectory(ExhibitorAccountRepository accounts) {
        this.accounts = accounts;
    }

    @Override
    public Optional<RegisteredUser> find(String username) {
        String code = username == null ? "" : username.trim().toUpperCase(Locale.ROOT);   // esp042 = ESP042
        if (!EXHIBITOR_CODE.matcher(code).matches()) {
            return Optional.empty();
        }
        return accounts.findUsable(code);
    }
}
