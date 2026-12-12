package com.guardian.ai;

import android.speech.tts.TextToSpeech;
import android.speech.tts.Voice;
import java.util.Comparator;
import java.util.Locale;
import java.util.Set;

public final class VoiceQuality {
    private VoiceQuality() {}
    public static boolean configure(TextToSpeech tts, Locale locale) {
        int language = tts.setLanguage(locale);
        if (language < TextToSpeech.LANG_AVAILABLE) language = tts.setLanguage(Locale.ENGLISH);
        if (language < TextToSpeech.LANG_AVAILABLE) return false;
        try {
            Voice current = tts.getVoice();
            Locale selected = current == null ? locale : current.getLocale();
            Set<Voice> voices = tts.getVoices();
            if (voices != null) voices.stream()
                .filter(v -> !v.isNetworkConnectionRequired() && v.getLocale().getLanguage().equals(selected.getLanguage()))
                .filter(v -> v.getFeatures() == null || !v.getFeatures().contains(TextToSpeech.Engine.KEY_FEATURE_NOT_INSTALLED))
                .max(Comparator.comparingInt(Voice::getQuality)
                    .thenComparingInt(v -> v.getLocale().equals(selected) ? 1 : 0)
                    .thenComparingInt(v -> -v.getLatency()))
                .ifPresent(tts::setVoice);
            tts.setSpeechRate(0.92f);
            tts.setPitch(1.0f);
        } catch (RuntimeException ignored) { /* Retain the provider's supported defaults. */ }
        return true;
    }
    public static String spokenText(String input) {
        return input.replaceAll("\\bGiB\\b", "gibibytes").replaceAll("\\bGB\\b", "gigabytes")
            .replace("%", " percent").replace("\n", " ");
    }
}
