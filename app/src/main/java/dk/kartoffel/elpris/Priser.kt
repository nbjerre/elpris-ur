package dk.kartoffel.elpris

import android.content.Context
import android.net.ConnectivityManager
import android.net.Network
import android.net.NetworkCapabilities
import android.net.NetworkRequest
import java.util.concurrent.CountDownLatch
import java.util.concurrent.TimeUnit
import org.json.JSONArray
import org.json.JSONObject
import java.net.HttpURLConnection
import java.net.URL
import java.net.URLEncoder
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.ZoneId
import java.time.ZonedDateTime
import java.time.temporal.ChronoUnit

/** Én time med totalpris i kr/kWh (alt inkl. moms). */
data class Time(val start: Long, val kr: Double)

object Priser {
    private const val API = "https://api.energidataservice.dk/dataset/"
    private const val ENERGINET = "5790000432752"
    val DK: ZoneId = ZoneId.of("Europe/Copenhagen")
    const val STANDARD_NET = "5790000611003" // N1 (344), standardvalg

    private fun prefs(c: Context) = c.getSharedPreferences("elpris", Context.MODE_PRIVATE)

    fun netselskab(c: Context): String = prefs(c).getString("gln", STANDARD_NET)!!
    fun saetNetselskab(c: Context, gln: String) = prefs(c).edit().putString("gln", gln).apply()
    fun hentetKl(c: Context): Long = prefs(c).getLong("hentet", 0)

    /** Gemte priser fra den seneste hentning. */
    fun gemte(c: Context): List<Time> {
        val arr = JSONArray(prefs(c).getString("priser", "[]"))
        return (0 until arr.length()).map {
            val a = arr.getJSONArray(it); Time(a.getLong(0), a.getDouble(1))
        }
    }

    /** Fra den time vi er i nu og fremad. */
    fun kommende(c: Context, nu: Long = System.currentTimeMillis()): List<Time> =
        gemte(c).filter { it.start + 3_600_000 > nu }

    /** Henter et datasæt. Siger serveren "for mange forespørgsler" (429), venter vi og prøver igen. */
    private fun hent(dataset: String, params: Map<String, String>): JSONArray {
        val q = params.entries.joinToString("&") { it.key + "=" + URLEncoder.encode(it.value, "UTF-8") }
        repeat(6) {
            val con = URL("$API$dataset?$q").openConnection() as HttpURLConnection
            con.connectTimeout = 15000; con.readTimeout = 20000
            try {
                val kode = con.responseCode
                if (kode == 200) return JSONObject(con.inputStream.bufferedReader().readText()).getJSONArray("records")
                if (kode != 429) throw RuntimeException("HTTP $kode")
                val svar = con.errorStream?.bufferedReader()?.readText().orEmpty()
                val sek = con.getHeaderField("Retry-After")?.toIntOrNull()
                    ?: Regex("""(\d+) second""").find(svar)?.groupValues?.get(1)?.toIntOrNull() ?: 15
                Thread.sleep((sek.coerceIn(1, 70) + 1) * 1000L)
            } finally { con.disconnect() }
        }
        throw RuntimeException("For mange forespørgsler")
    }

    private fun tid(s: String) = LocalDateTime.parse(s).atZone(DK)

    /** Finder den regel der gælder på tidspunktet og giver prisen for timen. */
    private fun timepris(regler: List<JSONObject>, t: ZonedDateTime): Double {
        val lokal = t.toLocalDateTime()
        val r = regler.firstOrNull {
            val fra = LocalDateTime.parse(it.getString("ValidFrom"))
            val til = it.optString("ValidTo").takeIf { s -> s.isNotEmpty() && s != "null" }
                ?.let { s -> LocalDateTime.parse(s) }
            !lokal.isBefore(fra) && (til == null || lokal.isBefore(til))
        } ?: return 0.0
        val time = r.optDouble("Price${t.hour + 1}")
        return if (time.isNaN()) r.optDouble("Price1", 0.0) else time
    }

