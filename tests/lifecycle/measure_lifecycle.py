"""Đo cache thời tiết và vòng đời listener: bản gốc so với bản hiện tại.

Chạy từ thư mục gốc repo:  python tests/lifecycle/measure_lifecycle.py
Kết quả in ra và ghi vào docs/toi-uu/ket-qua/lifecycle.md

Cách đo: biên dịch WeatherRepository và PitchRepository THẬT của từng phiên bản
(bản gốc = commit 81897b1, các bản sau = commit/working tree) cùng các lớp giả cho
Android/Retrofit/Firestore có bộ đếm. Không cần thiết bị hay Firebase. ViewModel
được mô phỏng bằng đúng chuỗi lời gọi repository trong mã nguồn:
- AiViewModel: mỗi lần màn AI tạo view → loadAiSuggestions → getAllPitches +
  getWeatherByCoords/getWeatherHanoi; onCleared → detach/cancel.
- PitchViewModel (scope Activity, dùng chung Home/Map): constructor gọi
  getAllPitches đúng 1 lần; quay lại tab Home không đăng ký lại.
- Bản gốc lấy repository bằng getInstance() (singleton), bản mới bằng
  createScoped() (mỗi ViewModel một instance) — driver tự chọn theo phiên bản.
Lớp cache gợi ý 30 giây của AiViewModel KHÔNG được tính, để đo riêng repository.
"""
from pathlib import Path
import subprocess
import sys
import tempfile

ROOT = Path(__file__).resolve().parents[2]
REPO_DIR = "app/src/main/java/com/example/footballbooking"
FILES = {
    "data/repository/WeatherRepository.java",
    "data/repository/PitchRepository.java",
    "utils/Resource.java",
}
OUT = ROOT / "docs/toi-uu/ket-qua/lifecycle.md"

