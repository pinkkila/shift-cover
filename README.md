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

## Testaus

GitHub Actions ajaa backendin ja frontendin testit jokaisessa pushissa, ja `main`-haaran image julkaistaan vasta, kun
molemmat menevät läpi.

- **Säännöt ilman Springiä:** aikataulusäännöt, tuuraajien järjestys, vapaiden aikojen haku, matka-aika ja
  asiakasviestit ovat puhtaita funktioita, joten yksikkötestit tarkistavat rajat minuutin tarkkuudella. Aika tulee
  injektoidusta `Clock`ista: testit siirtävät kelloa eivätkä koskaan odota.
- **Demodata:** kun jokainen siivooja on vuorollaan poissa, 75–90 %:lle hänen käynneistään löytyy tuuraaja ja
  vähintään 30 %:lle kaksi tai useampi. Generaattorin tiedot läpäisevät tietokannan rajoitteet ja aikataulusäännöt
  viikon jokaisena päivänä, ja `DemoScenarioTests` käy Ainon esimerkin läpi API:n kautta tiistaina klo 16 ja
  lauantaina.
- **Tietokanta:** repository- ja kyselytestit ajetaan oikeaa PostgreSQL 18:aa vasten (Testcontainers), myös
  rajoitteet: päällekkäinen käynti hylätään, peräkkäinen sallitaan.
- **API:** integraatiotestit kulkevat HTTP:n kautta: 409- ja 422-vastaukset, muutos ja sen muutoslokimerkintä samassa
  transaktiossa, ja tietokannan turvaverkko yksinään, kun säännöt on korvattu kaiken sallivalla tyngällä.
- **Virheenkäsittely:** jokainen virhe on ProblemDetail, eikä vastaukseen päädy luokkien nimiä, SQL:ää tai syötettyä
  arvoa. 500-virheen virhetunnus on sama kuin lokirivin pyyntötunniste.
- **Frontend (Vitest):** API-vastausten ja virheiden jäsentäminen, URL-tila (Takaisin-painike sulkee dialogin),
  vihjeen tekstit, lomakkeiden validointi ja ESLint-sääntö, joka kieltää `dangerouslySetInnerHTML`:n.
- **E2E (Playwright):** molemmat työnkulut sekä työpöydän leveydellä että 375 px:n puhelimella.

```sh
# backend/
./gradlew test                         # tarvitsee käynnissä olevan Dockerin (Testcontainers)

# frontend/
pnpm test                              # Vitest
pnpm exec playwright install chromium  # kerran
pnpm test:e2e                          # käynnistää itse backendin (bootTestRun) ja Viten
E2E_BASE_URL=http://localhost:8080 pnpm test:e2e   # docker compose up -ympäristöä vasten
```

