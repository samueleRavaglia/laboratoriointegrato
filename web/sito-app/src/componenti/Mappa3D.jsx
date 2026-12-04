// La mappa 3D dei padiglioni, fatta solo con le trasformazioni 3D del CSS: nessuna libreria.
// Gli oggetti sono facce piatte nello spazio; la "telecamera" è la trasformazione del piano che le contiene.
// Angolo, inclinazione e ingrandimento sono variabili CSS scritte direttamente sull'elemento: trascinando
// non si ridisegna nulla con React, cambia solo la trasformazione.
//
// I nomi NON stanno nella scena 3D (il testo ruotato viene sfocato): nella scena ci sono solo dei punti
// invisibili ("ancore"), e le etichette vengono appoggiate sopra, piatte, dove il punto compare sullo schermo.
//
// Attenzione se si modifica il CSS: su un elemento con figli 3D non usare opacity, filter o overflow,
// perché il browser li schiaccia sul piano.
import { memo, useCallback, useEffect, useRef } from "react";
import { PADIGLIONI } from "../dati.js";
import { useTesto } from "../lingua.js";
import { AIUOLE, ALBERI, ARREDI, AUTO, EDIFICI, FUORI, INGRESSI, LAMPIONI, PARCHEGGIO, PIANTA, PIAZZA, VIALETTI } from "../mappa.js";
import "./Mappa3D.css";

const STRETTO = 620; // sotto questa larghezza la pianta si guarda "in verticale"
const limita = (v, min, max) => Math.min(max, Math.max(min, v));
const centro = (e) => ({ x: e.x + e.larghezza / 2 - PIANTA.larghezza / 2, y: e.y + e.profondita / 2 - PIANTA.profondita / 2 });
const piatto = ({ x, y, l, p }) => ({ left: x, top: y, width: l, height: p });

/** Parallelepipedo: la cima e i quattro lati. */
function Solido({ x, y, l, p, h, z = 0, classe, colore }) {
  return (
    <div className={"solido " + classe} style={{ left: x, top: y, width: l, height: p, "--h": h + "px", "--tinta": colore, transform: `translateZ(${z}px)` }}>
      <i className="sopra" /><i className="nord" /><i className="sud" /><i className="ovest" /><i className="est" />
    </div>
  );
}

/** Pannello verticale (schermo, insegna, traliccio): appoggiato sul lato sud del punto dato. */
function Piano({ x, y, l, h, z = 0, classe, colore }) {
  return <i className={"piano " + classe} style={{ left: x, top: y - h, width: l, height: h, "--tinta": colore, "--z": z + "px" }} />;
}

/** Figura di una persona: un solo pannello che resta girato verso chi guarda. */
function Persona({ x, y, z = 0, colore }) {
  return <i className="omino" style={{ left: x, top: y, "--tinta": colore, "--z": z + "px" }} />;
}

/** Superficie orizzontale sollevata (la seduta): un elemento invece delle cinque facce di un solido. */
function Lastra({ x, y, l, p, h, classe }) {
  return <i className={"lastra " + classe} style={{ left: x, top: y, width: l, height: p, transform: `translateZ(${h}px)` }} />;
}

function Tendone({ x, y, l, p, z }) {
  return (
    <>
      {[[x + 3, y + 4], [x + l - 6, y + 4], [x + 3, y + p - 4], [x + l - 6, y + p - 4]].map(([px, py]) => (
        <Piano key={px + "-" + py} x={px} y={py} l={3} h={z} classe="palo" />
      ))}
      <i className="tendone" style={{ left: x, top: y, width: l, height: p, transform: `translateZ(${z}px) rotateX(-12deg)` }} />
    </>
  );
}

function Oggetto(o) {
  if (o.tipo === "persona") return <Persona {...o} />;
  if (o.tipo === "piano") return <Piano {...o} />;
  if (o.tipo === "lastra") return <Lastra {...o} />;
  if (o.tipo === "tendone") return <Tendone {...o} />;
  return <Solido {...o} />;
}

const Oggetti = memo(function Oggetti({ elenco }) {
  return elenco.map((o, i) => <Oggetto key={i} {...o} />);
});

