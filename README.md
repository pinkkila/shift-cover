# shift-cover

Tämän projekti on tehtävän toteutus, jossa piti rakentaa selaimessa kokeiltava minidemo, joka helpottaa siivousyrityksen
vuorosuunnittelua tai päivittäistä työnjohtoa.

Toteutuksena valmistui demo, jossa työntekijän voi kirjata poissaolevaksi (esim. sairastapaus) ja jonka jälkeen
sovellus helpottaa työntekijän vuorojen uudelleen järjestelyä ehdottamalla mahdollisia sopivia tuuraajia tai seuraavaa
sopivaa aikaa. Demo kuvaa tilannetta aamulla, kun työvuorot eivät ole vielä alkaneet.

Kaikki demon käyttämä data on kuvitteellista.

**Demo:** https://shift-cover.pinkkila.com

[![Päivänäkymä Ainon sairauspoissaolon jälkeen: kolme hänen käynneistään on avoimina, yksi on jo annettu tuuraajalle, ja oikealla näkyvät avoimet käynnit.](docs/images/day-board.png)](https://shift-cover.pinkkila.com)

## Kokeile näin

1. Avaa [demo](https://shift-cover.pinkkila.com) ja paina **Aloita esimerkki**. Ainon sairauspoissaolo on valmiiksi
   täytetty: paina **Tallenna**, niin hänen neljä vuoroaan muuttuvat avoimiksi.
2. Paina avoimen käynnin **Etsi tuuraaja** painiketta tai puneiseksi merkittyä vuoroa. Sovellus näyttää mahdolliset
   tuuraajat listana järjestettynä tuuraajan sopivuuden mukaan. Valinnan jälkeen
   sovellus antaa ehdotuksen asiakkaalle lähetettävästä viestistä. Ainon käynnit näyttävät kukin eri tilanteen:
    1. tuuraaja jolle kohde on tuttu,
    2. ei sopivien tuuraajien joukossa on työntekijä, jolle aika sopisi, mutta esteenä on lemmikkirajoitus
    3. aika jota kukaan ei voi tuurata ja joka pitää siirtää
    4. ei sopivien tuuraajien joukossa on työntekijä, jolle aika sopisi, mutta esteenä on enimmäistyöajan ylittyminen
3. Bonuksena sovelluksessa voi siirtää mitä tahansa aikaa muuhun ajakohtaan painamalla vuoroa, joka avaa vuoron tiedot
   ja vuoron siirtämisvalikot.

Demo on jaettu ja kaikki yhtäaikaiset käyttäjät näkevät samat tiedot. Tiedot nollautuvat joka yö ja demon voi aloittaa
alusta **Nollaa
demo** -painikkeella. Demo toimii myös puhelimella:

<p>
  <img src="docs/images/phone-substitutes.png" width="300" alt="Avoin käynti puhelimella: tuuraajat järjestyksessä perusteluineen.">
  &nbsp;&nbsp;
  <img src="docs/images/phone-message.png" width="300" alt="Tuuraajan valinnan jälkeen asiakkaalle luonnosteltu viesti ja Kopioi viesti -painike.">
</p>

## Oletukset ja niiden vaikutus demo toimintaan

- Vakiokäynnit ovat viikoittain tai joka toinen viikko. Kuukausittaisia käyntejä ja kertasiivouksia ei mallinneta.
- Työpäivät ovat maanantaista perjantaihin. Työajat ovat kello 8:n ja 17:n välillä ja ne ovat työntekijäkohtaisia:
  kokoaikaisilla 8–17, osa-aikaisilla 8–14 ja 11–17.
- Käynnillä on yksi siivooja ja työpareja ei mallinneta.
- Työntekijät hakevat tarvitsemansa avaimet työpäivän alussa, joten avainten noutoa ei mallinneta. Järjestelmä näyttää
  vain, missä avain on.
- Työntekijällä on noin kaksi käyntiä päivässä (pois lukien Aino demon alussa).
- Kahden käynnin välissä on aina matka-aika ja sen jälkeen puolen tunnin tauko, joka ei ole työaikaa.
- Päivän enimmäistyöaikaan lasketaan käyntien väliset matkat, mutta ei matkaa kotoa ensimmäiselle käynnille.
- Matka-aika arvioidaan linnuntiestä: etäisyys kertaa 1,3 huomioiden tiet ja liikenne, nopeus 25 km/h ja 10 minuuttia
  pysäköintiin.
- Poissaolo kestää enintään 14 päivää.
- Demossa esiintyvä "Mennyt" tarkoittaa mennyttä päivää, ei kellonaikaa, jotta demo toimii mihin aikaan tahansa. Oikea
  järjestelmä
  käyttäisi tietysti oikeaa aikaa.
- Demossa on käyntejä kuudesta viikosta taaksepäin neljään viikkoon eteenpäin, joten kauempana olevat päivät ovat
  tyhjiä.

## Tärkeimmät valinnat

Valitsin itselleni tutuimmat teknologiat demon toteuttamiseen ja pyrin pitämään toiminnallisuuden rajattuna, mutta
myös toteuttaen hyviä käytänteitä kuten ProblemDetails, validointi, logitus, monitasoinen eheyden varmistaminen, jossa
tietokanta viimeinen suojaus ja tietosuojan ottaminen huomioon koko toteutuksessa.

Demo on toteutettu agenttisesti koodaamalla ja käyttämäni työkalut olivat Claude Code ja JetBrains Air.

Muutamia tarkempia teknisiin toteutuksiin liittyviä valintoja voi lukea: [docs/adr](docs/adr) (englanniksi).

## Testaus

GitHub Actions ajaa backendin ja frontendin testit jokaisessa pushissa, ja `main`-haarassa image julkaistaan vasta, kun
testit menevät läpi.

- **Säännöt:** aikataulusäännöt, tuuraajien järjestys, vapaiden aikojen haku, matka-aika ja
  asiakasviestit ovat puhtaita funktioita ja yksikkötestit tarkistavat rajat minuutin tarkkuudella. Aika tulee
  injektoidusta `Clock`ista: testit siirtävät kelloa eivätkä koskaan odota.
- **Demodata:** kun jokainen siivooja on vuorollaan poissa, 75–90 %:lle hänen käynneistään löytyy tuuraaja ja
  vähintään 30 %:lle kaksi tai useampi. Generaattorin tiedot läpäisevät tietokannan rajoitteet ja aikataulusäännöt
  viikon jokaisena päivänä. `DemoScenarioTests` käy Ainon esimerkin läpi API:n kautta.
- **Tietokanta:** repository- ja kyselytestit ajetaan oikeaa PostgreSQL 18:aa vasten (Testcontainers).
- **API:** integraatiotestit kulkevat HTTP:n kautta: 409- ja 422-vastaukset. Muutos ja sen muutoslokimerkintä samassa
  transaktiossa. Tietokannan turvaverkko testataan erikseen.
- **Virheenkäsittely:** jokainen virhe on ProblemDetail, eikä vastaukseen päädy luokkien nimiä, SQL:ää tai syötettyä
  arvoa. 500-virheen virhetunnus on sama kuin lokirivin pyyntötunniste.
- **Frontend (Vitest):** API-vastausten ja virheiden jäsentäminen, URL-tila (Takaisin-painike sulkee dialogin),
  vihjeen tekstit, lomakkeiden validointi ja ESLint-sääntö, joka kieltää `dangerouslySetInnerHTML`.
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

E2E-testit nollaavat demon jokaisen testin alussa, joten niitä ei koskaan ajeta julkaistua demoa vasten.

## Keskeneräistä ja jatkokehitys

**Keskeneräistä:** suunnitelman lisätavoitteet, joita en ole vielä tehnyt.

- Virhetyyppien ohjesivut: jokaisen virhevastauksen `type` osoittaa sivulle
  `https://shift-cover.pinkkila.com/problems/{slug}`, mutta sivuja ei vielä ole, joten osoite palauttaa 404:n.
- Tuotannon lokit rakenteisena JSONina. Nyt ne ovat tekstiä ja jokaisella rivillä on pyynnön tunniste.
- E2E-testit CI:ssä Docker Composea vasten. Nyt ne ajetaan paikallisesti.

**Rajattu tietoisesti pois:**

- kirjautuminen
- viestien todellinen lähetys asiakkaille (ks. ADR 0005)
- käyntien luonti käsin
- ilmoitetun poissaolon peruminen tai lyhentäminen
- työparit
- kartta- tai reitityspalvelu.

## Käynnistysohje

**Demo omalla koneella** Dockerin ja Docker Composen tulee olla asennettuna:

```sh
git clone https://github.com/pinkkila/shift-cover.git
cd shift-cover
docker compose up
```

Avaa http://localhost:8080.

Pysäytä komennolla `docker compose down`.

**Kehitykseen** tarvitaan:

- JDK 25.
- Docker tulee olla päällä, koska kehityksen Postgres ja testien Testcontainers tarvitsevat sen.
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
  (`SubstituteRanker`), vapaiden aikojen haku (`SlotFinder`) ja matka-aika (`TravelTime`). 
- [`visit`][visit]: käynnin toiminnot (`VisitService`: tuuraaja, siirto ja peruminen), niiden tarkistukset ja
  asiakasviestit.
- [`absence`][absence]: poissaolon ilmoittaminen.
- [`dayboard`][dayboard]: päivänäkymän ja avointen käyntien SQL-kyselyt.
- [`audit`][audit]: muutosloki.
- [`cleaner`][cleaner] ja [`customer`][customer]: työntekijät sekä asiakkaat sopimuksineen.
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

- **Jokainen virhe on ProblemDetail** (RFC 9457): `type`, `title`, `status` ja `detail` sekä `code` ja `errorId`. Kaikki
  tulevat yhdestä luettelosta (`ProblemType`),
  joten ne vastaavat aina toisiaan. Validointivirheessä on `errors[]` kenttäkohtaisine viesteineen ja
  sääntörikkeessä (422) `violations[]` samoilla koodeilla kuin tuuraajaehdotusten esteissä.
- **Tietoturvan huomioiminen:** `detail` on aina ennalta määritettyä tekstiä. Vastaukseen ei päädy poikkeuksen viestiä,
  luokkien nimiä,
  SQL:ää, rajoitteiden nimiä eikä syötettyä arvoa. 500-virheessä on "Odottamaton virhe. Virhetunnus: …".
  Controller-metodit palauttavat vain DTO-luokkia, eivät koskaan aggregaatteja.
- **Pyyntötunniste yhdistää virheen lokiin:** jokainen pyyntö saa tunnisteen (saapuva `X-Request-Id` kelpaa, jos se on
  muodoltaan turvallinen) ja se on pyynnön jokaisella lokirivillä. Sama tunniste on virheen `errorId`, jonka
  käyttöliittymä näyttää 500-virheessä ("Virhetunnus: …").
- **Lokit:** INFO-tasolla pelkin tunnistein (`absence.reported absenceId=12 cleanerId=3 days=1
  affectedVisits=4`), odotetut asiakasvirheet DEBUG-tasolla, tietokannan kiinniottama kilpatilanne WARN-tasolla ja
  500-virheet ERROR-tasolla.
- **Validointi kolmessa kerroksessa:** (1) pyynnöt Bean Validationilla suomenkielisin viestein. (2) bisneslogiikan
  sääntöjen noudattamisen tarkistus (3) tietokannan `NOT NULL`-, viite-, `CHECK`- ja poissulkemisrajoitteet viimeisenä
  puolustuslinjana.
- **Frontendin validointi on käytettävyyttä, ei tietoturvaa:** Zod-skeemat toistavat palvelimen säännöt nopeaa
  palautetta varten, mutta palvelin tarkistaa kaiken uudelleen. Myös API-vastaukset jäsennetään Zodilla, joten
  odottamaton muoto näkyy virheilmoituksena eikä kaada näkymää. React näyttää tekstin aina tekstinä,
  `dangerouslySetInnerHTML` on kielletty ESLint-säännöllä.

