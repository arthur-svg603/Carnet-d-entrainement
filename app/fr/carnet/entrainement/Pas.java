package fr.carnet.entrainement;

import java.io.*;
import java.time.*;
import java.util.*;

/**
 * Pas comptés par le téléphone, pour qui n'a ni montre ni app de santé. Le capteur donne un cumul depuis le démarrage :
 * on note l'écart à chaque ouverture.
 * shortcut: app fermée, Android ne laisse pas lire le capteur sans notification permanente. Passer à un service visible si l'on veut des heures exactes.
 */
final class Pas {
    private static ZoneId Z() { return ZoneId.systemDefault(); }
    private final Properties p = new Properties();

    void charger(InputStream in) throws IOException { p.load(in); }
    void ecrire(OutputStream o) throws IOException { p.store(o, null); }

    /** compteur : cumul du capteur. demarrages : numéro du démarrage en cours. allume : heure de ce démarrage. */
    void releve(long compteur, long maintenant, int demarrages, long allume) {
        long dernier = nombre("dernier", -1), depuis = nombre("quand", maintenant), pas;
        if (dernier < 0) { // premier relevé : le cumul n'est utile que si le téléphone a démarré aujourd'hui
            pas = jour(allume).equals(jour(maintenant)) ? compteur : 0; depuis = maintenant;
        } else if (nombre("demarrages", -1) == demarrages && compteur >= dernier) pas = compteur - dernier;
        else { pas = compteur; depuis = Math.max(depuis, allume); }
        repartir(pas, Math.min(depuis, maintenant), maintenant);
        p.setProperty("dernier", "" + compteur); p.setProperty("quand", "" + maintenant); p.setProperty("demarrages", "" + demarrages);
    }

    /** App restée fermée plusieurs jours : pas répartis selon les heures éveillées de chacun, 7 h à 23 h. */
    private void repartir(long pas, long depuis, long fin) {
        if (pas <= 0) return;
        TreeMap<LocalDate, Long> poids = new TreeMap<>(); long total = 0;
        for (LocalDate j = jour(depuis); !j.isAfter(jour(fin)); j = j.plusDays(1)) {
            long h = Math.max(0, Math.min(fin, heure(j, 23)) - Math.max(depuis, heure(j, 7)));
            poids.put(j, h); total += h;
        }
        long reste = pas;
        for (Map.Entry<LocalDate, Long> e : poids.entrySet()) {
            boolean der = e.getKey().equals(poids.lastKey());
            long n = der ? reste : total == 0 ? 0 : Math.round((double) pas * e.getValue() / total);
            n = Math.min(n, reste); reste -= n;
            if (n > 0) p.setProperty(e.getKey().toString(), "" + (nombre(e.getKey().toString(), 0) + n));
        }
    }

    Map<String, Long> jours() {
        Map<String, Long> m = new TreeMap<>();
        for (String k : p.stringPropertyNames()) if (k.matches("\\d{4}-\\d\\d-\\d\\d")) m.put(k, nombre(k, 0));
        return m;
    }

    private long nombre(String k, long defaut) { try { return Long.parseLong(p.getProperty(k)); } catch (NumberFormatException e) { return defaut; } }
    private static LocalDate jour(long t) { return Instant.ofEpochMilli(t).atZone(Z()).toLocalDate(); }
    private static long heure(LocalDate j, int h) { return j.atTime(h, 0).atZone(Z()).toInstant().toEpochMilli(); }
}
