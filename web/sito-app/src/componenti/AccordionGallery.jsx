// Galleria "a fisarmonica": i pannelli stanno fianco a fianco e quello scelto si allarga.
// Adattata dal componente "AccordionGallery" (preso da fuori: indicare qui la fonte). Cambiato:
// i pannelli non sono link (dentro c'è un bottone), i dettagli li passa la pagina, le scritte sono in CSS.
import { useCallback, useEffect, useRef, useState } from "react";
import { gsap } from "gsap";
import { movimentoRidotto } from "../effetti.js";
import "./AccordionGallery.css";

const GAP = 10; // spazio tra i pannelli, come nel CSS
const INCLINAZIONE = 6; // gradi dei pannelli chiusi
const PARALLASSE = 0.5; // di quanto scorre la foto dentro il pannello chiuso
const DURATA = 0.6;

/**
 * @param items   [{ id, titolo, foto, alt, dettagli }]  dettagli = ciò che si legge nel pannello aperto
 * @param verticale  true sul telefono: i pannelli stanno uno sopra l'altro
 * @param quota   quanta parte dello spazio prende il pannello aperto (da 0 a 1)
 */
export default function AccordionGallery({ items, verticale = false, quota = 0.5, altezza = "640px" }) {
  const radice = useRef(null);
  const pannelli = useRef([]);
  const immagini = useRef([]);
  const linea = useRef(null);
  const primaVolta = useRef(true);
  const misuraFoto = useRef(320);
  const [attivo, setAttivo] = useState(0);
  const quanti = items.length;

  // gsap muove tre cose: larghezza dei pannelli (flexGrow), inclinazione e posizione delle foto.
  const disponi = useCallback((anima) => {
    const cresci = (quota * (quanti - 1)) / (1 - quota);
    const durata = anima && !movimentoRidotto() ? DURATA : 0;
    linea.current?.kill();
    const tl = gsap.timeline();

    pannelli.current.forEach((pannello, i) => {
      if (!pannello) return;
      const aperto = i === attivo;
      const giro = aperto ? 0 : i < attivo ? INCLINAZIONE : -INCLINAZIONE;
      tl.to(pannello, {
        flexGrow: aperto ? cresci : 1,
        ...(verticale ? { rotateX: -giro, rotateY: 0 } : { rotateY: giro, rotateX: 0 }),
        duration: durata, ease: "power3.out"
      }, 0);

      const scarto = Math.max(-1.5, Math.min(1.5, attivo - i));
      const spostamento = aperto ? 0 : scarto * PARALLASSE * misuraFoto.current * 0.06;
      tl.to(immagini.current[i], {
        xPercent: -50, yPercent: -50,
        x: verticale ? 0 : spostamento,
        y: verticale ? spostamento : 0,
        "--ag-gray": aperto ? 0 : 1,
        "--ag-dim": aperto ? 0 : 0.35,
        duration: durata, ease: "power3.out"
      }, 0);
    });
    linea.current = tl;
  }, [attivo, quanti, quota, verticale]);

  // Le foto hanno la misura del pannello aperto, così non si deformano mentre si allarga.
  useEffect(() => {
    const el = radice.current;
    const misura = () => {
      const r = el.getBoundingClientRect();
      const spazio = Math.max((verticale ? r.height : r.width) - GAP * (quanti - 1), 120);
      const aperto = spazio * quota;
      misuraFoto.current = Math.max(140, aperto * 1.12);
      el.style.setProperty("--ag-media-size", misuraFoto.current + "px");
      el.style.setProperty("--ag-aperto", aperto + "px");
      disponi(!primaVolta.current);
    };
    misura();
    const osservatore = new ResizeObserver(misura);
    osservatore.observe(el);
    return () => osservatore.disconnect();
  }, [disponi, quanti, quota, verticale]);

  useEffect(() => { primaVolta.current = false; }, []);
  useEffect(() => () => linea.current?.kill(), []);

  // Frecce: passa al pannello vicino.
  function tasti(i, evento) {
    if (evento.target !== evento.currentTarget) return;
    const passo = ["ArrowRight", "ArrowDown"].includes(evento.key) ? 1 : ["ArrowLeft", "ArrowUp"].includes(evento.key) ? -1 : 0;
    if (!passo) return;
    evento.preventDefault();
    pannelli.current[(i + passo + quanti) % quanti].focus();
  }

  return (
    <div
      ref={radice}
      className={"accordion-gallery" + (verticale ? " accordion-gallery--vertical" : "")}
      style={{ height: altezza }}
      role="list"
    >
      {items.map((item, i) => {
        const aperto = i === attivo;
        return (
          <div
            key={item.id}
            ref={(el) => (pannelli.current[i] = el)}
            className={"ag-panel" + (aperto ? " ag-panel--active" : "")}
            role="listitem"
            tabIndex={0}
            aria-label={item.titolo}
            aria-current={aperto ? "true" : undefined}
            onMouseEnter={() => setAttivo(i)}
            onFocus={() => setAttivo(i)}
            onClick={() => setAttivo(i)}
            onKeyDown={(e) => tasti(i, e)}
          >
            <span className="ag-panel__media" ref={(el) => (immagini.current[i] = el)}>
              <img src={item.foto} alt={item.alt} draggable="false" />
            </span>
            <span className="ag-panel__overlay" aria-hidden="true" />
            <span className="ag-nome" aria-hidden="true">{item.titolo}</span>
            <div className="ag-dettagli">{item.dettagli}</div>
          </div>
        );
      })}
    </div>
  );
}
