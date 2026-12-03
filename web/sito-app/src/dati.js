// Testi e foto usati da più pagine.
// Le foto stanno in public/foto/: sono di repertorio (licenza Unsplash), non di ARCADE Milano.

export const PADIGLIONI = {
  P1: {
    nome: "Console & PC", colore: "var(--ciano)",
    testo: "Le postazioni per provare i giochi su console e computer.",
    foto: "p1", alt: "Giocatori seduti a una fila di postazioni durante un evento",
    autore: "Stem List", pagina: "group-of-people-playing-online-games-ryRU-cd1yas"
  },
  P2: {
    nome: "Esports & Community", colore: "var(--arancio)",
    testo: "Il palco, l'area tornei e gli spazi delle community.",
    foto: "p2", alt: "Pubblico davanti a un grande schermo in una fiera di videogiochi",
    autore: "Les Taylor", pagina: "people-gathered-around-a-large-screen-at-an-event-rBMDVBAdRu4"
  },
  P3: {
    nome: "Indie, Retro & Cosplay", colore: "var(--viola)",
    testo: "Gli studi indipendenti, i classici di ieri e i costumi.",
    foto: "p3", alt: "Un banco con videogiochi in esposizione",
    autore: "Aaron Douglas", pagina: "a-table-filled-with-various-video-games-and-merchandise-Ji6vkn0COMA"
  }
};

// Il programma non c'è ancora: quando arriva, si scrive in "orario" (per esempio "Sabato, 15:00").
export const ATTIVITA = [
  {
    titolo: "Console", padiglione: "P1", orario: null,
    testo: "Le postazioni per provare i giochi su console, controller in mano.",
    foto: "console", alt: "Mani con due controller davanti a una partita di calcio sullo schermo",
    autore: "JESHOOTS.COM", pagina: "two-people-playing-sony-ps4-game-console-eCktzGjC-iU"
  },
  {
    titolo: "Gaming su PC", padiglione: "P1", orario: null,
    testo: "Le postazioni al computer, con cuffie, tastiera e mouse.",
    foto: "pc", alt: "Una persona con le cuffie gioca al computer",
    autore: "Sean Do", pagina: "person-using-computer-playing-fps-game-EHLd2utEf68"
  },
  {
    titolo: "Tornei esports", padiglione: "P2", orario: null,
    testo: "Il palco e l'area tornei: si gioca per vincere, e il pubblico guarda.",
    foto: "esports", alt: "Un giocatore di spalle a una postazione da torneo",
    autore: "Florian Olivo", pagina: "person-sitting-on-gaming-chair-while-playing-video-game-Mf23RF8xArY"
  },
  {
    titolo: "Community", padiglione: "P2", orario: null,
    testo: "Gli spazi delle community: ci si trova, si gioca insieme, si fa squadra.",
    foto: "community", alt: "Due persone di spalle con le cuffie giocano fianco a fianco",
    autore: "Alex Haney", pagina: "selective-focus-photography-of-two-persons-playing-game-in-front-of-monitors-lfQyS-TnqEg"
  },
  {
    titolo: "Retro e indie", padiglione: "P3", orario: null,
    testo: "I classici di ieri e, accanto, i giochi degli studi indipendenti di oggi.",
    foto: "retro", alt: "Una fila di cabinati arcade illuminati al neon",
    autore: "George Lakos", pagina: "lighted-arcade-machines-UKZdwm4ngiY"
  },
  {
    titolo: "Cosplay", padiglione: "P3", orario: null,
    testo: "Il posto dei costumi e dei personaggi, da guardare o da indossare.",
    foto: "cosplay", alt: "Una persona in costume, di spalle, con una mazza da baseball in spalla",
    autore: "Ashley Levinson", pagina: "a-woman-with-a-baseball-bat-in-her-hand-_0wsTjvYFLI"
  }
];
