// Italiano e inglese. Ogni testo sta accanto a dove si usa, scritto nelle due lingue: t("Biglietti", "Tickets").
// Nei dati le due versioni sono una coppia ["italiano", "inglese"], e si scrivono con t(...coppia).
// La scelta si ricorda nel browser.
import { createContext, useCallback, useContext } from "react";

export const Lingua = createContext("it");
const CHIAVE = "arcade.lingua";

export function linguaSalvata() {
  try { return localStorage.getItem(CHIAVE) === "en" ? "en" : "it"; } catch { return "it"; }
}
export function salvaLingua(lingua) {
  try { localStorage.setItem(CHIAVE, lingua); } catch { /* finestra privata: vale solo per questa visita */ }
}

export const useLingua = () => useContext(Lingua);

export function useTesto() {
  const lingua = useContext(Lingua);
  return useCallback((it, en) => (lingua === "en" ? en : it), [lingua]);
}

/** Per numeri scritti all'italiana o all'inglese. */
export const luogo = (lingua) => (lingua === "en" ? "en-GB" : "it-IT");
