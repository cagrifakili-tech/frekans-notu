package com.frekans.notu;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Set;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * Telsiz usullerine göre metin düzeltme ve konuşan tahmini (ICAO Doc 4444 Böl. 12, Annex 10 Cilt II usulleri).
 * Android'e bağlı değildir; masaüstünde de sınanır.
 */
final class Telsiz {
    // ---- Sözlük -------------------------------------------------------------------------------------------------
    private static Set<String> set(String s) { return new HashSet<>(Arrays.asList(s.trim().split("\\s+"))); }

    static final Set<String> NUM = set("zero one two three four five six seven eight nine niner ten eleven twelve hundred "
            + "thousand decimal point double triple oh tree fife");
    static final Set<String> ALFA = set("alpha alfa bravo charlie delta echo foxtrot golf hotel india juliett juliet kilo lima mike "
            + "november oscar papa quebec romeo sierra tango uniform victor whiskey whisky xray x-ray yankee zulu");
    /** Hava yolu ve uçak tipi çağrı adları (dünya geneli, sık duyulanlar). */
    static final Set<String> SIRKET = set("american delta united southwest jetblue skywest brickyard endeavor envoy republic frontier "
            + "alaska speedbird lufthansa klm turkish sunturk pegasus emirates qatari etihad ryanair easy easyjet swiss austrian csa fedex "
            + "ups cactus cessna citation skyhawk cherokee piper cirrus bonanza learjet gulfstream challenger falcon phenom giant "
            + "aeroflot finnair iberia vueling wizzair wizzer eurowings condor germanwings alitalia aegean olympic lot tarom shuttle "
            + "speedway cargolux singapore cathay qantas virgin saudia saudi egyptair elal korean asiana aircanada westjet jazz rouge "
            + "transat porter volaris aeromexico avianca latam copa kestrel oman gulf kuwaiti jetstar scandinavian norwegian norshuttle "
            + "skytravel travelservice lifeguard medevac helicopter piedmont blueridge airbaltic beeline topswiss airfrance dynasty "
            + "eva springbok ethiopian cedar jordanian thai malaysian indonesia ana japanair allegiant sunwing speedmark");
    private static final String UNITE = "tower|ground|approach|departure|departures|control|radar|delivery|center|centre|director|apron|"
            + "ramp|information|radio|arrival|precision|final|clearance|planning";
    private static final Set<String> UNIT = new HashSet<>(Arrays.asList(UNITE.split("\\|")));

    /** Kalıplarda geçen kelimeler. Bunlardan biri yazılmışsa yanlış sayılmaz, değiştirilmez. */
    static final Set<String> KELIME = set("a able abeam about above acknowledge active additional advise affirm affirmative after again "
            + "ahead air airborne aircraft airport airspace alert all alternate altimeter altitude amended an and any appears approach "
            + "approaching approved apron are area arrival as at atc avoid aware back backtrack base bay be before behind below better "
            + "between block boundary brakes braking break by bye call calling cancel cannot captain caution cavok center centre change "
            + "charts check circle circling circuit clear cleared clearance climb climbing closed closing cloud code come coming commence "
            + "company complete completed confirm conflict contact continue control controlled copied copy correct correction course "
            + "cross crossing cruise current day decision deck degrees delay delivery departing departure descend descending descent "
            + "destination details deviation direct direction discretion disregard distance dme do down downwind due during east eastbound "
            + "emergency engine enter established estimate estimated evening expect expected expedite expediting extend feet field "
            + "filed final fire first fix flight fly follow following for frequency friend from fuel further gate gear give giving glide go "
            + "going good gate ground gusting hand have heading heavy height held help hello hi high hold holding hour i ident identification "
            + "identified if ils immediate immediately in inbound increase information instructions intentions intercept intersection into is "
            + "it join joining just keep knots land landing last later leave leaving left less level lights limit line lined lining localizer "
            + "localiser long looking lost low lower maintain maintaining make mach may me message miles minimum minus minute minutes missed "
            + "monitor monitoring morning moving much my navigation ndb near need negative next night no normal north northbound not now number "
            + "observed occupied of off offset on only opposite or orbit other our out outbound outer over overtaking own parallel parking "
            + "pass passing pattern pilot plan please position possible preceding present pressure previous problem procedure proceed "
            + "published push pushback qfe qnh radar radial radio rate reach reached reaching read readback ready reason recleared "
            + "reduce reducing release released remain report reporting request requested requesting required rest restriction restrictions "
            + "resume resuming return revised right rnav roger roll rolling route runway rvr say second sector see separation sequence "
            + "service set short shortly sid side sight single sir slot slow slower south southbound space spacing speak speed squawk "
            + "squawking stand standard standby star start starting station still stop straight startup superior surface take takeoff taking "
            + "taxi taxiing taxiway tcas temperature terminal terminated terrain than thank thanks that the then there this threshold time "
            + "to today tower track traffic transition transmission transponder trouble turbulence turn turning type unable under unidentified "
            + "unknown until up us use vacate vacated vacating variable vector vectors vectoring verify vfr ifr via vicinity visibility visual vmc "
            + "vor wait waiting wake want warning was way we weather west westbound what when where which while will wilco wind with within "
            + "without wrong yes you your");
    /** Yanlış düzeltilirse anlamı tersine çevirebilecek kelimeler: asla tahminle yazılmaz. */
    static final Set<String> KRITIK = set("left right climb descend climbing descending cleared not negative affirm above below up down cancel "
            + "land landing takeoff take cross crossing short unable north south east west no before after stop go increase reduce first second "
            + "approved enter leave");

