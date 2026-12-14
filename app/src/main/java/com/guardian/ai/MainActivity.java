package com.guardian.ai;

import android.Manifest;
import android.app.Activity;
import android.app.NotificationManager;
import android.content.Intent;
import android.content.Context;
import android.content.SharedPreferences;
import android.content.pm.PackageManager;
import android.graphics.Color;
import android.os.Build;
import android.os.Bundle;
import android.provider.Settings;
import android.speech.RecognitionListener;
import android.speech.RecognizerIntent;
import android.speech.SpeechRecognizer;
import android.speech.tts.TextToSpeech;
import android.speech.tts.UtteranceProgressListener;
import android.view.View;
import android.widget.*;
import androidx.work.ExistingPeriodicWorkPolicy;
import androidx.work.PeriodicWorkRequest;
import androidx.work.WorkManager;
import java.text.DateFormat;
import java.util.ArrayList;
import java.util.Date;
import java.util.Locale;
import java.util.concurrent.TimeUnit;

public final class MainActivity extends Activity {
    private final GuardianBrain brain = new GuardianBrain();
    private TextView health, chat, voiceStatus;
    private EditText input;
    private Button voiceButton;
    private ScrollView scroll;
    private SpeechRecognizer recognizer;
    private TextToSpeech tts;
    private boolean ttsReady, voiceActive, foreground;
    private int session, voiceRetries, refreshSequence;
    private final android.os.Handler voiceHandler = new android.os.Handler(android.os.Looper.getMainLooper());
    private final java.util.concurrent.ExecutorService displayIo = java.util.concurrent.Executors.newSingleThreadExecutor();
    private HealthSnapshot displayed;
    private CloudConversation cloud;
    private boolean conversationBusy;
    private int conversationGeneration;
    private final java.util.concurrent.ExecutorService conversationIo = java.util.concurrent.Executors.newSingleThreadExecutor();
    private Button connectionButton;
    private TextView answerMode;
    private SharedPreferences prefs;
    private static final int MIC = 10, NOTIFICATIONS = 11;

