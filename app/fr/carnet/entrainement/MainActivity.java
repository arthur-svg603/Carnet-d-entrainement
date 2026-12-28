package fr.carnet.entrainement;

import android.app.Activity;
import android.app.AlertDialog;
import android.content.Intent;
import android.content.pm.PackageManager;
import android.hardware.*;
import android.net.Uri;
import android.os.*;
import android.provider.Settings;
import android.util.AtomicFile;
import android.webkit.*;
import java.io.*;
import java.nio.charset.StandardCharsets;
import java.time.LocalDate;
import org.json.*;

public class MainActivity extends Activity {
    private static final String PAGE = "file:///android_asset/index.html";
    private static final int ACCES = 1, SAUVER = 2, OUVRIR = 3, MARCHE = 4;
    private static final String COMPTER = android.Manifest.permission.ACTIVITY_RECOGNITION;
    private static SensorEventListener garde; // garde le compteur du téléphone allumé tant que l'app est en mémoire
    private String attentePas;
    private WebView w;
    private String aSauver;
    private String[] attente; // lecture mise de côté pendant la demande d'autorisation

    @Override protected void onCreate(Bundle b) {
        super.onCreate(b);
        w = new WebView(this);
        w.setBackgroundColor(getColor(R.color.fond));
        w.getSettings().setJavaScriptEnabled(true);
        w.getSettings().setDomStorageEnabled(true);
        w.getSettings().setTextZoom(100);
        w.getSettings().setBlockNetworkLoads(true); // la page n'a pas accès à Internet, seule la classe Garmin l'a
        w.addJavascriptInterface(new Pont(), "Android");
        w.setWebViewClient(new WebViewClient() {
            // Seule la page de l'app a accès au pont : aucune autre ne s'ouvre ici. Elle peut se recharger elle-même
            @Override public boolean shouldOverrideUrlLoading(WebView v, WebResourceRequest r) { return !PAGE.equals(r.getUrl().toString()); }
        });
        w.loadUrl(PAGE);
        setContentView(w);
        explique(getIntent());
    }

    @Override protected void onNewIntent(Intent i) { super.onNewIntent(i); explique(i); }

    private void explique(Intent i) {
        if (i == null || !"android.intent.action.VIEW_PERMISSION_USAGE".equals(i.getAction())) return;
        new AlertDialog.Builder(this).setTitle("Tes données restent ici")
            .setMessage("Le carnet lit tes pas, ton sommeil, tes calories, ton cœur, ton poids et tes courses pour les afficher. Il ne modifie rien dans Santé Connect et n'envoie ces données à personne. Il ne contacte que Garmin, et seulement si tu ajoutes ta clé dans les paramètres. Tes données ne quittent ton téléphone que si tu crées toi-même une sauvegarde ou si la sauvegarde Google du téléphone est activée.")
            .setPositiveButton("Compris", null).show();
    }

    @SuppressWarnings("deprecation")
    @Override public void onBackPressed() {
        w.evaluateJavascript("(()=>{const d=document.querySelector('dialog[open]');if(d)d.close();return !!d})()", r -> { if (!"true".equals(r)) moveTaskToBack(true); });
    }

    private void repond(String id, JSONObject o) {
        runOnUiThread(() -> w.evaluateJavascript("carnetReponse(" + JSONObject.quote(id) + "," + o + ")", null));
    }

    private void erreur(String id, String code) {
        try { repond(id, new JSONObject().put("erreur", code)); } catch (JSONException e) { throw new IllegalStateException(e); }
    }

    private void lire(String id, String debut, String fin) {
        new Thread(() -> {
            try { repond(id, new Sante(this).lire(LocalDate.parse(debut), LocalDate.parse(fin))); }
            catch (Exception e) { android.util.Log.w("Carnet", e); erreur(id, "lecture"); }
        }).start();
    }

    private boolean peutCompter() { return checkSelfPermission(COMPTER) == PackageManager.PERMISSION_GRANTED; }

