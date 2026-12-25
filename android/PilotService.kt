// Adattamento Neurotron 25-12-2026. Italiano, conferme e collegamento locale.
package com.ultron.phone

import android.accessibilityservice.AccessibilityService
import android.accessibilityservice.GestureDescription
import android.annotation.SuppressLint
import android.app.KeyguardManager
import android.content.Intent
import android.graphics.Color
import android.graphics.Path
import android.graphics.PixelFormat
import android.graphics.Rect
import android.graphics.drawable.GradientDrawable
import android.net.Uri
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.os.PowerManager
import android.os.SystemClock
import android.view.Gravity
import android.view.KeyEvent
import android.view.WindowManager
import android.view.accessibility.AccessibilityEvent
import android.view.accessibility.AccessibilityNodeInfo
import android.view.accessibility.AccessibilityWindowInfo
import android.widget.Button
import android.widget.LinearLayout
import android.widget.TextView
import java.net.HttpURLConnection
import java.net.URL
import java.util.concurrent.ConcurrentHashMap
import java.util.concurrent.ArrayBlockingQueue
import java.util.concurrent.SynchronousQueue
import java.util.concurrent.TimeUnit
import org.json.JSONArray
import org.json.JSONObject

/** An AI to ask: the address, key and settings the app already uses for chat. */
fun interface LocalModel { fun answer(system: String, user: String): String? }
class PilotRoute(val url: String, val key: String, val body: JSONObject, val local: LocalModel?)

/**
 * Pilot on the phone: reads the screen as a numbered list, asks the AI for the next steps, does them.
 * Android starts this only after you switch Ultron on under Settings > Accessibility, and it does
 * nothing until the app hands it a request. Sensitive controls require manual intervention.
 * Stop: the STOP button, or Volume Down twice.
 *
 * Reading the windows and falling back from a click to a tap follow OpenPhoneUse
 * (MIT, Copyright (c) 2026 joungminsung, github.com/joungminsung/OpenPhoneUse): see android/CREDITS.md.
 */
class PilotService : AccessibilityService() {
    private class Item(val node: AccessibilityNodeInfo, val label: String, val pkg: String)
    private class Screen(val pkg: String, val text: String, val items: List<Item>)
    private class Stopped(why: String) : Exception(why)

    private val main = Handler(Looper.getMainLooper())
    @Volatile private var lastEvent = 0L
    @Volatile private var stopped = ""
    private val calls: MutableSet<HttpURLConnection> = ConcurrentHashMap.newKeySet() // the AIs being asked now
    @Volatile private var refused = 0
    @Volatile private var running = false
    private var volumeAt = 0L
    private var bar: LinearLayout? = null
    private class Confirmation {
        val answer = ArrayBlockingQueue<Boolean>(1)
        val deadline = SystemClock.elapsedRealtime() + 45000L
    }
    @Volatile private var pending: Confirmation? = null

    override fun onServiceConnected() { on = this }
    override fun onUnbind(intent: Intent?): Boolean { on = null; halt("Pilot disattivato."); return super.onUnbind(intent) }
    override fun onInterrupt() = halt("Android ha interrotto Pilot.")
    override fun onAccessibilityEvent(event: AccessibilityEvent?) { lastEvent = SystemClock.uptimeMillis() }

    override fun onKeyEvent(event: KeyEvent): Boolean {
        if (running && event.action == KeyEvent.ACTION_DOWN && event.keyCode == KeyEvent.KEYCODE_VOLUME_DOWN && event.repeatCount == 0) {
            if (event.eventTime - volumeAt < 700) halt("Pilot interrotto con il tasto volume.")
            volumeAt = event.eventTime
        }
        return false // the volume still changes
    }

    private val session = PilotSession()
    @Synchronized fun halt(why: String) {
        session.clear()
        if (!running) return
        stopped = why
        pending?.answer?.offer(false)
        hangUp()
    }

    private fun hangUp() = calls.toList().forEach { c -> Thread { c.disconnect() }.start() }

    private fun scope(id: String, route: PilotRoute) = id + ":" + route.url + ":" + route.key

    fun authorized(id: String, route: PilotRoute) =
        session.valid(scope(id, route), SystemClock.elapsedRealtime())

