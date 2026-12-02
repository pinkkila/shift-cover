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

## Ongelma

Säännöllisen kotisiivouksen lupaus on vakiosiivooja: sama siivooja joka kerta. Kun siivooja ilmoittaa aamulla
sairastuneensa, työnjohtajalla on vähän aikaa järjestää hänen päivänsä käynnit, ja pidempi poissaolo koskee useaa
päivää. Jokaiselle käynnille tarvitaan tuuraaja, jolla on aikaa, joka ehtii paikalle edellisestä kohteesta, jolle
kohde sopii (esimerkiksi koira ja työrajoitus) ja jonka työpäivä ei veny liian pitkäksi, ja mieluiten joku, joka on
käynyt asiakkaalla ennenkin. Jos ketään ei löydy, käynti siirretään toiseen aikaan tai viimeisenä keinona perutaan.
Lopuksi jokaiselle asiakkaalle pitää kertoa muutoksesta.

ShiftCover tekee tästä ohjatun työnkulun, joka toimii myös puhelimella, koska sairastumisilmoitus tulee usein ennen
kuin työnjohtaja on koneen ääressä. Demon tavallinen työnkulku on käynnin siirto toiseen aikaan asiakkaan pyynnöstä,
ja poikkeustilanne on siivoojan poissaolo. Siirto on molemmissa sama toiminto samoine sääntöineen.

## Tärkeimmät valinnat

Kirjasin näistä valinnoista perustelut ja hylätyt vaihtoehdot ADR:iin (englanniksi):

- [Spring Data JDBC ja SQL-kyselyt JPA:n sijaan](docs/adr/0001-spring-data-jdbc-instead-of-jpa.md): aggregaatit
  tallennetaan Spring Data JDBC:llä, ja näkymät luetaan suoraan SQL:llä. Ei laiskaa latausta eikä piilotettuja
  kyselyjä.
- [Tietokannan turvaverkot](docs/adr/0002-database-safety-nets.md): Postgresin poissulkemisrajoitteet (exclusion
  constraints) estävät päällekkäiset käynnit ja poissaolot myös silloin, kun kaksi työnjohtajaa toimii yhtä aikaa.
  Optimistinen lukitus estää muutoksen vanhentuneelta näytöltä, ja muutos ja sen muutoslokimerkintä tallennetaan
  samassa transaktiossa.
- [Tuuraajien järjestys yhteisten sääntöjen päällä](docs/adr/0003-substitute-ranking-on-shared-rules.md): ehdotukset,
  vapaat ajat, tallennuksen tarkistus ja demodatan luonti käyttävät samaa sääntökoodia, joten ehdotettua tuuraajaa ei
  koskaan hylätä säännön takia. Matka-aika on yksinkertainen ja testattava arvio.
- [Yksi jaettu demo, joka luodaan suhteessa tähän päivään](docs/adr/0004-shared-demo-relative-to-today.md): demo
  toimii minä päivänä ja mihin aikaan tahansa. Tiedot luodaan uudelleen joka yö, ja "mennyt" tarkoittaa mennyttä
  päivää, ei kellonaikaa.
- [Asiakasviesti luonnoksena](docs/adr/0005-drafted-customer-messages.md): järjestelmä kirjoittaa viestin, ja
  työnjohtaja lähettää sen. ADR kertoo myös, miten lähetys lisättäisiin luotettavasti.
- Ilman ADR:ää: yksi Docker-image, jossa Spring Boot tarjoaa myös käyttöliittymän, joten CORSia ei tarvita. Vite
  Next.js:n sijaan, koska kyse on sisäisestä työkalusta, jonka taustalla on Spring-rajapinta: hakukoneoptimointia ja
  palvelinrenderöintiä ei tarvita.

Kaikki päätökset perusteluineen ovat suunnitelmissa: [docs/plans/](docs/plans/) (englanniksi).