    /**
     * På uret går appers internet som standard via telefonen (Bluetooth), og det virker ikke altid.
     * Derfor beder vi om urets WiFi (eller mobilnet), mens vi henter, og slipper det bagefter.
     */
    fun hentOgGem(c: Context) {
        val cm = c.getSystemService(ConnectivityManager::class.java)
        val klar = CountDownLatch(1)
        var net: Network? = null
        val cb = object : ConnectivityManager.NetworkCallback() {
            override fun onAvailable(n: Network) { net = n; klar.countDown() }
        }
        val req = NetworkRequest.Builder()
            .addCapability(NetworkCapabilities.NET_CAPABILITY_INTERNET)
            .addTransportType(NetworkCapabilities.TRANSPORT_WIFI)
            .addTransportType(NetworkCapabilities.TRANSPORT_CELLULAR)
            .build()
        try { cm.requestNetwork(req, cb) } catch (e: Exception) { klar.countDown() }
        try {
            klar.await(15, TimeUnit.SECONDS)
            net?.let { cm.bindProcessToNetwork(it) }
            hentOgGemNu(c)
        } finally {
            cm.bindProcessToNetwork(null)
            try { cm.unregisterNetworkCallback(cb) } catch (_: Exception) {}
        }
    }

    /** Henter spotpris, nettarif og Energinets tariffer + elafgift og gemmer totalprisen. */
    private fun hentOgGemNu(c: Context) {
        val idag = LocalDate.now(DK)
        val spot = hent("DayAheadPrices", mapOf(
            "start" to idag.toString(), "end" to idag.plusDays(2).toString(),
            "filter" to """{"PriceArea":["DK1"]}""", "columns" to "TimeDK,DayAheadPriceDKK",
            "sort" to "TimeDK asc", "limit" to "0"))
        if (spot.length() == 0) throw RuntimeException("Ingen spotpriser")

        val net = hent("DatahubPricelist", mapOf(
            "filter" to """{"GLN_Number":["${netselskab(c)}"],"Note":["Nettarif C","Nettarif C time"]}""",
            "sort" to "ValidFrom desc", "limit" to "200")).let { a -> (0 until a.length()).map { a.getJSONObject(it) } }
        // Har selskabet flere C-tariffer, så tag den med tidsopdelte priser (som almindelige hjem har).
        val koder = net.map { it.getString("ChargeTypeCode") }.distinct()
        val kode = koder.firstOrNull { k -> net.any { it.getString("ChargeTypeCode") == k && it.optString("Note") == "Nettarif C time" } }
            ?: koder.firstOrNull { k -> net.any { it.getString("ChargeTypeCode") == k && it.optDouble("Price18") > it.optDouble("Price1") } }
            ?: koder.firstOrNull()
        val netRegler = net.filter { it.getString("ChargeTypeCode") == kode }

        val en = hent("DatahubPricelist", mapOf(
            "filter" to """{"GLN_Number":["$ENERGINET"],"ChargeTypeCode":["40000","41000","EA-001"]}""",
            "sort" to "ValidFrom desc", "limit" to "50")).let { a -> (0 until a.length()).map { a.getJSONObject(it) } }
        val enRegler = listOf("40000", "41000", "EA-001").map { k -> en.filter { it.getString("ChargeTypeCode") == k } }

        // Spotpriserne kommer i kvarterer: lav gennemsnit pr. time.
        val timer = sortedMapOf<Long, MutableList<Double>>()
        for (i in 0 until spot.length()) {
            val r = spot.getJSONObject(i)
            val t = tid(r.getString("TimeDK")).truncatedTo(ChronoUnit.HOURS)
            timer.getOrPut(t.toInstant().toEpochMilli()) { mutableListOf() }
                .add(r.getDouble("DayAheadPriceDKK") / 1000.0)
        }
        val ud = JSONArray()
        for ((start, kvarterer) in timer) {
            val t = java.time.Instant.ofEpochMilli(start).atZone(DK)
            val tillaeg = timepris(netRegler, t) + enRegler.sumOf { timepris(it, t) }
            val total = (kvarterer.average() + tillaeg) * 1.25
            ud.put(JSONArray().put(start).put(Math.round(total * 100) / 100.0))
        }
        prefs(c).edit().putString("priser", ud.toString())
            .putLong("hentet", System.currentTimeMillis()).apply()
    }

    fun kr(v: Double) = String.format(java.util.Locale("da", "DK"), "%.2f", v)
}