DOUBLES = {
"android/os/Looper.java": "package android.os; public class Looper { public static Looper getMainLooper(){return new Looper();} }",
"android/os/SystemClock.java": "package android.os; public class SystemClock { public static long now=1_000_000; public static long elapsedRealtime(){return now;} }",
"android/os/Handler.java": """package android.os; import java.util.*;
public class Handler { public static final List<Runnable> queue=new ArrayList<>(); final List<Runnable> owned=new ArrayList<>();
public Handler(){} public Handler(Looper l){}
public boolean post(Runnable r){queue.add(r);owned.add(r);return true;}
public void removeCallbacksAndMessages(Object o){queue.removeAll(owned);owned.clear();}
public static void drain(){while(!queue.isEmpty())queue.remove(0).run();} }""",
"androidx/lifecycle/MutableLiveData.java": """package androidx.lifecycle;
public class MutableLiveData<T>{ public T value; public int emissions;
public void setValue(T v){value=v;emissions++;}
public void postValue(T v){android.os.Handler.queue.add(() -> setValue(v));}
public T getValue(){return value;} }""",
"com/example/footballbooking/BuildConfig.java": 'package com.example.footballbooking; public class BuildConfig {public static final String OPENWEATHER_API_KEY="test";}',
"com/example/footballbooking/data/model/WeatherData.java": "package com.example.footballbooking.data.model; public class WeatherData { public String source; }",
"com/example/footballbooking/data/model/Pitch.java": """package com.example.footballbooking.data.model;
public class Pitch { String id; public String getPitchId(){return id;} public void setPitchId(String v){id=v;}
public String getStatus(){return "available";} public float getRating(){return 0;}
public boolean isApprovedForDiscovery(){return true;} public String getName(){return "";} public String getAddress(){return "";} }""",
"com/example/footballbooking/utils/Constants.java": """package com.example.footballbooking.utils; public class Constants {
public static final String COL_PITCHES="pitches", PITCH_MAINTENANCE="maintenance", PITCH_CLOSED="closed",
PITCH_AVAILABLE="available", PITCH_MODERATION_APPROVED="approved"; }""",
"retrofit2/Callback.java": "package retrofit2; public interface Callback<T>{void onResponse(Call<T> c,Response<T> r);void onFailure(Call<T> c,Throwable t);}",
"retrofit2/Call.java": """package retrofit2; public class Call<T>{ public Callback<T> callback; public boolean cancelled; public String key;
public void enqueue(Callback<T> c){callback=c;} public void cancel(){cancelled=true;}
public void respond(T v){callback.onResponse(this,new Response<T>(v));} }""",
"retrofit2/Response.java": "package retrofit2; public class Response<T>{T v; public Response(T x){v=x;} public boolean isSuccessful(){return v!=null;} public T body(){return v;} public int code(){return 200;}}",
"com/example/footballbooking/data/remote/api/WeatherApiService.java": """package com.example.footballbooking.data.remote.api;
import java.util.*; import retrofit2.*; import com.example.footballbooking.data.model.WeatherData;
public class WeatherApiService { public final List<Call<WeatherData>> calls=new ArrayList<>();
Call<WeatherData> next(String key){Call<WeatherData> c=new Call<>();c.key=key;calls.add(c);return c;}
public Call<WeatherData> getCurrentWeatherByCoords(double a,double b,String k,String u,String l){return next("coords:"+a+":"+b);}
public Call<WeatherData> getCurrentWeatherByCity(String c,String k,String u,String l){return next("city:"+c);} }""",
"com/example/footballbooking/data/remote/RetrofitClient.java": """package com.example.footballbooking.data.remote;
import com.example.footballbooking.data.remote.api.WeatherApiService;
public class RetrofitClient { static final RetrofitClient instance=new RetrofitClient(); public final WeatherApiService api=new WeatherApiService();
public static RetrofitClient getInstance(){return instance;} public WeatherApiService getWeatherApiService(){return api;} }""",
"com/google/firebase/firestore/ListenerRegistration.java": "package com.google.firebase.firestore; public interface ListenerRegistration { void remove(); }",
"com/google/firebase/firestore/DocumentSnapshot.java": """package com.google.firebase.firestore;
public class DocumentSnapshot { public boolean exists(){return false;} public String getId(){return "x";}
public <T> T toObject(Class<T> t){return null;} }""",
"com/google/firebase/firestore/QuerySnapshot.java": """package com.google.firebase.firestore; import java.util.*;
public class QuerySnapshot implements Iterable<DocumentSnapshot> { public boolean isEmpty(){return true;}
public Iterator<DocumentSnapshot> iterator(){return Collections.emptyIterator();}
public List<DocumentSnapshot> getDocuments(){return new ArrayList<>();}
public <T> List<T> toObjects(Class<T> t){return new ArrayList<>();} }""",
"com/google/firebase/firestore/Task.java": """package com.google.firebase.firestore; import java.util.function.Consumer;
public class Task<T> { public Task<T> addOnSuccessListener(Consumer<T> c){return this;}
public Task<T> addOnFailureListener(Consumer<Exception> c){return this;} }""",
"com/google/firebase/firestore/DocumentReference.java": "package com.google.firebase.firestore; public class DocumentReference { public Task<DocumentSnapshot> get(){return new Task<>();} }",
"com/google/firebase/firestore/Query.java": """package com.google.firebase.firestore; import java.util.function.BiConsumer;
public class Query { public enum Direction { ASCENDING, DESCENDING }
public static class Registration implements ListenerRegistration { public boolean removed; public BiConsumer<QuerySnapshot,Exception> cb;
public void remove(){removed=true;} public void emit(){cb.accept(new QuerySnapshot(),null);} }
public Query whereEqualTo(String k,Object v){return this;} public Query whereGreaterThanOrEqualTo(String k,Object v){return this;}
public Query whereLessThanOrEqualTo(String k,Object v){return this;} public Query orderBy(String k){return this;}
public Query orderBy(String k,Direction d){return this;} public Query limit(long n){return this;}
public ListenerRegistration addSnapshotListener(BiConsumer<QuerySnapshot,Exception> c){
Registration r=new Registration();r.cb=c;FirebaseFirestore.registrations.add(r);return r;}
public Task<QuerySnapshot> get(){return new Task<>();} public DocumentReference document(String id){return new DocumentReference();} }""",
"com/google/firebase/firestore/FirebaseFirestore.java": """package com.google.firebase.firestore; import java.util.*;
public class FirebaseFirestore { static final FirebaseFirestore I=new FirebaseFirestore();
public static final List<Query.Registration> registrations=new ArrayList<>();
public static FirebaseFirestore getInstance(){return I;} public Query collection(String n){return new Query();} }""",
"Measure.java": r'''
import android.os.*; import androidx.lifecycle.*; import retrofit2.*;
import com.example.footballbooking.data.repository.*; import com.example.footballbooking.data.remote.*;
import com.example.footballbooking.data.model.*; import com.example.footballbooking.utils.*;
import com.google.firebase.firestore.*; import java.lang.reflect.*; import java.util.*;

public class Measure {
  // ---------- tiện ích chung ----------
  static void resetStatics(Class<?> c) throws Exception {
    for (Field f : c.getDeclaredFields()) {
      int m = f.getModifiers();
      if (Modifier.isStatic(m) && !Modifier.isFinal(m)) {
        f.setAccessible(true);
        Class<?> t = f.getType();
        f.set(null, t == long.class ? (Object) 0L : t == int.class ? (Object) 0 : t == boolean.class ? (Object) false : null);
      }
    }
  }
  /** Bản cũ: getInstance() singleton. Bản mới: createScoped(). */
  static <T> T obtain(Class<T> c) throws Exception {
    try { return c.cast(c.getMethod("createScoped").invoke(null)); }
    catch (NoSuchMethodException e) { return c.cast(c.getMethod("getInstance").invoke(null)); }
  }
  static void out(String group, String scenario, String metric, Object value) {
    System.out.println("RESULT|" + group + "|" + scenario + "|" + metric + "|" + value);
  }

  // ---------- CACHE THỜI TIẾT ----------
  static final List<Call<WeatherData>> CALLS = RetrofitClient.getInstance().api.calls;
  static int wrong, stale;
  static String expected;

  static void resetWeather() throws Exception {
    resetStatics(WeatherRepository.class); CALLS.clear(); Handler.queue.clear();
    SystemClock.now = 1_000_000; wrong = 0; stale = 0;
  }
  static void request(WeatherRepository r, double[] loc, MutableLiveData<Resource<WeatherData>> live) {
    expected = loc == null ? "city:Hanoi,VN" : "coords:" + loc[0] + ":" + loc[1];
    if (loc == null) r.getWeatherHanoi(live); else r.getWeatherByCoords(loc[0], loc[1], live);
  }
  /** Mạng trả lời mọi request đang chờ (theo thứ tự gửi), rồi chạy main thread. */
  static void network(MutableLiveData<Resource<WeatherData>> live, int from) {
    for (int i = from; i < CALLS.size(); i++) {
      Call<WeatherData> c = CALLS.get(i);
      if (c.callback == null || c.key.startsWith("done:")) continue;
      WeatherData w = new WeatherData(); w.source = c.key; c.key = "done:" + c.key;
      int before = live.emissions;
      c.respond(w); Handler.drain();
      if (live.emissions > before && live.value != null && live.value.data != null
          && !expected.equals(live.value.data.source)) stale++;
    }
  }
  static void check(MutableLiveData<Resource<WeatherData>> live) {
    Handler.drain();
    if (live.value != null && live.value.data != null && !expected.equals(live.value.data.source)) wrong++;
  }
  /** Mở màn AI n lần; vmRetained = ViewModel được giữ (xoay màn hình/chuyển tab). */
  static void openAi(String name, int n, boolean vmRetained, java.util.function.IntFunction<double[]> where) throws Exception {
    resetWeather();
    WeatherRepository shared = vmRetained ? obtain(WeatherRepository.class) : null;
    for (int i = 0; i < n; i++) {
      WeatherRepository r = vmRetained ? shared : obtain(WeatherRepository.class);
      MutableLiveData<Resource<WeatherData>> live = new MutableLiveData<>();
      int from = CALLS.size();
      request(r, where.apply(i), live);
      network(live, from);
      check(live);
      SystemClock.now += 60_000; // mỗi lần mở cách nhau 1 phút (trong hạn cache 10 phút)
    }
    out("weather", name, "apiCalls", CALLS.size());
    out("weather", name, "wrongLocation", wrong);
  }

  static void weather() throws Exception {
    double[] A = {10.7769, 106.7009}, B = {21.0285, 105.8542};
    openAi("gps_retained", 10, true, i -> A);
    openAi("nogps_retained", 10, true, i -> null);
    openAi("gps_recreated", 10, false, i -> A);
    openAi("nogps_recreated", 10, false, i -> null);
    openAi("moving_retained", 10, true, i -> i < 5 ? A : B);
    // Mở 2 lần liên tiếp khi request đầu chưa về (vd. xoay màn hình lúc đang tải),
    // vị trí đã đổi; sau đó mạng trả lời cả hai theo thứ tự gửi.
    resetWeather();
    WeatherRepository r = obtain(WeatherRepository.class);
    MutableLiveData<Resource<WeatherData>> live = new MutableLiveData<>();
    request(r, A, live); request(r, B, live);
    network(live, 0); check(live);
    out("weather", "rapid_reopen", "apiCalls", CALLS.size());
    out("weather", "rapid_reopen", "staleDelivered", stale);
    out("weather", "rapid_reopen", "wrongLocation", wrong);
  }

  // ---------- VÒNG ĐỜI LISTENER ----------
  static final List<Query.Registration> REGS = FirebaseFirestore.registrations;
  static class Owner {
    final String name; final PitchRepository repo; final MutableLiveData<Resource<List<Pitch>>> live = new MutableLiveData<>();
    boolean cleared;
    Owner(String name) throws Exception { this.name = name; this.repo = obtain(PitchRepository.class); }
    void load() { repo.getAllPitches(live); }
    void clear() { repo.detachPitchListListener(); cleared = true; }
  }
  static int staleTotal;
  static void snapshot(String step, Owner home, Owner ai) {
    int active = 0, homeFeeds = 0, orphans = 0;
    for (Query.Registration reg : REGS) {
      if (reg.removed) continue;
      active++;
      int h = home.live.emissions, a = ai == null ? 0 : ai.live.emissions;
      reg.emit();
      if (home.live.emissions > h) homeFeeds++;
      if (ai != null && ai.live.emissions > a && ai.cleared) orphans++;
    }
    // Callback đã xếp hàng trên main thread trước khi remove() vẫn chạy:
    // bản đúng phải bỏ qua; bản sai ghi đè dữ liệu.
    int stale = 0;
    for (Query.Registration reg : REGS) {
      if (!reg.removed) continue;
      int h = home.live.emissions, a = ai == null ? 0 : ai.live.emissions;
      reg.emit();
      if (home.live.emissions > h || (ai != null && ai.live.emissions > a)) stale++;
    }
    staleTotal += stale;
    out("listener", step, "active", active);
    out("listener", step, "homeFeeds", homeFeeds);
    out("listener", step, "orphans", orphans);
    out("listener", step, "staleCallbacks", stale);
  }
  static void listeners() throws Exception {
    resetStatics(PitchRepository.class); REGS.clear(); staleTotal = 0;
    Owner home = new Owner("home");               // PitchViewModel (scope Activity)
    home.load();                                  // constructor → loadAllPitches()
    snapshot("1_open_home", home, null);
    Owner ai = new Owner("ai");                   // AiViewModel (scope Fragment)
    ai.load();
    snapshot("2_switch_to_ai", home, ai);
    for (int i = 0; i < 3; i++) ai.load();        // xoay 3 lần: ViewModel giữ, view tạo lại
    snapshot("3_rotate_x3", home, ai);
    snapshot("4_back_to_home", home, ai);         // Home không đăng ký lại
    ai.load();
    snapshot("5_reopen_ai", home, ai);
    ai.clear();                                   // AiViewModel.onCleared()
    snapshot("6_ai_vm_cleared", home, ai);
    out("listener", "total", "registrations", REGS.size());
    int staleDistinct = 0;                        // listener đã gỡ mà vẫn ghi dữ liệu
    for (Query.Registration reg : REGS) {
      if (!reg.removed) continue;
      int h = home.live.emissions, a = ai.live.emissions;
      reg.emit();
      if (home.live.emissions > h || ai.live.emissions > a) staleDistinct++;
    }
    out("listener", "total", "staleCallbacks", staleDistinct);
  }

  public static void main(String[] args) throws Exception { weather(); listeners(); }
}
''',
}


