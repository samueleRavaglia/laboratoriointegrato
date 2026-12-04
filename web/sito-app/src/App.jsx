import { lazy, Suspense, useEffect, useState } from "react";
import Testata from "./componenti/Testata.jsx";
import Piede from "./componenti/Piede.jsx";
import Home from "./pagine/Home.jsx";
import Biglietti from "./pagine/Biglietti.jsx";
import Espositori from "./pagine/Espositori.jsx";
import Fiera from "./pagine/Fiera.jsx";
import Contatti from "./pagine/Contatti.jsx";
import { Lingua, linguaSalvata, salvaLingua } from "./lingua.js";

// La mappa 3D e gli eventi (con gsap) pesano di più: si scaricano solo quando si aprono.
const Mappa = lazy(() => import("./pagine/Mappa.jsx"));
const Eventi = lazy(() => import("./pagine/Eventi.jsx"));

// Le pagine si scelgono con la parte dopo # dell'indirizzo (#/biglietti): non serve configurare il server
// e non serve una libreria di navigazione. nome e titolo sono coppie [italiano, inglese].
export const PAGINE = [
  { via: "/", nome: ["Home", "Home"], titolo: ["ARCADE Milano · 18–20 dicembre 2026", "ARCADE Milano · 18–20 December 2026"], Pagina: Home },
  { via: "/mappa", nome: ["Mappa", "Map"], titolo: ["Mappa dei padiglioni · ARCADE Milano", "Hall map · ARCADE Milano"], Pagina: Mappa },
  { via: "/biglietti", nome: ["Biglietti", "Tickets"], titolo: ["Biglietti · ARCADE Milano", "Tickets · ARCADE Milano"], Pagina: Biglietti },
  { via: "/eventi", nome: ["Eventi", "Events"], titolo: ["Eventi · ARCADE Milano", "Events · ARCADE Milano"], Pagina: Eventi },
  { via: "/espositori", nome: ["Espositori", "Exhibitors"], titolo: ["Espositori · ARCADE Milano", "Exhibitors · ARCADE Milano"], Pagina: Espositori },
  { via: "/fiera", nome: ["La fiera", "The fair"], titolo: ["La fiera · ARCADE Milano", "The fair · ARCADE Milano"], Pagina: Fiera },
  { via: "/contatti", nome: ["Contatti", "Contact"], titolo: ["Contatti · ARCADE Milano", "Contact · ARCADE Milano"], Pagina: Contatti }
];

const viaCorrente = () => window.location.hash.replace(/^#/, "").split("?")[0] || "/";

export default function App() {
  const [via, setVia] = useState(viaCorrente);
  const [lingua, setLingua] = useState(linguaSalvata);

  useEffect(() => {
    const cambia = () => {
      setVia(viaCorrente());
      window.scrollTo(0, 0);
    };
    window.addEventListener("hashchange", cambia);
    return () => window.removeEventListener("hashchange", cambia);
  }, []);

  const pagina = PAGINE.find((p) => p.via === via) ?? PAGINE[0];
  useEffect(() => {
    const quale = lingua === "en" ? 1 : 0;
    document.title = pagina.titolo[quale];
    document.documentElement.lang = lingua;
    salvaLingua(lingua);
  }, [pagina, lingua]);

  return (
    <Lingua.Provider value={lingua}>
      <Testata via={pagina.via} cambiaLingua={setLingua} />
      {/* key: a ogni cambio pagina React ricrea il contenuto, e l'animazione di entrata riparte */}
      <main key={pagina.via} className="pagina-entra">
        <Suspense fallback={<div className="attesa-pagina"><span className="giro" role="status" aria-label={lingua === "en" ? "Loading" : "Caricamento"} /></div>}>
          <pagina.Pagina />
        </Suspense>
      </main>
      <Piede />
    </Lingua.Provider>
  );
}
