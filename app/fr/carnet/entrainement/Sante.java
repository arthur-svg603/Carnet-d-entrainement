package fr.carnet.entrainement;

import android.content.Context;
import android.content.pm.PackageManager;
import android.health.connect.*;
import android.health.connect.datatypes.*;
import android.health.connect.datatypes.units.*;
import android.os.OutcomeReceiver;
import java.time.*;
import java.util.*;
import java.util.concurrent.*;
import org.json.*;

/** Lecture seule de Santé Connect. Classe à part : elle n'existe qu'à partir d'Android 14. */
final class Sante {
    static final String[] ACCES = {HealthPermissions.READ_STEPS, HealthPermissions.READ_SLEEP, HealthPermissions.READ_TOTAL_CALORIES_BURNED, HealthPermissions.READ_ACTIVE_CALORIES_BURNED,
        HealthPermissions.READ_RESTING_HEART_RATE, HealthPermissions.READ_HEART_RATE_VARIABILITY, HealthPermissions.READ_WEIGHT,
        HealthPermissions.READ_EXERCISE, HealthPermissions.READ_DISTANCE};

    interface Depot<T> { void mettre(JSONObject jour, T valeur) throws JSONException; }
    interface Etape { void faire() throws Exception; }

    private final Context c;
    private final HealthConnectManager m;
    private final ZoneId zone = ZoneId.systemDefault();
    private final TreeMap<String, JSONObject> jours = new TreeMap<>();
    private final JSONArray courses = new JSONArray();
    private int lus, rates;

    Sante(Context c) { this.c = c; m = c.getSystemService(HealthConnectManager.class); }

    static boolean permis(Context c, String p) { return c.checkSelfPermission(p) == PackageManager.PERMISSION_GRANTED; }
    static boolean unAcces(Context c) { for (String p : ACCES) if (permis(c, p)) return true; return false; }

    JSONObject lire(LocalDate debut, LocalDate fin) throws JSONException {
        if (m == null) return new JSONObject().put("erreur", "absente");
        LocalDateTime d = debut.atStartOfDay(), f = fin.plusDays(1).atStartOfDay();
        etape(HealthPermissions.READ_STEPS, () -> parJour(d, f, StepsRecord.STEPS_COUNT_TOTAL, (j, v) -> j.put("steps", v)));
        etape(HealthPermissions.READ_TOTAL_CALORIES_BURNED, () -> calories(d, f));
        etape(HealthPermissions.READ_RESTING_HEART_RATE, () -> parJour(d, f, RestingHeartRateRecord.BPM_AVG, (j, v) -> j.put("restingHR", v)));
        etape(HealthPermissions.READ_WEIGHT, () -> parJour(d, f, WeightRecord.WEIGHT_AVG, (j, v) -> j.put("weight", Math.round(v.getInGrams() / 100) / 10.0)));
        etape(HealthPermissions.READ_HEART_RATE_VARIABILITY, () -> vfc(d, f));
        etape(HealthPermissions.READ_SLEEP, () -> sommeil(d, f));
        etape(HealthPermissions.READ_EXERCISE, () -> courses(d, f));
        // Tout a échoué : ne pas faire passer une panne pour « aucune donnée »
        if (lus == 0) return new JSONObject().put("erreur", rates == 0 ? "refus" : "lecture");
        return new JSONObject().put("jours", new JSONArray(jours.values())).put("courses", courses);
    }

    /** Un type illisible ou refusé n'empêche pas de lire les autres. */
    private void etape(String permission, Etape e) {
        if (!permis(c, permission)) return;
        try { e.faire(); lus++; } catch (Exception x) { rates++; android.util.Log.w("Carnet", permission, x); }
    }

    private JSONObject jour(LocalDate d) throws JSONException {
        JSONObject j = jours.get(d.toString());
        if (j == null) jours.put(d.toString(), j = new JSONObject().put("id", d.toString()));
        return j;
    }