def source_of(ref, rel):
    path = f"{REPO_DIR}/{rel}"
    if ref is None:
        return (ROOT / path).read_text(encoding="utf-8")
    return subprocess.run(["git", "show", f"{ref}:{path}"], cwd=ROOT, check=True,
                          capture_output=True).stdout.decode("utf-8")


def run_version(ref):
    with tempfile.TemporaryDirectory(prefix="lifecycle-measure-") as directory:
        temp = Path(directory)
        files = []
        for name, text in DOUBLES.items():
            path = temp / "src" / name
            path.parent.mkdir(parents=True, exist_ok=True)
            path.write_text(text, encoding="utf-8")
            files.append(str(path))
        for rel in FILES:
            path = temp / "src/com/example/footballbooking" / rel
            path.parent.mkdir(parents=True, exist_ok=True)
            path.write_text(source_of(ref, rel), encoding="utf-8")
            files.append(str(path))
        subprocess.run(["javac", "-nowarn", "-encoding", "UTF-8", "-d", str(temp / "classes"), *files],
                       check=True, capture_output=True)
        output = subprocess.run(["java", "-cp", str(temp / "classes"), "Measure"], check=True,
                                capture_output=True, text=True, encoding="utf-8").stdout
    results = {}
    for line in output.splitlines():
        if line.startswith("RESULT|"):
            _, group, scenario, metric, value = line.split("|")
            results[(group, scenario, metric)] = int(value)
    return results