    /** Doc 4444 kalıplarının sabit kelimeli çekirdekleri. Bir kelimesi bozuk yazılmışsa buradan düzeltilir. */
    private static final String[][] KALIP = split(
            "monitor ground|monitor tower|monitor apron|monitor approach|monitor departure|monitor radar|monitor frequency|contact ground|"
            + "contact tower|contact approach|contact departure|contact delivery|contact radar|contact apron|contact director|contact center|"
            + "when vacated contact ground|when ready contact|stand by for|remain this frequency|frequency change approved|"
            + "line up and wait|line up runway|hold short of runway|hold short runway|holding short runway|holding short of runway|"
            + "holding point runway|taxi to holding point|taxi via taxiway|taxi to stand|taxi straight ahead|via taxiway|hold position|"
            + "report when ready for departure|ready for departure|ready for immediate departure|be ready for immediate departure|"
            + "runway vacated|report runway vacated|report vacated|report airborne|backtrack runway|backtrack approved|request backtrack|"
            + "request taxi|request start up|start up approved|request pushback|pushback approved|push and start approved|"
            + "push back and start|request push and start|giving way to|give way to|traffic in sight|runway in sight|field in sight|"
            + "negative contact|looking out|number one|number two|continue approach|report final|report long final|report base|report downwind|"
            + "extend downwind|make short approach|cleared to land|cleared touch and go|cleared for takeoff|cleared for take off|"
            + "cleared ils approach|cleared visual approach|report established|report established on localizer|established on localizer|"
            + "established on the localizer|established localizer|intercept localizer|intercept the localizer|going around|standard missed approach|"
            + "caution wake turbulence|wake turbulence|surface wind|wind calm|turn left heading|turn right heading|fly heading|"
            + "continue present heading|present heading|report heading|runway heading|continue runway heading|resume own navigation|"
            + "own navigation|when able proceed direct|proceed direct|climb flight level|descend flight level|climb to flight level|"
            + "descend to flight level|climb to altitude|descend to altitude|maintain flight level|report passing flight level|"
            + "report reaching|report leaving|when ready descend|when ready climb|expedite climb|expedite descent|until further advised|"
            + "expect further clearance|expect approach clearance|no delay expected|expected approach time|expect vectors|expect ils approach|"
            + "vectors for ils approach|vectors for visual approach|vectoring for ils approach|maintain present speed|minimum clean speed|"
            + "minimum approach speed|resume normal speed|no speed restrictions|no atc speed restrictions|speed at your discretion|"
            + "or greater|or less|radar contact|radar service terminated|identified|for identification|squawk ident|confirm squawk|"
            + "reset squawk|squawk standby|traffic information|opposite direction|same direction|crossing left to right|crossing right to left|"
            + "clear of conflict|clear of traffic|flight planned route|flight plan route|standard instrument departure|read back correct|"
            + "readback correct|say again|stand by|go ahead|good day|good morning|good afternoon|good evening|bye bye|"
            + "information received|with information|transition level|flight level|holding pattern|braking action|low altitude warning|"
            + "check altimeter setting|localizer established|own separation|maintain own separation|expedite taxi|expedite vacating|"
            + "taxi into position|give me a call|short final|long final|right base|left base|left downwind|right downwind");

