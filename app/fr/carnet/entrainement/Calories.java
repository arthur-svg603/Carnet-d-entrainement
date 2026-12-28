package fr.carnet.entrainement;

import java.util.*;

/**
 * Calories d'une journée à partir des relevés bruts. Le total tout fait de Santé Connect ne convient pas :
 * il comble chaque trou, même les heures à venir, avec le repos d'un corps type de 73 kg.
 */
final class Calories {
    /** Relevés triés par début, chacun {début, fin, kcal} en secondes. Rend {kcal notées, secondes sans total}. */
    static double[] jour(List<double[]> totaux, List<double[]> actives, double debut, double fin) {
        double kcal = 0, vide = 0, pos = debut;
        List<double[]> trous = new ArrayList<>();
        for (double[] t : totaux) {
            double a = Math.max(t[0], pos), b = Math.min(t[1], fin);
            if (b <= a) continue; // hors du jour, ou déjà compté par un autre relevé
            if (a > pos) trous.add(new double[]{pos, a});
            kcal += t[2] * (b - a) / (t[1] - t[0]);
            pos = b;
        }
        if (fin > pos) trous.add(new double[]{pos, fin});
        for (double[] t : trous) vide += t[1] - t[0];
        // Dans les trous, l'activité a pu être notée à part, sans le repos
        pos = debut;
        for (double[] t : actives) {
            double a = Math.max(t[0], pos), b = Math.min(t[1], fin);
            if (b <= a) continue;
            for (double[] v : trous) kcal += t[2] * Math.max(0, Math.min(b, v[1]) - Math.max(a, v[0])) / (t[1] - t[0]);
            pos = b;
        }
        return new double[]{kcal, vide};
    }

    /** Pour comparer deux sources : trous comptés à 90 kcal par heure. Celle qui a vu le plus d'activité est la montre. */
    static double note(double[] r) { return r[0] + r[1] * .025; }
}
