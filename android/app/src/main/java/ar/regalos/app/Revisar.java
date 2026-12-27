package ar.regalos.app;

import android.app.Notification;
import android.app.NotificationManager;
import android.app.PendingIntent;
import android.app.job.JobInfo;
import android.app.job.JobParameters;
import android.app.job.JobScheduler;
import android.app.job.JobService;
import android.content.ComponentName;
import android.content.Context;
import android.content.Intent;
import android.content.SharedPreferences;
import java.io.ByteArrayOutputStream;
import java.io.InputStream;
import java.net.HttpURLConnection;
import java.net.URL;
import org.json.JSONObject;

/** Cada tanto mira si se publicó algo nuevo con aviso y le manda una notificación. */
public class Revisar extends JobService {
    static final int JOB = 77;
    static final int NOTI = 900;

    static void programar(Context ctx) {
        JobScheduler js = ctx.getSystemService(JobScheduler.class);
        if (js == null) return;
        for (JobInfo j : js.getAllPendingJobs()) if (j.getId() == JOB) return;
        JobInfo info = new JobInfo.Builder(JOB, new ComponentName(ctx, Revisar.class))
                .setRequiredNetworkType(JobInfo.NETWORK_TYPE_ANY)
                .setPeriodic(15 * 60 * 1000L)
                .setPersisted(true)
                .build();
        try { js.schedule(info); } catch (Exception ignored) { }
    }

    static String leerAviso() throws Exception {
        HttpURLConnection c = (HttpURLConnection) new URL(MainActivity.DATOS + "manifest.json?t=" + System.currentTimeMillis()).openConnection();
        c.setUseCaches(false);
        c.setConnectTimeout(15000);
        c.setReadTimeout(15000);
        try (InputStream in = c.getInputStream()) {
            ByteArrayOutputStream out = new ByteArrayOutputStream();
            byte[] b = new byte[8192];
            int n;
            while ((n = in.read(b)) > 0) out.write(b, 0, n);
            return new JSONObject(out.toString("UTF-8")).optString("aviso", "");
        } finally { c.disconnect(); }
    }

    static void revisar(Context ctx, boolean avisar) {
        try {
            String aviso = leerAviso();
            SharedPreferences p = ctx.getSharedPreferences("avisos", MODE_PRIVATE);
            if (!p.contains("ultimo")) { p.edit().putString("ultimo", aviso).apply(); return; }
            if (aviso.isEmpty() || aviso.equals(p.getString("ultimo", ""))) return;
            p.edit().putString("ultimo", aviso).apply();
            if (!avisar) return;
            Avisos.crearCanal(ctx);
            Intent ia = new Intent(ctx, MainActivity.class).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_CLEAR_TOP | Intent.FLAG_ACTIVITY_SINGLE_TOP).putExtra("sorpresa", true);
            PendingIntent abrir = PendingIntent.getActivity(ctx, NOTI, ia, PendingIntent.FLAG_IMMUTABLE | PendingIntent.FLAG_UPDATE_CURRENT);
            Notification n = new Notification.Builder(ctx, Avisos.CANAL)
                    .setSmallIcon(R.drawable.ic_noti)
                    .setColor(0xFF1F5A3F)
                    .setContentTitle("HAY UN NUEVO REGALO SORPRESA")
                    .setContentText("Abrí la app para verlo 🎁")
                    .setContentIntent(abrir)
                    .setAutoCancel(true)
                    .build();
            try { ctx.getSystemService(NotificationManager.class).notify(NOTI, n); } catch (SecurityException ignored) { }
        } catch (Exception ignored) { }
    }

    @Override
    public boolean onStartJob(JobParameters params) {
        new Thread(() -> { revisar(getApplicationContext(), true); jobFinished(params, false); }).start();
        return true;
    }

    @Override
    public boolean onStopJob(JobParameters params) { return true; }
}
