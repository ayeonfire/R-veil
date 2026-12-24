package fr.reveil.app.domain

/** Numéros de version publiés sur GitHub (« v1.18.33 »). Pur, testé. */
object AppVersion {
    private val FORMAT = Regex("""v?(\d{1,6}(?:\.\d{1,6}){1,3})""")
    private val TAG = Regex(""""tag_name"\s*:\s*"([^"]{1,40})"""")

    /** « 1.18.33 », ou null si le texte n'est pas un numéro de version. */
    fun clean(s: String?): String? = s?.trim()?.let { FORMAT.matchEntire(it) }?.groupValues?.get(1)

    /** Version annoncée par la réponse de l'API GitHub « releases/latest ». */
    fun fromReleaseJson(json: String): String? = clean(TAG.find(json)?.groupValues?.get(1))

    /** Vrai seulement si [candidate] est strictement plus récente ; faux au moindre doute. */
    fun isNewer(candidate: String?, current: String): Boolean {
        val a = clean(candidate)?.split('.')?.map { it.toInt() } ?: return false
        val b = clean(current)?.split('.')?.map { it.toInt() } ?: return false
        for (i in 0 until maxOf(a.size, b.size)) {
            val d = a.getOrElse(i) { 0 }.compareTo(b.getOrElse(i) { 0 })
            if (d != 0) return d > 0
        }
        return false
    }
}