    fun fly(request: String, routes: List<PilotRoute>, id: String): String {
        val route = routes.single()
        if (!id.matches(Regex("[0-9a-f]{32}"))) return "Sessione Pilot non valida."
        synchronized(this) {
            if (running) return "Pilot già attivo. Premi STOP."
            running = true
            stopped = ""
        }
        val said = try {
            check()
            if (!authorized(id, route)) {
                session.clear()
                val mode = if (route.local != null) "Modalità locale." else "Testo dello schermo inviato al PC via USB."
                if (!yes("Autorizzi Pilot per questa sessione? $mode Può leggere lo schermo, aprire app e siti, toccare e scrivere.\nTermina con STOP, a schermo spento o dopo 10 minuti di inattività.\nPrimo comando: $request"))
                    throw Stopped("Sessione Pilot non autorizzata.")
            }
            // Anche nei comandi successivi attendi che la barra STOP sia disponibile.
            val ready = java.util.concurrent.CountDownLatch(1)
            show("Sessione Pilot attiva", listOf("STOP"))
            main.post { ready.countDown() }
            if (!ready.await(3, TimeUnit.SECONDS)) throw Stopped("Barra Pilot non disponibile.")
            check()
            val result = drive(request, routes.toMutableList())
            synchronized(this) {
                check()
                session.allow(scope(id, route), SystemClock.elapsedRealtime())
            }
            result
        } catch (e: Stopped) {
            session.clear()
            e.message!!
        } catch (_: Exception) {
            session.clear()
            "Errore durante il controllo. Pilot interrotto."
        }
        show(said, null)
        main.postDelayed({ if (!running) hide() }, 8000)
        running = false
        return said
    }

    private fun drive(request: String, routes: MutableList<PilotRoute>): String {
        val did = ArrayList<String>()
        var last = ""
        var same = 0
        var doubted = false
        // The app named first needs no AI to find it, and a slow one makes you wait.
        PilotRules.firstApp(request, apps().map { it.first })?.let { app ->
            show("Apro \"$app\"", listOf("STOP"))
            val result = open(app, "")
            if (PilotRules.justOpen(request, app))
                return if (result == "ok") "$app è in primo piano." else "Apertura di $app non confermata. $result"
            did.add("open $app -> $result")
            settle()
        }
        repeat(ROUNDS) {
            show("Leggo lo schermo…", listOf("STOP"))
            var screen = read()
            // Android hides some private screens (passwords, payments) from apps like this one.
            if (screen.items.isEmpty() && screen.pkg != packageName) // read() already looked three times
                // Nothing at all from the start: an app update can leave Android's switch on but dead.
                return if (did.isEmpty() && screen.pkg.isEmpty()) "Riattiva Neurotron Pilot nelle impostazioni di accessibilità."
                else "Schermata protetta. Continua manualmente."
            show("Elaboro…", listOf("STOP"))
            val recent = did.takeLast(4).joinToString("\n").takeLast(420)
            val view = if (routes.firstOrNull()?.local != null) screen.text.take(1700) else screen.text
            val reply = ask(routes, "Richiesta: $request\nPassaggi precedenti:\n$recent\nSchermo attuale:\n$view")
            var acted = false
            for (line in PilotRules.commands(reply)) {
                val step = PilotRules.parse(line) ?: continue
                check()
                // Claimed right after acting: look at the result first.
                if (step.cmd == "done") {
                    if (acted) break
                    val missing = PilotRules.unproved(step.text, screen.text) ?: return step.text
                    if (doubted) return "${step.text.trimEnd('.')}. Verifica il risultato. Non vedo $missing sullo schermo."
                    doubted = true
                    did.add("done -> risultato non verificato, manca $missing sullo schermo")
                    acted = true
                    break
                }
                if (step.cmd == "open" && did.any { it.startsWith("${line.trim()} -> $NO_APP") }) return "App ${step.text} non trovata."
                // The same step on the same screen, three times: it isn't working.
                same = if (line.trim() + screen.text == last) same + 1 else 1
                last = line.trim() + screen.text
                if (same >= 3 && step.cmd == "open" && screen.pkg != packageName) return "${appName(screen.pkg)} è aperta. Non so come proseguire."
                if (same >= 3 && did.last().endsWith(OPEN_ALREADY)) return "${step.text} è aperta."
                if (same >= 3) return "Nessun cambiamento dopo tre tentativi. Pilot interrotto."
                show(when(step.cmd) {
                    "click" -> "Seleziono un elemento…"
                    "open" -> "Apro l’app…"
                    "type" -> "Preparo la scrittura…"
                    "scroll" -> "Scorro la pagina…"
                    "wait" -> "Attendo…"
                    "enter" -> "Preparo l’invio…"
                    else -> "Eseguo il passaggio…"
                }, listOf("STOP"))
                val result = act(step, screen)
                did.add("${line.trim().take(120)} -> $result")
                acted = true
                settle()
                if (step.cmd == "type" || step.cmd == "wait") continue
                // A keypad keeps its buttons, so the AI's next tap still means the same one. Else: new screen, new numbers.
                val now = if (step.cmd == "click") read() else break
                if (now.pkg != screen.pkg || !PilotRules.sameControls(screen.items.map { it.label }, now.items.map { it.label })) break
                screen = now
            }
            if (!acted) return "Procedura interrotta. Non so come proseguire."
        }
        return "Raggiunto il limite di $ROUNDS schermate."
    }

