// Client dell'API ARCADE per le pagine web (cruscotto staff e portale espositori).
// Contratto: api/openapi.yaml. Tutte le chiamate vanno a /api sullo stesso indirizzo della pagina
// (nginx inoltra all'API, web/nginx.conf): niente indirizzi scritti a mano, niente CORS.
//
// Il token del login resta nel browser fino alla scadenza (8 ore): lo schermo in fiera non deve
// chiedere la password a ogni ricaricamento. L'autorizzazione la decide sempre l'API (D8):
// il browser non filtra e non sceglie nulla per conto dell'utente.

const ArcadeApi = (() => {
  const BASE = "/api";
  const CHIAVE = "arcade.sessione";

  // localStorage puo' mancare o lanciare (finestra privata, dati bloccati): la pagina funziona lo stesso.
  const memoria = {
    leggi() {
      try { return JSON.parse(localStorage.getItem(CHIAVE)); } catch { return null; }
    },
    scrivi(valore) {
      try { localStorage.setItem(CHIAVE, JSON.stringify(valore)); } catch { /* resta solo in pagina */ }
    },
    cancella() {
      try { localStorage.removeItem(CHIAVE); } catch { /* niente da cancellare */ }
    },
  };

  let sessione = memoria.leggi();
  if (sessione && Date.parse(sessione.scade_il) <= Date.now()) {
    sessione = null;
    memoria.cancella();
  }

  /** Errore dell'API con lo stato HTTP e il problem+json, se c'e'. */
  class ErroreApi extends Error {
    constructor(stato, problema) {
      super((problema && (problema.detail || problema.title)) || `Errore ${stato}`);
      this.stato = stato;
      this.problema = problema;
    }
  }

  async function leggiProblema(risposta) {
    try { return await risposta.json(); } catch { return null; }
  }

  async function login(username, password) {
    const risposta = await fetch(`${BASE}/auth/login`, {
      method: "POST",
      headers: { "Content-Type": "application/json" },
      body: JSON.stringify({ username, password }),
    });
    if (!risposta.ok) throw new ErroreApi(risposta.status, await leggiProblema(risposta));
    sessione = await risposta.json();
    memoria.scrivi(sessione);
    return sessione.utente;
  }

  function logout() {
    sessione = null;
    memoria.cancella();
  }

  /**
   * GET su un percorso del contratto, con i parametri non vuoti in query string.
   * Restituisce { dati, esempio }: esempio e' true quando risponde lo scheletro F-09
   * (header X-Arcade-Esempio), cosi' la pagina puo' dirlo a chi guarda.
   * Un 401 cancella la sessione: il token e' scaduto o non e' piu' valido.
   */
  async function get(percorso, parametri = {}) {
    const query = new URLSearchParams(
      Object.entries(parametri).filter(([, v]) => v !== undefined && v !== null && v !== "")).toString();
    const url = `${BASE}${percorso}${query ? `?${query}` : ""}`;
    const risposta = await fetch(url, {
      headers: sessione ? { Authorization: `Bearer ${sessione.token}` } : {},
      cache: "no-store",
    });
    if (risposta.status === 401) logout();
    if (!risposta.ok) throw new ErroreApi(risposta.status, await leggiProblema(risposta));
    return {
      dati: await risposta.json(),
      esempio: risposta.headers.get("X-Arcade-Esempio") === "true",
      simulazione: risposta.headers.get("X-Arcade-Simulazione") === "true",   // simulatore di giornata (STF-07)
    };
  }

  /**
   * POST di un corpo JSON su un percorso del contratto (app di scansione allo stand, POR-05).
   * Restituisce { stato, dati }; un errore HTTP lancia ErroreApi con i campi sbagliati del 422.
   */
  async function post(percorso, corpo) {
    const risposta = await fetch(`${BASE}${percorso}`, {
      method: "POST",
      headers: {
        "Content-Type": "application/json",
        ...(sessione ? { Authorization: `Bearer ${sessione.token}` } : {}),
      },
      body: JSON.stringify(corpo),
    });
    if (risposta.status === 401) logout();
    if (!risposta.ok) throw new ErroreApi(risposta.status, await leggiProblema(risposta));
    return { stato: risposta.status, dati: await risposta.json() };
  }

  /**
   * Resta in ascolto di un flusso Server-Sent Events (GET /cruscotto/stream, STF-08) e chiama suEvento(nome, dati)
   * per ogni evento. Usa fetch e non EventSource, perche' EventSource non sa mandare il token (D-API-1).
   * Finisce quando il server chiude (dopo 30 minuti) o quando si annulla il segnale; un errore HTTP lancia ErroreApi.
   */
  async function ascolta(percorso, parametri, suEvento, segnale) {
    const query = new URLSearchParams(
      Object.entries(parametri).filter(([, v]) => v !== undefined && v !== null && v !== "")).toString();
    const risposta = await fetch(`${BASE}${percorso}${query ? `?${query}` : ""}`, {
      headers: sessione ? { Authorization: `Bearer ${sessione.token}`, Accept: "text/event-stream" } : {},
      cache: "no-store",
      signal: segnale,
    });
    if (risposta.status === 401) logout();
    if (!risposta.ok) throw new ErroreApi(risposta.status, await leggiProblema(risposta));
    const lettore = risposta.body.pipeThrough(new TextDecoderStream()).getReader();
    let resto = "";
    for (;;) {
      const { value, done } = await lettore.read();
      if (done) return;
      resto += value.replace(/\r\n/g, "\n");
      let fine;
      while ((fine = resto.indexOf("\n\n")) >= 0) {          // ogni evento finisce con una riga vuota
        const blocco = resto.slice(0, fine);
        resto = resto.slice(fine + 2);
        const nome = (blocco.match(/^event:(.*)$/m) || [])[1];
        const dati = (blocco.match(/^data:(.*)$/m) || [])[1];
        if (nome && dati) suEvento(nome.trim(), JSON.parse(dati));
      }
    }
  }

  return {
    login,
    logout,
    get,
    post,
    ascolta,
    ErroreApi,
    get utente() { return sessione ? sessione.utente : null; },
  };
})();