/** Tutto quello che sta fuori: prato, parcheggio, strada, alberi, lampioni, piazza. Non cambia mai. */
const Esterno = memo(function Esterno() {
  return (
    <>
      <i className="terra" />
      {AIUOLE.map((a, i) => <i key={i} className="aiuola" style={piatto(a)} />)}
      <i className="parcheggio" style={piatto(PARCHEGGIO)} />
      <i className="strada" />
      <i className="piazza" style={piatto(PIAZZA)}><b /></i>
      {VIALETTI.map((v, i) => (
        <i key={i} className={"vialetto " + (v.x1 === v.x2 ? "verticale" : "")} style={{
          left: Math.min(v.x1, v.x2) - (v.x1 === v.x2 ? 18 : 0),
          top: Math.min(v.y1, v.y2) - (v.y1 === v.y2 ? 18 : 0),
          width: Math.abs(v.x2 - v.x1) || 36,
          height: Math.abs(v.y2 - v.y1) || 36
        }} />
      ))}
      {EDIFICI.map((e) => <i key={e.sigla} className="ombra" style={{ left: e.x, top: e.y, width: e.larghezza, height: e.profondita }} />)}

      {AUTO.map((a, i) => (
        <div key={i} className="auto">
          <Solido x={a.x} y={a.y} l={22} p={40} h={9} z={3} classe="scocca" colore={a.colore} />
          <Solido x={a.x + 3} y={a.y + 10} l={16} p={20} h={8} z={12} classe="abitacolo" colore={a.colore} />
        </div>
      ))}

      {ALBERI.map(([x, y], i) => <i key={i} className={"albero" + (i % 3 === 0 ? " alto" : "")} style={{ left: x, top: y }} />)}

      {LAMPIONI.map(([x, y]) => (
        <div key={x + "-" + y} className="gruppo">
          <i className="alone" style={{ left: x - 34, top: y - 34 }} />
          <i className="lampione" style={{ left: x, top: y }} />
        </div>
      ))}

      {/* visitatori che camminano sui vialetti */}
      {VIALETTI.flatMap((v, i) => [0, 1].map((n) => (
        <div key={i + "-" + n} className="cammina" aria-hidden="true" style={{
          "--x1": v.x1 + (n ? 7 : -7) + "px", "--y1": v.y1 + (n ? 7 : -7) + "px",
          "--x2": v.x2 + (n ? 7 : -7) + "px", "--y2": v.y2 + (n ? 7 : -7) + "px",
          "--tinta": n ? "#f2f0ea" : "#e8c15a",
          animationDelay: -(i * 1.3 + n * 2.6) + "s", animationDirection: n ? "reverse" : "normal"
        }}><i className="omino" /></div>
      )))}
      <Oggetti elenco={FUORI} />
    </>
  );
});

/** Arco d'ingresso con insegna e tornelli. */
function Ingresso({ ing }) {
  const lungoX = ing.asse === "x";
  const pezzo = (spostamento, l, p) => lungoX
    ? { x: spostamento - l / 2, y: -p / 2, l, p }
    : { x: -p / 2, y: spostamento - l / 2, l: p, p: l };
  return (
    <div className="ingresso" style={{ left: ing.x, top: ing.y, "--c": PADIGLIONI[ing.padiglione].colore }}>
      <i className="zerbino" />
      <Solido {...pezzo(-32, 8, 10)} h={46} classe="pilastro" />
      <Solido {...pezzo(32, 8, 10)} h={46} classe="pilastro" />
      <Solido {...pezzo(0, 72, 10)} h={10} z={46} classe="architrave" />
      {[-18, 0, 18].map((s) => <Solido key={s} {...pezzo(s, 5, 14)} h={13} classe="tornello" />)}
      <i className="ancora" data-per={ing.padiglione + ing.nome[0]} style={{ left: 0, top: 0, transform: "translateZ(68px)" }} />
    </div>
  );
}

function Padiglione({ edificio, stato, scegli }) {
  const { sigla, x, y, larghezza, profondita, altezza, etichetta, insegna } = edificio;
  const dati = PADIGLIONI[sigla];
  return (
    <div className={"pad " + stato} style={{ left: x, top: y, width: larghezza, height: profondita, "--c": dati.colore, "--alto": altezza + "px" }}>
      <i className="pavimento" onClick={() => scegli(sigla)} />
      <i className="muro nord" />
      <i className="muro sud"><b>{insegna}</b><u /></i>
      <i className="muro ovest" /><i className="muro est" />
      {[[0, 0], [larghezza - 10, 0], [0, profondita - 10], [larghezza - 10, profondita - 10]].map(([px, py]) => (
        <Solido key={px + "-" + py} x={px} y={py} l={10} p={10} h={altezza + 6} classe="colonna" />
      ))}
      <Oggetti elenco={ARREDI[sigla]} />
      <i className="tetto" onClick={() => scegli(sigla)}><b>{sigla}</b></i>
      <i className="ancora" data-per={sigla} style={{ left: larghezza / 2, top: profondita * etichetta, transform: `translateZ(${altezza + 22}px)` }} />
    </div>
  );
}

