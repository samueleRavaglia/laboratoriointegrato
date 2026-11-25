// Formati italiani condivisi tra le pagine: numeri, percentuali, date e ore in Europe/Rome.
// Solo presentazione: i valori arrivano gia' calcolati dalle viste mart (D4).

const Formato = (() => {
  const FUSO = "Europe/Rome";
  const intero = new Intl.NumberFormat("it-IT", { maximumFractionDigits: 0, useGrouping: true });
  const decimale = new Intl.NumberFormat("it-IT", { minimumFractionDigits: 0, maximumFractionDigits: 1 });
  const giorno = new Intl.DateTimeFormat("it-IT", { timeZone: FUSO, weekday: "long", day: "numeric", month: "long" });
  const ora = new Intl.DateTimeFormat("it-IT", { timeZone: FUSO, hour: "2-digit", minute: "2-digit" });
  const oraNumero = new Intl.DateTimeFormat("it-IT", { timeZone: FUSO, hour: "numeric", hourCycle: "h23" });

  const vuoto = (v) => v === null || v === undefined || Number.isNaN(v);

  return {
    /** 16420 -> "16.420" */
    numero: (v) => (vuoto(v) ? "—" : intero.format(v)),

    /** Stima arrotondata alle centinaia: 16373 -> "16.400". Una stima non ha la precisione del singolo ingresso. */
    centinaia: (v) => (vuoto(v) ? "—" : intero.format(Math.round(v / 100) * 100)),

    /** 19.4 -> "▲ 19,4%", -3 -> "▼ 3%", 0 -> "= 0%" */
    variazione: (pct) => {
      if (vuoto(pct)) return null;
      const segno = pct > 0 ? "▲" : pct < 0 ? "▼" : "=";
      return `${segno} ${decimale.format(Math.abs(pct))}%`;
    },

    /** "2026-12-19" -> "sabato 19 dicembre" (la data e' un giorno di calendario: mezzogiorno evita salti di fuso) */
    giorno: (data) => (data ? giorno.format(new Date(`${data}T12:00:00Z`)) : "—"),

    /** istante ISO -> "11:42" in ora italiana */
    ora: (istante) => (istante ? ora.format(new Date(istante)) : "—"),

    /** istante ISO -> 11 (ora italiana, 0-23) */
    oraNumero: (istante) => Number(oraNumero.format(new Date(istante))),

    /** prima lettera maiuscola: "sabato" -> "Sabato" */
    maiuscola: (s) => (s ? s.charAt(0).toUpperCase() + s.slice(1) : s),
  };
})();