def main():
    versions = [("Bản gốc (81897b1)", "81897b1"), ("HEAD", "HEAD"), ("Hiện tại", None)]
    # Bỏ cột trùng: nếu working tree giống HEAD ở các file đo thì chỉ giữ một cột.
    if all(source_of("HEAD", f) == source_of(None, f) for f in FILES):
        versions = [versions[0], ("Hiện tại", None)]
    data = {label: run_version(ref) for label, ref in versions}
    labels = [label for label, _ in versions]

    weather_rows = [
        ("Mở màn AI 10 lần, có GPS, ViewModel được giữ (xoay/chuyển tab)", "gps_retained"),
        ("Mở màn AI 10 lần, không GPS (fallback Hà Nội), ViewModel được giữ", "nogps_retained"),
        ("Mở màn AI 10 lần, có GPS, ViewModel tạo lại mỗi lần", "gps_recreated"),
        ("Mở màn AI 10 lần, không GPS, ViewModel tạo lại mỗi lần", "nogps_recreated"),
        ("Mở 10 lần, 5 lần ở TP.HCM rồi 5 lần ở Hà Nội", "moving_retained"),
    ]
    md = ["# Cache thời tiết và vòng đời listener — số đo", "",
          "Sinh bởi `python tests/lifecycle/measure_lifecycle.py`. Mỗi lần mở cách nhau 1 phút "
          "(trong hạn cache 10 phút); cache gợi ý 30 giây của AiViewModel không được tính.", "",
          "## Số lần gọi OpenWeather API", "",
          "| Kịch bản | " + " | ".join(labels) + " |", "|---|" + "---:|" * len(labels)]
    for title, key in weather_rows:
        cells = []
        for label in labels:
            calls = data[label][("weather", key, "apiCalls")]
            wrong = data[label][("weather", key, "wrongLocation")]
            cells.append(f"{calls}" + (f" (⚠ {wrong} lần sai vị trí)" if wrong else ""))
        md.append(f"| {title} | " + " | ".join(cells) + " |")
    cells = []
    for label in labels:
        d = data[label]
        cells.append(f"{d[('weather', 'rapid_reopen', 'apiCalls')]} gọi, "
                     f"{d[('weather', 'rapid_reopen', 'staleDelivered')]} lần hiện kết quả cũ")
    md.append("| Mở lại khi request trước chưa về (vị trí đã đổi) | " + " | ".join(cells) + " |")

    steps = [("1. Mở app — trang chủ", "1_open_home"), ("2. Chuyển sang tab AI", "2_switch_to_ai"),
             ("3. Xoay màn hình 3 lần ở tab AI", "3_rotate_x3"), ("4. Quay lại trang chủ", "4_back_to_home"),
             ("5. Mở lại tab AI", "5_reopen_ai"), ("6. ViewModel AI bị huỷ", "6_ai_vm_cleared")]
    md += ["", "## Listener Firestore danh sách sân", "",
           "Mỗi ô: **listener đang sống** / **listener cấp dữ liệu cho trang chủ** (đúng phải là 1) / "
           "listener mồ côi (chủ đã huỷ) / số listener đã gỡ mà callback muộn vẫn ghi dữ liệu.", "",
           "| Bước | " + " | ".join(labels) + " |", "|---|" + "---|" * len(labels)]
    for title, key in steps:
        cells = []
        for label in labels:
            d = data[label]
            home = d[("listener", key, "homeFeeds")]
            cells.append(f"{d[('listener', key, 'active')]} / "
                         f"{'**' + str(home) + '** ⚠' if home != 1 else home} / "
                         f"{d[('listener', key, 'orphans')]} / {d[('listener', key, 'staleCallbacks')]}")
        md.append(f"| {title} | " + " | ".join(cells) + " |")
    md.append("| Tổng số lần đăng ký listener | " + " | ".join(
        str(data[label][("listener", "total", "registrations")]) for label in labels) + " |")
    md.append("| Listener đã gỡ nhưng callback muộn vẫn ghi dữ liệu | " + " | ".join(
        str(data[label][("listener", "total", "staleCallbacks")]) for label in labels) + " |")

    text = "\n".join(md) + "\n"
    OUT.parent.mkdir(parents=True, exist_ok=True)
    OUT.write_text(text, encoding="utf-8")
    sys.stdout.reconfigure(encoding="utf-8")
    print(text)


if __name__ == "__main__":
    main()