    /** Lit le compteur de pas du téléphone, note l'écart depuis la dernière fois et rend les pas de chaque jour. */
    private void lirePas(String id) {
        SensorManager m = getSystemService(SensorManager.class);
        Sensor s = m.getDefaultSensor(Sensor.TYPE_STEP_COUNTER);
        if (s == null || !peutCompter()) { rendPas(id, false, null); return; }
        if (garde == null) {
            garde = new SensorEventListener() {
                @Override public void onSensorChanged(SensorEvent e) { }
                @Override public void onAccuracyChanged(Sensor x, int n) { }
            };
            ((SensorManager) getApplicationContext().getSystemService(SENSOR_SERVICE)).registerListener(garde, s, SensorManager.SENSOR_DELAY_NORMAL);
        }
        Handler h = new Handler(Looper.getMainLooper());
        SensorEventListener[] l = new SensorEventListener[1];
        Runnable tard = () -> { m.unregisterListener(l[0]); rendPas(id, true, null); }; // capteur muet : on rend ce qui est déjà noté
        l[0] = new SensorEventListener() {
            private boolean fini;
            @Override public void onSensorChanged(SensorEvent e) {
                if (fini) return;
                fini = true; h.removeCallbacks(tard); m.unregisterListener(this); rendPas(id, true, (long) e.values[0]);
            }
            @Override public void onAccuracyChanged(Sensor x, int n) { }
        };
        h.postDelayed(tard, 3000);
        m.registerListener(l[0], s, SensorManager.SENSOR_DELAY_FASTEST);
    }

    private void rendPas(String id, boolean actif, Long compteur) {
        AtomicFile f = new AtomicFile(new File(getNoBackupFilesDir(), "pas"));
        Pas pas = new Pas();
        try (InputStream in = f.openRead()) { pas.charger(in); }
        catch (FileNotFoundException e) { /* premier relevé */ }
        catch (IOException | IllegalArgumentException e) { android.util.Log.w("Carnet", e); pas = new Pas(); }
        if (compteur != null) {
            long t = System.currentTimeMillis();
            pas.releve(compteur, t, Settings.Global.getInt(getContentResolver(), Settings.Global.BOOT_COUNT, 0), t - SystemClock.elapsedRealtime());
            FileOutputStream o = null;
            try { o = f.startWrite(); pas.ecrire(o); f.finishWrite(o); }
            catch (IOException e) { f.failWrite(o); android.util.Log.w("Carnet", e); }
        }
        try { repond(id, new JSONObject().put("actif", actif).put("jours", new JSONObject(pas.jours()))); }
        catch (JSONException e) { throw new IllegalStateException(e); }
    }

    @Override public void onRequestPermissionsResult(int code, String[] p, int[] r) {
        if (code == MARCHE && attentePas != null) { String id = attentePas; attentePas = null; lirePas(id); return; }
        if (code != ACCES || attente == null) return;
        String[] a = attente; attente = null;
        if (Sante.unAcces(this)) lire(a[0], a[1], a[2]); else erreur(a[0], "refus");
    }

    @Override protected void onActivityResult(int code, int res, Intent i) {
        Uri u = res == RESULT_OK && i != null ? i.getData() : null;
        if (code == SAUVER) {
            String s = aSauver; aSauver = null;
            if (u == null || s == null) { erreur("sauver", "annule"); return; }
            try (OutputStream o = getContentResolver().openOutputStream(u, "wt")) { o.write(s.getBytes(StandardCharsets.UTF_8)); repond("sauver", new JSONObject()); }
            catch (Exception e) { erreur("sauver", "ecriture"); }
        } else if (code == OUVRIR) {
            if (u == null) { erreur("ouvrir", "annule"); return; }
            try (InputStream in = getContentResolver().openInputStream(u)) {
                ByteArrayOutputStream o = new ByteArrayOutputStream(); byte[] t = new byte[8192];
                for (int n; (n = in.read(t)) > 0; ) { o.write(t, 0, n); if (o.size() > 20_000_000) throw new IOException("trop gros"); }
                repond("ouvrir", new JSONObject().put("texte", o.toString("UTF-8")));
            } catch (Exception e) { erreur("ouvrir", "lecture"); }
        }
    }

    private interface Demande { JSONObject faire() throws Exception; }

    private void garmin(String id, Demande d) {
        new Thread(() -> {
            try { repond(id, d.faire()); }
            catch (Garmin.Souci e) { android.util.Log.w("Carnet", e.getMessage()); erreur(id, e.code); }
            catch (IOException e) { erreur(id, "reseau"); }
            catch (Exception e) { android.util.Log.w("Carnet", e.getClass().getName()); erreur(id, "lecture"); }
        }).start();
    }

