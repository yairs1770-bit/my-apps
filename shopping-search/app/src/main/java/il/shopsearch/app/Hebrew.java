package il.shopsearch.app;

import com.google.android.gms.tasks.Tasks;
import com.google.mlkit.nl.translate.TranslateLanguage;
import com.google.mlkit.nl.translate.Translation;
import com.google.mlkit.nl.translate.Translator;
import com.google.mlkit.nl.translate.TranslatorOptions;
import java.util.concurrent.TimeUnit;

/** On-device translation: free, no key. The language model downloads once. */
final class Hebrew {
    private static final Translator TO_EN = make(TranslateLanguage.HEBREW, TranslateLanguage.ENGLISH),
        TO_HE = make(TranslateLanguage.ENGLISH, TranslateLanguage.HEBREW);
    private static volatile boolean ready;

    private static Translator make(String from, String to) {
        return Translation.getClient(new TranslatorOptions.Builder().setSourceLanguage(from).setTargetLanguage(to).build());
    }

    static boolean isHebrew(String s) { return s.matches("(?s).*[\\u05D0-\\u05EA].*"); }

    static boolean prepare() {
        if (ready) return true;
        try { Tasks.await(TO_EN.downloadModelIfNeeded(), 120, TimeUnit.SECONDS); ready = true; } catch (Exception e) { android.util.Log.w("shopsearch", "model", e); }
        return ready;
    }

    static String toEnglish(String s) throws Exception { return Tasks.await(TO_EN.translate(s), 30, TimeUnit.SECONDS); }
    static String toHebrew(String s) throws Exception { return Tasks.await(TO_HE.translate(s), 30, TimeUnit.SECONDS); }
}
