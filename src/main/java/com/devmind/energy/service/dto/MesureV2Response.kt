package com.devmind.energy.service.dto

import com.fasterxml.jackson.annotation.JsonIgnoreProperties

/**
 * Reponse de l'API Mesures v2 d'Enedis (mesure_synchrone_auto/v2), par exemple :
 *
 * ```
 * {"idPrm":"...","etapeMetier":"BRUT","periode":{"dateDebut":"2026-12-15","dateFin":"2026-12-16"},
 *  "modeCalcul":"MESURE","grandeur":[{"grandeurMetier":"CONS","grandeurPhysique":"PA","unite":"W",
 *  "points":[{"v":"0","d":"2026-12-15 00:30:00","ec":"0","iv":"0","n":"B","p":"PT30M"}]}]}
 * ```
 *
 * Un point de courbe de charge est date a la fin de son intervalle. Comme [MeterReadingResponse], tous les
 * champs sont nullables et les proprietes inconnues ignorees.
 */
@JsonIgnoreProperties(ignoreUnknown = true)
data class MesureV2Response(
    val idPrm: String? = null,
    val etapeMetier: String? = null,
    val periode: Periode? = null,
    val modeCalcul: String? = null,
    val grandeur: List<Grandeur>? = null
) {
    @JsonIgnoreProperties(ignoreUnknown = true)
    data class Periode(
        val dateDebut: String? = null,
        val dateFin: String? = null
    )

    @JsonIgnoreProperties(ignoreUnknown = true)
    data class Grandeur(
        val grandeurMetier: String? = null,
        val grandeurPhysique: String? = null,
        val unite: String? = null,
        val points: List<Point>? = null
    )

    /**
     * `v` valeur, `d` date, `p` pas de mesure, `n` nature de la mesure (B pour brute...).
     */
    @JsonIgnoreProperties(ignoreUnknown = true)
    data class Point(
        val v: String? = null,
        val d: String? = null,
        val p: String? = null,
        val n: String? = null
    )

    /**
     * Convertit la reponse au format `meter_reading` expose par cette application, afin que ses clients ne
     * dependent pas du format Enedis. Seule la premiere grandeur est reprise : les courbes de charge, les
     * donnees quotidiennes et les index n'en renvoient qu'une.
     */
    fun toMeterReadingResponse(): MeterReadingResponse {
        val first = grandeur?.firstOrNull()
        val points = first?.points.orEmpty()
        return MeterReadingResponse(
            meterReading = MeterReadingResponse.MeterReading(
                usagePointId = idPrm,
                start = periode?.dateDebut,
                end = periode?.dateFin,
                quality = etapeMetier,
                readingType = MeterReadingResponse.ReadingType(
                    measurementKind = first?.grandeurPhysique,
                    measuringPeriod = points.firstOrNull()?.p,
                    unit = first?.unite,
                    aggregate = modeCalcul
                ),
                intervalReading = points.map {
                    MeterReadingResponse.IntervalReading(
                        value = it.v,
                        date = it.d,
                        intervalLength = it.p,
                        measureType = it.n
                    )
                }
            )
        )
    }
}