    /** Ce que la page peut demander au téléphone. */
    private class Pont {
        private final AtomicFile f = new AtomicFile(new File(getFilesDir(), "carnet.json"));

        /** « absent » si rien n'a jamais été écrit, « illisible » en cas de panne : la page ne doit alors rien écraser. */
        @JavascriptInterface public synchronized String charger() {
            try { return new String(f.readFully(), StandardCharsets.UTF_8); }
            catch (FileNotFoundException e) { return "absent"; }
            catch (IOException e) { return "illisible"; }
        }

        @JavascriptInterface public synchronized boolean ecrire(String s) {
            FileOutputStream o = null;
            try { o = f.startWrite(); o.write(s.getBytes(StandardCharsets.UTF_8)); f.finishWrite(o); return true; }
            catch (IOException e) { f.failWrite(o); return false; }
        }

        // Hors des sauvegardes de Google. La page peut poser ou retirer la clé, jamais la relire
        private final AtomicFile cle = new AtomicFile(new File(getNoBackupFilesDir(), "garmin"));
        private final Garmin garmin = new Garmin(Garmin.SERVEUR);

        @JavascriptInterface public boolean garminLie() { return cle.getBaseFile().exists(); }

        @JavascriptInterface public void garminRetirer() { cle.delete(); }

        @JavascriptInterface public void garminConnecter(String id, String c) {
            garmin(id, () -> {
                garmin.connecter(c); // une clé refusée n'est pas gardée
                FileOutputStream o = null;
                try { o = cle.startWrite(); o.write(c.getBytes(StandardCharsets.UTF_8)); cle.finishWrite(o); }
                catch (IOException e) { cle.failWrite(o); throw new IllegalStateException("stockage"); }
                return new JSONObject();
            });
        }

        @JavascriptInterface public void garminLire(String id, String fin) {
            garmin(id, () -> new JSONObject(garmin.lire(new String(cle.readFully(), StandardCharsets.UTF_8), LocalDate.parse(fin))));
        }

        @JavascriptInterface public void garminPage() {
            runOnUiThread(() -> {
                try { startActivity(new Intent(Intent.ACTION_VIEW, Uri.parse("https://connect.garmin.com/app/settings/personalApiToken"))); }
                catch (android.content.ActivityNotFoundException e) { android.util.Log.w("Carnet", "pas de navigateur"); }
            });
        }

        @JavascriptInterface public void pas(String id, boolean demander) {
            runOnUiThread(() -> {
                if (!demander || peutCompter() || getSystemService(SensorManager.class).getDefaultSensor(Sensor.TYPE_STEP_COUNTER) == null) { lirePas(id); return; }
                if (attentePas != null) erreur(attentePas, "refus");
                attentePas = id;
                requestPermissions(new String[]{COMPTER}, MARCHE);
            });
        }

        @JavascriptInterface public void sante(String id, String debut, String fin, boolean demander) {
            runOnUiThread(() -> {
                if (Build.VERSION.SDK_INT < 34) erreur(id, "version");
                else if (demander && !tous()) {
                    if (attente != null) erreur(attente[0], "refus");
                    attente = new String[]{id, debut, fin};
                    requestPermissions(Sante.ACCES, ACCES);
                } else if (Sante.unAcces(MainActivity.this)) lire(id, debut, fin);
                else erreur(id, "refus");
            });
        }

        private boolean tous() { for (String p : Sante.ACCES) if (!Sante.permis(MainActivity.this, p)) return false; return true; }

        @JavascriptInterface public void sauver(String s, String nom) {
            runOnUiThread(() -> {
                aSauver = s;
                startActivityForResult(new Intent(Intent.ACTION_CREATE_DOCUMENT).addCategory(Intent.CATEGORY_OPENABLE).setType("application/json").putExtra(Intent.EXTRA_TITLE, nom), SAUVER);
            });
        }

        @JavascriptInterface public void ouvrir() {
            runOnUiThread(() -> startActivityForResult(new Intent(Intent.ACTION_OPEN_DOCUMENT).addCategory(Intent.CATEGORY_OPENABLE).setType("*/*"), OUVRIR));
        }
    }
}
