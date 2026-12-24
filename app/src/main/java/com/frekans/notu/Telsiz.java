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
            + "eva hawaiian kalitta atlas execjet polar zealand mexicana jetlinx ameriflight compass horizon redwood springbok ethiopian cedar jordanian thai malaysian indonesia ana japanair allegiant sunwing speedmark");
    private static final Set<String> IKINCI = set("air al europe travel shuttle wings jet cargo line lines flot france canada berlin india "
            + "bird baltic china mauritius malta arabia algerie force express star");
    private static final String UNITE = "tower|ground|approach|departure|departures|control|radar|delivery|center|centre|director|apron|"
            + "ramp|information|radio|arrival|precision|final|clearance|planning";
    private static final Set<String> UNIT = new HashSet<>(Arrays.asList(UNITE.split("\\|")));

    /** Kalıplarda geçen kelimeler. Bunlardan biri yazılmışsa yanlış sayılmaz, değiştirilmez. */
    static final Set<String> KELIME = set("a able abeam about above acknowledge active additional advise affirm affirmative after again "
            + "ahead air airborne aircraft airport airspace alert all alternate altimeter altitude amended an and any appears approach "
            + "approaching approved apron are area arrival as at atc avoid aware back backtrack base bay be because before behind below better "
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
    /** Herkese açık brevity kelimeleri (ATP 1-02.1 türü listeler): yanlış yazım sanılıp değiştirilmesin, çağrı adı sanılmasın. */
    static final Set<String> BREVITY = set("tally visual blind joy bingo joker angels cherubs bogey fence bullseye pigeons anchor marshal "
            + "pancake posit feet wet dry playtime buster saunter divert scramble homeplate rtb parrot strangle sweet sour tanker texaco "
            + "eyeball padlocked popeye judy minimize ziplip pogo kick saddled stripped echelon abreast bandit nordo wingman flight "
            + "recovery overhead initial formation refueling tac tacan");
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
        char kim = '?';        // A = ATC, P = pilot, K = ikisi aynı parçada
        boolean emin;
        double puan;
        String cagri = "";
        final double[] ek = new double[5];   // kural puanı ve önceki konuşmayla ilgili ölçüler
        String anahtar = "";   // süzgeç için: çağrı adının numarası (yoksa adı)
        boolean tahminCagri;   // çağrı adı söylenmedi, önceki konuşmadan alındı
        String sade = "";      // kuralların baktığı sadeleştirilmiş metin
    }

    static String duzelt(String s) {
        String[] w = s.trim().split("\\s+"), o = w.clone();
        boolean[] fix = new boolean[w.length];
        for (int i = 0; i < w.length; i++) fix[i] = w[i].endsWith("*");
        while (true) {
            double best = 0; int bi = -1; String bw = null;
            for (String[] k : KALIP) {
                for (int i = 0; k.length > 1 && i + k.length <= w.length; i++) {
                    int bad = -1, ok = 0;
                    for (int j = 0; j < k.length; j++) {
                        if (!fix[i + j] && norm(w[i + j]).equals(k[j])) ok++; else bad = i + j;
                    }
                    if (ok != k.length - 1 || fix[bad]) continue;
                    String got = norm(w[bad]), want = k[bad - i];
                    if (got.length() < 3 || KRITIK.contains(want) || bilinen(got)) continue;
                    double y = benzer(got, want);
                    if (y < (k.length > 2 ? 0.5 : 0.55)) continue;
                    y += k.length * 0.01;
                    if (y > best) { best = y; bi = bad; bw = want; }
                }
            }
            if (bi < 0) break;
            w[bi] = bw; fix[bi] = true;
        }
        StringBuilder b = new StringBuilder();
        for (int i = 0; i < w.length; i++) {
            if (i > 0) b.append(' ');
            b.append(w[i]);
            if (fix[i] && !w[i].equals(o[i])) b.append('*');
        }
        return b.toString();
    }

    /** Gerçek bir telsiz kelimesi mi? "standing", "proceeding" gibi çekimler de öyledir; dokunulmaz. */
    private static boolean bilinen(String g) {
        if (KRITIK.contains(g) || KELIME.contains(g) || num(g) || ALFA.contains(g) || SIRKET.contains(g) || UNIT.contains(g)
                || BREVITY.contains(g)) return true;
        if (g.length() < 6 || !g.endsWith("ing")) return false;
        String k = g.substring(0, g.length() - 3);
        return KELIME.contains(k) || KELIME.contains(k + "e") || KELIME.contains(k.substring(0, k.length() - 1));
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
        int[] a = adli(w, from), n = numarali(w, from);
        return a == null ? n : n == null || a[0] <= n[0] ? a : n;
    }

    /** ABD'de pilotlar sık sık yalnız numarayı söyler: "4623, cleared to land". Yalnız başta ya da sonda aranır. */
    private static int[] numarali(String[] w, int from) {
        if (!meydan.abd) return null;
        if (from == 0 && w.length > 1 && w[0].matches("[1-9]\\d{2,3}") && !w[1].matches("feet|knots|degrees|miles|left|right|decimal")) {
            int j = 1;
            while (j < w.length && j < 3 && ALFA.contains(w[j])) j++;
            return new int[]{0, j};
        }
        int i = w.length - 1;
        if (i > 0 && i >= from && w[i].matches("[1-9]\\d{2,3}") && !w[i - 1].matches("heading|level|squawk|altitude|qnh|altimeter|maintain|climb|"
                + "descend|at|to|speed|runway|wind|than|knots|above|below|frequency|on|ground|tower|departure|approach|N")) return new int[]{i, i + 1};
        return null;
    }

    static volatile Meydan meydan = Meydan.HEPSI[0];
    static final Ucaklar ucaklar = new Ucaklar();

    private static int[] adli(String[] w, int from) {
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
            boolean ad = SIRKET.contains(w[i]) || w[i].equals("air") && i + 1 < w.length && (num(w[i + 1]) || IKINCI.contains(w[i + 1]) || !KELIME.contains(w[i + 1])) || w[i].length() > 2 && !num(w[i]) && !KELIME.contains(w[i]) && !BREVITY.contains(w[i]) && !UNIT.contains(w[i]);
            if (!ad) continue;
            int j = i + 1;
            while (j < w.length && j - i < 3 && (SIRKET.contains(w[j]) || IKINCI.contains(w[j]) || !num(w[j]) && !KELIME.contains(w[j]) && !ALFA.contains(w[j])
                    && !UNIT.contains(w[j]))) j++;
            int s = j;
            while (j < w.length && (num(w[j]) || ALFA.contains(w[j])) && j - s < 5 && !w[j].equals("decimal") && !w[j].equals("point")) j++;
            boolean yer = j < w.length && (w[j].equals("decimal") || w[j].equals("point"))
                    || s < w.length && num(w[s]) && (w[s].indexOf('.') >= 0 || w[s].length() > 5);   // frekans, çağrı adı değil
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
        String t = r.metin.toLowerCase(Locale.ROOT).replace("*", "").replaceAll("[,?!;:]|\\.(?!\\d)", " ").replaceAll("\\s+", " ").trim();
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
        if (c1 == null || c1[0] > 0) v -= 1.3;                            // ATC uçağın çağrı adıyla başlar
        if (q.equals("C")) v = -1.5;                                      // yalnız çağrı adı: genelde pilotun onayı

        // Karşılıklı konuşma: aynı bilgiler az önce söylendiyse geri okumadır.
        double[] f = r.ek;
        f[0] = v;
        if (ms - sonMs < 15000 && !sonKisi.isEmpty()) {
            double ayni = ortak(t, sonMetin);
            if (sonKisi.equals("A")) { f[1] = 1; f[2] = ayni; } else { f[3] = 1; f[4] = ayni; }
        }
        if (AGIRLIK.isEmpty()) {
            v += -0.8 * f[1] - (f[2] > 0.4 ? 1.5 : 0) + 0.8 * f[3];
        } else {
            v = AGIRLIK.getOrDefault("#sabit", 0.0);
            for (int i = 0; i < f.length; i++) v += f[i] * AGIRLIK.getOrDefault("#" + i, 0.0);
            for (String x : ozellik(q)) v += AGIRLIK.getOrDefault(x, 0.0);
        }
        r.puan = v;
        r.sade = q;
        r.kim = v >= 0 ? 'A' : 'P';
        r.emin = Math.abs(v) >= 1.2;
        // Aynı çağrı adı hem en başta hem en sonda: talimat ile geri okuma arada boşluk olmadan bitişmiş.
        if (c1 != null && c2 != null && c1[0] == 0 && c2[1] == w.length && c2[0] - c1[1] >= 5
                && w[c1[1] - 1].equals(w[c2[1] - 1]) && w[c1[0]].equals(w[c2[0]])) { r.kim = 'K'; r.emin = false; }
        sonKisi = r.emin ? String.valueOf(r.kim) : "";
        if (r.cagri.isEmpty() && ms - sonMs < 12000 && !sonCagri.isEmpty()) { r.cagri = sonCagri; r.tahminCagri = true; }
        r.anahtar = anahtar(r.cagri);
        sonMetin = t; sonMs = ms; sonCagri = r.cagri;
        return r;
    }

    /** Etiketli gerçek telsiz kayıtlarından öğrenilmiş ağırlıklar (UWB-ATCC, CC BY-NC-SA 4.0). Boşsa yalnız kurallar çalışır. */
    static final java.util.Map<String, Double> AGIRLIK = new java.util.HashMap<>();

    static void yukle(java.io.InputStream in) throws java.io.IOException {
        java.io.BufferedReader r = new java.io.BufferedReader(new java.io.InputStreamReader(in, java.nio.charset.StandardCharsets.UTF_8));
        for (String l; (l = r.readLine()) != null; ) {
            int i = l.lastIndexOf('\t');
            if (i > 0) AGIRLIK.put(l.substring(0, i), Double.parseDouble(l.substring(i + 1)));
        }
    }

    /** Tek ve ikili kelimeler; sözlük dışı kelimeler (yer adları vb.) X olur ki başka ülkelerde de geçerli kalsın. */
    static Set<String> ozellik(String q) {
        String[] w = ("^ " + q + " $").split(" ");
        for (int i = 1; i < w.length - 1; i++)
            if (!w[i].equals("C") && !w[i].equals("N") && !KELIME.contains(w[i]) && !UNIT.contains(w[i])) w[i] = "X";
        Set<String> s = new HashSet<>();
        for (int i = 1; i < w.length; i++) { s.add(w[i]); s.add(w[i - 1] + " " + w[i]); }
        return s;
    }

    /** Aynı uçağın farklı yazılışları birleşsin: "united 790", "unit 790 heavy" → "790"; "november 1 2 a b" → "12ab". */
    static String anahtar(String c) {
        StringBuilder b = new StringBuilder();
        String ilk = "";
        for (String x : c.toLowerCase(Locale.ROOT).replace("*", "").split("\\s+")) {
            if (x.isEmpty() || x.equals("heavy") || x.equals("super")) continue;
            if (Character.isDigit(x.charAt(0))) b.append(x);
            else if (ALFA.contains(x) && !(ilk.isEmpty() && b.length() == 0)) b.append(x.charAt(0));
            else if (ilk.isEmpty()) ilk = x;
        }
        return b.length() > 0 && Character.isDigit(b.charAt(0)) ? b.toString() : (ilk + " " + b).trim();
    }

    private static final Set<String> TALIMAT = set("turn climb descend contact monitor taxi hold line cleared cross fly squawk maintain proceed "
            + "continue reduce increase runway follow give start push vacate stop expedite make wind behind traffic");

    /**
     * Bitişik söylenmiş konuşmaları ayırır. Yeni konuşma; bir uçağın çağrı adı + talimatla ya da + kule adıyla (ATC), veya
     * kule adı + çağrı adıyla (pilot) başlar. ara[i]: i. kelimeden önceki sessizlik (sn). Dönen: her parçanın başladığı kelime.
     */
    static List<Integer> bol(String[] w, float[] ara) {
        List<Integer> r = new ArrayList<>();
        r.add(0);
        int son = 0;
        for (int i = 1; i < w.length; i++) {
            boolean yeni = false;
            if (i - son >= 2) {
                int[] c = adli(w, i);
                boolean burada = c != null && c[0] == i && !onek(w, i);
                if (burada && c[1] < w.length) {
                    String x = w[c[1]];
                    // Sıra "…çağrı adı | çağrı adı talimat" ya da "talimat … | çağrı adı talimat"
                    yeni = TALIMAT.contains(x) || kuleAdi(w, c[1]) > 0;
                    int[] d = adli(w, c[1]);
                    if (!yeni && d != null && d[0] == c[1]) { r.add(c[1]); son = c[1]; i = c[1]; continue; }   // iki çağrı adı yan yana
                    // Geri okumanın sonundaki çağrı adı + yeni talimat karışmasın: arada belirgin sessizlik varsa orada böl.
                    if (yeni && ara[c[1]] >= 0.3f && ara[c[1]] > ara[i] + 0.1f && kuleAdi(w, c[1]) == 0) { r.add(c[1]); son = c[1]; i = c[1]; continue; }
                }
                int k = kuleAdi(w, i);
                if (!yeni && k > 0 && !w[i - 1].matches("contact|monitor|call|to|with|for|the") && i + k < w.length) {
                    int[] d = adli(w, i + k);
                    int[] e = adli(w, son);
                    boolean cagriBitti = e != null && sonCagriSonu(w, son, i) == i;
                    yeni = d != null && d[0] == i + k && !cagriBitti;
                }
                if (!yeni && ara[i] >= 0.6f) yeni = true;
            }
            if (yeni) { r.add(i); son = i; }
        }
        return r;
    }

    private static boolean onek(String[] w, int i) { return w[i - 1].matches("contact|monitor|follow|behind|traffic|the|a|for|and|to|via|direct|departing|landing|company"); }

    private static int sonCagriSonu(String[] w, int from, int to) {
        int s = -1;
        for (int[] c = adli(w, from); c != null && c[1] <= to; c = adli(w, c[1])) s = c[1];
        return s;
    }

    /** i'den başlayan istasyon adının uzunluğu ("tower", "kennedy tower", "san francisco tower"); yoksa 0. */
    private static int kuleAdi(String[] w, int i) {
        for (int n = 0; n < 3 && i + n < w.length; n++) {
            if (w[i + n].matches("tower|ground|approach|departure|radar|center|delivery")) return n + 1;
            if (num(w[i + n]) || KELIME.contains(w[i + n]) || ALFA.contains(w[i + n])) return 0;
        }
        return 0;
    }

    /** Bir ses parçasının tamamı: sayılar, meydan adları, konuşma ayırma, kalıp düzeltme, konuşan. ara null olabilir. */
    List<Sonuc> cozumle(String[] ham, float[] ara, long ms) {
        List<Rakam.Parca> p = Rakam.cevir(ham);
        List<Sonuc> o = new ArrayList<>();
        if (p.isEmpty()) return o;
        String[] y = new String[p.size()];
        for (int i = 0; i < y.length; i++) y[i] = p.get(i).yazi;
        meydan.duzelt(y);
        // Canlı uçak listesi: çağrı adının listedeki açık karşılığını yaz. "united 79" → "united 790*"
        String[] z = new String[y.length];
        for (int i = 0; i < y.length; i++) z[i] = y[i].isEmpty() ? "-" : y[i].contains(" ") ? "-" : y[i].replace("*", "");
        for (int[] c = cagri(z, 0); c != null; c = c[1] < z.length ? cagri(z, c[1]) : null) {
            String d = String.join(" ", Arrays.copyOfRange(z, c[0], c[1])), g = ucaklar.bul(d);
            if (g == null || g.equals(d.replace(" heavy", ""))) continue;
            boolean agir = z[c[1] - 1].equals("heavy");
            StringBuilder q = new StringBuilder();
            for (String x : g.split(" ")) q.append(q.length() > 0 ? " " : "").append(x).append((" " + d + " ").contains(" " + x + " ") ? "" : "*");
            y[c[0]] = q + (agir ? " heavy" : "");
            for (int i = c[0] + 1; i < c[1]; i++) y[i] = "";
        }
        // Düzeltme bir yere birden çok kelime koyabilir; aynı anda ham karşılığını da taşı.
        List<String> k = new ArrayList<>(), h = new ArrayList<>();
        List<Float> a = new ArrayList<>();
        for (int i = 0; i < y.length; i++) {
            float bos = ara == null ? 0 : ara[p.get(i).bas];
            String[] q = y[i].isEmpty() ? new String[]{""} : y[i].split(" ");
            for (int j = 0; j < q.length; j++) { k.add(q[j]); h.add(j == 0 ? p.get(i).yazi : ""); a.add(j == 0 ? bos : 0f); }
        }
        for (int i = k.size() - 1; i >= 0; i--) if (k.get(i).isEmpty()) {          // boş kalan yer: ham kelimeyi öncekine kat
            if (i > 0) h.set(i - 1, (h.get(i - 1) + " " + h.get(i)).trim());
            k.remove(i); h.remove(i); a.remove(i);
        }
        String[] w = new String[k.size()];
        float[] f = new float[w.length];
        for (int i = 0; i < w.length; i++) { w[i] = k.get(i).replace("*", ""); f[i] = a.get(i); }
        List<Integer> bas = bol(w, f);
        for (int i = 0; i < bas.size(); i++) {
            int s = bas.get(i), e = i + 1 < bas.size() ? bas.get(i + 1) : w.length;
            Sonuc r = isle(String.join(" ", k.subList(s, e)), ms + i * 1000L);
            r.asil = String.join(" ", h.subList(s, e)).replaceAll("\\s+", " ").trim();
            o.add(r);
        }
        return o;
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
