"""Prove JVM del ciclo di ascolto. Simula le API minime di Android, senza SDK né audio."""
from pathlib import Path
from subprocess import run
from tempfile import TemporaryDirectory

ROOT = Path(__file__).resolve().parents[1]
APP = "it.dona70778.neurotron"
STUBS = {
    "android.content.Context": "class Context { public int checkSelfPermission(String perm){return 0;} }",
    "android.content.SharedPreferences": """interface SharedPreferences {
        String getString(String key,String def); boolean getBoolean(String key,boolean def);
        Editor edit();
        interface Editor {
            Editor putString(String key,String val); Editor putBoolean(String key,boolean val);
            Editor remove(String key); boolean commit();
        }
    }""",
    "android.Manifest": 'class Manifest { public static class permission { public static String RECORD_AUDIO="mic"; } }',
    "android.content.pm.PackageManager": "class PackageManager { public static int PERMISSION_GRANTED=0; }",
    "android.util.Log": "class Log { public static void i(String k,String v){} }",
    "android.os.Build": "class Build { public static class VERSION { public static int SDK_INT=35; } }",
    "android.os.Looper": "class Looper { public static Looper getMainLooper(){return new Looper();} }",
    "android.os.SystemClock": "class SystemClock {public static long elapsedRealtime(){return Handler.now;} }",
    "android.os.Bundle": """class Bundle {
        final ArrayList<String> words;
        public Bundle(String... s){words=new ArrayList<>(Arrays.asList(s));}
        public ArrayList<String> getStringArrayList(String key){return words;}
    }""",
    "android.os.Handler": """class Handler {
        public Handler(Looper looper){}
        static long now;
        static Map<Runnable,Long> pending=new LinkedHashMap<>();
        public void removeCallbacksAndMessages(Object token){pending.clear();}
        public void removeCallbacks(Runnable r){pending.remove(r);}
        public void postDelayed(Runnable r,long delay){pending.put(r,now+delay);}
        public static void advance(long ms){
            long until=now+ms;
            while(!pending.isEmpty()){
                Map.Entry<Runnable,Long> job=Collections.min(pending.entrySet(),Map.Entry.comparingByValue());
                if(job.getValue()>until)break;
                now=job.getValue();
                pending.remove(job.getKey());
                job.getKey().run();
            }
            now=until;
        }
    }""",
    "android.content.Intent": """class Intent extends HashMap<String,Object>{
        public Intent(String action){}
        public Intent putExtra(String k,Object v){put(k,v);return this;}
        public Intent putStringArrayListExtra(String k,ArrayList<String> v){return putExtra(k,v);}
    }""",
    "org.json.JSONObject": """class JSONObject {
        public JSONObject put(String k,Object v){return this;}
    }""",
    "android.speech.RecognizerIntent": """class RecognizerIntent {
        public static String ACTION_RECOGNIZE_SPEECH="speech", EXTRA_LANGUAGE="lang",
         EXTRA_LANGUAGE_MODEL="model", LANGUAGE_MODEL_FREE_FORM="free", EXTRA_PREFER_OFFLINE="offline",
         EXTRA_PARTIAL_RESULTS="partials", EXTRA_MAX_RESULTS="max", EXTRA_BIASING_STRINGS="names";
    }""",
    "android.speech.RecognitionListener": """interface RecognitionListener {
        void onReadyForSpeech(android.os.Bundle b);
        void onBeginningOfSpeech();
        void onEndOfSpeech();
        void onError(int code);
        void onResults(android.os.Bundle b);
        void onPartialResults(android.os.Bundle b);
    }""",
    "android.speech.SpeechRecognizer": """class SpeechRecognizer {
        public static int ERROR_NO_MATCH=7, ERROR_SPEECH_TIMEOUT=6, ERROR_LANGUAGE_NOT_SUPPORTED=12,
        ERROR_LANGUAGE_UNAVAILABLE=13, ERROR_RECOGNIZER_BUSY=8, ERROR_SERVER_DISCONNECTED=11,
        ERROR_CLIENT=5, ERROR_TOO_MANY_REQUESTS=10;
        public static String RESULTS_RECOGNITION="words";
        public static RecognitionListener listener;
        public static int starts,flushes;
        public static android.content.Intent intent;
        public static boolean isOnDeviceRecognitionAvailable(Object a){return true;}
        public static SpeechRecognizer createOnDeviceSpeechRecognizer(Object a){return new SpeechRecognizer();}
        public void setRecognitionListener(RecognitionListener l){listener=l;}
        public void triggerModelDownload(android.content.Intent i){}
        public void startListening(android.content.Intent i){starts++;intent=i;}
        public void stopListening(){flushes++;}
        public void cancel(){}
        public void destroy(){listener=null;}
    }""",
}

if __name__ == "__main__":
    with TemporaryDirectory() as directory:
        tmp = Path(directory)
        files = [ROOT / "android" / name for name in ("WakePhrase.java", "LocalSpeech.java", "WakeAnswer.java", "UpdateRelease.java")]
        files.append(ROOT / "tests" / "WakeFlow.java")
        for qualified, body in STUBS.items():
            package, name = qualified.rsplit(".", 1)
            path = tmp / f"{name}.java"
            path.write_text(f"package {package}; import java.util.*; public {body}", encoding="utf-8")
            files.append(path)
        run(["javac", "-encoding", "UTF-8", "--release", "8", "-d", tmp, *files], check=True)
        for test in ("WakePhrase", "WakeFlow", "UpdateRelease"):
            run(["java", "-ea", "-cp", tmp, f"{APP}.{test}"], check=True)
