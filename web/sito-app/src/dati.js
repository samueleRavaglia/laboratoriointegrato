// Testi e foto usati da più pagine. Le coppie sono ["italiano", "inglese"] (vedi lingua.js).
// Le foto stanno in public/foto/: sono di repertorio (licenza Unsplash), non di ARCADE Milano.

export const PADIGLIONI = {
  P1: {
    nome: ["Console & PC", "Console & PC"], colore: "var(--ciano)",
    testo: ["Le postazioni per provare i giochi su console e computer.", "Stations to try games on consoles and computers."],
    foto: "p1", alt: ["Giocatori seduti a una fila di postazioni durante un evento", "Players seated at a row of stations during an event"],
    autore: "Stem List", pagina: "group-of-people-playing-online-games-ryRU-cd1yas"
  },
  P2: {
    nome: ["Esports & Community", "Esports & Community"], colore: "var(--arancio)",
    testo: ["Il palco, l'area tornei e gli spazi delle community.", "The stage, the tournament area and the community spaces."],
    foto: "p2", alt: ["Pubblico davanti a un grande schermo in una fiera di videogiochi", "Crowd in front of a big screen at a video game fair"],
    autore: "Les Taylor", pagina: "people-gathered-around-a-large-screen-at-an-event-rBMDVBAdRu4"
  },
  P3: {
    nome: ["Indie, Retro & Cosplay", "Indie, Retro & Cosplay"], colore: "var(--viola)",
    testo: ["Gli studi indipendenti, i classici di ieri e i costumi.", "Independent studios, yesterday's classics and costumes."],
    foto: "p3", alt: ["Un banco con videogiochi in esposizione", "A table with video games on display"],
    autore: "Aaron Douglas", pagina: "a-table-filled-with-various-video-games-and-merchandise-Ji6vkn0COMA"
  }
};

// Il programma non c'è ancora: quando arriva, si scrive in "orario" una coppia (["Sabato, 15:00", "Saturday, 15:00"]).
export const ATTIVITA = [
  {
    titolo: ["Console", "Consoles"], padiglione: "P1", orario: null,
    testo: ["Le postazioni per provare i giochi su console, controller in mano.", "Stations to try console games, controller in hand."],
    foto: "console", alt: ["Mani con due controller davanti a una partita di calcio sullo schermo", "Hands holding two controllers in front of a football match on screen"],
    autore: "JESHOOTS.COM", pagina: "two-people-playing-sony-ps4-game-console-eCktzGjC-iU"
  },
  {
    titolo: ["Gaming su PC", "PC gaming"], padiglione: "P1", orario: null,
    testo: ["Le postazioni al computer, con cuffie, tastiera e mouse.", "Computer stations with headsets, keyboard and mouse."],
    foto: "pc", alt: ["Una persona con le cuffie gioca al computer", "A person with headphones playing on a computer"],
    autore: "Sean Do", pagina: "person-using-computer-playing-fps-game-EHLd2utEf68"
  },
  {
    titolo: ["Tornei esports", "Esports tournaments"], padiglione: "P2", orario: null,
    testo: ["Il palco e l'area tornei: si gioca per vincere, e il pubblico guarda.", "The stage and tournament area: players play to win, and the crowd watches."],
    foto: "esports", alt: ["Un giocatore di spalle a una postazione da torneo", "A player seen from behind at a tournament station"],
    autore: "Florian Olivo", pagina: "person-sitting-on-gaming-chair-while-playing-video-game-Mf23RF8xArY"
  },
  {
    titolo: ["Community", "Community"], padiglione: "P2", orario: null,
    testo: ["Gli spazi delle community: ci si trova, si gioca insieme, si fa squadra.", "Community spaces: meet up, play together, team up."],
    foto: "community", alt: ["Due persone di spalle con le cuffie giocano fianco a fianco", "Two people with headphones playing side by side, seen from behind"],
    autore: "Alex Haney", pagina: "selective-focus-photography-of-two-persons-playing-game-in-front-of-monitors-lfQyS-TnqEg"
  },
  {
    titolo: ["Retro e indie", "Retro and indie"], padiglione: "P3", orario: null,
    testo: ["I classici di ieri e, accanto, i giochi degli studi indipendenti di oggi.", "Yesterday's classics next to today's games from independent studios."],
    foto: "retro", alt: ["Una fila di cabinati arcade illuminati al neon", "A row of neon-lit arcade cabinets"],
    autore: "George Lakos", pagina: "lighted-arcade-machines-UKZdwm4ngiY"
  },
  {
    titolo: ["Cosplay", "Cosplay"], padiglione: "P3", orario: null,
    testo: ["Il posto dei costumi e dei personaggi, da guardare o da indossare.", "The place for costumes and characters, to watch or to wear."],
    foto: "cosplay", alt: ["Una persona in costume, di spalle, con una mazza da baseball in spalla", "A person in costume, seen from behind, with a baseball bat on the shoulder"],
    autore: "Ashley Levinson", pagina: "a-woman-with-a-baseball-bat-in-her-hand-_0wsTjvYFLI"
  }
];
