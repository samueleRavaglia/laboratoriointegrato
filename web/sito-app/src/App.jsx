import { useEffect, useState } from "react";
import Testata from "./componenti/Testata.jsx";
import Piede from "./componenti/Piede.jsx";
import Home from "./pagine/Home.jsx";
import Mappa from "./pagine/Mappa.jsx";
import Biglietti from "./pagine/Biglietti.jsx";
import Eventi from "./pagine/Eventi.jsx";
import Espositori from "./pagine/Espositori.jsx";
import Fiera from "./pagine/Fiera.jsx";
import Contatti from "./pagine/Contatti.jsx";

// Le pagine si scelgono con la parte dopo # dell'indirizzo (#/biglietti): non serve configurare il server
// e non serve una libreria di navigazione.
export const PAGINE = [
  { via: "/", nome: "Home", titolo: "ARCADE Milano · 18–20 dicembre 2026", Pagina: Home },
  { via: "/mappa", nome: "Mappa", titolo: "Mappa dei padiglioni · ARCADE Milano", Pagina: Mappa },
  { via: "/biglietti", nome: "Biglietti", titolo: "Biglietti · ARCADE Milano", Pagina: Biglietti },
  { via: "/eventi", nome: "Eventi", titolo: "Eventi · ARCADE Milano", Pagina: Eventi },
  { via: "/espositori", nome: "Espositori", titolo: "Espositori · ARCADE Milano", Pagina: Espositori },
  { via: "/fiera", nome: "La fiera", titolo: "La fiera · ARCADE Milano", Pagina: Fiera },
  { via: "/contatti", nome: "Contatti", titolo: "Contatti · ARCADE Milano", Pagina: Contatti }
];

const viaCorrente = () => window.location.hash.replace(/^#/, "").split("?")[0] || "/";

export default function App() {
  const [via, setVia] = useState(viaCorrente);

  useEffect(() => {
    const cambia = () => {
      setVia(viaCorrente());
      window.scrollTo(0, 0);
    };
    window.addEventListener("hashchange", cambia);
    return () => window.removeEventListener("hashchange", cambia);
  }, []);

  const pagina = PAGINE.find((p) => p.via === via) ?? PAGINE[0];
  useEffect(() => { document.title = pagina.titolo; }, [pagina]);

  return (
    <>
      <Testata via={pagina.via} />
      {/* key: a ogni cambio pagina React ricrea il contenuto, e l'animazione di entrata riparte */}
      <main key={pagina.via} className="pagina-entra">
        <pagina.Pagina />
      </main>
      <Piede />
    </>
  );
}
