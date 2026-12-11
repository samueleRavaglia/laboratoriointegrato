// Cruscotto staff (STF-03, STF-08). Resta collegato a GET /api/cruscotto/stream e ridisegna a ogni evento:
// riepilogo e stand appena arrivano nuove letture ai varchi, battito ogni 15 secondi. Gli ingressi per ora non sono
// nello stream e si rileggono ogni 30 secondi. I numeri sono quelli delle viste mart (D4): qui si formatta soltanto.
// Se lo stream non e' disponibile il cruscotto torna alla lettura ogni 15 secondi e riprova dopo 30 secondi.
//
// Parametri facoltativi nell'indirizzo, passati all'API cosi' come sono:
//   ?edizione=2025&data=2025-12-20   per rivedere un giorno passato: lettura periodica, lo stream e' solo per oggi

(() => {
  const LETTURA_MS = 15000;       // lettura periodica, se non c'e' lo stream
  const ORARI_MS = 30000;         // ingressi per ora (non sono nello stream)
  const RIPROVA_STREAM_MS = 30000;
  const RITARDO_S = 60;           // oltre: "Ultimo dato X min fa" (docs/ui/cruscotto-staff.md, Stati)
  const PERSO_S = 300;            // oltre: "Collegamento perso"
  const APERTURA = 9;             // core.parametro ora_apertura: prima, il confronto lascia il posto all'orario
  const CHIUSURA = 19;            // core.parametro ora_chiusura: dopo, i numeri sono quelli finali del giorno
  const GIORNI_FIERA = 3;         // ogni edizione dura tre giorni (core.edizione)

  const $ = (id) => document.getElementById(id);
  const parametri = Object.fromEntries(
    ["edizione", "data"].map((k) => [k, new URLSearchParams(location.search).get(k)]));

  let ultimoDato = null;          // Date.now() dell'ultimo evento o dell'ultima lettura riuscita
  let esempio = false;            // true se ha risposto lo scheletro F-09 con gli esempi del contratto
  let simulazione = null;         // durante il simulatore (STF-07): l'ora simulata dei dati, altrimenti null
  let aggiornatoIl = null;        // aggiornato_il dell'ultimo riepilogo
  let timerLettura = null, timerOrari = null, timerRiprova = null;
  let stream = null;              // AbortController dello stream aperto

  // --- accesso -------------------------------------------------------------------------------
  function mostraAccesso(messaggio = "") {
    fermaTutto();
    $("cornice").hidden = true;
    $("accesso").hidden = false;
    $("messaggio-accesso").textContent = messaggio;
    $("utente").focus();
  }

  $("modulo-accesso").addEventListener("submit", async (evento) => {
    evento.preventDefault();
    $("messaggio-accesso").textContent = "";
    try {
      const utente = await ArcadeApi.login($("utente").value.trim(), $("password").value);
      $("password").value = "";
      if (utente.ruolo !== "STAFF") {
        ArcadeApi.logout();
        mostraAccesso("Questo account non è dello staff: il cruscotto è riservato allo staff in fiera.");
        return;
      }
      avvia();
    } catch (errore) {
      if (errore.stato === 401) mostraAccesso("Utente o password non corretti.");
      else if (errore.stato) mostraAccesso(`L'API ha rifiutato l'accesso (errore ${errore.stato}): ${errore.message}`);
      else mostraAccesso("Il servizio non risponde: controlla che l'API sia avviata e riprova.");
    }
  });

  // --- schermo -------------------------------------------------------------------------------
  function adatta() {
    const scala = Math.min(innerWidth / 1920, innerHeight / 1080);
    const schermo = $("schermo");
    schermo.style.transform = `translate(${(innerWidth - 1920 * scala) / 2}px, ${(innerHeight - 1080 * scala) / 2}px) scale(${scala})`;
  }
  addEventListener("resize", adatta);

  function avvia() {
    $("accesso").hidden = true;
    $("cornice").hidden = false;
    adatta();
    fermaTutto();
    aggiornaOrari();
    timerOrari = setInterval(aggiornaOrari, ORARI_MS);
    if (parametri.data) avviaLettura();       // un giorno passato non cambia: basta leggerlo
    else apriStream();
  }

  function fermaTutto() {
    clearInterval(timerLettura);
    clearInterval(timerOrari);
    clearTimeout(timerRiprova);
    if (stream) stream.abort();
    stream = null;
  }

  // Un errore di autorizzazione chiude lo schermo; qualsiasi altro errore si gestisce riprovando.
  function errorePermessi(errore) {
    if (errore && errore.stato === 401) { mostraAccesso("Sessione scaduta: accedi di nuovo."); return true; }
    if (errore && errore.stato === 403) { mostraAccesso("Questo account non è dello staff."); return true; }
    return false;
  }

  // --- stream (STF-08) -----------------------------------------------------------------------
  function apriStream() {
    const controllo = new AbortController();
    stream = controllo;
    ArcadeApi.ascolta("/cruscotto/stream", { edizione: parametri.edizione }, suEvento, controllo.signal)
      .then(() => { if (stream === controllo) apriStream(); })      // chiuso dal server dopo 30 minuti: ci si ricollega
      .catch((errore) => {
        if (controllo.signal.aborted || errorePermessi(errore)) return;
        // Stream non disponibile (rete, API senza STF-08): lettura periodica e nuovo tentativo tra poco
        stream = null;
        avviaLettura();
        timerRiprova = setTimeout(() => { clearInterval(timerLettura); apriStream(); }, RIPROVA_STREAM_MS);
      });
  }

  function suEvento(nome, dati) {
    if (nome === "riepilogo") {
      disegnaRiepilogo(dati);
      aggiornatoIl = dati.aggiornato_il;
      if (simulazione) simulazione = aggiornatoIl;
    } else if (nome === "stand") {
      disegnaStand(dati);
    } else if (nome === "battito") {
      simulazione = dati.simulazione ? dati.ora : null;
    }
    ultimoDato = Date.now();
    disegnaStato();
  }

  // --- lettura periodica ---------------------------------------------------------------------
  function avviaLettura() {
    clearInterval(timerLettura);
    leggiRiepilogoEStand();
    timerLettura = setInterval(leggiRiepilogoEStand, LETTURA_MS);
  }

  async function leggiRiepilogoEStand() {
    const letture = await Promise.allSettled([
      ArcadeApi.get("/cruscotto/riepilogo", parametri),
      ArcadeApi.get("/cruscotto/stand", { edizione: parametri.edizione, limite: 3 }),
    ]);
    const rifiuto = letture.find((l) => l.status === "rejected");
    if (rifiuto && errorePermessi(rifiuto.reason)) return;
    const [riepilogo, stand] = letture.map((l) => (l.status === "fulfilled" ? l.value : null));
    if (riepilogo) {
      disegnaRiepilogo(riepilogo.dati);
      aggiornatoIl = riepilogo.dati.aggiornato_il;
      esempio = riepilogo.esempio;
      simulazione = riepilogo.simulazione ? aggiornatoIl : null;
    }
    if (stand) disegnaStand(stand.dati);
    if (riepilogo && stand) ultimoDato = Date.now();
    disegnaStato();
  }

  async function aggiornaOrari() {
    try {
      const orari = await ArcadeApi.get("/cruscotto/ingressi-orari", parametri);
      disegnaOrari(orari.dati);
      esempio = orari.esempio;
      // la fascia SIMULAZIONE compare subito, senza aspettare il primo battito dello stream
      if (orari.simulazione && !simulazione) simulazione = aggiornatoIl;
      if (!orari.simulazione) simulazione = null;
      disegnaStato();
    } catch (errore) {
      errorePermessi(errore);
    }
  }

  // --- intestazione e stato del collegamento -------------------------------------------------
  function disegnaStato() {
    // In simulazione l'orologio mostra l'ora della giornata riprodotta, non quella vera
    $("orologio").textContent = Formato.ora(simulazione || new Date().toISOString());
    const pillola = $("stato-collegamento");
    const testo = pillola.querySelector("span");
    const avviso = $("avviso");
    const secondi = ultimoDato ? (Date.now() - ultimoDato) / 1000 : Infinity;

    if (secondi < RITARDO_S) {
      pillola.className = "pillola ok";
      testo.textContent = "In diretta";
    } else if (secondi < PERSO_S) {
      pillola.className = "pillola ritardo";
      testo.textContent = `Ultimo dato ${Math.max(1, Math.round(secondi / 60))} min fa`;
    } else {
      pillola.className = "pillola perso";
      testo.textContent = ultimoDato ? "Collegamento perso" : "Nessun collegamento";
    }

    if (secondi >= PERSO_S) {
      avviso.className = "avviso perso";
      avviso.textContent = ultimoDato
        ? `Collegamento perso alle ${Formato.ora(new Date(ultimoDato).toISOString())}: i numeri sono fermi a quell'ora`
        : "L'API non risponde: nessun dato da mostrare";
      avviso.hidden = false;
    } else if (simulazione) {
      avviso.className = "avviso esempio";
      avviso.textContent = "SIMULAZIONE";
      avviso.title = "Giornata 2025 riprodotta in modo accelerato dal simulatore (STF-07): non è la fiera vera";
      avviso.hidden = false;
    } else if (esempio) {
      avviso.className = "avviso esempio";
      avviso.textContent = "DATI DI ESEMPIO";
      avviso.title = "L'API risponde con gli esempi del contratto: nessun numero viene dal database";
      avviso.hidden = false;
    } else {
      avviso.hidden = true;
    }
  }
  setInterval(() => { if (!$("cornice").hidden) disegnaStato(); }, 1000);

  // --- scelta del giorno (demo) ----------------------------------------------------------------
  // I giorni sono link all'indirizzo con ?edizione=&data=: la pagina si ricarica e mostra quel giorno.
  // Il bottoncino apre e chiude il pannello; da chiuso compare solo muovendo il mouse e sparisce dopo 3 secondi.
  document.querySelectorAll("#giorni a").forEach((a) => {
    if (a.dataset.data !== (parametri.data || "")) return;
    a.setAttribute("aria-current", "page");
    $("giorni-scelto").textContent = parametri.data ? `${a.textContent} ${parametri.data.slice(0, 4)}` : "Oggi";
  });
  // Link al gestionale Power Apps: l'indirizzo sta in .env (POWERAPPS_GESTIONALE_URL) e arriva da /config.json.
  fetch("/config.json", { cache: "no-store" })
    .then((r) => (r.ok ? r.json() : {}))
    .then((config) => {
      if (!/^https:\/\//.test(config.gestionale || "")) return;
      $("link-gestionale").href = config.gestionale;
      $("link-gestionale").hidden = false;
    })
    .catch(() => { /* senza configurazione il link resta nascosto */ });
  const apriGiorni = (aperto) => {
    $("giorni").classList.toggle("aperto", aperto);
    $("giorni-bolla").setAttribute("aria-expanded", String(aperto));
  };
  $("giorni-bolla").addEventListener("click", () => apriGiorni(!$("giorni").classList.contains("aperto")));
  $("giorni-chiudi").addEventListener("click", () => { apriGiorni(false); $("giorni-bolla").focus(); });
  addEventListener("keydown", (e) => { if (e.key === "Escape") apriGiorni(false); });
  let nascondi = 0;
  addEventListener("pointermove", () => {
    $("cornice").classList.add("mouse");
    clearTimeout(nascondi);
    nascondi = setTimeout(() => $("cornice").classList.remove("mouse"), 3000);
  });

  // --- numeri principali e padiglioni --------------------------------------------------------
  function confronto(elemento, pct, edizione, oraDati) {
    elemento.replaceChildren();
    if (oraDati < APERTURA) {
      elemento.textContent = `Apertura alle ${APERTURA}:00`;
      return;
    }
    const testo = Formato.variazione(pct);
    if (!testo) {
      elemento.textContent = "nessun confronto con l'anno prima";
      return;
    }
    const b = document.createElement("b");
    b.textContent = testo;
    b.className = pct > 0 ? "su" : pct < 0 ? "giu" : "";
    const quando = oraDati >= CHIUSURA ? "sul giorno intero del" : "sulla stessa ora del";
    elemento.append(b, ` ${quando} ${edizione - 1}`);
  }

  // Fuori dai giorni di fiera, senza ingressi, non c'e' niente da misurare: trattini e un messaggio al posto
  // degli zeri, che sullo schermo sembrerebbero un guasto.
  function disegnaFuoriFiera() {
    $("presenza-circa").hidden = true;
    for (const id of ["presenza-valore", "ingressi-valore", "antipassback", "codici-sconosciuti"]) $(id).textContent = "—";
    $("presenza-confronto").textContent = "non è un giorno di fiera";
    $("ingressi-confronto").textContent = "non è un giorno di fiera";
    $("sicurezza-ora").textContent = "";

    const scheda = document.createElement("div");
    scheda.className = "pannello fuori";
    const titolo = document.createElement("strong");
    titolo.textContent = "I numeri compaiono nei giorni di fiera";
    const testo = document.createElement("span");
    testo.textContent = "Il cruscotto è collegato e si aggiorna da solo con il primo ingresso ai varchi.";
    scheda.append(titolo, testo);
    $("padiglioni").replaceChildren(scheda);
  }

  function disegnaRiepilogo(r) {
    const oraDati = r.aggiornato_il ? Formato.oraNumero(r.aggiornato_il) : CHIUSURA;
    $("titolo-edizione").textContent = `ARCADE Milano ${r.edizione}`;
    $("titolo-giorno").textContent = r.giorno_fiera
      ? `· ${Formato.maiuscola(Formato.giorno(r.data))} · giorno ${r.giorno_fiera} di ${GIORNI_FIERA}`
      : `· ${Formato.maiuscola(Formato.giorno(r.data))} · fuori dai giorni di fiera`;

    if (!r.giorno_fiera && !(r.ingressi_oggi && r.ingressi_oggi.valore)) {
      disegnaFuoriFiera();
      return;
    }
    $("presenza-circa").hidden = false;

    const p = r.presenza_stimata || {};
    const ore = p.permanenza_minuti ? p.permanenza_minuti / 60 : null;
    $("presenza-spiega").textContent = ore
      ? `chi è entrato nelle ultime ${Number.isInteger(ore) ? ore : Formato.numero(p.permanenza_minuti)} ${Number.isInteger(ore) ? "ore" : "minuti"}`
      : "stima: i tornelli non contano le uscite";
    $("presenza-valore").textContent = Formato.centinaia(p.valore);
    confronto($("presenza-confronto"), p.confronto_anno_prima_pct, r.edizione, oraDati);

    const i = r.ingressi_oggi || {};
    $("ingressi-valore").textContent = Formato.numero(i.valore);
    confronto($("ingressi-confronto"), i.confronto_anno_prima_pct, r.edizione, oraDati);

    disegnaPadiglioni(r.padiglioni || []);

    const s = r.sicurezza || {};
    $("sicurezza-ora").textContent = s.ora !== undefined && s.ora !== null ? `ore ${s.ora}:00–${s.ora + 1}:00` : "";
    $("antipassback").textContent = Formato.numero(s.antipassback);
    $("codici-sconosciuti").textContent = Formato.numero(s.codice_sconosciuto);
  }

  function disegnaPadiglioni(padiglioni) {
    const modello = $("modello-padiglione");
    const schede = padiglioni.map((pad) => {
      const scheda = modello.content.firstElementChild.cloneNode(true);
      scheda.dataset.pad = pad.codice;
      scheda.querySelector(".nome").textContent = `${pad.codice} · ${pad.nome}`;
      scheda.querySelector(".presenza").textContent = `~${Formato.centinaia(pad.presenza_stimata)}`;
      scheda.querySelector(".ingressi-etichetta").textContent = `ingressi da ${pad.codice} oggi`;
      scheda.querySelector(".ingressi").textContent = Formato.numero(pad.ingressi_oggi);

      const varchi = pad.varchi || [];
      const fermi = varchi.filter((v) => v.fermo);
      const stato = scheda.querySelector(".varchi-stato");
      stato.textContent = fermi.length ? `● ${fermi.map((v) => v.codice).join(", ")} ferm${fermi.length > 1 ? "i" : "o"}` : "● varchi ok";
      stato.classList.toggle("fermo", fermi.length > 0);
      scheda.classList.toggle("con-fermo", fermi.length > 0);

      // "ultima ora · Nord 3.070 · Sud 2.450": il nome del varco senza il padiglione, che e' gia' nel titolo
      const riga = scheda.querySelector(".varchi-pad");
      riga.append("ultima ora");
      for (const v of varchi) {
        const b = document.createElement("b");
        b.textContent = Formato.numero(v.ingressi_ultima_ora);
        if (v.fermo) b.className = "fermo";
        riga.append(` · ${v.codice.replace(`${pad.codice}-`, "")} `, b);
      }
      return scheda;
    });
    $("padiglioni").replaceChildren(...schede);
  }

  // --- ingressi per ora ----------------------------------------------------------------------
  function disegnaOrari(o) {
    const annoPrima = o.data_confronto ? o.data_confronto.slice(0, 4) : null;
    $("legenda-prima").textContent = annoPrima ? `stesso giorno ${annoPrima}` : "anno prima";
    $("orari-spiega").textContent = annoPrima
      ? `oggi e ${Formato.giorno(o.data_confronto)} ${annoPrima}`
      : "oggi";

    const svg = $("barre");
    const ns = "http://www.w3.org/2000/svg";
    const ore = (o.ore || []).filter((h) => h.oggi !== null || h.anno_prima !== null);
    svg.replaceChildren();

    // il disegno usa le misure vere del riquadro, cosi' testi e angoli non si deformano
    const W = svg.clientWidth || 1200, H = svg.clientHeight || 220;
    svg.setAttribute("viewBox", `0 0 ${W} ${H}`);
    const el = (nome, attr, testo) => {
      const e = document.createElementNS(ns, nome);
      for (const k in attr) e.setAttribute(k, attr[k]);
      if (testo !== undefined) e.textContent = testo;
      svg.appendChild(e);
      return e;
    };
    const massimo = Math.max(0, ...ore.flatMap((h) => [h.oggi || 0, h.anno_prima || 0]));
    if (!massimo) {
      el("text", { x: W / 2, y: H / 2, fill: "#b6bccb", "font-size": 30, "text-anchor": "middle" }, "Nessun ingresso da mostrare");
      return;
    }

    const basso = H - 38, alto = 34;
    const y = (v) => basso - (v / massimo) * (basso - alto);
    const passo = W / ore.length, larga = Math.min(52, passo * 0.34);
    // barra con la cima arrotondata e la base piatta sull'asse
    const barra = (x, v, attr) => {
      const cima = y(v), r = Math.min(6, basso - cima);
      el("path", { d: `M${x},${basso} V${cima + r} Q${x},${cima} ${x + r},${cima} H${x + larga - r} ` +
                      `Q${x + larga},${cima} ${x + larga},${cima + r} V${basso} Z`, ...attr });
    };

    for (let i = 1; i <= 3; i += 1) el("line", { x1: 0, x2: W, y1: y((massimo * i) / 3), y2: y((massimo * i) / 3), stroke: "#2c3444", "stroke-width": 2 });
    el("line", { x1: 0, x2: W, y1: basso, y2: basso, stroke: "#6b758c", "stroke-width": 2 });
    const piuAlta = Math.max(0, ...ore.map((h) => h.oggi || 0));
    ore.forEach((h, i) => {
      const centro = i * passo + passo / 2;
      if (h.anno_prima !== null) barra(centro - larga - 1, h.anno_prima, { fill: "#6b758c" });
      if (h.oggi !== null) {
        const incompleta = h.completa === false;
        barra(centro + 1, h.oggi, incompleta
          ? { fill: "rgba(79,208,230,.14)", stroke: "#4fd0e6", "stroke-width": 3, "stroke-dasharray": "10 6" }
          : { fill: "#4fd0e6" });
        // un solo numero scritto: l'ora di oggi con piu' ingressi
        if (piuAlta && h.oggi === piuAlta) {
          // sopra la piu' alta delle due barre, per non finire sopra quella dell'anno prima
          el("text", { x: centro, y: y(Math.max(h.oggi, h.anno_prima || 0)) - 10, fill: "#f2f0ea", "font-size": 28,
                       "font-weight": 700, "text-anchor": "middle" }, Formato.numero(h.oggi));
        }
      }
      el("text", { x: centro, y: H - 6, fill: "#b6bccb", "font-size": 26, "text-anchor": "middle" }, h.ora);
    });
  }

  // --- stand più visitati --------------------------------------------------------------------
  function disegnaStand(s) {
    const righe = (s.stand || []).slice(0, 3).map((st) => {
      const voce = document.createElement("div");
      voce.className = "voce";
      const b = document.createElement("b");
      b.textContent = Formato.numero(st.visite);
      voce.append(st.codice, b);
      return voce;
    });
    if (!righe.length) {
      const vuoto = document.createElement("div");
      vuoto.className = "vuoto";
      vuoto.textContent = "Nessuna visita registrata nell'ultima ora";
      righe.push(vuoto);
    }
    $("stand").replaceChildren(...righe);
  }

  // --- avvio ---------------------------------------------------------------------------------
  if (ArcadeApi.utente && ArcadeApi.utente.ruolo === "STAFF") avvia();
  else mostraAccesso();
})();
