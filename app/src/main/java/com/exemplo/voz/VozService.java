package com.exemplo.voz;

import android.app.*;
import android.content.Intent;
import android.net.Uri;
import android.os.*;
import android.speech.*;
import java.util.ArrayList;
import java.util.regex.Pattern;

public class VozService extends Service {
    public static String status = "Parado";

    // {formas de falar, pacote do app, site reserva}
    private static final String[][] COMANDOS = {
        {"youtube|you tube|iutube", "com.google.android.youtube", "https://youtube.com"},
        {"facebook|face book|face", "com.facebook.katana", "https://facebook.com"},
        {"instagram|insta", "com.instagram.android", "https://instagram.com"},
        {"firefox|fire fox", "org.mozilla.firefox", "https://mozilla.org/firefox"}
    };

    private final Handler handler = new Handler(Looper.getMainLooper());
    private final Runnable reiniciar = this::ouvir;
    private SpeechRecognizer voz;
    private boolean ativo;
    private int sessao;

    @Override
    public int onStartCommand(Intent i, int flags, int id) {
        if (i != null && "PARAR".equals(i.getAction())) {
            stopSelf();
            return START_NOT_STICKY;
        }
        NotificationChannel canal = new NotificationChannel("voz", "Voz", NotificationManager.IMPORTANCE_LOW);
        getSystemService(NotificationManager.class).createNotificationChannel(canal);
        PendingIntent abrir = PendingIntent.getActivity(this, 0,
                new Intent(this, MainActivity.class), PendingIntent.FLAG_IMMUTABLE);
        PendingIntent parar = PendingIntent.getService(this, 1,
                new Intent(this, VozService.class).setAction("PARAR"), PendingIntent.FLAG_IMMUTABLE);
        startForeground(1, new Notification.Builder(this, "voz")
                .setContentTitle("Comando de Voz ouvindo")
                .setSmallIcon(android.R.drawable.ic_btn_speak_now)
                .setContentIntent(abrir)
                .addAction(android.R.drawable.ic_media_pause, "Parar", parar)
                .build());
        if (!ativo) {
            ativo = true;
            ouvir();
        }
        return START_NOT_STICKY;
    }

    private void ouvir() {
        if (!ativo) return;
        final int minha = ++sessao;
        if (voz != null) voz.destroy();
        voz = SpeechRecognizer.createSpeechRecognizer(this);
        voz.setRecognitionListener(new RecognitionListener() {
            public void onReadyForSpeech(Bundle b) {
                if (minha != sessao) return;
                status = "Pode falar";
                agendar(15000);
            }
            public void onBeginningOfSpeech() {
                if (minha == sessao) agendar(15000);
            }
            public void onPartialResults(Bundle b) {
                if (minha == sessao) analisar(b);
            }
            public void onResults(Bundle b) {
                if (minha != sessao) return;
                if (!analisar(b)) agendar(400);
            }
            public void onError(int e) {
                if (minha != sessao) return;
                if (e == SpeechRecognizer.ERROR_INSUFFICIENT_PERMISSIONS) {
                    status = "Sem permissão de microfone (app ou app do Google)";
                    agendar(5000);
                } else if (e == SpeechRecognizer.ERROR_NETWORK || e == SpeechRecognizer.ERROR_NETWORK_TIMEOUT) {
                    status = "Sem internet, tentando de novo";
                    agendar(5000);
                } else if (e == SpeechRecognizer.ERROR_NO_MATCH || e == SpeechRecognizer.ERROR_SPEECH_TIMEOUT) {
                    agendar(400);
                } else {
                    status = "Erro " + e + ", tentando de novo";
                    agendar(2000);
                }
            }
            public void onRmsChanged(float v) {}
            public void onBufferReceived(byte[] b) {}
            public void onEndOfSpeech() {}
            public void onEvent(int t, Bundle b) {}
        });
        agendar(15000); // se a escuta travar, reinicia sozinha
        voz.startListening(new Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH)
                .putExtra(RecognizerIntent.EXTRA_LANGUAGE_MODEL, RecognizerIntent.LANGUAGE_MODEL_FREE_FORM)
                .putExtra(RecognizerIntent.EXTRA_LANGUAGE, "pt-BR")
                .putExtra(RecognizerIntent.EXTRA_PARTIAL_RESULTS, true)
                .putExtra(RecognizerIntent.EXTRA_MAX_RESULTS, 5));
    }

    private void agendar(int ms) {
        handler.removeCallbacks(reiniciar);
        handler.postDelayed(reiniciar, ms);
    }

    private boolean analisar(Bundle b) {
        ArrayList<String> frases = b.getStringArrayList(SpeechRecognizer.RESULTS_RECOGNITION);
        if (frases == null) return false;
        for (String frase : frases) {
            if (frase.isEmpty()) continue;
            status = "Ouvi: " + frase;
            for (String[] c : COMANDOS) {
                if (Pattern.compile("\\b(" + c[0] + ")\\b").matcher(frase.toLowerCase()).find()) {
                    sessao++; // ignora o resto desta escuta
                    abrirApp(c);
                    agendar(2500);
                    return true;
                }
            }
        }
        return false;
    }

    private void abrirApp(String[] c) {
        Intent app = getPackageManager().getLaunchIntentForPackage(c[1]);
        if (app == null) app = new Intent(Intent.ACTION_VIEW, Uri.parse(c[2]));
        try {
            startActivity(app.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK));
        } catch (Exception e) {
            status = "Não consegui abrir: " + e.getMessage();
        }
    }

    @Override
    public void onDestroy() {
        ativo = false;
        sessao++;
        handler.removeCallbacksAndMessages(null);
        if (voz != null) voz.destroy();
        status = "Parado";
    }

    @Override
    public IBinder onBind(Intent i) { return null; }
}