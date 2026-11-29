package sk.havrila.cvicime.teoria

/**
 * Teoretická časť appky. Obsah vychádza z rešerše meta-analýz (2017–2026),
 * ktorá prešla adversariálnym overením — a preto je pri každom článku poctivo
 * uvedené, či ide o dokázané zistenie alebo o prax trénerov bez štúdií.
 */
data class Clanok(
    val id: String,
    val emoji: String,
    val titulok: String,
    /** DOKAZANE / PRAX / ZMIESANE - zobrazuje sa ako štítok. */
    val zaklad: String,
    val perex: String,
    val telo: String,
)

object Teoria {

    const val DOKAZANE = "podložené štúdiami"
    const val PRAX = "prax trénerov"
    const val ZMIESANE = "čiastočne podložené"

    val clanky: List<Clanok> = listOf(
        Clanok(
            id = "prvy-mesiac",
            emoji = "🧠",
            titulok = "Prvé týždne rastie hlavne nervový systém",
            zaklad = DOKAZANE,
            perex = "Prečo ti čísla letia hore, ale zrkadlo mlčí.",
            telo = "V prvých týždňoch tréningu pochádza väčšina nárastu sily z nervového systému: " +
                "mozog sa učí zapájať viac svalových vlákien naraz, rýchlejšie a v lepšom poradí. " +
                "Sval rastie tiež — merateľné zväčšenie zachytia štúdie už po 3–4 týždňoch, len je " +
                "spočiatku malé (a časť skorého „zväčšenia\" je opuch po nezvyklej záťaži).\n\n" +
                "Praktický dôsledok: keď po dvoch týždňoch spravíš o štyri kliky viac, je to skutočný " +
                "pokrok — len zatiaľ je väčšinou v nervoch, nie v centimetroch. Preto ti appka v prvom " +
                "mesiaci ukazuje opakovania a výdrže, nie obvody. Zrkadlo príde, len neskôr než čísla.\n\n" +
                "Keď sa teda po pár týždňoch telo v zrkadle ešte nemení, neznamená to, že tréning " +
                "„nefunguje\". Funguje — sila ide prvá, viditeľný sval za ňou.",
        ),
        Clanok(
            id = "objem",
            emoji = "📦",
            titulok = "Objem: hlavný ovládač rastu",
            zaklad = DOKAZANE,
            perex = "Počet tvrdých sérií za týždeň rozhoduje viac než čokoľvek iné.",
            telo = "Najväčšia meta-regresia k tejto otázke (Pelland 2025; 67 štúdií, vyše 2000 ľudí) " +
                "ukazuje: rast svalu stúpa s počtom tvrdých sérií na partiu za týždeň — ale s klesajúcim " +
                "výnosom. Už ~4 série týždenne vyvolajú merateľný rast; okolo 8–12 sérií je výborné pásmo; " +
                "nad ~18 sérií pribúda už len málo a rastie únava.\n\n" +
                "Preto appka počíta týždenné série na každú partiu, štartuje nízko (8) a dvíha pomaly. " +
                "Séria sa počíta ako „tvrdá\", keď je dotiahnutá blízko zlyhania — nie rozcvičkové kolo. " +
                "Do týždenného objemu sa rátajú série zo silového bloku aj z kondičného kruhu a intenzívneho " +
                "kruhu; rozohriatie, mobilita a zručnosti nie.\n\n" +
                "Sila (na rozdiel od objemu svalu) reaguje viac na frekvenciu a blízkosť k maximálnej " +
                "záťaži než na hromadenie sérií — aj preto sú v pláne ťažšie variácie, nie nekonečné opakovania.",
        ),
        Clanok(
            id = "zlyhanie",
            emoji = "🛑",
            titulok = "Do zlyhania netreba",
            zaklad = DOKAZANE,
            perex = "„Ešte 1–2 v zálohe\" buduje rovnako — a zregeneruješ rýchlejšie.",
            telo = "Meta-analýzy porovnávajúce tréning do úplného zlyhania s tréningom tesne pred ním " +
                "nenašli pri sile žiadny rozdiel a pri raste svalu nanajvýš triviálny náskok zlyhania — " +
                "vykúpený výrazne dlhšou regeneráciou.\n\n" +
                "Preto sa ťa appka po sérii pýta „koľko si mal ešte v sebe?\". Cieľ v silovom bloku je " +
                "1–2 opakovania v zálohe. Do zlyhania choď nanajvýš občas pri poslednej sérii — nie preto, " +
                "že by to bolo lepšie, ale aby si vedel svoj strop odhadovať presnejšie.\n\n" +
                "Pozor na odhad: začiatočníci sa v rezerve mýlia priemerne o ~1 opakovanie. Preto je " +
                "hlavným signálom pre appku skutočný počet opakovaní a rezerva je len korekcia.",
        ),
        Clanok(
            id = "pauzy",
            emoji = "⏱️",
            titulok = "Pauzy, páry a kruh",
            zaklad = ZMIESANE,
            perex = "90 sekúnd stačí. A kým jeden sval oddychuje, druhý môže pracovať.",
            telo = "Do ~60 sekúnd je dôkaz jasný: príliš krátke pauzy zmenšujú výkon v ďalšej sérii " +
                "natoľko, že klesá celkový objem práce, a s ním aj rast. Nad ~90 sekúnd sa pre rast " +
                "svalu podľa meta-analýzy (Singer 2024) nič merateľné nepridá — dlhšia pauza pomáha " +
                "hlavne maximálnej sile trénovaných ľudí (Grgic 2018). Preto má Klasika pauzu 90 s " +
                "a len najťažšie stupne 2,5 minúty. Kratšiu pauzu sa dá dohnať jednou sériou navyše " +
                "(Longo 2022).\n\n" +
                "Páry (supersety): dva cviky na iné svaly, napríklad dipy a príťahy, sa striedajú " +
                "a pauza je až po oboch. Meta-analýza 19 štúdií (Zhang 2025) našla rovnakú silu aj " +
                "svaly ako pri klasike, len za kratší čas. Nefunguje to pri dvoch cvikoch na ten istý " +
                "sval (dipy + kliky) — tam objem klesá.\n\n" +
                "Intenzívny kruh bez pauzy zdvihne kondíciu (VO₂max ~+6 %) a trochu aj silu, najmä " +
                "začiatočníkom (Ramos-Campo 2021). Na maximálnu silu, svaly a zručnosti ako stojka " +
                "či L-sit je ale slabší — zručnosti sa učia na čerstvo, nikdy v kruhu. Rozumné je " +
                "najviac 2–3× do týždňa.",
        ),
        Clanok(
            id = "variacie",
            emoji = "🪜",
            titulok = "Progresia = ťažšia variácia, nie viac opakovaní",
            zaklad = ZMIESANE,
            perex = "Kliky vyrobili podobný sval ako ľahší bench press. Podmienka: rovnaká tvrdosť.",
            telo = "V priamom porovnaní (Kikuchi 2017) vyrobili kliky podobný prírastok svalu ako " +
                "tlak na lavičke: prsia +18,3 % vs +19,4 %, triceps +9,5 % vs +10,3 %. Pozor: bench " +
                "sa tam robil s ľahkou váhou (~40 % maxima) a do zlyhania, takže to neznamená, že kliky " +
                "nahradia ťažký bench. Rozhodujúca nebola pomôcka, ale blízkosť k zlyhaniu.\n\n" +
                "Háčik vlastnej váhy: sval rastie aj pri 30 a viac opakovaniach, ak ideš blízko " +
                "zlyhania — séria je ale dlhá, nepríjemná a maximálnu silu buduje slabšie. Praktickejšie " +
                "je posunúť sa na ťažšiu variáciu s menej opakovaniami — preto je celá " +
                "knižnica postavená ako rebríky stupňov a appka ťa posúva hore, keď splníš horný cieľ " +
                "opakovaní so zálohou.\n\n" +
                "Platí to aj naopak: keď stupeň nejde, klesnúť o stupeň nižšie nie je hanba, je to " +
                "presnejšie dávkovanie.",
        ),
        Clanok(
            id = "rozsah",
            emoji = "🤸",
            titulok = "Plný rozsah pohybu je aj tréning pohyblivosti",
            zaklad = ZMIESANE,
            perex = "Hlboký drep je zároveň tréning pohyblivosti.",
            telo = "Silový tréning cez plný rozsah pohybu podľa meta-analýz zväčšuje pohyblivosť " +
                "podobne ako strečing (Afonso 2021, Alizadeh 2023) — a k tomu pridáva silu. Štúdií je " +
                "zatiaľ menej a sú rôznorodé, takže ide skôr o „porovnateľne\" než o presné „rovnako\".\n\n" +
                "Preto hlboký drep, plné príťahy a kliky s plnou dráhou robia veľkú časť práce na " +
                "pohyblivosti. Mobilitný blok v appke pridáva cielene to, čo ti chýba k cieľom — ramená " +
                "pre stojku, zadná strana stehien pre L-sit, členky pre hlboký drep, zápästia pre oboje.\n\n" +
                "A pri lýtkach platí zvlášť: rast bol najväčší pri výponoch s hlbokým natiahnutím " +
                "v spodnej polohe — preto rebrík výponov stojí na schode, päta pod úrovňou špičky.",
        ),
        Clanok(
            id = "zrucnosti",
            emoji = "🎯",
            titulok = "Stojka a L-sit: prečo sú na začiatku tréningu",
            zaklad = PRAX,
            perex = "Zručnosť sa učí čerstvá hlava, nie unavená.",
            telo = "Poctivo: pre stojku ani L-sit neexistuje žiadna vedecká štúdia, ktorá by povedala, " +
                "koľko minút a ako často je optimálne. Všetky odporúčania pochádzajú z gymnastickej " +
                "praxe — tá sa ale desaťročia zhoduje na troch veciach:\n\n" +
                "1. Zručnosť sa trénuje na začiatku, kým si čerstvý. Unavené telo sa učí zlé vzory.\n" +
                "2. Nikdy do zlyhania. Pád zo stojky nič nenaučí; kontrolovaný zostup áno.\n" +
                "3. Radšej krátko a často než dlho a zriedka.\n\n" +
                "Preto má skill blok v pláne pevné miesto hneď po rozohriatí, malý objem a veľkú rezervu — " +
                "a nikdy sa neškrtá, ani keď máš len 15 minút. Je lacný na únavu a je to tvoj cieľ.\n\n" +
                "Pri meraní výdrží ešte jedna poctivosť: nevie sa, koľko sekúnd rozdielu je už skutočné " +
                "zlepšenie a koľko je len denné kolísanie. Appka preto pri výdržiach ukazuje trend, " +
                "nie víťazné vyhlásenia.",
        ),
        Clanok(
            id = "muscle-up",
            emoji = "💪",
            titulok = "Muscle-up má vstupnú bránu",
            zaklad = PRAX,
            perex = "Najprv ~10 príťahov a ~8 tlakov nad hrazdou. Skratka neexistuje.",
            telo = "Zhoda trénerov naprieč zdrojmi: pred prvým muscle-upom treba vedieť zhruba " +
                "10–12 čistých príťahov, 8–10 tlakových opakovaní (dipy alebo ich náhrada) a mať " +
                "kontrolu nad falošným úchopom.\n\n" +
                "Nie je to byrokracia — prechod cez hrazdu je najnamáhavejší bod celého pohybu " +
                "a slabé príťahy sa tam prejavia trhaním, kmitaním a preťaženými lakťami.\n\n" +
                "Appka tieto čísla priamo netestuje. Rebrík muscle-upu je ale rozložený na stupne " +
                "(falošný úchop, vysoké a výbušné príťahy, podpor, negatívy), takže striktný muscle-up " +
                "príde na rad až po nich. Na obrazovke Pokrok vidíš, ktorý z rebríkov, ktoré k nemu " +
                "vedú (rebrík muscle-upu, príťahy, vis), je najďalej.",
        ),
        Clanok(
            id = "denna-doba",
            emoji = "🌗",
            titulok = "Sila kolíše počas dňa",
            zaklad = DOKAZANE,
            perex = "Preto sa retest robí v rovnakú dennú dobu ako prvý test.",
            telo = "Okamžitý výkon je podvečer prirodzene o niečo vyšší než ráno — telesná teplota aj " +
                "nervový systém majú denný rytmus. Na dlhodobý prírastok sily a svalu však čas tréningu " +
                "podľa meta-analýz merateľne nevplýva; adaptácia je skôr špecifická na čas: kto trénuje " +
                "ráno, dvíha hlavne rannú silu.\n\n" +
                "Praktické dôsledky:\n" +
                "1. Podvečer sa ti môže cvičiť o niečo ľahšie, ale pre výsledky je dôležitejšie cvičiť " +
                "vtedy, keď to reálne zvládaš pravidelne. S tromi deťmi podľa toho neplánuj život.\n" +
                "2. Dôležitejšie: retest maximálok rob v podobnú dennú dobu ako prvý test. Test ráno " +
                "a retest večer ukáže „pokrok\", ktorý je len kolísanie počas dňa. Appka si čas testu " +
                "pamätá a upozorní ťa, keby si sa meral v inú dobu.",
        ),
        Clanok(
            id = "bielkoviny",
            emoji = "🍳",
            titulok = "Bielkoviny: jedno číslo stačí",
            zaklad = DOKAZANE,
            perex = "1,6–2,2 g na kilo váhy denne. Viac už nič nepridá.",
            telo = "Meta-analýza 49 štúdií (Morton 2018): prírastok svalu rastie s príjmom bielkovín " +
                "len po hranicu ~1,6 g na kilogram telesnej váhy denne (horný odhad 2,2 g/kg). " +
                "Nad tým už nič nepribúda.\n\n" +
                "Načasovanie, „anabolické okno\" po tréningu ani presné rozdelenie do jedál nemajú " +
                "podľa dôkazov podstatný význam — rozhoduje denný súčet.\n\n" +
                "Preto appka nerieši jedálniček: ukazuje jedno číslo vypočítané z tvojej váhy a jedno " +
                "ťuknutie denne, či si ho zhruba trafil. Orientačne: 100 g tvarohu ~12 g, vajce ~7 g, " +
                "100 g kuracích pŕs ~23 g, šošovica na tanieri ~15 g.",
        ),
        Clanok(
            id = "deload",
            emoji = "😮‍💨",
            titulok = "Deload nie je trest",
            zaklad = PRAX,
            perex = "Keď dva tréningy po sebe končíš na doraz, treba uhnúť.",
            telo = "Publikované číselné kritériá pre deload neexistujú — sami autori prehľadov píšu, " +
                "že kvalitný výskum chýba. Zhoda praxe ale je: keď výkon opakovane stagnuje alebo klesá " +
                "a série končia bez zálohy, telo nestíha regenerovať a ďalšie tlačenie situáciu zhoršuje.\n\n" +
                "Appka to sleduje jednoducho: dva tréningy po sebe, v ktorých väčšina silových sérií " +
                "skončila na doraz, spustia jeden ľahší tréning — pri každom silovom cviku o sériu menej, " +
                "cieľ nie nad základ, väčšia rezerva a bez kondičného bloku. Nie je to trest ani krok " +
                "späť — po odľahčení sa výkon zvyčajne vráti.\n\n" +
                "Rovnaká logika platí pre život s malými deťmi: po prebdenej noci je lepší krátky ľahký " +
                "tréning než hrdinský výkon, ktorý zaplatíš týždňom stagnácie.",
        ),
        Clanok(
            id = "deti",
            emoji = "🧒",
            titulok = "Deti: odmena nesmie byť sľúbená vopred",
            zaklad = ZMIESANE,
            perex = "Prečo ukazovateľ nikdy neukazuje, aké zviera sa odomkne.",
            telo = "Klasický experiment (Lepper 1973): škôlkarom, ktorí RADI kreslili, sľúbili diplom " +
                "za kreslenie. Po odovzdaní diplomov kreslili vo voľnej hre o polovicu menej než predtým — " +
                "odmena sľúbená vopred zabila radosť z činnosti. Tie isté deti, ktoré dostali diplom " +
                "NEČAKANE, kreslili ďalej rovnako rady.\n\n" +
                "Preto v rodinnom režime:\n" +
                "• pásik plnenia nikdy neukazuje, čo sa odomkne — zviera je prekvapenie,\n" +
                "• text pri odomknutí pomenúva, ČO dieťa dokázalo („prešiel si izbu ako medveď\"), " +
                "nie „vyhral si\",\n" +
                "• zviera sa nikdy neodoberá a deti sa nikdy neporovnávajú medzi sebou,\n" +
                "• najsilnejší motivátor si asi ty: deti aktívnych rodičov, ktorí sa hýbu s nimi, " +
                "bývajú aktívnejšie (súvis je dobre opísaný, príčinnosť menej istá).\n\n" +
                "Poctivo: Lepperov pokus je o kreslení, nie o pohybe, a ako presne fungujú zbierky či " +
                "zvieratká v cvičebných appkách pre deti, štúdie zatiaľ nevedia. Pravidlá vyššie sú " +
                "opatrné použitie toho, čo sa vie o motivácii.\n\n" +
                "A drž telefón v ruke ty. Obrazovka je odpaľovač cvičenia, nie zábava — WHO odporúča " +
                "deťom do 4 rokov najviac hodinu obrazovky denne.",
        ),
        Clanok(
            id = "navyk",
            emoji = "🔁",
            titulok = "Návyk drží kotva, nie vôľa",
            zaklad = ZMIESANE,
            perex = "„Keď uložím deti\" funguje lepšie než „o 20:00\".",
            telo = "Z výskumu zmeny správania vychádzajú ako najúčinnejšie tri veci: sledovanie vlastnej " +
                "aktivity (to robí appka za teba), spúšťač naviazaný na existujúcu rutinu (kotva) " +
                "a — najsilnejšie — riešenie prekážok namiesto pripomínania.\n\n" +
                "Kotva znamená: nie „cvičím o ôsmej\", ale „cvičím, keď uložím deti\". Rutina, ktorá " +
                "sa deje tak či tak, potiahne novú činnosť so sebou.\n\n" +
                "A keď vypadneš — čo sa pri troch deťoch stane — appka sa nepýta „prečo si zlyhal\", " +
                "ale „čo prekážalo\" a ponúkne menšiu verziu. Dva krátke tréningy sú viac než jeden " +
                "hrdinský plán, ktorý sa nikdy nestane. Pri sériách dní a odznakoch je dôkaz slabý: " +
                "dlhodobý prínos pre návyk sa nepotvrdil a pretrhnutá séria môže človeka skôr odradiť — " +
                "preto ich táto appka nemá.",
        ),
    )

    fun podla(id: String): Clanok? = clanky.firstOrNull { it.id == id }
}
