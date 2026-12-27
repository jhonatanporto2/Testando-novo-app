package com.exemplo.voz;

import android.Manifest;
import android.app.Activity;
import android.content.Intent;
import android.content.pm.PackageManager;
import android.net.Uri;
import android.os.*;
import android.provider.Settings;
import android.speech.SpeechRecognizer;
import android.widget.*;

public class MainActivity extends Activity {
    private final Handler handler = new Handler(Looper.getMainLooper());
    private TextView texto;
    private final Runnable atualizar = new Runnable() {
        public void run() {
            texto.setText(VozService.status);
            handler.postDelayed(this, 500);
        }
    };

    @Override
    protected void onCreate(Bundle b) {
        super.onCreate(b);
        LinearLayout tela = new LinearLayout(this);
        tela.setOrientation(LinearLayout.VERTICAL);
        tela.setPadding(48, 200, 48, 48);
        texto = new TextView(this);
        texto.setTextSize(22);
        texto.setPadding(0, 0, 0, 48);
        tela.addView(texto);
        botao(tela, "Começar a ouvir", this::iniciar);
        botao(tela, "Parar", () -> stopService(new Intent(this, VozService.class)));
        botao(tela, "Ajustes de bateria", () ->
                startActivity(new Intent(Settings.ACTION_IGNORE_BATTERY_OPTIMIZATION_SETTINGS)));
        setContentView(tela);
    }

    private void botao(LinearLayout tela, String nome, Runnable acao) {
        Button b = new Button(this);
        b.setText(nome);
        b.setOnClickListener(v -> acao.run());
        tela.addView(b);
    }

    @Override
    protected void onResume() {
        super.onResume();
        handler.post(atualizar);
    }

    @Override
    protected void onPause() {
        super.onPause();
        handler.removeCallbacks(atualizar);
    }

    private void iniciar() {
        if (checkSelfPermission(Manifest.permission.RECORD_AUDIO) != PackageManager.PERMISSION_GRANTED) {
            String[] p = Build.VERSION.SDK_INT >= 33
                    ? new String[]{Manifest.permission.RECORD_AUDIO, Manifest.permission.POST_NOTIFICATIONS}
                    : new String[]{Manifest.permission.RECORD_AUDIO};
            requestPermissions(p, 1);
        } else if (!SpeechRecognizer.isRecognitionAvailable(this)) {
            Toast.makeText(this, "Instale ou ative o app do Google", Toast.LENGTH_LONG).show();
        } else if (!Settings.canDrawOverlays(this)) {
            Toast.makeText(this, "Ative 'sobrepor a outros apps', volte e toque de novo", Toast.LENGTH_LONG).show();
            startActivity(new Intent(Settings.ACTION_MANAGE_OVERLAY_PERMISSION,
                    Uri.parse("package:" + getPackageName())));
        } else {
            startForegroundService(new Intent(this, VozService.class));
        }
    }
}