    private static String[][] split(String s) {
        String[] a = s.split("\\|");
        String[][] r = new String[a.length][];
        for (int i = 0; i < a.length; i++) r[i] = a[i].split(" ");
        Arrays.sort(r, (x, y) -> y.length - x.length);       // uzun kalıp önce
        return r;
    }

    // ---- Düzeltme -----------------------------------------------------------------------------------------------
    static boolean num(String w) { return NUM.contains(w) || !w.isEmpty() && Character.isDigit(w.charAt(0)); }

    static final class Sonuc {
        String metin;          // düzeltilen kelimelerin sonunda * bulunur
        String asil;           // modelin yazdığı
        char kim = '?';        // A = ATC, P = pilot
        boolean emin;
        double puan;
        String cagri = "";
        String sade = "";      // kuralların baktığı sadeleştirilmiş metin
    }

    static String duzelt(String s) {
        String[] w = s.trim().split("\\s+"), o = w.clone();
        boolean[] fix = new boolean[w.length];
        for (String[] k : KALIP) {
            if (k.length < 2) continue;
            for (int i = 0; i + k.length <= w.length; i++) {
                int bad = -1, ok = 0;
                for (int j = 0; j < k.length; j++) {
                    if (fix[i + j]) { ok = -99; break; }
                    if (norm(w[i + j]).equals(k[j])) ok++; else bad = i + j;
                }
                if (ok != k.length - 1) continue;
                String got = norm(w[bad]), want = k[bad - i];
                if (got.length() < 3 || KRITIK.contains(want) || KRITIK.contains(got) || KELIME.contains(got) || num(got)
                        || ALFA.contains(got) || SIRKET.contains(got) || UNIT.contains(got)) continue;
                if (benzer(got, want) < (k.length > 2 ? 0.5 : 0.55)) continue;
                w[bad] = want; fix[bad] = true;
            }
        }
        StringBuilder b = new StringBuilder();
        for (int i = 0; i < w.length; i++) {
            if (i > 0) b.append(' ');
            b.append(w[i]);
            if (fix[i] && !w[i].equals(o[i])) b.append('*');
        }
        return b.toString();
    }

    private static String norm(String w) { return w.toLowerCase(Locale.ROOT).replaceAll("^[^a-z0-9]+|[^a-z0-9]+$", ""); }

    /** 1 = aynı, 0 = hiç benzemiyor (yazım uzaklığı). */
    static double benzer(String a, String b) {
        int[] p = new int[b.length() + 1];
        for (int j = 0; j < p.length; j++) p[j] = j;
        for (int i = 1; i <= a.length(); i++) {
            int d = p[0]; p[0] = i;
            for (int j = 1; j < p.length; j++) {
                int t = p[j];
                p[j] = Math.min(Math.min(p[j], p[j - 1]) + 1, d + (a.charAt(i - 1) == b.charAt(j - 1) ? 0 : 1));
                d = t;
            }
        }
        return 1.0 - (double) p[b.length()] / Math.max(a.length(), b.length());
    }

    // ---- Konuşan ------------------------------------------------------------------------------------------------
    private static final class Kural {
        final Pattern p; final double v;
        Kural(double v, String re) { this.v = v; p = Pattern.compile(re); }
    }
    private static Kural k(double v, String re) { return new Kural(v, re); }