    private fun check() {
        if (stopped.isNotEmpty()) throw Stopped(stopped)
        if (!getSystemService(PowerManager::class.java).isInteractive || getSystemService(KeyguardManager::class.java).isKeyguardLocked)
            throw Stopped("Telefono bloccato. Pilot interrotto.")
    }

    // -------------------------------------------------------------- reading
    /** Mid-animation a screen can read as empty, and the AI then guesses: look again first. */
    private fun read(): Screen {
        repeat(3) { readOnce().let { if (it.items.isNotEmpty()) return it }; SystemClock.sleep(700) }
        return readOnce()
    }

    private fun readOnce(): Screen {
        check()
        val items = ArrayList<Item>()
        val out = StringBuilder()
        var front = ""
        val seen = HashSet<String>()
        for (w in windows) { // the top window comes first
            if (w.type == AccessibilityWindowInfo.TYPE_INPUT_METHOD || w.type == AccessibilityWindowInfo.TYPE_ACCESSIBILITY_OVERLAY) continue
            val root = w.root ?: continue
            val pkg = root.packageName?.toString() ?: continue
            if (w.type != AccessibilityWindowInfo.TYPE_APPLICATION && !w.isActive) continue // status and navigation bars
            guard(pkg)
            if (front.isEmpty() || w.isActive) front = pkg
            if (pkg == packageName) { out.append("(Neurotron è in primo piano. Apri l’app richiesta)\n"); continue }
            out.append("App: ${appName(pkg)}\n")
            walk(root, pkg, items, out, seen)
        }
        if (out.isEmpty()) out.append("(nessun pulsante o testo visibile)")
        return Screen(front, PilotRules.listed(out.toString()).take(9000), items)
    }

    private fun walk(n: AccessibilityNodeInfo, pkg: String, items: MutableList<Item>, out: StringBuilder, seen: MutableSet<String>) {
        if (!n.isVisibleToUser || items.size >= 120) return
        val own = own(n)
        val use = n.isClickable || n.isEditable || n.isCheckable
        if (use || n.isScrollable) {
            val label = own.ifEmpty { if (use) inside(n) else "" }
            val kind = when { n.isEditable -> "campo"; n.isCheckable -> "interruttore"; n.isClickable -> "pulsante"; else -> "area scorrevole" }
            items.add(Item(n, label, pkg))
            out.append("#${items.size} $kind \"${PilotRules.redact(label.ifEmpty { codeName(n) })}\"")
            if (n.isPassword) out.append(" (password riservata all’utente)")
            else if (n.isEditable && !n.text.isNullOrEmpty() && !n.isShowingHintText) out.append(" = \"${PilotRules.redact(n.text.toString().take(200))}\"")
            if (n.isCheckable) out.append(if (n.isChecked) " attivo" else " disattivato")
            if (n.isSelected) out.append(" selezionato")
            if (!n.isEnabled) out.append(" disabilitato")
            out.append('\n')
            seen.add(label)
        } else if (own.isNotEmpty() && seen.none { own in it }) {
            out.append("testo \"${PilotRules.redact(own)}\"\n")
        }
        for (i in 0 until n.childCount) n.getChild(i)?.let { walk(it, pkg, items, out, seen) }
    }

