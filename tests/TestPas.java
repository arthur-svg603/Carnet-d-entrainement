package fr.carnet.entrainement;

import java.io.*;
import java.time.*;
import java.util.*;

public class TestPas {
    static long t(String s) { return LocalDateTime.parse(s).atZone(ZoneId.systemDefault()).toInstant().toEpochMilli(); }
    static void vrai(Pas p, String attendu, String nom) { if (!p.jours().toString().equals(attendu)) throw new AssertionError(nom + " : " + p.jours()); }
    public static void main(String[] a) throws Exception {
        long vieux = t("2026-12-20T08:00");
        Pas p = new Pas();
        p.releve(50000, t("2026-12-28T10:00"), 3, vieux); vrai(p, "{}", "premier relevé : ancien cumul ignoré");
        p.releve(52500, t("2026-12-28T18:00"), 3, vieux); vrai(p, "{2026-12-28=2500}", "même jour");
        p.releve(52500, t("2026-12-28T18:01"), 3, vieux); vrai(p, "{2026-12-28=2500}", "relu sans bouger");
        ByteArrayOutputStream o = new ByteArrayOutputStream(); p.ecrire(o); p = new Pas(); p.charger(new ByteArrayInputStream(o.toByteArray()));
        p.releve(800, t("2026-12-28T21:00"), 4, t("2026-12-28T19:00")); vrai(p, "{2026-12-28=3300}", "redémarrage : le cumul repart de zéro");
        p.releve(3800, t("2026-12-29T11:00"), 4, t("2026-12-28T19:00")); vrai(p, "{2026-12-28=4300, 2026-12-29=2000}", "nuit entre deux : 2 h le soir, 4 h le matin");
        p.releve(9800, t("2026-12-31T23:30"), 4, t("2026-12-28T19:00"));
        if (p.jours().values().stream().mapToLong(x -> x).sum() != 12300 || p.jours().size() != 4) throw new AssertionError("absence : " + p.jours());
        p.releve(9900, t("2026-12-31T20:00"), 4, t("2026-12-28T19:00")); // horloge reculée
        if (p.jours().values().stream().mapToLong(x -> x).sum() != 12400) throw new AssertionError("horloge : " + p.jours());
        Pas q = new Pas(); q.releve(1200, t("2026-12-28T10:00"), 1, t("2026-12-28T07:30")); vrai(q, "{2026-12-28=1200}", "allumé aujourd'hui");
        System.out.println("OK pas");
    }
}
