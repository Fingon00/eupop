package ootie.service.emoji;

import java.text.Normalizer;
import java.util.Arrays;
import java.util.Locale;
import javax.annotation.Nullable;

public enum RealmEmojis implements OotieEmoji {
    aceh("Aceh"),
    adal("Adal"),
    ajam("Ajam"),
    ajuuraan("Ajuuraan"),
    albania("Albania"),
    algiers("Algiers"),
    aq_qoyunlu("Aq Qoyunlu"),
    aragon("Aragon"),
    athens("Athens"),
    augsburg("Augsburg"),
    austria("Austria"),
    ava("Ava"),
    ayutthaya("Ayutthaya"),
    aztec("Aztec"),
    baluchistan("Baluchistan"),
    banten("Banten"),
    basra("Basra"),
    bavaria("Bavaria"),
    beloozero("Beloozero"),
    bengal("Bengal"),
    benin("Benin"),
    bijapur("Bijapur"),
    bitlis("Bitlis"),
    bohemia("Bohemia"),
    bosnia("Bosnia"),
    brabant("Brabant"),
    bran_prussia("Bran.-Prussia"),
    brandenburg("Brandenburg"),
    bremen("Bremen"),
    brittany("Brittany"),
    brunei("Brunei"),
    brunswick("Brunswick"),
    bukhara("Bukhara"),
    burgundy("Burgundy"),
    byzantium("Byzantium"),
    c_africa("C. Africa"),
    c_america("C. America"),
    candar("Candar"),
    castile("Castile"),
    chagatai("Chagatai"),
    circassia("Circassia"),
    cleves("Cleves"),
    cologne("Cologne"),
    crimea("Crimea"),
    croatia("Croatia"),
    cyprus("Cyprus"),
    delhi("Delhi"),
    demak("Demak"),
    denmark("Denmark"),
    desmond("Desmond"),
    djerid("Djerid"),
    england("England"),
    ethiopia("Ethiopia"),
    fars("Fars"),
    ferrara("Ferrara"),
    flanders("Flanders"),
    florence("Florence"),
    france("France"),
    frankfurt("Frankfurt"),
    friesland("Friesland"),
    fulo("Fulo"),
    gazikumukh("Gazikumukh"),
    gelre("Gelre"),
    genoa("Genoa"),
    georgia("Georgia"),
    granada("Granada"),
    great_horde("Great Horde"),
    gujarat("Gujarat"),
    hamburg("Hamburg"),
    hejaz("Hejaz"),
    holland("Holland"),
    holstein("Holstein"),
    hormuz("Hormuz"),
    hungary("Hungary"),
    imereti("Imereti"),
    inca("Inca"),
    japan("Japan"),
    jenne("Jenne"),
    kanem_bornu("Kanem Bornu"),
    karaman("Karaman"),
    katsina("Katsina"),
    kazakh("Kazakh"),
    kazan("Kazan"),
    khiva("Khiva"),
    kilwa("Kilwa"),
    knights("Knights"),
    kongo("Kongo"),
    korea("Korea"),
    kurland("Kurland"),
    leinster("Leinster"),
    liege("Liege"),
    lithuania("Lithuania"),
    livonian_ord("Livonian Ord."),
    lorraine("Lorraine"),
    lubeck("L\u00fcbeck"),
    madagascar("Madagascar"),
    magdeburg("Magdeburg"),
    mainz("Mainz"),
    majapahit("Majapahit"),
    malacca("Malacca"),
    mali("Mali"),
    mamluks("Mamluks"),
    manchu("Manchu"),
    mantua("Mantua"),
    mazovia("Mazovia"),
    mecklenburg("Mecklenburg"),
    milan("Milan"),
    ming("Ming"),
    moldavia("Moldavia"),
    mongolia("Mongolia"),
    morocco("Morocco"),
    mughals("Mughals"),
    muscovy("Muscovy"),
    mushasha("Mushasha"),
    mutapa("Mutapa"),
    munster("M\u00fcnster"),
    najd("Najd"),
    naples("Naples"),
    navarra("Navarra"),
    naxos("Naxos"),
    netherlands("Netherlands"),
    nogai("Nogai"),
    norway("Norway"),
    novgorod("Novgorod"),
    nuremberg("Nuremberg"),
    odoyev("Odoyev"),
    oirat("Oirat"),
    ottomans("Ottomans"),
    papal_st("Papal St."),
    parma("Parma"),
    pasai("Pasai"),
    perm("Perm"),
    persia("Persia"),
    poland("Poland"),
    polish_lith_c("Polish-Lith. C."),
    pomerania("Pomerania"),
    portugal("Portugal"),
    provence("Provence"),
    pskov("Pskov"),
    qara_qoyunlu("Qara Qoyunlu"),
    ragusa("Ragusa"),
    ramazan("Ramazan"),
    riga("Riga"),
    russia("Russia"),
    ryazan("Ryazan"),
    salzburg("Salzburg"),
    savoy("Savoy"),
    saxony("Saxony"),
    scotland("Scotland"),
    serbia("Serbia"),
    shirvan("Shirvan"),
    siena("Siena"),
    silesia("Silesia"),
    songhai("Songhai"),
    spain("Spain"),
    stettin("Stettin"),
    sweden("Sweden"),
    switzerland("Switzerland"),
    taungu("Taungu"),
    teutonic_o("Teutonic O."),
    the_palatinate("The Palatinate"),
    timbuktu("Timbuktu"),
    timurids("Timurids"),
    tlemcen("Tlemcen"),
    transoxiana("Transoxiana"),
    transylvania("Transylvania"),
    trebizond("Trebizond"),
    trier("Trier"),
    tripoli("Tripoli"),
    tunis("Tunis"),
    tuscany("Tuscany"),
    tver("Tver"),
    tyrone("Tyrone"),
    ulm("Ulm"),
    uzbek("Uzbek"),
    venice("Venice"),
    vijayanagar("Vijayanagar"),
    wallachia("Wallachia"),
    warsangali("Warsangali"),
    wolgast("Wolgast"),
    yarkand("Yarkand"),
    yaroslavl("Yaroslavl"),
    yemen("Yemen"),
    zaporozhie("Zaporozhie");