    private fun own(n: AccessibilityNodeInfo): String {
        val hint = if (android.os.Build.VERSION.SDK_INT >= 26) n.hintText else null
        val words = if (n.isEditable) n.contentDescription ?: hint ?: n.text?.takeIf { n.isShowingHintText } else n.contentDescription?.takeIf { it.isNotBlank() } ?: n.text
        return words?.toString()?.replace(Regex("\\s+"), " ")?.trim()?.take(120) ?: ""
    }

    /** A row's words sit in its children. */
    private fun inside(n: AccessibilityNodeInfo, depth: Int = 0): String {
        if (depth > 4) return ""
        val parts = ArrayList<String>()
        for (i in 0 until n.childCount) {
            val c = n.getChild(i) ?: continue
            if (c.isVisibleToUser && !c.isPassword) (own(c).ifEmpty { inside(c, depth + 1) }).takeIf { it.isNotEmpty() }?.let { parts.add(it) }
        }
        return parts.joinToString(", ").take(160)
    }

    private fun codeName(n: AccessibilityNodeInfo) = n.viewIdResourceName?.substringAfterLast('/') ?: ""

    private fun appName(pkg: String) = try { packageManager.getApplicationLabel(packageManager.getApplicationInfo(pkg, 0)).toString() } catch (_: Exception) { pkg }

    private fun guard(pkg: String) {
        if (PilotRules.blocked(pkg, appName(pkg)))
            throw Stopped("Schermata sensibile. Continua manualmente.")
    }

    // --------------------------------------------------------------- acting
    private fun act(s: PilotRules.Step, screen: Screen): String {
        val item = if (s.cmd == "click") {
            val (at, problem) = PilotRules.pick(screen.items.map { PilotRules.redact(it.label.ifEmpty { codeName(it.node) }) }, s.id, s.text)
            screen.items[at ?: return problem]
        } else s.id?.let { screen.items.getOrNull(it - 1) ?: return "elemento assente #$it" }
        if (item != null && (!item.node.refresh() || !item.node.isVisibleToUser)) return "#${s.id} non è più disponibile"
        if (item != null) guard(item.pkg)
        return when (s.cmd) {
            "open" -> open(s.text, screen.pkg)
            "click" -> {
                val n = item!!.node
                if (n.isPassword) return "campo password riservato all’utente"
                val label = own(n).ifEmpty { inside(n) } // as it reads now, not as it did before
                if (PilotRules.risky(label, codeName(n), true))
                    throw Stopped("Comando sensibile o sconosciuto. Continua manualmente.")
                check()
                val already = if (n.isSelected) OPEN_ALREADY else ""
                if (!n.refresh() || !n.isVisibleToUser || n.isPassword || !inFront(item.pkg) || own(n).ifEmpty { inside(n) } != label)
                    throw Stopped("Il pulsante è cambiato. Tocco annullato.")
                if (press(n) || tap(n)) "toccato \"${PilotRules.redact(label)}\"$already" else "tocco non riuscito"
            }
            "type" -> {
                val n = item!!.node
                if (n.isPassword) throw Stopped("Inserisci la password manualmente.")
                if (!PilotRules.typable(s.text)) throw Stopped("Possibile numero di carta. Continua manualmente.")
                if (!n.isEditable) return "#${s.id} non è un campo"
                n.performAction(AccessibilityNodeInfo.ACTION_FOCUS)
                check()
                if (!n.refresh() || !n.isVisibleToUser || !n.isEditable || n.isPassword || !n.isFocused || !inFront(item.pkg))
                    throw Stopped("Il campo è cambiato. Scrittura annullata.")
                if (n.performAction(AccessibilityNodeInfo.ACTION_SET_TEXT, Bundle().apply { putCharSequence(AccessibilityNodeInfo.ACTION_ARGUMENT_SET_TEXT_CHARSEQUENCE, s.text) })) "ok" else "scrittura non riuscita"
            }
            "press" -> when (s.text) {
                "enter" -> enter()
                else -> if (performGlobalAction(when (s.text) { "back" -> GLOBAL_ACTION_BACK; "home" -> GLOBAL_ACTION_HOME; else -> GLOBAL_ACTION_NOTIFICATIONS })) "ok" else "operazione non riuscita"
            }
            "scroll" -> {
                val target = item?.node ?: screen.items.map { it.node }.filter { it.isScrollable }.maxByOrNull { val r = Rect(); it.getBoundsInScreen(r); r.width() * r.height() }
                // Only up/down: "forward" on a sideways pager (TikTok) opens the creator's profile.
                val way = (if (s.text == "up") AccessibilityNodeInfo.AccessibilityAction.ACTION_SCROLL_UP else AccessibilityNodeInfo.AccessibilityAction.ACTION_SCROLL_DOWN).id
                if (target != null && target.actionList.any { it.id == way } && target.performAction(way)) {
                    // A list moves a page at a time, a web page only a fifth of one.
                    if (target.className?.contains("WebView") == true) repeat(2) { SystemClock.sleep(150); check(); target.performAction(way) }
                    settle()
                    if (readOnce().text != screen.text) return "ok"
                }
                // Video feeds (TikTok, YouTube Shorts) have no up/down action, or ignore it: move a finger instead.
                val r = Rect().also { target?.getBoundsInScreen(it) }
                if (r.isEmpty) r.set(0, 0, resources.displayMetrics.widthPixels, resources.displayMetrics.heightPixels)
                check()
                if (swipe(r, s.text == "up")) { settle(); if (readOnce().text != screen.text) return "ok" }
                if (target == null) "nessuna area scorrevole" else "fine dello scorrimento"
            }
            else -> { SystemClock.sleep(s.text.toLong()); "ok" }
        }
    }