    private <T> void parJour(LocalDateTime d, LocalDateTime f, AggregationType<T> type, Depot<T> depot) throws Exception {
        CompletableFuture<List<AggregateRecordsGroupedByPeriodResponse<T>>> r = new CompletableFuture<>();
        m.aggregateGroupByPeriod(new AggregateRecordsRequest.Builder<T>(new LocalTimeRangeFilter.Builder().setStartTime(d).setEndTime(f).build())
            .addAggregationType(type).build(), Period.ofDays(1), Runnable::run, vers(r));
        for (AggregateRecordsGroupedByPeriodResponse<T> g : r.get(40, TimeUnit.SECONDS)) {
            T v = g.get(type);
            // Sans source, Santé Connect peut proposer une valeur théorique : on l'ignore
            if (v != null && !g.getDataOrigins(type).isEmpty()) depot.mettre(jour(g.getStartTime().toLocalDate()), v);
        }
    }

    private void calories(LocalDateTime d, LocalDateTime f) throws Exception {
        Map<String, List<double[]>> totaux = new HashMap<>(), actives = new HashMap<>();
        for (TotalCaloriesBurnedRecord x : tout(TotalCaloriesBurnedRecord.class, d, f)) range(totaux, x, x.getEnergy());
        if (permis(c, HealthPermissions.READ_ACTIVE_CALORIES_BURNED))
            for (ActiveCaloriesBurnedRecord x : tout(ActiveCaloriesBurnedRecord.class, d, f)) range(actives, x, x.getEnergy());
        Set<String> sources = new HashSet<>(totaux.keySet()); sources.addAll(actives.keySet());
        for (Map<String, List<double[]>> t : List.of(totaux, actives)) for (List<double[]> l : t.values()) l.sort(Comparator.comparingDouble(r -> r[0]));
        long maintenant = Instant.now().getEpochSecond();
        for (LocalDate j = d.toLocalDate(); j.isBefore(f.toLocalDate()); j = j.plusDays(1)) {
            double a = j.atStartOfDay(zone).toEpochSecond(), b = Math.min(maintenant, j.plusDays(1).atStartOfDay(zone).toEpochSecond());
            double[] mieux = null;
            for (String s : sources) {
                double[] r = Calories.jour(totaux.getOrDefault(s, List.of()), actives.getOrDefault(s, List.of()), a, b);
                if (r[0] > 0 && (mieux == null || Calories.note(r) > Calories.note(mieux))) mieux = r;
            }
            if (mieux != null) jour(j).put("kcal", Math.round(mieux[0])).put("trou", Math.round(mieux[1]));
        }
    }

    private static void range(Map<String, List<double[]>> t, IntervalRecord x, Energy e) {
        t.computeIfAbsent(String.valueOf(x.getMetadata().getDataOrigin().getPackageName()), k -> new ArrayList<>())
            .add(new double[]{x.getStartTime().getEpochSecond(), x.getEndTime().getEpochSecond(), e.getInCalories() / 1000});
    }

    private void vfc(LocalDateTime d, LocalDateTime f) throws Exception {
        Map<LocalDate, double[]> t = new HashMap<>();
        for (HeartRateVariabilityRmssdRecord x : tout(HeartRateVariabilityRmssdRecord.class, d, f)) {
            double[] a = t.computeIfAbsent(x.getTime().atZone(zone).toLocalDate(), k -> new double[2]);
            a[0] += x.getHeartRateVariabilityMillis(); a[1]++;
        }
        for (Map.Entry<LocalDate, double[]> e : t.entrySet()) jour(e.getKey()).put("hrv", Math.round(e.getValue()[0] / e.getValue()[1]));
    }

