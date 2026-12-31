package kr.aac.board;

import android.content.Context;
import android.os.Handler;
import android.os.Looper;
import android.speech.tts.TextToSpeech;
import android.speech.tts.Voice;
import java.util.Locale;

/** Only fixed UI labels go here. Never inspect the editor or request a voice download. */
final class LocalCues {
    private final Handler main=new Handler(Looper.getMainLooper());
    private TextToSpeech engine;
    private Voice local;
    private int generation;
    private String pending;

    void open(Context context) {
        if (engine!=null) return;
        int token=++generation;
        try {
            engine=new TextToSpeech(context.getApplicationContext(),status->
                main.post(()->{
                    if (token!=generation || engine==null || status!=TextToSpeech.SUCCESS) return;
                    try {
                        for (Voice v:engine.getVoices()) {
                            if (!v.isNetworkConnectionRequired() && Locale.KOREAN.getLanguage().equals(v.getLocale().getLanguage())
                                    && !v.getFeatures().contains(TextToSpeech.Engine.KEY_FEATURE_NOT_INSTALLED)
                                    && engine.setVoice(v)==TextToSpeech.SUCCESS && v.equals(engine.getVoice())) {
                                local=v;
                                if (pending!=null) say(pending);
                                break;
                            }
                        }
                    } catch (RuntimeException unavailable) { local=null; }
                }));
        } catch (RuntimeException unavailable) { engine=null; }
    }

    void say(String label) {
        pending=label;
        if (engine==null || local==null) return;
        try {
            if (local.equals(engine.getVoice())) engine.speak(label,TextToSpeech.QUEUE_FLUSH,null,"card");
        } catch (RuntimeException unavailable) { local=null; }
    }

    void quiet() {
        pending=null;
        if (engine!=null) try { engine.stop(); } catch (RuntimeException ignored) {}
    }

    void close() {
        generation++;
        quiet();
        if (engine!=null) try { engine.shutdown(); } catch (RuntimeException ignored) {}
        engine=null;
        local=null;
    }
}