    private fun enter(): String {
        val f = findFocus(AccessibilityNodeInfo.FOCUS_INPUT) ?: return "nessun campo selezionato"
        guard(f.packageName?.toString() ?: "")
        if (f.isPassword) throw Stopped("Inserisci la password manualmente.")
        if (!PilotRules.enterIsSafe(f.hintText?.toString().orEmpty(), codeName(f)))
            throw Stopped("Premi Invio manualmente.")
        check()
        if (!f.refresh() || !f.isFocused || !f.isVisibleToUser || f.isPassword || !inFront(f.packageName.toString()))
            throw Stopped("Il campo è cambiato. Invio annullato.")
        return if (f.performAction(AccessibilityNodeInfo.AccessibilityAction.ACTION_IME_ENTER.id)) "ok" else "invio non riuscito"
    }

    private fun press(n: AccessibilityNodeInfo): Boolean = n.isClickable && n.performAction(AccessibilityNodeInfo.ACTION_CLICK)

    private fun tap(n: AccessibilityNodeInfo): Boolean {
        val r = Rect()
        n.getBoundsInScreen(r)
        if (r.isEmpty) return false
        return gesture(Path().apply { moveTo(r.exactCenterX(), r.exactCenterY()) }, 60)
    }

    /** A finger up the middle of [r] (content moves down, "scroll down"), or down it for [up]. */
    private fun swipe(r: Rect, up: Boolean): Boolean {
        val (from, to) = if (up) 0.3f to 0.7f else 0.7f to 0.3f
        // Slow, so a list doesn't fly past what Pilot has to read.
        return gesture(Path().apply { moveTo(r.exactCenterX(), r.top + r.height() * from); lineTo(r.exactCenterX(), r.top + r.height() * to) }, 700)
    }

    private fun gesture(path: Path, ms: Long): Boolean {
        val done = SynchronousQueue<Boolean>()
        val g = GestureDescription.Builder().addStroke(GestureDescription.StrokeDescription(path, 0, ms)).build()
        return dispatchGesture(g, object : GestureResultCallback() {
            override fun onCompleted(d: GestureDescription?) { done.offer(true, 1, TimeUnit.SECONDS) }
            override fun onCancelled(d: GestureDescription?) { done.offer(false, 1, TimeUnit.SECONDS) }
        }, null) && done.poll(2, TimeUnit.SECONDS) == true
    }

