package com.frekans.notu;

import java.util.ArrayList;
import java.util.Collection;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.TreeMap;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/** Meydan çevresindeki uçakların çağrı adları. Duyulan çağrı adını yalnız listede tek ve açık karşılığı varsa düzeltir. */
final class Ucaklar {
    private static final Map<String, String> SIRKET = new HashMap<>();
    static {
        String s = "AAL american,DAL delta,UAL united,SWA southwest,JBU jetblue,ASA alaska,SKW skywest,RPA brickyard,EDV endeavor,ENY envoy,"
                + "FFT frontier,NKS spirit,HAL hawaiian,AAY allegiant,VXP avelo,MXY moxy,JIA blue streak,PDT piedmont,GJS lindbergh,ASH air shuttle,"
                + "UCA commutair,QXE horizon,FDX fedex,UPS ups,GTI giant,CKS connie,ABX abex,ATN air transport,PAC polar,CLX cargolux,EJA execjet,"
                + "LXJ flexjet,XOJ exojet,VJA vista america,JTL jet linx,BAW speedbird,VIR virgin,DLH lufthansa,GEC lufthansa cargo,AFR airfrans,KLM klm,"
                + "SWR swiss,AUA austrian,SAS scandinavian,FIN finnair,IBE iberia,TAP air portugal,EIN shamrock,ITY itarrow,THY turkish,"
                + "UAE emirates,QTR qatari,ETD etihad,SVA saudia,ELY elal,MSR egyptair,ETH ethiopian,RAM royalair maroc,ICE iceair,NOZ nordic,LOT lot,"
                + "ACA air canada,JZA jazz,WJA westjet,POE porter,TSC air transat,AMX aeromexico,VOI volaris,VIV aeroenlaces,AVA avianca,CMP copa,"
                + "LAN lan chile,TAM tam,ARG argentina,QFA qantas,ANZ new zealand,FJI fiji,SIA singapore,CPA cathay,EVA eva,CAL dynasty,SJX starwalker,"
                + "JAL japanair,ANA all nippon,KAL koreanair,AAR asiana,APZ air premia,CCA air china,CES china eastern,CSN china southern,CHH hainan,"
                + "PAL philippine,HVN vietnam airlines,THA thai,AIC airindia,CSC si chuan,ZIPAIR zipair,TZP zippy,BOX german cargo,NCA nippon cargo,"
                + "CPZ compass,AWI wisconsin,SCX sun country,MTN mountain,AMF ameriflight,CFG condor,BEL beeline,AEE aegean,TVS skytravel,CSA csa";
        for (String x : s.split(",")) { int i = x.indexOf(' '); SIRKET.put(x.substring(0, i), x.substring(i + 1)); }
    }
    private static final String[] HARF = ("alpha bravo charlie delta echo foxtrot golf hotel india juliett kilo lima mike november oscar papa "
            + "quebec romeo sierra tango uniform victor whiskey x-ray yankee zulu").split(" ");
    private static final Pattern P = Pattern.compile("([A-Z]{3})(\\d{1,4})([A-Z]{0,2})");

    /** anahtar ("790", "45km") → okunuş ("united 790"). Aynı numaralı iki uçak varsa ikisi de tutulur. */
    private volatile Map<String, List<String>> liste = new HashMap<>();
    volatile long an;

    /** "UAL790" → "united 790"; "N123AB" → "november 123 alpha bravo"; tanınmayan → null. */
    static String oku(String f) {
        f = f.trim().toUpperCase(java.util.Locale.ROOT);
        Matcher m = P.matcher(f);
        StringBuilder b = new StringBuilder();
        String son;
        if (m.matches()) {
            String ad = SIRKET.get(m.group(1));
            if (ad == null) return null;
            b.append(ad).append(' ').append(Integer.parseInt(m.group(2)));
            son = m.group(3);
        } else if (f.matches("N\\d{1,5}[A-Z]{0,2}")) {
            String r = f.replaceAll("[^0-9]", "");
            b.append("november ").append(r);
            son = f.substring(1 + r.length());
        } else return null;
        for (char c : son.toCharArray()) b.append(' ').append(HARF[c - 'A']);
        return b.toString();
    }

    void koy(Collection<String> ucus) {
        Map<String, List<String>> y = new HashMap<>();
        for (String f : ucus) {
            String o = oku(f);
            if (o == null) continue;
            List<String> l = y.computeIfAbsent(Telsiz.anahtar(o), k -> new ArrayList<>());
            if (!l.contains(o)) l.add(o);
        }
        liste = y;
        an = System.currentTimeMillis();
    }

    List<String> hepsi() {
        TreeMap<String, String> t = new TreeMap<>();
        for (List<String> l : liste.values()) for (String s : l) t.put(s, s);
        return new ArrayList<>(t.values());
    }

    /**
     * Duyulan çağrı adının listedeki karşılığı ya da null.
     * 1) Numara birebir aynı ve o numara tek uçakta: ad düzeltilir. 2) Ad aynı, numarada tek hane farklı/eksik ve tek aday: numara düzeltilir.
     */
    String bul(String duyulan) {
        String k = Telsiz.anahtar(duyulan), ad = duyulan.replace("*", "").replaceAll("\\s*\\d.*$", "").trim();
        Map<String, List<String>> l = liste;
        List<String> t = l.get(k);
        if (t != null) {
            for (String s : t) if (s.startsWith(ad + " ")) return s;
            return t.size() == 1 && k.replaceAll("\\D", "").length() >= 3 ? t.get(0) : null;
        }
        if (ad.isEmpty() || k.length() < 3) return null;
        String aday = null;
        for (Map.Entry<String, List<String>> e : l.entrySet()) for (String s : e.getValue()) {
            if (!s.startsWith(ad + " ") || uzak(k, e.getKey()) != 1) continue;
            if (aday != null) return null;
            aday = s;
        }
        return aday;
    }

    private static int uzak(String a, String b) {
        return (int) Math.round((1 - Telsiz.benzer(a, b)) * Math.max(a.length(), b.length()));
    }
}