    /** Artı puan ATC, eksi puan pilot. "N" sayı, "C" uçak çağrı adı demektir (aşağıda yerine konur). */
    private static final Kural[] KURAL = {
        // Pilotun kendi durumu/isteği (Doc 4444'te yıldızlı kalıplar)
        k(-3, "\\b(wilco|mayday|pan pan|looking out|looking for (the )?traffic|going around|holding short|lining up|runway vacated|giving way)\\b"),
        k(-3, "(?<!report )(?<!advise )\\b(traffic|field|runway|airport) in sight\\b"),
        k(-2.5, "(?<!on )\\b(request|requesting)\\b(?! (approved|granted|not))"),
        k(-2.5, "\\b(ready for (departure|pushback|push|taxi|start|takeoff|copy)|fully ready|ready to copy|ready at)\\b"),
        k(-2, "\\b(we|we're|we are|we have|we'd|our|us|i'm|we'll|my)\\b"),
        k(-2, "\\b(with you|checking in|on your frequency|information [a-z]+ (on board|received)|with information|have information|with [a-z]+ on board)\\b"),
        k(-2, "\\b(squawking|resetting|slowing down|expediting|stopping|starting up|unable|minimum fuel|tcas ra|returning to)\\b"),
        k(-1.6, "^(C )?(climbing|descending|leaving|passing|maintaining|turning|reducing|holding|approaching|inbound|outbound|taxiing|crossing|joining|proceeding|continuing|monitoring|established|down to|up to|out of)\\b"),
        k(-1, "\\b(climbing|descending|passing|leaving|maintaining|turning|reducing|proceeding|monitoring|approaching)\\b"),
        k(-1.2, "(?<!report )(?<!when )(?<!until )\\bestablished\\b"),
        k(-1.5, "\\b(have a (good|nice)|thank you|thanks)\\b.*C$"),
        // ATC'nin işi: izin, bilgi, talimat
        k(3, "\\b(radar contact|identified|radar service|read ?back (is )?correct|surface wind|low altitude warning|terrain alert)\\b"),
        k(2.5, "\\b(advise|report|expect|confirm|caution|verify)\\b"),
        k(2.5, "\\bwind (is )?(calm|N|variable)"),
        k(2.5, "\\btraffic\\b.*\\bo'?clock\\b"),
        k(2, "\\b(number N|continue approach|stand ?by for|is approved|approved|available|due (to )?traffic|for spacing|for separation|for sequence|behind (the )?(landing|departing))\\b"),
        k(2, "\\b(vectors for|vectoring|resume own navigation|are you (ready|able)|do you|can you|could you|will you|your)\\b"),
        k(1.5, "\\b(say again|station calling|go ahead|correct|negative)\\b.*"),
        k(1.2, "\\b(please|sir)\\b"),
        // Yer: çağrı adı başta + talimat → ATC; sonda → geri okuma
        k(2.5, "^C (turn|climb|descend|contact|monitor|taxi|hold|line|cleared|cross|fly|squawk|maintain|proceed|continue|reduce|increase|runway|follow|give|join|start|push|vacate|stop|expedite|make|set|stand|good|hello|roger|now|you|after|when|direct|speed|right|left|wind|behind|traffic(?! in sight)|affirm|recleared|no|say|N)\\b"),
        k(1.0, "^C\\b"),
        k(-3.0, "\\bC$"),
    };

    /** İstasyon adı: "ankara tower", "esenboğa ground"... "contact/monitor ... tower" bir yönlendirmedir, sayılmaz. */
    private static final Pattern IST = Pattern.compile("(?:^|\\s)((?:[a-z']+ ){0,2}(?:" + UNITE + "))\\b");
    private static final Pattern YON = Pattern.compile("\\b(contact|monitor|call|frequency|for|to|on|with|cleared|via|after|short|long|report|standard|continue|visual|ils|missed|instrument|this|on|expect|ready|left|right|N|from)\\b");

    /** Çağrı adını bulur; [başlangıç, bitiş) kelime sıraları ya da null. */
    static int[] cagri(String[] w, int from) {
        for (int i = from; i < w.length; i++) {
            // N123AB, G-ABCD, OK-FAO: en az 3 harf kodu/rakam, ilki harf
            if (ALFA.contains(w[i])) {
                int j = i;
                while (j < w.length && (ALFA.contains(w[j]) || num(w[j])) && j - i < 7) j++;
                int harf = 0;
                for (int q = i; q < j; q++) if (ALFA.contains(w[q])) harf++;
                String once = i > 0 ? w[i - 1] : "";
                boolean yol = once.matches("via|taxiway|on|at|information|gate|stand|cross|point|and|to|ils|short|of|squawk");
                if (!yol && (harf >= 3 || w[i].equals("november") && j - i >= 3 || w[i].equals("delta") && j - i >= 2 && num(w[i + 1])))
                    return new int[]{i, j};
                i = Math.max(i, j - 1);
                continue;
            }
            boolean ad = SIRKET.contains(w[i]) || w[i].length() > 2 && !num(w[i]) && !KELIME.contains(w[i]) && !UNIT.contains(w[i]);
            if (!ad) continue;
            int j = i + 1;
            while (j < w.length && j - i < 3 && (SIRKET.contains(w[j]) || !num(w[j]) && !KELIME.contains(w[j]) && !ALFA.contains(w[j])
                    && !UNIT.contains(w[j]))) j++;
            int s = j;
            while (j < w.length && (num(w[j]) || ALFA.contains(w[j])) && j - s < 5 && !w[j].equals("decimal") && !w[j].equals("point")) j++;
            boolean yer = j < w.length && (w[j].equals("decimal") || w[j].equals("point"));
            if (j > s && !yer) {
                if (j < w.length && w[j].equals("heavy")) j++;
                return new int[]{i, j};
            }
            i = j - 1;
        }
        return null;
    }

