package fr.carnet.entrainement;

import com.sun.net.httpserver.*;
import java.net.*;
import java.nio.charset.StandardCharsets;
import java.time.LocalDate;
import java.util.*;

/** Parle à un faux serveur Garmin, sur cet ordinateur. */
public class TestGarmin {
    static int jetons, panne; static String valide; static List<String> vus = new ArrayList<>();
    static void rends(HttpExchange x, int n, String s) throws java.io.IOException {
        byte[] b = s.getBytes(StandardCharsets.UTF_8); x.sendResponseHeaders(n, n == 204 ? -1 : b.length); if (n != 204) x.getResponseBody().write(b); x.close();
    }
    static void vrai(boolean b, String m) { if (!b) throw new AssertionError(m); }
    static String code(Garmin g, String cle) throws Exception { try { g.lire(cle, LocalDate.of(2026, 12, 28)); return "ok"; } catch (Garmin.Souci s) { return s.code; } }
    public static void main(String[] a) throws Exception {
        HttpServer s = HttpServer.create(new InetSocketAddress("127.0.0.1", 0), 0);
        s.createContext("/", x -> {
            String acces = x.getRequestHeaders().getFirst("Authorization"), u = x.getRequestURI().toString(); vus.add(x.getRequestMethod() + " " + u);
            if (panne != 0) rends(x, panne, "");
            else if (u.endsWith("/token")) { if (acces.equals("ApiKey bonne-cle")) rends(x, 200, valide = "jeton" + ++jetons); else rends(x, 401, ""); }
            else if (!acces.equals("Bearer " + valide)) rends(x, 401, "");
            else if (u.contains("/hrv")) rends(x, 204, "");
            else if (u.contains("/sleep")) rends(x, 200, "[{\"calendarDate\":\"2026-12-28\"}]");
            else rends(x, 200, "{\"data\":[]}");
        });
        s.start();
        Garmin g = new Garmin("http://127.0.0.1:" + s.getAddress().getPort());
        String r = g.lire("bonne-cle", LocalDate.of(2026, 12, 28));
        vrai(r.equals("{\"resumes\":{\"data\":[]},\"sommeil\":[[{\"calendarDate\":\"2026-12-28\"}],[{\"calendarDate\":\"2026-12-28\"}],[{\"calendarDate\":\"2026-12-28\"}]],\"vfc\":[]}"), r);
        vrai(vus.get(0).startsWith("POST ") && vus.size() == 8 && jetons == 1, vus.toString());
        vrai(vus.contains("GET /sleep-service/sleep/dailySleepSummariesByDate?startDate=2026-11-29&endDate=2026-12-28") && vus.contains("GET /hrv-service/hrv/daily/2026-09-30/2026-10-29"), vus.toString());
        valide = "perime"; vrai(code(g, "bonne-cle").equals("ok") && jetons == 2, "jeton renouvelé une fois");
        vrai(code(g, "autre-cle").equals("cle"), "clé refusée"); vrai(code(g, "avec espace\r\n").equals("cle"), "clé mal copiée");
        vrai(code(g, "bonne-cle").equals("ok"), "retour à la bonne clé");
        panne = 429; vrai(code(g, "bonne-cle").equals("limite"), "limite"); panne = 500; vrai(code(g, "bonne-cle").equals("lecture"), "panne");
        s.stop(0); System.out.println("OK garmin");
    }
}
