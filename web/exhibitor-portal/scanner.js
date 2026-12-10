// Scanner allo stand (POR-05). Legge GET /api/portale/stand per sapere quale stand è il proprio e manda ogni visita
// a POST /api/portale/scansioni. L'ora la mette l'API (anche durante il simulatore); minori e consenso li decide il
// database: qui si mostra soltanto l'esito che torna (D4).

(() => {
  const $ = (id) => document.getElementById(id);
  let edizione = null;
  let visite = 0;
  let contatti = 0;
  let lettore = null;      // BarcodeDetector, se il browser lo offre
  let flusso = null;       // fotocamera accesa

  // --- accesso -------------------------------------------------------------------------------
  function mostraAccesso(messaggio = "") {
    fermaCamera();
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
        mostraAccesso("Questo account non è di un espositore.");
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

  async function avvia() {
    $("accesso").hidden = true;
    $("pagina").hidden = false;
    try {
      const { dati } = await ArcadeApi.get("/portale/stand");
      edizione = dati.edizione;
      $("ragione-sociale").textContent = dati.espositore.ragione_sociale;
      $("descrizione-stand").textContent =
        `Stand ${dati.stand.codice} · padiglione ${dati.stand.padiglione} · edizione ${dati.edizione}`;
      $("avviso").hidden = true;
    } catch (errore) {
      if (errore.stato === 401) return mostraAccesso("La sessione è scaduta: accedi di nuovo.");
      $("registra").disabled = true;
      $("avviso").hidden = false;
      $("avviso").textContent = errore.stato === 404
        ? "Non hai uno stand in nessuna edizione: lo scanner non ha a chi attribuire le visite."
        : "Il servizio non risponde. Riprova tra qualche minuto.";
    }
  }

  // --- modulo --------------------------------------------------------------------------------
  const fascia = () => document.querySelector("input[name=fascia]:checked").value;

  function aggiornaEmail() {
    $("campo-email").hidden = !$("consenso").checked;
    $("nota-minore").hidden = fascia() !== "14-17";
  }
  $("consenso").addEventListener("change", aggiornaEmail);
  $("fasce").addEventListener("change", aggiornaEmail);

  function nuovoId() {
    if (crypto.randomUUID) return crypto.randomUUID();
    const b = crypto.getRandomValues(new Uint8Array(16));
    b[6] = (b[6] & 0x0f) | 0x40;
    b[8] = (b[8] & 0x3f) | 0x80;
    const h = [...b].map((x) => x.toString(16).padStart(2, "0")).join("");
    return `${h.slice(0, 8)}-${h.slice(8, 12)}-${h.slice(12, 16)}-${h.slice(16, 20)}-${h.slice(20)}`;
  }

  function esito(testo, ok) {
    $("esito").textContent = testo;
    $("esito").className = `esito ${ok ? "ok" : "ko"}`;
  }

  function annota(risposta, biglietto) {
    visite += 1;
    if (risposta.contatto_registrato) contatti += 1;
    $("n-visite").textContent = visite;
    $("n-contatti").textContent = contatti;
    const riga = document.createElement("li");
    const ora = new Date().toLocaleTimeString("it-IT", { hour: "2-digit", minute: "2-digit" });
    const chi = document.createElement("span");
    chi.textContent = `${ora} · ${biglietto || "senza biglietto"}`;
    const cosa = document.createElement("span");
    cosa.textContent = risposta.minore ? "minore: solo visita"
      : risposta.contatto_registrato ? "visita e contatto" : "solo visita";
    riga.append(chi, cosa);
    $("ultime").prepend(riga);
    while ($("ultime").children.length > 8) $("ultime").lastElementChild.remove();
  }

  $("modulo-scansione").addEventListener("submit", async (evento) => {
    evento.preventDefault();
    const biglietto = $("biglietto").value.replace(/\s+/g, "");
    const consenso = $("consenso").checked;
    const corpo = {
      id_scansione: nuovoId(),
      edizione,
      fascia_eta: fascia(),
      consenso_marketing: consenso,
      codice_biglietto: biglietto || null,
      provincia: $("provincia").value.trim().toUpperCase() || null,
      email: consenso ? $("email").value.trim() || null : null,
      interesse: $("interesse").value.trim() || null,
    };
    $("registra").disabled = true;
    try {
      const { dati } = await ArcadeApi.post("/portale/scansioni", corpo);
      annota(dati, biglietto);
      esito(dati.minore ? "Visita registrata. È un minore: il contatto non si salva."
        : dati.contatto_registrato ? "Visita e contatto registrati."
          : "Visita registrata, senza contatto.", true);
      for (const id of ["biglietto", "email", "interesse"]) $(id).value = "";
      $("consenso").checked = false;
      aggiornaEmail();
      $("biglietto").focus();
    } catch (errore) {
      if (errore.stato === 401) return mostraAccesso("La sessione è scaduta: accedi di nuovo.");
      const campi = errore.problema && errore.problema.errori;
      esito(campi && campi.length
        ? `Da correggere: ${campi.map((c) => `${c.campo} (${c.messaggio})`).join("; ")}`
        : errore.stato ? `Non registrata (errore ${errore.stato}): ${errore.message}` : "Il servizio non risponde.", false);
    } finally {
      $("registra").disabled = false;
    }
  });

  // --- fotocamera (solo dove il browser sa leggere i QR) -----------------------------------
  async function preparaCamera() {
    if (!("BarcodeDetector" in window) || !navigator.mediaDevices) return;
    try {
      const formati = await BarcodeDetector.getSupportedFormats();
      if (!formati.includes("qr_code")) return;
      lettore = new BarcodeDetector({ formats: ["qr_code"] });
      $("camera").hidden = false;
    } catch { /* niente fotocamera: si scrive il codice a mano */ }
  }

  function fermaCamera() {
    if (flusso) flusso.getTracks().forEach((t) => t.stop());
    flusso = null;
    $("anteprima").hidden = true;
    $("camera").textContent = "Inquadra il QR";
  }

  $("camera").addEventListener("click", async () => {
    if (flusso) return fermaCamera();
    try {
      flusso = await navigator.mediaDevices.getUserMedia({ video: { facingMode: "environment" } });
    } catch {
      esito("La fotocamera non è disponibile: scrivi il codice a mano.", false);
      return;
    }
    const video = $("anteprima");
    video.srcObject = flusso;
    video.hidden = false;
    await video.play();
    $("camera").textContent = "Chiudi la fotocamera";
    const cerca = async () => {
      if (!flusso) return;
      try {
        const trovati = await lettore.detect(video);
        if (trovati.length) {
          $("biglietto").value = trovati[0].rawValue.trim();
          fermaCamera();
          document.querySelector("input[name=fascia]:checked").focus();
          return;
        }
      } catch { /* fotogramma non pronto */ }
      requestAnimationFrame(cerca);
    };
    cerca();
  });

  preparaCamera();
  aggiornaEmail();
  if (ArcadeApi.utente && ArcadeApi.utente.ruolo === "ESPOSITORE") avvia();
  else mostraAccesso();
})();