    @Override public void onCreate(Bundle state) {
        super.onCreate(state);
        prefs = getSharedPreferences(HealthWorker.PREFS, MODE_PRIVATE);
        LinearLayout page = new LinearLayout(this);
        page.setOrientation(LinearLayout.VERTICAL);
        int pad = (int) (20 * getResources().getDisplayMetrics().density);
        page.setPadding(pad, pad, pad, pad);
        page.setBackgroundColor(Color.rgb(245, 248, 252));
        if (Build.VERSION.SDK_INT >= 35) {
            page.setOnApplyWindowInsetsListener((v, insets) -> {
                android.graphics.Insets bars = insets.getInsets(android.view.WindowInsets.Type.systemBars());
                v.setPadding(pad + bars.left, pad + bars.top, pad + bars.right, pad + bars.bottom);
                return insets;
            });
        }
        setContentView(page);
        TextView title = new TextView(this);
        title.setText("GUARDIAN"); title.setTextSize(28); title.setTextColor(Color.rgb(20, 50, 80));
        page.addView(title);
        health = new TextView(this); health.setTextSize(15); page.addView(health);
        LinearLayout healthActions = new LinearLayout(this);
        healthActions.setOrientation(LinearLayout.HORIZONTAL);
        page.addView(healthActions);
        Button refreshButton = new Button(this); refreshButton.setText("Refresh");
        refreshButton.setOnClickListener(v -> refresh());
        healthActions.addView(refreshButton, new LinearLayout.LayoutParams(0, -2, 1));
        Button details = new Button(this); details.setText("Details");
        details.setOnClickListener(v -> new android.app.AlertDialog.Builder(this).setTitle("Device health measurements • v" + BuildConfig.VERSION_NAME)
            .setMessage(displayed == null ? "Reading device..." : brain.summary(displayed))
            .setPositiveButton("Close", null).show());
        healthActions.addView(details, new LinearLayout.LayoutParams(0, -2, 1));
        connectionButton = new Button(this); connectionButton.setText("AI connection");
        connectionButton.setOnClickListener(v -> configureConnection());
        healthActions.addView(connectionButton, new LinearLayout.LayoutParams(0, -2, 1));
        Switch background = new Switch(this); background.setText("Periodic background health checks");
        background.setChecked(prefs.getBoolean("enabled", false)); page.addView(background);
        background.setOnCheckedChangeListener((b, enabled) -> {
            
            if (enabled) {
                schedule();
                if (Build.VERSION.SDK_INT >= 33 && checkSelfPermission(Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED)
                    requestPermissions(new String[]{Manifest.permission.POST_NOTIFICATIONS}, NOTIFICATIONS);
            } else {
                HealthSchedule.stop(this);
                NotificationManager nm = getSystemService(NotificationManager.class);
                if (nm != null) nm.cancel(1);
                prefs.edit().putInt("last_alert", 0).apply();
            }
        });
        if (BuildConfig.GUARDIAN_NATIVE) button(page, "Offline AI research lab", v -> {
            stopVoice();
            startActivity(new Intent(this, NativeResearchActivity.class));
        });
        button(page, "Health dashboard", v -> startActivity(new Intent(this, DashboardActivity.class)));
        button(page, "Health history & privacy", v -> HistoryPanel.show(this));
        button(page, "Resolve storage issue", v -> {
            stopVoice();
            startActivity(new Intent(this, StorageRecoveryActivity.class));
        });
        button(page, "Review battery usage", v -> {
            stopVoice();
            new android.app.AlertDialog.Builder(this).setTitle("Review battery usage?")
                .setMessage("Open Android battery usage information to review high consumption. Guardian will not alter settings or claim to have fixed battery drain from a single reading.")
                .setNegativeButton("Cancel", null)
                .setPositiveButton("Open battery usage", (d,w) -> {
                    try { startActivity(new Intent(Intent.ACTION_POWER_USAGE_SUMMARY)); }
                    catch (RuntimeException e) {
                        android.widget.Toast.makeText(this, "Battery usage screen unavailable. Use Android Settings > Battery.", android.widget.Toast.LENGTH_LONG).show();
                    }
                }).show();
        });
        voiceStatus = new TextView(this);
        voiceStatus.setText("Voice off. Speech provider may process audio remotely.");
        page.addView(voiceStatus);
        voiceButton = button(page, "Start voice conversation", v -> {
            if (voiceActive) stopVoice();
            else if (checkSelfPermission(Manifest.permission.RECORD_AUDIO) != PackageManager.PERMISSION_GRANTED)
                requestPermissions(new String[]{Manifest.permission.RECORD_AUDIO}, MIC);
            else startVoice();
        });
        answerMode = new TextView(this); answerMode.setText("Local diagnostic mode");
        page.addView(answerMode);
        scroll = new ScrollView(this);
        chat = new TextView(this); chat.setTextSize(16); chat.setText("Guardian: Ask me about your phone's current health.\n");
        chat.setTextIsSelectable(true);
        scroll.addView(chat); page.addView(scroll, new LinearLayout.LayoutParams(-1, 0, 1));
        input = new EditText(this); input.setHint("Ask about your phone"); input.setSingleLine(false);
        page.addView(input);
        button(page, "Send", v -> {
            if (conversationBusy) { android.widget.Toast.makeText(this, "Guardian is answering.", android.widget.Toast.LENGTH_SHORT).show(); return; }
            String message = input.getText().toString().trim();
            if (!message.isEmpty()) {
                stopVoice();
                input.setText("");
                reply(message, false);
            }
        });
        tts = new TextToSpeech(this, status -> runOnUiThread(() -> {
            if (status == TextToSpeech.SUCCESS && tts != null) {
                ttsReady = VoiceQuality.configure(tts, Locale.getDefault());
            }
        }));
        tts.setOnUtteranceProgressListener(new UtteranceProgressListener() {
            @Override public void onStart(String id) {}
            @Override public void onDone(String id) { runOnUiThread(() -> {
                if (voiceActive && foreground && id.equals("reply-" + session)) {
                    final int current = session;
                    voiceHandler.postDelayed(() -> { if (current == session) listen(); }, 350);
                }
            }); }
            @Override public void onError(String id) { runOnUiThread(() -> {
                if (voiceActive && id.equals("reply-" + session)) { stopVoice(); voiceStatus.setText("Speech output unavailable."); }
            }); }
        });
        if (background.isChecked()) schedule();
        refresh();
    }
    private Button button(LinearLayout page, String label, View.OnClickListener listener) {
        Button b = new Button(this); b.setText(label); b.setOnClickListener(listener); page.addView(b); return b;
    }
    private void configureConnection() {
        stopVoice();
        if (cloud != null) {
            disconnectCloud();
            return;
        }
        LinearLayout fields = new LinearLayout(this);
        fields.setOrientation(LinearLayout.VERTICAL);
        int pad = (int)(16 * getResources().getDisplayMetrics().density);
        fields.setPadding(pad, 0, pad, 0);
        TextView disclosure = new TextView(this);
        disclosure.setText("Developer test connection. Enabling sends your typed questions or voice transcripts, current device readings and recent topic labels to the HTTPS backend you enter. Optional model processing sends question text and topic labels to its configured provider. No audio, personal files or history database is sent by this connection. Avoid sensitive text. Disconnects when leaving this screen. Basic diagnostics work offline.");
        fields.addView(disclosure);
        EditText endpoint = new EditText(this); endpoint.setHint("https://your-server/v1/converse");
        endpoint.setInputType(android.text.InputType.TYPE_CLASS_TEXT | android.text.InputType.TYPE_TEXT_VARIATION_URI);
        fields.addView(endpoint);
        EditText key = new EditText(this); key.setHint("Development session token");
        key.setInputType(android.text.InputType.TYPE_CLASS_TEXT | android.text.InputType.TYPE_TEXT_VARIATION_PASSWORD);
        fields.addView(key);
        CheckBox model = new CheckBox(this); model.setText("Allow experimental model processing of questions");
        fields.addView(model);
        new android.app.AlertDialog.Builder(this).setTitle("Optional AI test session").setView(fields)
            .setNegativeButton("Cancel", null)
            .setPositiveButton("Enable for this screen", (d,w) -> {
                try {
                    cloud = new CloudConversation(endpoint.getText().toString(), key.getText().toString(), model.isChecked());
                    connectionButton.setText("Disconnect AI");
                    answerMode.setText("Backend configured; not connected until next question");
                    brain.clearContext();
                } catch (Exception e) {
                    android.widget.Toast.makeText(this, "Enter a valid HTTPS endpoint and development token.", android.widget.Toast.LENGTH_LONG).show();
                } finally { key.setText(""); }
            }).show();
    }
    private void disconnectCloud() {
        conversationGeneration++;
        conversationBusy = false;
        if (cloud != null) { cloud.close(); cloud = null; }
        brain.clearContext();
        if (connectionButton != null) connectionButton.setText("AI connection");
        if (answerMode != null) answerMode.setText("Local diagnostic mode");
    }
    private void schedule() { HealthSchedule.start(this); }
    private void refresh() {
        final int sequence = ++refreshSequence;
        long generation = HealthHistory.generation(this);
        HealthSnapshot h = DeviceMonitor.read(this);
        displayed = h;
        showHealth(h);
        Context app = getApplicationContext();
        if (HealthHistory.enabled(this)) HealthHistory.IO.execute(() -> {
            try { HealthHistory.record(app, h, generation); }
            catch (RuntimeException e) { android.util.Log.w("Guardian", "History save unavailable"); }
        });
        displayIo.execute(() -> {
            HealthSnapshot enriched = DisplayCapacity.read(app, h);
            runOnUiThread(() -> {
                if (!isDestroyed() && !isFinishing() && sequence == refreshSequence) {
                    displayed = enriched;
                    showHealth(enriched);
                }
            });
        });
    }
    private void showHealth(HealthSnapshot h) {
        long last = prefs.getLong("last_check", 0);
        health.setText(CapacityText.compact(h) + "\nMeasured: " + DateFormat.getTimeInstance().format(new Date(h.timestamp))
            + "\nLast background check: " + (last == 0 ? "none" : DateFormat.getDateTimeInstance().format(new Date(last))));
    }
    private void reply(String message, boolean spoken) {
        if (conversationBusy) return;
        HealthSnapshot h = DeviceMonitor.read(this);
        String question = message.toLowerCase(Locale.ROOT);
        boolean maintenance = question.matches("(?s).*\\b(maintenance|feedback)\\b.*");
        boolean baseline = question.matches("(?s).*\\b(baseline|anomaly|anomalies|unusual)\\b.*");
        if (maintenance || baseline || question.matches("(?s).*\\b(history|trend|trends|yesterday|last 24 hours)\\b.*")) {
            final int current = session;
            Context app = getApplicationContext();
            HealthHistory.IO.execute(() -> {
                String result;
                try { result = maintenance ? HealthHistory.maintenanceReport(app) : baseline ? HealthHistory.baseline(app, h) : HealthHistory.report(app); }
                catch (RuntimeException e) { result = "Health history is unavailable."; }
                final String answer = result;
                runOnUiThread(() -> {
                    if (!isFinishing() && !isDestroyed() && (!spoken || (voiceActive && foreground && current == session)))
                        deliverReply(message, answer, spoken);
                });
            });
            return;
        }
        final int current = session;
        final int generation = conversationGeneration;
        final CloudConversation connection = foreground ? cloud : null;
        final java.util.List<String> previous = brain.context();
        conversationBusy = true;
        if (connection != null) answerMode.setText("Requesting diagnostic topics…");
        Context app = getApplicationContext();
        conversationIo.execute(() -> {
            HealthSnapshot enriched = DisplayCapacity.read(app, h);
            CloudConversation.Result remote = null;
            if (connection != null) {
                try { remote = connection.ask(message, enriched, previous); }
                catch (Exception ignored) { /* No credentials or user content are logged. */ }
            }
            final CloudConversation.Result result = remote;
            runOnUiThread(() -> {
                if (generation != conversationGeneration || isFinishing() || isDestroyed()) return;
                conversationBusy = false;
                if (!foreground || (spoken && (!voiceActive || current != session))) return;
                answerMode.setText(result == null ? (connection == null ? "Local diagnostic mode" : "AI backend unavailable — local diagnostics") :
                    ("model_routed".equals(result.mode) ? "AI-assisted topic selection • local evidence" : "Backend diagnostic routing • local evidence"));
                HealthSnapshot fresh = System.currentTimeMillis() - enriched.timestamp > 300000 ? DeviceMonitor.read(this) : enriched;
                deliverReply(message, brain.answerWithTopics(message, fresh, result == null ? null : result.topics), spoken);
            });
        });
    }
    private void deliverReply(String message, String answer, boolean spoken) {
        chat.append("\nYou: " + message + "\nGuardian: " + answer + "\n");
        scroll.post(() -> scroll.fullScroll(View.FOCUS_DOWN));
        refresh();
        if (spoken && voiceActive) {
            if (!ttsReady) { stopVoice(); voiceStatus.setText("Text-to-speech unavailable. Read the answer above."); return; }
            voiceStatus.setText("Guardian speaking…");
            int result = tts.speak(VoiceQuality.spokenText(answer), TextToSpeech.QUEUE_FLUSH, null, "reply-" + session);
            if (result == TextToSpeech.ERROR) { stopVoice(); voiceStatus.setText("Speech output failed."); }
        }
    }
    private void startVoice() {
        if (!foreground || conversationBusy) return;
        if (!ttsReady) { voiceStatus.setText("Voice output is not ready or is unavailable."); return; }
        try {
            if (Build.VERSION.SDK_INT >= 31 && SpeechRecognizer.isOnDeviceRecognitionAvailable(this))
                recognizer = SpeechRecognizer.createOnDeviceSpeechRecognizer(this);
            else if (SpeechRecognizer.isRecognitionAvailable(this))
                recognizer = SpeechRecognizer.createSpeechRecognizer(this);
            else { voiceStatus.setText("No speech recognition service installed."); return; }
        } catch (RuntimeException e) { stopVoice(); voiceStatus.setText("Could not start speech recognition."); return; }
        voiceActive = true; session++; voiceRetries = 0; voiceButton.setText("Stop voice conversation");
        final int current = session;
        recognizer.setRecognitionListener(new RecognitionListener() {
            private boolean valid() { return voiceActive && foreground && session == current; }
            @Override public void onReadyForSpeech(Bundle b) { if (valid()) voiceStatus.setText("Listening…"); }
            @Override public void onBeginningOfSpeech() {}
            @Override public void onRmsChanged(float rms) {}
            @Override public void onBufferReceived(byte[] data) {}
            @Override public void onEndOfSpeech() { if (valid()) voiceStatus.setText("Processing…"); }
            @Override public void onError(int error) {
                if (!valid()) return;
                if (error == SpeechRecognizer.ERROR_NO_MATCH || error == SpeechRecognizer.ERROR_SPEECH_TIMEOUT)
                    retryVoice();
                else { stopVoice(); voiceStatus.setText("Voice paused (recognition error " + error + "). Tap start to retry."); }
            }
            @Override public void onResults(Bundle results) {
                if (!valid()) return;
                ArrayList<String> matches = results.getStringArrayList(SpeechRecognizer.RESULTS_RECOGNITION);
                if (matches == null || matches.isEmpty() || matches.get(0).trim().isEmpty()) {
                    retryVoice(); return;
                }
                voiceRetries = 0;
                reply(matches.get(0), true);
            }
            @Override public void onPartialResults(Bundle b) {}
            @Override public void onEvent(int type, Bundle b) {}
        });
        listen();
    }
    private void retryVoice() {
        if (++voiceRetries > 2) {
            stopVoice(); voiceStatus.setText("I could not hear you clearly. Tap start to try again."); return;
        }
        voiceStatus.setText("I didn't catch that. Listening again shortly…");
        final int current = session;
        voiceHandler.postDelayed(() -> { if (session == current) listen(); }, 800);
    }
    private void listen() {
        if (!voiceActive || !foreground || recognizer == null) return;
        Intent intent = new Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH);
        intent.putExtra(RecognizerIntent.EXTRA_LANGUAGE_MODEL, RecognizerIntent.LANGUAGE_MODEL_FREE_FORM);
        intent.putExtra(RecognizerIntent.EXTRA_LANGUAGE, Locale.getDefault().toLanguageTag());
        intent.putExtra(RecognizerIntent.EXTRA_MAX_RESULTS, 1);
        try { recognizer.startListening(intent); }
        catch (RuntimeException e) { stopVoice(); voiceStatus.setText("Could not listen. Tap start to retry."); }
    }
    private void stopVoice() {
        voiceActive = false; session++; voiceHandler.removeCallbacksAndMessages(null);
        if (recognizer != null) { recognizer.cancel(); recognizer.destroy(); recognizer = null; }
        if (tts != null) tts.stop();
        voiceButton.setText("Start voice conversation");
        voiceStatus.setText("Voice off. Speech provider may process audio remotely.");
    }
    @Override public void onRequestPermissionsResult(int request, String[] permissions, int[] results) {
        super.onRequestPermissionsResult(request, permissions, results);
        if (request == MIC) {
            if (results.length > 0 && results[0] == PackageManager.PERMISSION_GRANTED)
                voiceStatus.setText("Microphone allowed. Tap start to begin.");
            else voiceStatus.setText("Microphone permission denied. Text chat is available.");
        }
    }
    @Override protected void onResume() { super.onResume(); foreground = true; refresh(); }
    @Override protected void onPause() { foreground = false; stopVoice(); disconnectCloud(); super.onPause(); }
    @Override protected void onDestroy() { stopVoice(); disconnectCloud(); conversationIo.shutdownNow(); displayIo.shutdownNow(); if (tts != null) { tts.shutdown(); tts = null; } super.onDestroy(); }
}
