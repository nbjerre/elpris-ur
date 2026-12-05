package dk.kartoffel.elpris

/** Netselskaber og deres nummer (GLN) i Energinets prisliste. */
object Netselskaber {
    val alle: List<Pair<String, String>> = listOf(
        "N1 (131)" to "5790001089030",
        "N1 (344)" to "5790000611003",
        "N1 (016)" to "5790002502699",
        "Aal El-Net" to "5790001095451",
        "Dinel" to "5790000610099",
        "Elinord" to "5790001095277",
        "Elnet Midt" to "5790001100520",
        "FLOW Elnet" to "5790000392551",
        "Forsyning Elnet" to "5790001088309",
        "Grindsted Elnet" to "5790000681105",
        "Hammel Elforsyning" to "5790001090166",
        "Ikast El Net" to "5790000682102",
        "L-Net" to "5790001090111",
        "Læsø Elnet" to "5790001103460",
        "Midtfyns Elforsyning" to "5790001089023",
        "Netselskabet Elværk" to "5790000681358",
        "NOE Net" to "5790000395620",
        "Nord Energi Net" to "5790000610877",
        "Sunds Net" to "5790001095444",
        "Tarm Elværk Net" to "5790000706419",
        "TREFOR El-net" to "5790000392261",
        "Veksel" to "5790001088217",
        "Vores Elnet" to "5790000610976",
    )

    fun navn(gln: String) = alle.firstOrNull { it.second == gln }?.first ?: gln
}