    /** Sommeil rangé au jour du réveil. Si deux apps notent la même nuit, on garde la plus complète au lieu d'additionner. */
    private void sommeil(LocalDateTime d, LocalDateTime f) throws Exception {
        Map<LocalDate, Map<String, Long>> t = new HashMap<>();
        for (SleepSessionRecord s : tout(SleepSessionRecord.class, d.minusDays(1), f)) {
            long sec = Duration.between(s.getStartTime(), s.getEndTime()).getSeconds();
            for (SleepSessionRecord.Stage e : s.getStages()) {
                int k = e.getType();
                if (k == SleepSessionRecord.StageType.STAGE_TYPE_AWAKE || k == SleepSessionRecord.StageType.STAGE_TYPE_AWAKE_IN_BED || k == SleepSessionRecord.StageType.STAGE_TYPE_AWAKE_OUT_OF_BED)
                    sec -= Duration.between(e.getStartTime(), e.getEndTime()).getSeconds();
            }
            t.computeIfAbsent(s.getEndTime().atZone(zone).toLocalDate(), k -> new HashMap<>())
                .merge(String.valueOf(s.getMetadata().getDataOrigin().getPackageName()), Math.max(0, sec), Long::sum);
        }
        for (Map.Entry<LocalDate, Map<String, Long>> e : t.entrySet())
            if (!e.getKey().isBefore(d.toLocalDate())) jour(e.getKey()).put("sleepSecs", Collections.max(e.getValue().values()));
    }

    private void courses(LocalDateTime d, LocalDateTime f) throws Exception {
        if (!permis(c, HealthPermissions.READ_DISTANCE)) return;
        for (ExerciseSessionRecord s : tout(ExerciseSessionRecord.class, d, f)) {
            int k = s.getExerciseType();
            if (k != ExerciseSessionType.EXERCISE_SESSION_TYPE_RUNNING && k != ExerciseSessionType.EXERCISE_SESSION_TYPE_RUNNING_TREADMILL) continue;
            Length km = pendant(s, DistanceRecord.DISTANCE_TOTAL);
            Energy kcal = permis(c, HealthPermissions.READ_TOTAL_CALORIES_BURNED) ? pendant(s, TotalCaloriesBurnedRecord.ENERGY_TOTAL) : null;
            String quand = s.getStartTime().atZone(zone).toLocalDateTime().toString();
            JSONObject o = new JSONObject().put("id", s.getMetadata().getId()).put("type", "Run").put("date", quand).put("start_date_local", quand)
                .put("duration_sec", Duration.between(s.getStartTime(), s.getEndTime()).getSeconds()).put("distance_m", km == null ? 0 : km.getInMeters());
            if (kcal != null) o.put("calories", Math.round(kcal.getInCalories() / 1000));
            courses.put(o);
        }
    }

    private <T> T pendant(ExerciseSessionRecord s, AggregationType<T> type) throws Exception {
        CompletableFuture<AggregateRecordsResponse<T>> r = new CompletableFuture<>();
        m.aggregate(new AggregateRecordsRequest.Builder<T>(new TimeInstantRangeFilter.Builder().setStartTime(s.getStartTime()).setEndTime(s.getEndTime()).build())
            .addAggregationType(type).build(), Runnable::run, vers(r));
        return r.get(40, TimeUnit.SECONDS).get(type);
    }

    private <T extends android.health.connect.datatypes.Record> List<T> tout(Class<T> type, LocalDateTime d, LocalDateTime f) throws Exception {
        List<T> l = new ArrayList<>();
        long page = -1;
        do {
            ReadRecordsRequestUsingFilters.Builder<T> b = new ReadRecordsRequestUsingFilters.Builder<>(type)
                .setTimeRangeFilter(new LocalTimeRangeFilter.Builder().setStartTime(d).setEndTime(f).build()).setPageSize(5000);
            if (page != -1) b.setPageToken(page);
            CompletableFuture<ReadRecordsResponse<T>> r = new CompletableFuture<>();
            m.readRecords(b.build(), Runnable::run, vers(r));
            ReadRecordsResponse<T> x = r.get(40, TimeUnit.SECONDS);
            l.addAll(x.getRecords());
            page = x.getNextPageToken();
        } while (page != -1);
        return l;
    }

    private static <R> OutcomeReceiver<R, HealthConnectException> vers(CompletableFuture<R> f) {
        return new OutcomeReceiver<R, HealthConnectException>() {
            @Override public void onResult(R r) { f.complete(r); }
            @Override public void onError(HealthConnectException e) { f.completeExceptionally(e); }
        };
    }
}