    private final String imageName;

    RealmEmojis(String imageName) {
        this.imageName = imageName;
    }

    public static RealmEmojis fromImageName(String imageName) {
        return Arrays.stream(values())
                .filter(realmEmoji -> realmEmoji.imageName.equals(imageName))
                .findFirst()
                .orElseThrow(() -> new IllegalArgumentException("No realm emoji for image: " + imageName));
    }

    @Nullable
    public static RealmEmojis findByRealmName(@Nullable String realmName) {
        if (realmName == null) return null;
        String normalizedName = normalizeName(realmName);
        return switch (normalizedName) {
            case "brandenburg_prussia" -> bran_prussia;
            case "central_africa" -> c_africa;
            case "central_america" -> c_america;
            case "kazakhs" -> kazakh;
            case "livonian_order" -> livonian_ord;
            case "papal_states" -> papal_st;
            case "polish_lithuanian_commonwealth" -> polish_lith_c;
            case "teutonic_order" -> teutonic_o;
            default ->
                Arrays.stream(values())
                        .filter(realmEmoji -> realmEmoji.name().equals(normalizedName))
                        .findFirst()
                        .orElse(null);
        };
    }

    private static String normalizeName(String name) {
        return Normalizer.normalize(name, Normalizer.Form.NFKD)
                .toLowerCase(Locale.ROOT)
                .replaceAll("\\p{M}+", "")
                .replaceAll("[^a-z0-9]+", "_")
                .replaceAll("^_+|_+$", "");
    }

    @Override
    public String toString() {
        return emojiString();
    }
}
