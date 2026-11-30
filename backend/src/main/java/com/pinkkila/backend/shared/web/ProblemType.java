package com.pinkkila.backend.shared.web;

import org.springframework.http.HttpStatus;

import java.net.URI;
import java.util.Locale;

/**
 * The error catalogue. Every error response is built from one of these, so its {@code type}, {@code code},
 * {@code status} and {@code title} always match. The description and what to do are for the
 * {@code /problems/{slug}} documentation pages.
 */
public enum ProblemType {

    VALIDATION_FAILED(HttpStatus.BAD_REQUEST, "Virheellinen pyyntö",
            "Pyynnön tiedot eivät läpäisseet tarkistusta: esimerkiksi pakollinen tieto puuttuu tai arvo on sallitun "
                    + "alueen ulkopuolella. Kenttäkohtaiset virheet ovat errors-listassa.",
            "Korjaa errors-listan kentät ja lähetä pyyntö uudelleen."),

    MALFORMED_REQUEST(HttpStatus.BAD_REQUEST, "Pyyntöä ei voitu lukea",
            "Pyyntö on väärin muotoiltu: JSON on rikki, siinä on tuntematon kenttä tai arvo, parametrin tyyppi on "
                    + "väärä tai pakollinen parametri puuttuu.",
            "Tarkista pyynnön muoto ja lähetä se uudelleen. Päivämäärät ovat muotoa VVVV-KK-PP."),

    NOT_FOUND(HttpStatus.NOT_FOUND, "Ei löytynyt",
            "Pyydettyä kohdetta tai osoitetta ei ole. Demon tiedot luodaan joka yö uudelleen, joten aiemmin haettu "
                    + "kohde voi olla poistunut.",
            "Hae tiedot uudelleen."),

    METHOD_NOT_ALLOWED(HttpStatus.METHOD_NOT_ALLOWED, "Metodi ei ole sallittu",
            "Osoite ei tue pyynnön HTTP-metodia. Sallitut metodit ovat vastauksen Allow-otsakkeessa.",
            "Käytä jotakin Allow-otsakkeen metodeista."),

    UNSUPPORTED_MEDIA_TYPE(HttpStatus.UNSUPPORTED_MEDIA_TYPE, "Sisältötyyppiä ei tueta",
            "Pyynnön rungon sisältötyyppiä ei tueta. Rajapinta ottaa vastaan vain JSONia.",
            "Lähetä runko JSON-muodossa ja Content-Type-otsakkeella application/json."),

    VERSION_CONFLICT(HttpStatus.CONFLICT, "Tilanne muuttui",
            "Käyntiä muutettiin sillä välin, kun tarkastelit sitä, joten pyynnön versio on vanhentunut.",
            "Päivitä tiedot ja ehdotukset ja tee muutos uudelleen."),

    ABSENCE_EXISTS(HttpStatus.CONFLICT, "Poissaolo on jo ilmoitettu",
            "Siivoojalle on jo ilmoitettu poissaolo, joka osuu osittain samoille päiville.",
            "Tarkista siivoojan poissaolot ja valitse päivät, joille ei ole poissaoloa."),

    SCHEDULE_CONFLICT(HttpStatus.CONFLICT, "Siivooja on jo varattu",
            "Siivoojalle ehdittiin juuri varata toinen käynti samaan aikaan, esimerkiksi toisen työnjohtajan "
                    + "samanaikaisella muutoksella.",
            "Päivitä ehdotukset ja valitse toinen tuuraaja tai aika."),

    DATA_CONFLICT(HttpStatus.CONFLICT, "Ristiriita tiedoissa",
            "Muutos olisi rikkonut tietojen eheyden, esimerkiksi viitannut tietoon, jota ei enää ole.",
            "Päivitä tiedot ja yritä uudelleen."),

    RULE_VIOLATION(HttpStatus.UNPROCESSABLE_CONTENT, "Muutos rikkoo sääntöä",
            "Muutos rikkoisi aikataulun säännön: esimerkiksi käynnit menisivät päällekkäin, työaika ylittyisi tai "
                    + "päivä on jo mennyt. Rikotut säännöt ovat violations-listassa.",
            "Valitse toinen tuuraaja tai aika violations-listan perusteella."),

    INTERNAL_ERROR(HttpStatus.INTERNAL_SERVER_ERROR, "Odottamaton virhe",
            "Palvelimella tapahtui odottamaton virhe. Sen tiedot on kirjattu lokiin virhetunnuksella (errorId).",
            "Yritä hetken kuluttua uudelleen. Jos virhe toistuu, ilmoita virhetunnus.");

    private static final String TYPE_BASE_URI = "https://shift-cover.pinkkila.com/problems/";

    private final HttpStatus status;
    private final String title;
    private final String description;
    private final String action;

    ProblemType(HttpStatus status, String title, String description, String action) {
        this.status = status;
        this.title = title;
        this.description = description;
        this.action = action;
    }

    /** Stable for the frontend to switch on: the enum name, e.g. {@code VERSION_CONFLICT}. */
    public String code() {
        return name();
    }

    /** The code in kebab-case, e.g. {@code version-conflict}. Derived, so it can never drift from the code. */
    public String slug() {
        return name().toLowerCase(Locale.ROOT).replace('_', '-');
    }

    /** The same base URI in every environment: the type names the kind of error, not the server that answered. */
    public URI typeUri() {
        return URI.create(TYPE_BASE_URI + slug());
    }

    public HttpStatus status() {
        return status;
    }

    public String title() {
        return title;
    }

    public String description() {
        return description;
    }

    /** What the client should do about it. */
    public String action() {
        return action;
    }

}