E2E-testit nollaavat demon jokaisen testin alussa, joten niitä ei koskaan ajeta julkaistua demoa vasten. Julkaisun
tarkistan käsin [manuaalisella testilistalla](#manuaalinen-testilista).

## Keskeneräistä ja jatkokehitys

**Keskeneräistä:** suunnitelman lisätavoitteet, joita en ole vielä tehnyt.

- Virhetyyppien ohjesivut: jokaisen virhevastauksen `type` osoittaa sivulle
  `https://shift-cover.pinkkila.com/problems/{slug}`, mutta sivuja ei vielä ole, joten osoite palauttaa 404:n.
- Tuotannon lokit rakenteisena JSONina. Nyt ne ovat tekstiä, ja jokaisella rivillä on pyynnön tunniste.
- Testi, joka varmistaa, ettei asiakkaan nimi päädy lokiin.
- Testi, jossa kaksi pyyntöä varaa saman siivoojan oikeasti samaan aikaan. Tietokannan turvaverkon testaa jo
  deterministinen testi (ks. ADR 0002).
- E2E-testit CI:ssä Docker Composea vasten. Nyt ne ajetaan paikallisesti.

**Rajattu tietoisesti pois:**

- kirjautuminen ja roolit, pyyntöjen rajoittaminen (rate limiting) ja palkanlaskenta;
- viestien todellinen lähetys asiakkaille (ks. ADR 0005);
- sopimusten ja toistosääntöjen muokkaus, myös vakiosiivoojan vaihto, jolla yli 14 päivän poissaolo hoidettaisiin;
- käyntien luonti käsin (jokainen käynti tulee sopimuksesta) ja ilmoitetun poissaolon peruminen tai lyhentäminen;
- työparit, avainten noutaminen ja kartta- tai reitityspalvelu.

**Seuraavaksi** tekisin viestien lähetyksen outboxin kautta (ADR 0005), käyntien luonnin sopimuksista ajastetulla
työllä, säännön, joka estää jo alkaneiden käyntien muuttamisen, ja kirjautumisen, jotta muutosloki kertoo, kuka
muutoksen teki.

## Käynnistysohje

**Demo omalla koneella** tarvitsee vain Dockerin ja Docker Composen:

```sh
git clone https://github.com/pinkkila/shift-cover.git
cd shift-cover
docker compose up
```

Avaa http://localhost:8080. Ensimmäinen käynnistys rakentaa imagen, mikä kestää muutaman minuutin. Pysäytä
komennolla `docker compose down`.

**Kehitykseen** tarvitaan:

- JDK 25. Gradle etsii sen tavallisista asennuspaikoista, mutta ei lataa sitä itse.
- Docker käynnissä: kehityksen Postgres ja testien Testcontainers käyttävät sitä.
- Node 26 ja pnpm Corepackin kautta. Node 25:stä alkaen Corepack ei tule Noden mukana, joten se asennetaan
  erikseen; Corepack ottaa pnpm:n version `package.json`:n `packageManager`-kentästä ja kysyy ensimmäisellä kerralla
  luvan ladata sen:

  ```sh
  npm install --global corepack@0.36.0 && corepack enable
  ```

```sh
# backend/
./gradlew bootRun       # käynnistää myös Postgresin (backend/compose.yaml) Docker Composella
./gradlew bootTestRun   # tai: kertakäyttöinen tietokanta Testcontainersilla

# frontend/
pnpm install
pnpm dev                # http://localhost:5173, joka välittää /api-kutsut backendille
```

---

## Koodin rakenne

Backend on jaettu paketteihin toiminnon mukaan (`backend/src/main/java/com/pinkkila/backend/`):

- [`scheduling`][scheduling] on sovelluksen ydin: aikataulusäännöt (`ScheduleRules`), tuuraajien järjestys
  (`SubstituteRanker`), vapaiden aikojen haku (`SlotFinder`) ja matka-aika (`TravelTime`). Kaikki ovat puhtaita
  funktioita ilman Springiä ja tietokantaa.
- [`visit`][visit]: käynnin toiminnot (`VisitService`: tuuraaja, siirto ja peruminen), niiden tarkistukset ja
  asiakasviestit.
- [`absence`][absence]: poissaolon ilmoittaminen.
- [`dayboard`][dayboard]: päivänäkymän ja avointen käyntien SQL-kyselyt.
- [`audit`][audit]: muutosloki.
- [`cleaner`][cleaner] ja [`customer`][customer]: siivoojat sekä asiakkaat sopimuksineen.
- [`demo`][demo]: demodatan luonti suhteessa tähän päivään, Ainon esimerkkipäivä ja nollaus.
- [`shared`][shared]: kello (`ClockConfig`) ja yhteiset luokat. `shared.web`: virheluettelo (`ProblemType`),
  virheenkäsittely ja pyyntötunniste.
- Tietokannan skeema: [`V1__schema.sql`][schema].

Frontend (`frontend/src/`):

- [`api`][api]: `apiFetch`, API-vastausten Zod-skeemat ja TanStack Query -kyselyt.
- [`board`][board]: päivänäkymä (aikajana koneella, lista puhelimella), avoimet käynnit ja vihje.
- [`visit`][fe-visit], [`absence`][fe-absence], [`log`][fe-log] ja [`demo`][fe-demo]: käynti- ja viestidialogi,
  poissaolodialogi, muutosloki ja demon nollaus.
- [`lib`][lib]: URL-tila (Takaisin-painike), virheiden tekstit ja päivämäärät.
- [`components/ui`][ui]: shadcn/ui-komponentit.

Muut: E2E-testit kansiossa [`frontend/e2e`][e2e], image [`Dockerfile`][dockerfile], paikallinen käynnistys
[`compose.yaml`][compose], tuotanto [`deploy/`][deploy], CI [`.github/workflows/ci.yml`][ci] sekä ADR:t, suunnitelmat
ja kuvat [`docs/`][docs].

[scheduling]: backend/src/main/java/com/pinkkila/backend/scheduling/
[visit]: backend/src/main/java/com/pinkkila/backend/visit/
[absence]: backend/src/main/java/com/pinkkila/backend/absence/
[dayboard]: backend/src/main/java/com/pinkkila/backend/dayboard/
[audit]: backend/src/main/java/com/pinkkila/backend/audit/
[cleaner]: backend/src/main/java/com/pinkkila/backend/cleaner/
[customer]: backend/src/main/java/com/pinkkila/backend/customer/
[demo]: backend/src/main/java/com/pinkkila/backend/demo/
[shared]: backend/src/main/java/com/pinkkila/backend/shared/
[schema]: backend/src/main/resources/db/migration/V1__schema.sql
[api]: frontend/src/api/
[board]: frontend/src/board/
[fe-visit]: frontend/src/visit/
[fe-absence]: frontend/src/absence/
[fe-log]: frontend/src/log/
[fe-demo]: frontend/src/demo/
[lib]: frontend/src/lib/
[ui]: frontend/src/components/ui/
[e2e]: frontend/e2e/
[dockerfile]: Dockerfile
[compose]: compose.yaml
[deploy]: deploy/
[ci]: .github/workflows/ci.yml
[docs]: docs/

## Virheenkäsittely, lokitus ja validointi

- **Jokainen virhe on ProblemDetail** (RFC 9457): `type`, `title`, `status` ja `detail` sekä `code`, jonka mukaan
  käyttöliittymä valitsee suomenkielisen viestin, ja `errorId`. Kaikki tulevat yhdestä luettelosta (`ProblemType`),
  joten ne vastaavat aina toisiaan. Validointivirheessä on `errors[]` kenttäkohtaisine viesteineen ja
  sääntörikkeessä (422) `violations[]` samoilla koodeilla kuin tuuraajaehdotusten esteissä.
- **Mitään ei vuoda:** `detail` on aina oma tekstimme. Vastaukseen ei päädy poikkeuksen viestiä, luokkien nimiä,
  SQL:ää, rajoitteiden nimiä eikä syötettyä arvoa, ja 500-virheessä on vain "Odottamaton virhe. Virhetunnus: …".
  Ohjaimet palauttavat vain DTO-luokkia, eivät koskaan aggregaatteja.
- **Pyyntötunniste yhdistää virheen lokiin:** jokainen pyyntö saa tunnisteen (saapuva `X-Request-Id` kelpaa, jos se on
  muodoltaan turvallinen), ja se on pyynnön jokaisella lokirivillä. Sama tunniste on virheen `errorId`, jonka
  käyttöliittymä näyttää 500-virheessä ("Virhetunnus: …").
- **Lokit:** liiketapahtumat INFO-tasolla pelkin tunnistein (`absence.reported absenceId=12 cleanerId=3 days=1
  affectedVisits=4`), odotetut asiakasvirheet DEBUG-tasolla, tietokannan kiinni ottama kilpatilanne WARN-tasolla ja
  500-virheet ERROR-tasolla pinojälkineen. Lokiin ei kirjoiteta nimiä, osoitteita, puhelinnumeroita, viestejä,
  pyyntöjen sisältöä eikä poissaolon tyyppiä.
- **Validointi kolmessa kerroksessa:** (1) pyynnöt Bean Validationilla suomenkielisin viestein, ja tuntematon kenttä
  on virhe; (2) liiketoimintasäännöt palvelussa injektoidulla kellolla; (3) tietokannan `NOT NULL`-, viite-, `CHECK`-
  ja poissulkemisrajoitteet viimeisenä puolustuslinjana.
- **Frontendin validointi on käytettävyyttä, ei tietoturvaa:** Zod-skeemat toistavat palvelimen säännöt nopeaa
  palautetta varten, mutta palvelin tarkistaa kaiken uudelleen. Myös API-vastaukset jäsennetään Zodilla, joten
  odottamaton muoto näkyy virheilmoituksena eikä kaada näkymää. React näyttää tekstin aina tekstinä,
  `dangerouslySetInnerHTML` on kielletty ESLint-säännöllä, ja tuotannossa CSP sallii skriptit vain omalta
  palvelimelta.

## Tietosuoja

Demossa on vain kuviteltuja tietoja, mutta tein sen niin kuin oikean järjestelmän, joka käsittelee työntekijöiden ja
asiakkaiden tietoja:

- **Ei diagnooseja.** Jo tieto siitä, että työntekijä on sairauslomalla, on terveystieto, ja laki yksityisyyden
  suojasta työelämässä sallii työnantajan käsitellä terveystietoja vain tiettyihin tarkoituksiin, kuten sairausajan
  palkan maksamiseen. Siksi järjestelmä tallentaa vain poissaolon tyypin eikä koskaan vapaata tekstiä: vapaaseen
  kenttään kirjoitettaisiin pian "flunssa" tai "selkä kipeä". Lomakkeessa lukee: "Syytä ei kysytä, eikä tyyppiä
  näytetä päivänäkymässä."
- **"Poissa" kaikille tyypeille,** myös lomalle. Jos loma näkyisi lomana, muut poissaolot paljastuisivat
  terveyteen liittyviksi. Muutoslokikaan ei kerro tyyppiä.
- **Tilapäinen hoitovapaa** eikä "lapsen sairaus": termi nimeää vapaan, ei lapsen sairautta.
- **Työrajoitukset allergioiden sijaan:** järjestelmä tietää "Ei koirakohteita", ei syytä.
- **Asiakasviesti ei kerro syytä:** vakiosiivooja "on estynyt", ja viesteissä on vain etunimet.
- **Tietojen minimointi:** avaimista tallennetaan vain käsittelytapa, ei koskaan koodeja. Henkilötunnuksia ja
  sähköpostiosoitteita ei ole, asiakkaan huomautuksilla on pituusraja, eikä luonnosteltuja viestejä tallenneta.
  Asiakkaan puhelinnumero on vain muutoksen vastauksessa viestidialogia varten, ei päivänäkymässä, ja numerot ovat
  selvästi keksittyjä.
- **Lokeissa on tunnisteita, ei henkilötietoja.**

## Oletukset

En tunne työnjohdon todellista prosessia, joten tein nämä oletukset:

- "Mennyt" tarkoittaa mennyttä päivää, ei kellonaikaa, jotta demo toimii mihin aikaan tahansa. Oikea järjestelmä
  estäisi myös jo alkaneiden käyntien muuttamisen.
- Siivoojat hakevat tarvitsemansa avaimet työpäivän alussa, joten avainten noutoa ei mallinneta. Järjestelmä näyttää
  vain, missä avain on.
- Käynnillä on yksi siivooja; työpareja ei mallinneta.
- Poissaolo kestää enintään 14 päivää. Pidempi poissaolo vaihtaisi sopimuksen vakiosiivoojan, mikä on rajattu pois.
- Työpäivät ovat maanantaista perjantaihin, ja työajat ovat kello 8:n ja 17:n välillä. Ne sovitaan
  siivoojakohtaisesti: kokoaikaisilla 8–17, osa-aikaisilla 8–14 ja 11–17.
- Siivoojalla on noin kaksi käyntiä päivässä: vakioasiakkaita noin 1,5, ja kertasiivoukset, joita ei mallinneta,
  täyttävät loput. Kokoaikaisella on yksi ja osa-aikaisella kaksi arkipäivää ilman vakioasiakkaita, ja tämä vapaa
  kalenteriaika on tilaa tuuraukselle.
- Kahden käynnin välissä on aina matka-aika ja sen jälkeen puolen tunnin tauko, joka ei ole työaikaa.
- Matka-aika arvioidaan linnuntiestä: etäisyys kertaa 1,3 teiden vuoksi, nopeus 25 km/h ja 10 minuuttia pysäköintiin.
- Päivän enimmäistyöaikaan lasketaan käyntien väliset matkat mutta ei matkaa kotoa ensimmäiselle käynnille.
- Vakiokäynnit ovat viikoittain tai joka toinen viikko. Kuukausittaisia käyntejä ja kertasiivouksia ei mallinneta.
- Demossa on käyntejä kuudesta viikosta taaksepäin neljään viikkoon eteenpäin, joten kauempana olevat päivät ovat
  tyhjiä.
- Yksi jaettu demo kokeilijakohtaisten hiekkalaatikoiden sijaan.
