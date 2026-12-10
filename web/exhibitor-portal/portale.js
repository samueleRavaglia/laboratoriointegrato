// Area espositori (POR-07, POR-10). Legge GET /api/portale/stand, /visite, /confronto-padiglione, /contatti
// e /riepilogo: l'API restituisce solo i dati dell'espositore del token (POR-08), qui si formatta e basta (D4).
// L'esportazione dei contatti (POR-09) ha l'API ma non ancora un pulsante in questa pagina. Lo scanner allo stand è in scanner.html.

(() => {
  const $ = (id) => document.getElementById(id);
  const ns = "http://www.w3.org/2000/svg";
  const NOMI_FASCIA = { ND: "non dichiarata", altre: "altre fasce" };
  const NOMI_PROVINCIA = { ND: "non dichiarata", altre: "altre province" };

  let visite = null;          // ultima risposta di /portale/visite
  let confronto = null;       // ultima risposta di /portale/confronto-padiglione
  let giornoScelto = null;

  // --- accesso -------------------------------------------------------------------------------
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
      if (utente.ruolo !== "ESPOSITORE") {
        ArcadeApi.logout();
        mostraAccesso("Questo account non è di un espositore. Lo staff usa il cruscotto.");
        return;
      }
      avvia();
    } catch (errore) {
      if (errore.stato === 401) mostraAccesso("Codice espositore o password non corretti.");
      else if (errore.stato) mostraAccesso(`Accesso non riuscito (errore ${errore.stato}): ${errore.message}`);
      else mostraAccesso("Il servizio non risponde. Riprova tra qualche minuto.");
    }
  });

  $("esci").addEventListener("click", () => {
    ArcadeApi.logout();
    mostraAccesso();
  });

  $("edizione").addEventListener("change", () => carica($("edizione").value || null));

  function avvia() {
    $("accesso").hidden = true;
    $("pagina").hidden = false;
    carica(null);
  }

  // --- letture -------------------------------------------------------------------------------
  async function carica(edizione) {
    const parametri = { edizione };
    const [stand, vis, conf, cont, riep] = await Promise.allSettled([
      ArcadeApi.get("/portale/stand", parametri),
      ArcadeApi.get("/portale/visite", parametri),
      ArcadeApi.get("/portale/confronto-padiglione", parametri),
      ArcadeApi.get("/portale/contatti", parametri),
      ArcadeApi.get("/portale/riepilogo", parametri),
    ]);
    const errore = [stand, vis, conf, cont].find((l) => l.status === "rejected");
    if (errore && errore.reason.stato === 401) return mostraAccesso("Sessione scaduta: accedi di nuovo.");
    if (errore && errore.reason.stato === 403) return mostraAccesso("Questo account non è di un espositore.");

    if (stand.status === "rejected") {
      $("contenuto").hidden = true;
      $("scheda-stand").hidden = true;
      $("descrizione-stand").textContent = edizione ? `Edizione ${edizione}` : "—";
      avviso(stand.reason.stato === 404
        ? `Nessuno stand a tuo nome ${edizione ? `nel ${edizione}` : ""}. Scegli un'altra edizione.`
        : "Non è stato possibile leggere i dati del tuo stand. Riprova tra qualche minuto.");
      return;
    }
    disegnaStand(stand.value.dati);
    if (errore) {
      avviso("Alcuni dati non sono disponibili in questo momento. Riprova tra qualche minuto.");
      return;
    }
    $("contenuto").hidden = false;
    visite = vis.value.dati;
    confronto = conf.value.dati;
    disegnaNumeri(visite, cont.value.dati);
    // se manca solo il riepilogo, il resto della pagina resta leggibile
    disegnaRiepilogo(riep.status === "fulfilled" ? riep.value.dati : null, stand.value.dati);
    disegnaGiorni();
    disegnaProfilo(cont.value.dati.profilo || []);
  }

  function avviso(testo) {
    $("avviso").textContent = testo;
    $("avviso").hidden = !testo;
  }

  // --- intestazione e numeri -----------------------------------------------------------------
  function disegnaStand(s) {
    $("ragione-sociale").textContent = s.espositore.ragione_sociale || s.espositore.codice;
    $("descrizione-stand").textContent = `Stand ${s.stand.codice} · edizione ${s.edizione}`;
    disegnaSchedaStand(s);
    $("padiglione-nome").textContent = s.stand.padiglione;
    if ($("edizione").value === "") {
      // la prima volta si mostra l'ultima edizione: il menu la indica senza cambiare la scelta "la più recente"
      $("edizione").options[0].textContent = `la più recente (${s.edizione})`;
    }
    const senzaScanner = !s.con_scanner;
    let testo = "";
    if (senzaScanner) {
      testo = daVenire(s.edizione)
        ? `Per il ${s.edizione} non ci sono ancora dati: visite e contatti compaiono durante la fiera.`
        : `Nel ${s.edizione} il tuo stand non aveva lo scanner: non ci sono visite né contatti da mostrare.`;
    }
    avviso(testo);
    $("riquadro-visite").hidden = senzaScanner;
    $("riquadro-contatti").hidden = senzaScanner;
  }

  // --- scheda dello stand -----------------------------------------------------------------------
  // Pianta vista dall'alto, non in scala: abbiamo i m² ma non la forma. Le pareti dipendono dalla posizione
  // (dato del database): linea 1 lato aperto, angolo 2, penisola 3, isola 4 (come nel sito, pagina Espositori).
  const NOMI_PADIGLIONE = { P1: "Console & PC", P2: "Esports & Community", P3: "Indie, Retro & Cosplay" };
  const CHIUSI = { linea: ["sopra", "destra", "sinistra"], angolo: ["sopra", "sinistra"], penisola: ["sopra"], isola: [] };
  const LATI = { sopra: "M40 40H190", destra: "M190 40V190", sotto: "M40 190H190", sinistra: "M40 40V190" };
  const CORRIDOIO = { sopra: [40, 4, 150, 32], destra: [194, 40, 36, 150], sotto: [40, 194, 150, 36], sinistra: [4, 40, 32, 150] };

  function disegnaSchedaStand(s) {
    const posizione = String(s.stand.posizione || "").toLowerCase();
    const chiusi = CHIUSI[posizione] || [];
    const aperti = 4 - chiusi.length;
    $("scheda-stand").hidden = false;
    $("stand-edizione").textContent = `Edizione ${s.edizione}`;
    $("stand-codice").textContent = s.stand.codice;
    $("stand-padiglione").textContent = `${s.stand.padiglione} · ${NOMI_PADIGLIONE[s.stand.padiglione] || ""}`.replace(/ · $/, "");
    $("stand-mq").textContent = `${Formato.numero(s.stand.mq)} m²`;
    $("stand-posizione").textContent = CHIUSI[posizione]
      ? `${Formato.maiuscola(posizione)} · ${aperti === 1 ? "1 lato aperto" : aperti + " lati aperti"}`
      : Formato.maiuscola(posizione || "—");

    const svg = $("pianta-stand");
    const el = (nome, attr, testo) => {
      const e = document.createElementNS(ns, nome);
      for (const k in attr) e.setAttribute(k, attr[k]);
      if (testo !== undefined) e.textContent = testo;
      svg.appendChild(e);
      return e;
    };
    svg.replaceChildren();
    svg.setAttribute("aria-label", `Pianta dello stand ${s.stand.codice}: ${aperti} lati aperti sul corridoio`);
    el("rect", { width: 240, height: 240, class: "griglia" });
    for (const lato of Object.keys(LATI)) {
      if (chiusi.includes(lato)) continue;
      const [x, y, w, h] = CORRIDOIO[lato];
      el("rect", { x, y, width: w, height: h, class: "corridoio" });
      const verticale = lato === "destra" || lato === "sinistra";
      el("text", { x: x + w / 2, y: y + h / 2 + 4, class: "scritta-corridoio", "text-anchor": "middle",
        transform: verticale ? `rotate(90 ${x + w / 2} ${y + h / 2})` : "" }, "CORRIDOIO");
    }
    el("rect", { x: 40, y: 40, width: 150, height: 150, class: "area" });
    for (const [lato, d] of Object.entries(LATI)) el("path", { d, class: chiusi.includes(lato) ? "parete" : "aperto" });
    el("text", { x: 115, y: 113, class: "codice-pianta", "text-anchor": "middle" }, s.stand.codice);
    el("text", { x: 115, y: 133, class: "mq-pianta", "text-anchor": "middle" }, `${Formato.numero(s.stand.mq)} m²`);
    el("text", { x: 236, y: 236, class: "nota-pianta", "text-anchor": "end" }, "non in scala");
  }

  // La fiera e' a dicembre: l'edizione dell'anno in corso non e' ancora finita.
  function daVenire(edizione) {
    return edizione >= new Date().getFullYear();
  }

  function disegnaNumeri(v, c) {
    $("visite-totale").textContent = Formato.numero(v.totale);
    $("contatti-raccolti").textContent = Formato.numero(c.raccolti);
    $("contatti-esportabili").textContent = Formato.numero(c.esportabili);
    $("contatti-esclusi").textContent = c.raccolti === null
      ? "nessun contatto raccolto"
      : `esclusi ${Formato.numero(c.minori)} ${c.minori === 1 ? "minorenne" : "minorenni"} e ${Formato.numero(c.senza_consenso)} senza consenso`;
  }

  // --- riepilogo e rinnovo (POR-10) ----------------------------------------------------------
  function disegnaRiepilogo(r, s) {
    const momento = r && r.momento_migliore;
    $("momento-ora").textContent = momento ? `${momento.ora}:00` : "—";
    $("momento-giorno").textContent = momento
      ? `${Formato.giorno(momento.data)}, dalle ${momento.ora} alle ${momento.ora + 1}: ${Formato.numero(momento.visite)} visite`
      : "l'ora con più visite";

    // la differenza la calcola il database (mart.riepilogo_espositore): qui si scrive soltanto
    const variazione = r ? Formato.variazione(r.differenza_pct) : null;
    $("visite-variazione").hidden = !variazione;
    if (variazione) {
      $("visite-variazione").textContent = `${variazione} sull'anno prima (${Formato.numero(r.visite_anno_prima)})`;
      $("visite-variazione").classList.toggle("giu", r.differenza_pct < 0);
    }

    let nota = "";
    if (!r) nota = "Il riepilogo non è disponibile in questo momento.";
    else if (r.visite === null && s.con_scanner) nota = "Non ci sono ancora visite per questa edizione: il riepilogo si riempie con la fiera.";
    else if (r.visite !== null && !variazione) nota = "Non ci sono visite dell'anno prima con cui fare il confronto.";
    $("nota-riepilogo").textContent = nota;
    $("nota-riepilogo").hidden = !nota;

    // l'invito al rinnovo ha senso dopo aver esposto: con dei dati, o in un'edizione passata senza scanner
    const mostra = Boolean(r) && (r.visite !== null || (!s.con_scanner && !daVenire(r.edizione)));
    $("rinnovo").hidden = !mostra;
    if (!mostra) return;
    const prelazione = r.rinnovo.prelazione;
    const scadenza = r.rinnovo.scadenza_prelazione;
    $("titolo-rinnovo").textContent = prelazione ? "Il tuo stand ti aspetta" : "Ci rivediamo in fiera";
    $("testo-rinnovo").textContent = prelazione
      ? `Hai esposto nel ${r.edizione}: hai la prelazione sullo stand ${s.stand.codice}. ` +
        (scadenza ? `Scade ${Formato.giorno(scadenza)}.` : "La scadenza te la comunica il tuo referente commerciale.")
      : `Hai già un contratto per un'edizione successiva al ${r.edizione}.`;
    $("azione-rinnovo").hidden = !prelazione;
  }

  // --- visite per ora ------------------------------------------------------------------------
  function disegnaGiorni() {
    const giorni = [...new Set((visite.per_ora || []).map((h) => h.data))];
    if (!giorni.includes(giornoScelto)) giornoScelto = giorni[0] || null;
    const bottoni = giorni.map((g) => {
      const b = document.createElement("button");
      b.type = "button";
      b.textContent = Formato.maiuscola(Formato.giorno(g));
      b.setAttribute("aria-pressed", String(g === giornoScelto));
      b.addEventListener("click", () => { giornoScelto = g; disegnaGiorni(); });
      return b;
    });
    $("giorni").replaceChildren(...bottoni);
    disegnaGrafico();
  }

  function disegnaGrafico() {
    const ore = (visite.per_ora || []).filter((h) => h.data === giornoScelto);
    const medie = new Map((confronto.per_ora || []).filter((h) => h.data === giornoScelto).map((h) => [h.ora, h.media_padiglione]));
    $("nota-media").hidden = ![...medie.values()].some((m) => m === null);

    const svg = document.createElementNS(ns, "svg");
    const W = 900, H = 300, basso = 250, alto = 24, sinistra = 8;
    svg.setAttribute("viewBox", `0 0 ${W} ${H}`);
    svg.setAttribute("role", "img");
    svg.setAttribute("aria-label", `Visite per ora del ${Formato.giorno(giornoScelto)}`);
    if (!ore.length) {
      $("grafico-visite").replaceChildren(svg);
      return;
    }
    const massimo = Math.max(1, ...ore.map((h) => h.visite || 0), ...[...medie.values()].map((m) => m || 0));
    const y = (v) => basso - (v / massimo) * (basso - alto);
    const passo = (W - sinistra) / ore.length, larga = Math.min(48, passo * 0.55);
    const el = (nome, attr, testo) => {
      const e = document.createElementNS(ns, nome);
      for (const k in attr) e.setAttribute(k, attr[k]);
      if (testo !== undefined) e.textContent = testo;
      svg.appendChild(e);
      return e;
    };
    const colore = (nome) => getComputedStyle(document.documentElement).getPropertyValue(nome).trim();

    el("line", { x1: 0, x2: W, y1: basso, y2: basso, stroke: colore("--linea"), "stroke-width": 2 });
    ore.forEach((h, i) => {
      const centro = sinistra + i * passo + passo / 2;
      if (h.visite === null) {
        // dato mancante (A15): un trattino sulla base, mai una barra a zero
        el("line", { x1: centro - larga / 2, x2: centro + larga / 2, y1: basso - 6, y2: basso - 6,
                     stroke: colore("--mancante"), "stroke-width": 4, "stroke-linecap": "round" });
        el("text", { x: centro, y: basso - 16, "text-anchor": "middle", "font-size": 15, fill: colore("--tenue") }, "—");
      } else {
        el("rect", { x: centro - larga / 2, y: y(h.visite), width: larga, height: basso - y(h.visite), rx: 4, fill: colore("--accento") });
        el("text", { x: centro, y: y(h.visite) - 6, "text-anchor": "middle", "font-size": 15, fill: colore("--testo") },
           Formato.numero(h.visite));
      }
      const media = medie.get(h.ora);
      if (media !== null && media !== undefined) {
        const segno = el("line", { x1: centro - larga / 2 - 8, x2: centro + larga / 2 + 8, y1: y(media), y2: y(media),
                                   stroke: colore("--media"), "stroke-width": 3 });
        el("title", {}, `Media del padiglione: ${Formato.numero(Math.round(media))} visite`);
        segno.appendChild(svg.lastChild);
      }
      el("text", { x: centro, y: basso + 24, "text-anchor": "middle", "font-size": 15, fill: colore("--tenue") }, `${h.ora}:00`);
    });
    $("grafico-visite").replaceChildren(svg);
  }

  // --- profilo dei contatti ------------------------------------------------------------------
  function disegnaProfilo(profilo) {
    for (const dimensione of ["fascia_eta", "provincia"]) {
      const nomi = dimensione === "fascia_eta" ? NOMI_FASCIA : NOMI_PROVINCIA;
      const righe = profilo.filter((p) => p.dimensione === dimensione).map((p) => {
        const tr = document.createElement("tr");
        const nome = document.createElement("td");
        nome.textContent = nomi[p.valore] || p.valore;
        const quanti = document.createElement("td");
        quanti.className = p.oscurato ? "n oscurato" : "n";
        quanti.textContent = p.oscurato ? "meno di 10" : Formato.numero(p.contatti);
        tr.append(nome, quanti);
        return tr;
      });
      if (!righe.length) {
        const tr = document.createElement("tr");
        const td = document.createElement("td");
        td.textContent = "Nessun contatto raccolto";
        tr.appendChild(td);
        righe.push(tr);
      }
      $(`profilo-${dimensione}`).replaceChildren(...righe);
    }
  }

  // --- avvio ---------------------------------------------------------------------------------
  if (ArcadeApi.utente && ArcadeApi.utente.ruolo === "ESPOSITORE") avvia();
  else mostraAccesso();
})();
