# ShiftCover

Selaimessa toimiva demo kotisiivousyrityksen työnjohtoon: kun siivooja sairastuu, ShiftCover ehdottaa hänen
käynneilleen tuuraajat perusteluineen ja luonnostelee viestin jokaiselle asiakkaalle.

**Demo:** https://shift-cover.pinkkila.com

**Tekniikat:** Java 25 · Spring Boot 4 · Spring Data JDBC · PostgreSQL 18 · React 19 · TypeScript · Vite ·
Tailwind CSS · shadcn/ui · Docker · GitHub Actions · AWS

[![Päivänäkymä Ainon sairauspoissaolon jälkeen: kolme hänen käynneistään on avoimina, yksi on jo annettu tuuraajalle, ja oikealla näkyvät avoimet käynnit.](docs/images/day-board.png)](https://shift-cover.pinkkila.com)

## Kokeile näin

1. Avaa [demo](https://shift-cover.pinkkila.com) ja paina **Aloita esimerkki**. Ainon sairauspoissaolo on valmiiksi
   täytetty: paina **Tallenna**, niin hänen neljä käyntiään muuttuvat avoimiksi.
2. Paina avoimen käynnin **Etsi tuuraaja** ja valitse tuuraaja. Ehdotukset kertovat perusteensa, ja valinnan jälkeen
   saat asiakkaalle valmiin viestin (**Kopioi viesti**). Ainon käynnit näyttävät kukin eri tilanteen: selvä paras
   tuuraaja, koirarajoitus, päivän enimmäistyöaika ja käynti, jota kukaan ei voi tuurata ja joka siirretään toiseen
   aikaan.
3. Avaa mikä tahansa muu käynti ja siirrä se toiseen aikaan, kuten asiakkaan pyynnöstä tehtäisiin. Kaikki muutokset
   näkyvät **Muutosloki**-näkymässä.

Kirjautumista ei ole, koska demon tiedot ovat kuviteltuja. Demo on jaettu: kaikki kokeilijat näkevät samat tiedot.
Tiedot nollautuvat joka yö, ja voit aloittaa alusta **Nollaa demo** -painikkeella. Demo toimii myös puhelimella:

<p>
  <img src="docs/images/phone-substitutes.png" width="300" alt="Avoin käynti puhelimella: tuuraajat järjestyksessä perusteluineen.">
  &nbsp;&nbsp;
  <img src="docs/images/phone-message.png" width="300" alt="Tuuraajan valinnan jälkeen asiakkaalle luonnosteltu viesti ja Kopioi viesti -painike.">
</p>
