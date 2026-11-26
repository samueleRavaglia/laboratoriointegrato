// Cruscotto staff (STF-03). Legge GET /api/cruscotto/riepilogo, /ingressi-orari e /stand ogni 15 secondi
// e li mostra senza ricalcolare nulla: i numeri sono quelli delle viste mart (D4), qui si formatta soltanto.
// STF-08 sostituira' la lettura periodica con /cruscotto/stream; la resa a schermo resta questa.
//
// Parametri facoltativi nell'indirizzo, passati all'API cosi' come sono:
//   ?edizione=2025&data=2025-12-20   per rivedere un giorno passato (confronto, prove, simulatore STF-07)

(() => {
  const OGNI_MS = 15000;          // frequenza delle letture
  const RITARDO_S = 60;           // oltre: "Ultimo dato X min fa" (docs/ui/cruscotto-staff.md, Stati)
  const PERSO_S = 300;            // oltre: "Collegamento perso"
  const APERTURA = 9;             // core.parametro ora_apertura: prima, il confronto lascia il posto all'orario
  const CHIUSURA = 19;            // core.parametro ora_chiusura: dopo, i numeri sono quelli finali del giorno
  const GIORNI_FIERA = 3;         // ogni edizione dura tre giorni (core.edizione)

  const $ = (id) => document.getElementById(id);
  const parametri = Object.fromEntries(
    ["edizione", "data"].map((k) => [k, new URLSearchParams(location.search).get(k)]));

  let ultimoDato = null;          // Date.now() dell'ultima lettura riuscita
  let esempio = false;            // true se ha risposto lo scheletro F-09 con gli esempi del contratto
  let simulazione = null;         // durante il simulatore (STF-07): l'ora simulata dei dati, altrimenti null
  let timer = null;

  // --- accesso -------------------------------------------------------------------------------
  function mostraAccesso(messaggio = "") {
    clearInterval(timer);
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
    aggiorna();
    clearInterval(timer);
    timer = setInterval(aggiorna, OGNI_MS);
  }

  async function aggiorna() {
    const letture = await Promise.allSettled([
      ArcadeApi.get("/cruscotto/riepilogo", parametri),
      ArcadeApi.get("/cruscotto/ingressi-orari", parametri),
      ArcadeApi.get("/cruscotto/stand", { edizione: parametri.edizione, limite: 3 }),
    ]);
    const rifiuto = letture.find((l) => l.status === "rejected");
    if (rifiuto && rifiuto.reason.stato === 401) return mostraAccesso("Sessione scaduta: accedi di nuovo.");
    if (rifiuto && rifiuto.reason.stato === 403) return mostraAccesso("Questo account non è dello staff.");

    const [riepilogo, orari, stand] = letture.map((l) => (l.status === "fulfilled" ? l.value : null));
    if (riepilogo) disegnaRiepilogo(riepilogo.dati);
    if (orari) disegnaOrari(orari.dati);
    if (stand) disegnaStand(stand.dati);
    if (riepilogo && orari && stand) {
      ultimoDato = Date.now();
      esempio = riepilogo.esempio || orari.esempio || stand.esempio;
      simulazione = riepilogo.simulazione ? riepilogo.dati.aggiornato_il : null;
    }
    disegnaStato();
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

  function disegnaRiepilogo(r) {
    const oraDati = r.aggiornato_il ? Formato.oraNumero(r.aggiornato_il) : CHIUSURA;
    $("titolo-edizione").textContent = `ARCADE Milano ${r.edizione}`;
    $("titolo-giorno").textContent = r.giorno_fiera
      ? `· ${Formato.maiuscola(Formato.giorno(r.data))} · giorno ${r.giorno_fiera} di ${GIORNI_FIERA}`
      : `· ${Formato.maiuscola(Formato.giorno(r.data))} · fuori dai giorni di fiera`;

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
      scheda.querySelector(".nome").textContent = `${pad.codice} · ${pad.nome}`;
      scheda.querySelector(".presenza").textContent = `~${Formato.centinaia(pad.presenza_stimata)}`;
      scheda.querySelector(".ingressi-etichetta").textContent = `ingressi da ${pad.codice} oggi`;
      scheda.querySelector(".ingressi").textContent = Formato.numero(pad.ingressi_oggi);

      const varchi = pad.varchi || [];
      const fermi = varchi.filter((v) => v.fermo);
      const stato = scheda.querySelector(".varchi-stato");
      stato.textContent = fermi.length ? `● ${fermi.map((v) => v.codice).join(", ")} ferm${fermi.length > 1 ? "i" : "o"}` : "● varchi ok";
      stato.classList.toggle("fermo", fermi.length > 0);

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
    if (!ore.length) return;

    const W = 1300, H = 220, basso = 180, alto = 8;
    const massimo = Math.max(1, ...ore.flatMap((h) => [h.oggi || 0, h.anno_prima || 0]));
    const y = (v) => basso - (v / massimo) * (basso - alto);
    const passo = W / ore.length, larga = Math.min(60, passo * 0.34);
    const el = (nome, attr) => {
      const e = document.createElementNS(ns, nome);
      for (const k in attr) e.setAttribute(k, attr[k]);
      svg.appendChild(e);
      return e;
    };

    for (let i = 1; i <= 3; i += 1) el("line", { x1: 0, x2: W, y1: y((massimo * i) / 3), y2: y((massimo * i) / 3), stroke: "#3a3d45", "stroke-width": 2 });
    ore.forEach((h, i) => {
      const centro = i * passo + passo / 2;
      if (h.anno_prima !== null) {
        el("rect", { x: centro - larga - 3, y: y(h.anno_prima), width: larga, height: basso - y(h.anno_prima), rx: 4, fill: "#6b6f7a" });
      }
      if (h.oggi !== null) {
        const incompleta = h.completa === false;
        el("rect", { x: centro + 3, y: y(h.oggi), width: larga, height: Math.max(0, basso - y(h.oggi)), rx: 4,
                     fill: incompleta ? "transparent" : "#f2f2f0", stroke: incompleta ? "#f2f2f0" : "none",
                     "stroke-width": incompleta ? 4 : 0, "stroke-dasharray": incompleta ? "12 8" : "" });
      }
      const t = el("text", { x: centro, y: 212, fill: "#a9acb5", "font-size": 28, "text-anchor": "middle" });
      t.textContent = h.ora;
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
