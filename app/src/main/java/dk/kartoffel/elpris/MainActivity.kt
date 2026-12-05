package dk.kartoffel.elpris

import android.app.Activity
import android.graphics.Color
import android.graphics.Typeface
import android.os.Bundle
import android.view.Gravity
import android.view.View
import android.widget.Button
import android.widget.LinearLayout
import android.widget.ScrollView
import android.widget.TextView
import java.time.Instant
import java.time.format.DateTimeFormatter

/** Skærmen når man trykker på boksen: priserne de næste timer + valg af netselskab. */
class MainActivity : Activity() {
    private val kl = DateTimeFormatter.ofPattern("HH:mm")

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        PrisArbejder.planlaeg(this)
        visPriser()
        if (Priser.kommende(this).size < 12) hentDirekte()
    }

    /** Henter priserne med det samme, mens skærmen er åben (uden at vente på baggrundsjobbet). */
    private var henter = false
    private fun hentDirekte() {
        if (henter) return
        henter = true
        Thread {
            val fejl = try { Priser.hentOgGem(this); null } catch (e: Exception) {
                android.util.Log.w("Elpris", "Direkte hentning fejlede: $e", e); e
            }
            runOnUiThread {
                henter = false
                if (isDestroyed) return@runOnUiThread
                if (fejl == null) PrisArbejder.opdaterUrskive(this)
                visPriser(if (fejl != null) "Kunne ikke hente priser.\nTjek at uret har net." else null)
            }
        }.start()
    }

    private fun dp(v: Int) = (v * resources.displayMetrics.density).toInt()

    private fun ramme(byg: LinearLayout.() -> Unit) {
        val liste = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            gravity = Gravity.CENTER_HORIZONTAL
            setPadding(dp(24), dp(28), dp(24), dp(40))
            byg()
        }
        setContentView(ScrollView(this).apply { addView(liste); isVerticalScrollBarEnabled = false })
        liste.requestFocus()
    }

    private fun tekst(s: String, str: Float = 15f, farve: Int = Color.WHITE, fed: Boolean = false) =
        TextView(this).apply {
            text = s; textSize = str; setTextColor(farve); gravity = Gravity.CENTER
            if (fed) typeface = Typeface.DEFAULT_BOLD
        }

    private fun visPriser(besked: String? = null): Unit = ramme {
        val timer = Priser.kommende(this@MainActivity).take(24)
        addView(tekst("⚡ Elpris (vest)", 16f, Color.rgb(255, 213, 79), true))
        if (timer.isEmpty()) {
            addView(tekst(besked ?: "Henter priser...", 14f))
        } else {
            val sorteret = timer.map { it.kr }.sorted()
            val billig = sorteret[sorteret.size / 3]
            val dyr = sorteret[sorteret.size * 2 / 3]
            timer.forEachIndexed { i, t ->
                val farve = when {
                    t.kr <= billig -> Color.rgb(102, 187, 106)
                    t.kr >= dyr -> Color.rgb(239, 83, 80)
                    else -> Color.rgb(255, 202, 40)
                }
                val tid = if (i == 0) "Nu" else Instant.ofEpochMilli(t.start).atZone(Priser.DK).format(kl)
                addView(LinearLayout(this@MainActivity).apply {
                    setPadding(0, dp(3), 0, dp(3))
                    addView(tekst(tid, if (i == 0) 18f else 15f, Color.LTGRAY, i == 0).apply { gravity = Gravity.START },
                        LinearLayout.LayoutParams(0, -2, 1f))
                    addView(tekst("${Priser.kr(t.kr)} kr", if (i == 0) 18f else 15f, farve, true).apply { gravity = Gravity.END },
                        LinearLayout.LayoutParams(0, -2, 1f))
                }, LinearLayout.LayoutParams(-1, -2))
            }
            val hentet = Priser.hentetKl(this@MainActivity)
            addView(tekst("Alt inkl. tarif, afgift og moms\n(ikke elselskabets tillæg)\nHentet " +
                Instant.ofEpochMilli(hentet).atZone(Priser.DK).format(kl), 11f, Color.GRAY).apply { setPadding(0, dp(8), 0, 0) })
        }
        addView(Button(this@MainActivity).apply {
            text = "Netselskab:\n" + Netselskaber.navn(Priser.netselskab(this@MainActivity))
            textSize = 12f; isAllCaps = false
            setOnClickListener { visNetselskaber() }
        }, LinearLayout.LayoutParams(-1, -2).apply { topMargin = dp(8) })
        addView(Button(this@MainActivity).apply {
            text = "Hent nu"; textSize = 12f; isAllCaps = false
            setOnClickListener { text = "Henter..."; hentDirekte() }
        }, LinearLayout.LayoutParams(-1, -2))
    }

    private fun visNetselskaber(): Unit = ramme {
        addView(tekst("Vælg dit netselskab", 15f, Color.rgb(255, 213, 79), true))
        addView(tekst("Står på din elregning", 11f, Color.GRAY))
        val valgt = Priser.netselskab(this@MainActivity)
        Netselskaber.alle.forEach { (navn, gln) ->
            addView(Button(this@MainActivity).apply {
                text = if (gln == valgt) "✓ $navn" else navn
                textSize = 13f; isAllCaps = false
                setOnClickListener {
                    Priser.saetNetselskab(this@MainActivity, gln)
                    visPriser()
                    hentDirekte()
                }
            }, LinearLayout.LayoutParams(-1, -2))
        }
    }

}