    private String sonKisi = "", sonMetin = "", sonCagri = "";
    private long sonMs;

    /** Tek konuşmayı düzeltir ve kimin söylediğini tahmin eder. ms: konuşmanın başlama anı. */
    Sonuc isle(String ham, long ms) {
        Sonuc r = new Sonuc();
        r.asil = ham;
        r.metin = duzelt(ham);
        String t = r.metin.toLowerCase(Locale.ROOT).replace("*", "").replaceAll("[.,?!;:]", " ").replaceAll("\\s+", " ").trim();
        String[] w = t.split(" ");
        double v = 0;

        int[] c1 = cagri(w, 0), c2 = null;
        if (c1 != null) for (int[] n = cagri(w, c1[1]); n != null; n = cagri(w, n[1])) c2 = n;
        if (c1 != null) r.cagri = String.join(" ", Arrays.copyOfRange(w, c1[0], c1[1]));

        // İlk çağrı sırası: aranan önce, arayan sonra söylenir.
        Matcher m = IST.matcher(t);
        while (m.find()) {
            String ad = m.group(1);
            if (YON.matcher(ad).find()) continue;
            int at = kelimeSira(t, m.start(1)), son = at + ad.split(" ").length;
            String once = at > 0 ? w[at - 1] : "";
            if (YON.matcher(once).matches()) continue;
            if (son < w.length && num(w[son])) continue;                 // "tower 118.7" → frekans
            if (c1 != null && c1[0] < at && at - c1[1] <= 1) v += 4;     // "TURKISH 123, ankara tower" → ATC
            else if (at == 0 && (c1 == null || c1[0] >= son)) v -= 4;    // "ankara tower, TURKISH 123" → pilot
            break;
        }

        // Kurallar için sadeleştirilmiş metin: çağrı adı C, sayılar N
        StringBuilder b = new StringBuilder();
        for (int i = 0; i < w.length; i++) {
            boolean c = c1 != null && i >= c1[0] && i < c1[1] || c2 != null && i >= c2[0] && i < c2[1];
            String x = c ? "C" : num(w[i]) ? "N" : w[i];
            if (b.length() > 0) {
                String son = b.substring(b.lastIndexOf(" ") + 1);
                if ((x.equals("N") || x.equals("C")) && son.equals(x)) continue;
                b.append(' ');
            }
            b.append(x);
        }
        String q = b.toString().replaceAll("( (good )?(bye|day|morning|evening|afternoon|night|bye bye|thank you|thanks|sir))+$", "");
        for (Kural k : KURAL) if (k.p.matcher(q).find()) v += k.v;
        if (q.equals("C")) v = -1.5;                                      // yalnız çağrı adı: genelde pilotun onayı

        // Karşılıklı konuşma: aynı uçağa az önce ATC konuştuysa ve aynı bilgiler tekrarlanıyorsa geri okumadır.
        if (ms - sonMs < 15000 && !sonKisi.isEmpty()) {
            double ayni = ortak(t, sonMetin);
            if (sonKisi.equals("A")) v -= 0.8 + (ayni > 0.4 ? 1.5 : 0);
            else v += 0.8;
        }
        r.puan = v;
        r.sade = q;
        r.kim = v >= 0 ? 'A' : 'P';
        r.emin = Math.abs(v) >= 1.5;
        sonKisi = r.emin ? String.valueOf(r.kim) : "";
        sonMetin = t; sonMs = ms; sonCagri = r.cagri;
        return r;
    }

    private static int kelimeSira(String t, int at) {
        int n = 0;
        for (int i = 0; i < at; i++) if (t.charAt(i) == ' ') n++;
        return n;
    }

    /** Yeni metindeki sayı ve anlamlı kelimelerin ne kadarı öncekinde de var. */
    private static double ortak(String a, String b) {
        Set<String> s = new HashSet<>(Arrays.asList(b.split(" ")));
        List<String> l = new ArrayList<>();
        for (String x : a.split(" ")) if (num(x) || x.length() > 3) l.add(x);
        if (l.isEmpty()) return 0;
        int n = 0;
        for (String x : l) if (s.contains(x)) n++;
        return (double) n / l.size();
    }
}
