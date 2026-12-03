// Qualità dei dati (STF-09): legge GET /api/qualita/anomalie e riempie la tabella. Solo ruolo STAFF,
// deciso dall'API; la sessione e' la stessa del cruscotto (shared/api.js).

(() => {
  const $ = (id) => document.getElementById(id);

  function mostraAccesso(messaggio = "") {
    $("pagina").hidden = true;
    $("accesso").hidden = false;
    $("messaggio-accesso").textContent = messaggio;
    $("utente").focus();
  }

  $("modulo-accesso").addEventListener("submit", async (evento) => {
    evento.preventDefault();
    try {
      const utente = await ArcadeApi.login($("utente").value.trim(), $("password").value);
      $("password").value = "";
      if (utente.ruolo !== "STAFF") {
        ArcadeApi.logout();
        mostraAccesso("Questa pagina è riservata allo staff.");
        return;
      }
      avvia();
    } catch (errore) {
      if (errore.stato === 401) mostraAccesso("Utente o password non corretti.");
      else if (errore.stato) mostraAccesso(`Accesso non riuscito (errore ${errore.stato}): ${errore.message}`);
      else mostraAccesso("Il servizio non risponde: controlla che l'API sia avviata e riprova.");
    }
  });

  $("esci").addEventListener("click", () => {
    ArcadeApi.logout();
    mostraAccesso();
  });

  $("sorgente").addEventListener("change", carica);

  function avvia() {
    $("accesso").hidden = true;
    $("pagina").hidden = false;
    carica();
  }

  function messaggio(testo) {
    $("messaggio").textContent = testo;
    $("messaggio").hidden = !testo;
  }

  async function carica() {
    const sorgente = $("sorgente").value;
    try {
      const { dati } = await ArcadeApi.get("/qualita/anomalie", { sorgente });
      if (sorgente !== $("sorgente").value) return;   // nel frattempo è stata scelta un'altra sorgente
      disegna(dati.anomalie);
      messaggio(dati.anomalie.length ? "" : "Nessuna anomalia registrata per questa sorgente.");
    } catch (errore) {
      if (errore.stato === 401) return mostraAccesso("Sessione scaduta: accedi di nuovo.");
      if (errore.stato === 403) return mostraAccesso("Questa pagina è riservata allo staff.");
      disegna([]);
      messaggio("Non è stato possibile leggere le anomalie. Riprova tra qualche minuto.");
    }
  }

  function disegna(anomalie) {
    const cella = (testo, classe) => {
      const td = document.createElement("td");
      td.textContent = testo;
      if (classe) td.className = classe;
      return td;
    };
    $("righe").replaceChildren(...anomalie.map((a) => {
      const tr = document.createElement("tr");
      const azione = document.createElement("td");
      const etichetta = document.createElement("span");
      etichetta.className = `azione ${a.azione}`;
      etichetta.textContent = a.azione;
      azione.appendChild(etichetta);
      tr.append(cella(a.codice, "codice"), cella(a.descrizione), azione, cella(Formato.numero(a.righe), "n"));
      return tr;
    }));
  }

  if (ArcadeApi.utente && ArcadeApi.utente.ruolo === "STAFF") avvia();
  else mostraAccesso();
})();
