package fr.carnet.entrainement;

import java.io.*;
import java.net.*;
import java.nio.charset.StandardCharsets;
import java.time.LocalDate;
import java.util.*;

/** Lecture des données Garmin avec la clé personnelle de l'utilisateur. Seul endroit de l'app qui utilise Internet. */
final class Garmin {
    static final String SERVEUR = "https://personal.connectapi.garmin.com";

    /** code : « cle » refusée ou expirée, « limite » de demandes atteinte, « lecture » pour le reste. */
    static final class Souci extends IOException {
        private static final long serialVersionUID = 1;
        final String code;
        Souci(String code, int http) { super(code + " (" + http + ")"); this.code = code; }
    }

    private final String serveur;
    private String jeton, cleDuJeton; // valable 24 h, gardé en mémoire seulement

    Garmin(String serveur) { this.serveur = serveur; }

    /** Échange la clé contre un jeton. Échoue si Garmin refuse la clé. */
    synchronized void connecter(String cle) throws IOException {
        jeton = null;
        if (!cle.matches("[\\x21-\\x7e]{8,4096}")) throw new Souci("cle", 0);
        try { jeton = appel("POST", "/personalapitoken-service/personal-api/personal-api-key/token", "ApiKey " + cle); }
        catch (Souci s) { throw s.getMessage().matches(".*\\((400|401|403)\\)") ? new Souci("cle", 401) : s; }
        if (jeton == null || !jeton.trim().matches("[\\x21-\\x7e]+")) { jeton = null; throw new Souci("lecture", 200); }
        jeton = jeton.trim(); cleDuJeton = cle;
    }

    /** Les 90 derniers jours, en texte JSON : {resumes, sommeil:[...], vfc:[...]}. Une partie absente n'empêche pas les autres. */
    synchronized String lire(String cle, LocalDate fin) throws IOException {
        List<String> sommeil = new ArrayList<>(), vfc = new ArrayList<>();
        String[] resumes = {"null"};
        Souci dernier = null; int lus = 0;
        List<Object[]> demandes = new ArrayList<>();
        demandes.add(new Object[]{null, "/usersummary-service/v2/dailysummaries?startDate=" + fin.minusDays(89) + "&endDate=" + fin});
        for (int i = 0; i < 3; i++) { // 31 jours au plus par demande
            LocalDate b = fin.minusDays(30L * i), a = b.minusDays(29);
            demandes.add(new Object[]{sommeil, "/sleep-service/sleep/dailySleepSummariesByDate?startDate=" + a + "&endDate=" + b});
            demandes.add(new Object[]{vfc, "/hrv-service/hrv/daily/" + a + "/" + b});
        }
        for (Object[] d : demandes) {
            try {
                String t = donnees(cle, (String) d[1]); lus++;
                if (t == null) continue;
                if (d[0] == null) resumes[0] = t; else { @SuppressWarnings("unchecked") List<String> l = (List<String>) d[0]; l.add(t); }
            } catch (Souci s) {
                if (!s.code.equals("lecture")) throw s;
                dernier = s;
            }
        }
        if (lus == 0) throw dernier;
        return "{\"resumes\":" + resumes[0] + ",\"sommeil\":[" + String.join(",", sommeil) + "],\"vfc\":[" + String.join(",", vfc) + "]}";
    }

    private String donnees(String cle, String chemin) throws IOException {
        boolean neuf = jeton == null || !cle.equals(cleDuJeton);
        if (neuf) connecter(cle);
        try { return appel("GET", chemin, "Bearer " + jeton); }
        catch (Souci s) {
            if (neuf || !s.getMessage().endsWith("(401)")) throw s;
            connecter(cle); // jeton périmé
            return appel("GET", chemin, "Bearer " + jeton);
        }
    }

    private String appel(String methode, String chemin, String acces) throws IOException {
        HttpURLConnection c = (HttpURLConnection) new URL(serveur + chemin).openConnection();
        try {
            c.setRequestMethod(methode);
            c.setInstanceFollowRedirects(false); // la clé ne part jamais ailleurs
            c.setConnectTimeout(15000); c.setReadTimeout(20000);
            c.setRequestProperty("Authorization", acces);
            c.setRequestProperty("Accept", methode.equals("GET") ? "application/json" : "*/*");
            c.setRequestProperty("User-Agent", "Carnet-entrainement");
            if (methode.equals("POST")) { c.setDoOutput(true); c.setFixedLengthStreamingMode(0); c.getOutputStream().close(); }
            int n = c.getResponseCode();
            if (n == 204) return null;
            if (n != 200) throw new Souci(n == 429 ? "limite" : "lecture", n);
            try (InputStream in = c.getInputStream()) {
                ByteArrayOutputStream o = new ByteArrayOutputStream(); byte[] t = new byte[8192];
                for (int k; (k = in.read(t)) > 0; ) { o.write(t, 0, k); if (o.size() > 20_000_000) throw new Souci("lecture", n); }
                return o.size() == 0 ? null : new String(o.toByteArray(), StandardCharsets.UTF_8);
            }
        } finally { c.disconnect(); }
    }
}