    private fun apps() = packageManager.queryIntentActivities(Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_LAUNCHER), 0).map { it.loadLabel(packageManager).toString() to it.activityInfo.packageName }

    private fun inFront(pkg: String) = rootInActiveWindow?.packageName?.toString() == pkg

    private fun open(name: String, front: String): String {
        check()
        var target: String? = null
        val site = Regex("""^(https?://)?([\w-]+(\.[\w-]+)+(/\S*)?)$""").find(name.trim())
        val intent = if (site != null) {
            guard(site.groupValues[2].substringBefore('/'))
            val destination = "https://" + site.groupValues[2]
            Intent(Intent.ACTION_VIEW, Uri.parse(destination))
        } else {
            val apps = apps()
            val label = name.trim()
            val pkg = PilotRules.exactPackage(label, apps)
                ?: return "$NO_APP o nome ambiguo. Controlla il nome esatto."
            target = pkg
            if (PilotRules.blocked(pkg, label)) throw Stopped("App sensibile. Apri $label manualmente.")
            if (pkg == front) return "$label è già in primo piano, prosegui"
            packageManager.getLaunchIntentForPackage(pkg) ?: return "$label non si può aprire"
        }
        if (name.length > 200) throw Stopped("Apertura annullata.")
        check()
        try { startActivity(intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)) } catch (_: Exception) { return "apertura non riuscita" }
        if (target == null) return "apertura del sito richiesta"
        repeat(24) {
            check()
            if (inFront(target)) return "ok"
            SystemClock.sleep(150)
        }
        return "Verifica sul telefono quale app è in primo piano."
    }

    /** Waits until the screen has been quiet for a moment, 3 seconds at most. */
    private fun settle() {
        val t = SystemClock.uptimeMillis()
        SystemClock.sleep(250)
        while (SystemClock.uptimeMillis() - lastEvent < 350 && SystemClock.uptimeMillis() - t < 3000) SystemClock.sleep(50)
        check()
    }

    // --------------------------------------------------------------- asking
    private fun ask(routes: MutableList<PilotRoute>, user: String): String {
        routes.singleOrNull()?.local?.let { model ->
            check()
            val output = model.answer(PilotRules.PROMPT, user)
            check()
            return output?.replace(Regex("(?s)<think>.*?</think>"), "")?.trim()?.takeIf { it.isNotBlank() }
                ?: throw Stopped("Importa un GGUF ChatML compatibile e riprova con una richiesta più breve.")
        }
        refused = 0
        val said = PilotRules.quickest(routes, 6_000, { check(); SystemClock.sleep(2_000) }) { r ->
            check()
            var c: HttpURLConnection? = null
            try {
                c = URL("http://127.0.0.1:18761/local").openConnection() as HttpURLConnection
                calls.add(c)
                c.instanceFollowRedirects = false // the key goes nowhere else
                c.connectTimeout = 8_000
                c.readTimeout = 90_000
                c.requestMethod = "POST"
                c.doOutput = true
                c.setRequestProperty("Content-Type", "application/json")
                c.setRequestProperty("Authorization", "Bearer ${r.key}")
                val messages = JSONArray().put(JSONObject().put("role", "system").put("content", PilotRules.PROMPT)).put(JSONObject().put("role", "user").put("content", user))
                val body = JSONObject(r.body.toString()).put("messages", messages).put("stream", false)
                c.outputStream.use { it.write(body.toString().toByteArray()) }
                if (c.responseCode != 200) { refused = c.responseCode; return@quickest null }
                val text = JSONObject(c.inputStream.bufferedReader().readText()).getJSONArray("choices").getJSONObject(0).getJSONObject("message").optString("content")
                val plain = text.replace(Regex("(?s)<think>.*?</think>"), "").trim()
                if (plain.isNotEmpty() && plain != "null") return@quickest plain
            } catch (_: Exception) {
                // this one is busy or away: the next one answers
            } finally {
                c?.let { calls.remove(it); it.disconnect() }
            }
            null
        }
        hangUp() // whoever is still thinking about this screen
        check()
        return said ?: throw Stopped("Modello non disponibile. Controlla il codice e il collegamento USB.")
    }

    // Ogni conferma ha una risposta distinta. Un tocco tardivo non vale per il passo successivo.
    private fun yes(question: String): Boolean {
        val prompt = Confirmation()
        pending = prompt
        try {
            check()
            show(question, listOf("No", "Sì"), prompt)
            while (true) {
                check()
                val left = prompt.deadline - SystemClock.elapsedRealtime()
                if (left <= 0) throw Stopped("Conferma scaduta dopo 45 secondi. Azione annullata. Ripeti il comando.")
                val answer = prompt.answer.poll(minOf(left, 500L), TimeUnit.MILLISECONDS) ?: continue
                check()
                return answer
            }
        } finally { pending = null }
    }

    // -------------------------------------------------------------- the bar
    @SuppressLint("SetTextI18n")
    private fun show(text: String, buttons: List<String>?, prompt: Confirmation? = null) = main.post {
        if (prompt != null && pending !== prompt) return@post
        val d = resources.displayMetrics.density
        fun px(v: Int) = (v * d).toInt()
        val manager = getSystemService(WindowManager::class.java)
        // Misura di nuovo lo spazio concesso dal sistema anche dopo una rotazione.
        val box = bar ?: object : LinearLayout(this@PilotService) {
            override fun onMeasure(widthMeasureSpec: Int, heightMeasureSpec: Int) {
                val available = MeasureSpec.getSize(widthMeasureSpec)
                val width = (available - px(24)).coerceIn(1, px(560))
                super.onMeasure(MeasureSpec.makeMeasureSpec(width, MeasureSpec.EXACTLY), heightMeasureSpec)
            }
        }.apply {
            gravity = Gravity.CENTER_VERTICAL
            setPadding(px(16), px(8), px(8), px(8))
            background = GradientDrawable().apply { setColor(Color.parseColor("#FA210F38")); cornerRadius = 24 * d; setStroke(px(1), Color.parseColor("#80FF54")) }
            filterTouchesWhenObscured = true // no other app may cover the question
            val p = WindowManager.LayoutParams(WindowManager.LayoutParams.WRAP_CONTENT, WindowManager.LayoutParams.WRAP_CONTENT, WindowManager.LayoutParams.TYPE_ACCESSIBILITY_OVERLAY,
                WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE, PixelFormat.TRANSLUCENT)
            p.gravity = Gravity.TOP or Gravity.CENTER_HORIZONTAL
            p.y = px(40)
            try { manager.addView(this, p) } catch (_: Exception) {
                if (buttons != null) halt("Impossibile mostrare la barra. Riattiva Pilot.")
                return@post
            }
            bar = this
        }
        box.removeAllViews()
        val detail = TextView(this).apply {
            this.text = "Neurotron · $text"
            setTextColor(Color.WHITE)
            textSize = 14f
            maxHeight = resources.displayMetrics.heightPixels / 3
            movementMethod = android.text.method.ScrollingMovementMethod.getInstance()
        }
        box.addView(detail, LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f))
        val actions = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL }
        if (buttons != null) box.addView(actions)
        if (prompt != null) {
            val timer = TextView(this).apply { gravity = Gravity.CENTER; setTextColor(Color.WHITE) }
            actions.addView(timer)
            fun tick() {
                if (pending !== prompt) return
                val left = prompt.deadline - SystemClock.elapsedRealtime()
                timer.text = "${(left.coerceAtLeast(0) + 999) / 1000} s"
                if (left > 0) main.postDelayed({ tick() }, 1000)
            }
            tick()
        }
        for (b in buttons ?: emptyList()) actions.addView(Button(this).apply {
            this.text = b
            isAllCaps = false
            filterTouchesWhenObscured = true
            setOnClickListener {
                if (b == "STOP") halt("Pilot interrotto.")
                else if (prompt != null && pending === prompt && SystemClock.elapsedRealtime() < prompt.deadline && prompt.answer.offer(b == "Sì")) {
                    for (i in 0 until actions.childCount) actions.getChildAt(i).isEnabled = false
                }
            }
        })
    }

    private fun hide() {
        bar?.let { try { getSystemService(WindowManager::class.java).removeView(it) } catch (_: Exception) {} }
        bar = null
    }

    companion object {
        const val ROUNDS = 25 // screens looked at per request
        private const val NO_APP = "app non trovata"
        private const val OPEN_ALREADY = ", già selezionato"
        @Volatile var on: PilotService? = null
    }
}
