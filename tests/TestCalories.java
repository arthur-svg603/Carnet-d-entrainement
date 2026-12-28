package fr.carnet.entrainement;

import java.util.*;

public class TestCalories {
    static final double H = 3600;
    static List<double[]> l(double... v) { List<double[]> l = new ArrayList<>(); for (int i = 0; i < v.length; i += 3) l.add(new double[]{v[i] * H, v[i + 1] * H, v[i + 2]}); return l; }
    static void verifie(String nom, double[] r, double kcal, double heures) {
        if (Math.abs(r[0] - kcal) > .01 || Math.abs(r[1] / H - heures) > .001) throw new AssertionError(nom + " : " + r[0] + " kcal, " + r[1] / H + " h");
    }
    public static void main(String[] x) {
        verifie("journée complète", Calories.jour(l(0, 24, 2400), l(10, 11, 300), 0, 24 * H), 2400, 0);
        verifie("heures à venir ignorées", Calories.jour(l(0, 10, 1000), l(), 0, 16 * H), 1000, 6);
        verifie("activité ajoutée dans les trous seulement", Calories.jour(l(0, 10, 1000), l(9, 11, 200), 0, 16 * H), 1100, 6);
        verifie("séance déjà dans le total", Calories.jour(l(0, 24, 2400, 18, 19, 600), l(), 0, 24 * H), 2400, 0);
        verifie("relevés qui se chevauchent", Calories.jour(l(0, 2, 200, 1, 3, 200), l(4, 5, 50, 4, 5, 50), 0, 6 * H), 350, 3);
        verifie("nuit à cheval sur minuit", Calories.jour(l(-2, 6, 800), l(), 0, 24 * H), 600, 18);
        verifie("aucun relevé ce jour", Calories.jour(l(30, 31, 100), l(), 0, 24 * H), 0, 24);
        if (!(Calories.note(new double[]{2400, 0}) > Calories.note(new double[]{1600, 0}))) throw new AssertionError("source");
        System.out.println("OK calories");
    }
}
