# Security policy

- Conservare segreti in variabili d'ambiente o nel secret store della piattaforma, mai nel repository.
- Tenere i dati reali fuori da Git; usare campioni sintetici per test e demo.
- Applicare il principio del minimo privilegio a database, API e Power Platform.
- L'identità dell'espositore deve derivare dalla sessione autenticata, mai da un ID fornito liberamente dal client.
- Registrare gli eventi di audit senza includere dati personali non necessari.
- Segnalare vulnerabilità privatamente ai responsabili del progetto.