export default function Mappa3D({ scelto, onScegli }) {
  const t = useTesto();
  const palco = useRef(null);
  const vista = useRef(null);
  const base = useRef(1);       // quanto rimpicciolire la pianta per farla stare nel riquadro
  const stretto = useRef(false);
  const trascinato = useRef(false);
  const sceltoOra = useRef(scelto);
  const giro = useRef({ id: 0, fino: 0 });

  /** Appoggia ogni etichetta dove la sua ancora compare sullo schermo. */
  const posiziona = useCallback(() => {
    const el = palco.current;
    if (!el) return;
    const quadro = el.getBoundingClientRect();
    el.querySelectorAll("[data-nome]").forEach((nome) => {
      const ancora = el.querySelector(`.ancora[data-per="${nome.dataset.nome}"]`);
      const a = ancora.getBoundingClientRect();
      const x = Math.round(a.left - quadro.left - el.clientLeft), y = Math.round(a.top - quadro.top - el.clientTop);
      nome.style.transform = `translate(${x}px, ${y}px) translate(-50%, -100%)`;
      // fuori dal riquadro l'etichetta sparisce, invece di restare tagliata a metà
      nome.classList.toggle("fuori", x < 20 || x > el.clientWidth - 20 || y < 24 || y > el.clientHeight - 56);
    });
  }, []);

  /** Mentre la vista si muove, le etichette la seguono fotogramma per fotogramma. */
  const segui = useCallback((durata = 950) => {
    const g = giro.current;
    g.fino = performance.now() + durata;
    if (g.id) return;
    const passo = (ora) => {
      posiziona();
      g.id = ora < g.fino ? requestAnimationFrame(passo) : 0;
    };
    g.id = requestAnimationFrame(passo);
  }, [posiziona]);

  const applica = useCallback(() => {
    const el = palco.current, v = vista.current;
    if (!el || !v) return;
    el.style.setProperty("--angolo", v.angolo + "deg");
    el.style.setProperty("--inclinazione", v.inclinazione + "deg");
    el.style.setProperty("--s", String(base.current * v.zoom));
    el.style.setProperty("--cx", v.cx + "px");
    el.style.setProperty("--cy", v.cy + "px");
    segui();
  }, [segui]);

  const iniziale = useCallback(() => ({ angolo: stretto.current ? -78 : -24, inclinazione: 54, zoom: 1, cx: 0, cy: 0 }), []);

  // l'angolo equivalente più vicino a quello attuale: dopo tanti giri non si torna indietro girando su se stessi
  const verso = (meta, da) => da + ((((meta - da) % 360) + 540) % 360) - 180;

  const inquadra = useCallback((sigla) => {
    const v = vista.current;
    const edificio = EDIFICI.find((e) => e.sigla === sigla);
    if (edificio) {
      // quasi di fronte: così i padiglioni stanno fianco a fianco e quello aperto non resta coperto
      Object.assign(v, { cx: centro(edificio).x, cy: centro(edificio).y, zoom: stretto.current ? 1.6 : 1.85,
        angolo: verso(-18, v.angolo), inclinazione: 52 });
    } else if (v.cx || v.cy) {
      Object.assign(v, { cx: 0, cy: 0, zoom: 1, angolo: verso(iniziale().angolo, v.angolo), inclinazione: 54 });
    }
    applica();
  }, [applica, iniziale]);

  // misura il riquadro: da qui dipende la scala (e l'orientamento sui telefoni)
  useEffect(() => {
    const el = palco.current;
    const misura = () => {
      const { width, height } = el.getBoundingClientRect();
      const eraStretto = stretto.current;
      stretto.current = width < STRETTO;
      base.current = stretto.current ? Math.min(width / 690, height / 680) : Math.min(width / 1120, height / 600);
      const daRifare = !vista.current || eraStretto !== stretto.current;
      if (daRifare) vista.current = iniziale();
      el.classList.toggle("stretto", stretto.current);
      if (daRifare && sceltoOra.current) inquadra(sceltoOra.current);
      else applica();
    };
    misura();
    segui(1600); // la pagina sta ancora comparendo: le etichette si riallineano fino alla fine
    const osserva = new ResizeObserver(misura);
    osserva.observe(el);
    const g = giro.current;
    return () => {
      osserva.disconnect();
      cancelAnimationFrame(g.id);
      g.id = 0;
    };
  }, [applica, iniziale, inquadra, segui]);

  useEffect(() => { sceltoOra.current = scelto; inquadra(scelto); segui(); }, [scelto, inquadra, segui]);

  // trascinare gira la pianta; col dito solo di lato, così in su e in giù la pagina continua a scorrere
  useEffect(() => {
    const el = palco.current;
    let da = null;
    const giu = (e) => {
      trascinato.current = false;
      if (e.button !== 0 || e.target.closest(".comandi-mappa")) return;
      da = { x: e.clientX, y: e.clientY, id: e.pointerId, tocco: e.pointerType === "touch" };
    };
    const muovi = (e) => {
      if (!da || e.pointerId !== da.id) return;
      const dx = e.clientX - da.x, dy = e.clientY - da.y;
      if (!trascinato.current) {
        if (Math.hypot(dx, dy) < 6) return;
        trascinato.current = true;
        el.setPointerCapture(da.id);
        el.classList.add("trascina");
      }
      vista.current.angolo += dx * 0.35;
      if (!da.tocco) vista.current.inclinazione = limita(vista.current.inclinazione - dy * 0.25, 0, 68);
      da.x = e.clientX;
      da.y = e.clientY;
      applica();
    };
    const su = () => {
      da = null;
      el.classList.remove("trascina");
      // il click di rilascio arriva subito: dopo, i click da tastiera devono tornare a funzionare
      setTimeout(() => { trascinato.current = false; }, 0);
    };
    // dopo un trascinamento il "click" di rilascio non deve aprire un padiglione
    const filtra = (e) => {
      if (trascinato.current) { e.stopPropagation(); e.preventDefault(); trascinato.current = false; }
    };
    el.addEventListener("pointerdown", giu);
    el.addEventListener("pointermove", muovi);
    el.addEventListener("pointerup", su);
    el.addEventListener("pointercancel", su);
    el.addEventListener("click", filtra, true);
    return () => {
      el.removeEventListener("pointerdown", giu);
      el.removeEventListener("pointermove", muovi);
      el.removeEventListener("pointerup", su);
      el.removeEventListener("pointercancel", su);
      el.removeEventListener("click", filtra, true);
    };
  }, [applica]);

  const cambia = (modifica) => { modifica(vista.current); applica(); };
  const ripristina = () => {
    vista.current = iniziale();
    onScegli(null);
    applica();
  };
  const stato = (sigla) => (!scelto ? "" : scelto === sigla ? "scelto" : "spento");

  return (
    <div className="mappa-palco" ref={palco}>
      <div className="mappa-mondo" style={{ width: PIANTA.larghezza, height: PIANTA.profondita }}>
        <Esterno />
        {EDIFICI.map((edificio) => (
          <Padiglione key={edificio.sigla} edificio={edificio} scegli={onScegli} stato={stato(edificio.sigla)} />
        ))}
        {INGRESSI.map((ing) => <Ingresso key={ing.padiglione + ing.nome[0]} ing={ing} />)}
      </div>

      <div className="etichette">
        {INGRESSI.map((ing) => (
          <span key={ing.padiglione + ing.nome[0]} data-nome={ing.padiglione + ing.nome[0]} className="etichetta-ingresso">
            <span>{t("Ingresso ", "Entrance ")}</span><b>{ing.padiglione} {t(...ing.nome)}</b>
          </span>
        ))}
        {EDIFICI.map(({ sigla }) => (
          <button key={sigla} type="button" data-nome={sigla} className={"etichetta-pad " + stato(sigla)}
            style={{ "--c": PADIGLIONI[sigla].colore }} aria-pressed={scelto === sigla} onClick={() => onScegli(sigla)}>
            <b>{sigla}</b><span>{t(...PADIGLIONI[sigla].nome)}</span>
          </button>
        ))}
      </div>

      <div className="comandi-mappa" role="group" aria-label={t("Comandi della mappa", "Map controls")}>
        <button type="button" aria-label={t("Gira a sinistra", "Rotate left")} onClick={() => cambia((v) => { v.angolo -= 45; })}>⟲</button>
        <button type="button" aria-label={t("Gira a destra", "Rotate right")} onClick={() => cambia((v) => { v.angolo += 45; })}>⟳</button>
        <button type="button" aria-label={t("Avvicina", "Zoom in")} onClick={() => cambia((v) => { v.zoom = limita(v.zoom * 1.2, 0.7, 2.6); })}>+</button>
        <button type="button" aria-label={t("Allontana", "Zoom out")} onClick={() => cambia((v) => { v.zoom = limita(v.zoom / 1.2, 0.7, 2.6); })}>−</button>
        <button type="button" onClick={() => cambia((v) => { v.inclinazione = v.inclinazione > 20 ? 0 : 54; })}>2D / 3D</button>
        <button type="button" onClick={ripristina}>{t("Ripristina", "Reset")}</button>
      </div>
    </div>
  );
}
