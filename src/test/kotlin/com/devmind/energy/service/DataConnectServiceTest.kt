package com.devmind.energy.service

import com.devmind.energy.EnergyProperties
import com.devmind.energy.service.dto.MeterReadingResponse
import io.mockk.every
import io.mockk.mockk
import java.time.LocalDate
import org.assertj.core.api.Assertions.assertThat
import org.junit.jupiter.api.BeforeEach
import org.junit.jupiter.api.Test
import org.springframework.http.HttpHeaders
import org.springframework.http.HttpMethod
import org.springframework.http.MediaType
import org.springframework.test.web.client.MockRestServiceServer
import org.springframework.test.web.client.match.MockRestRequestMatchers.header
import org.springframework.test.web.client.match.MockRestRequestMatchers.method
import org.springframework.test.web.client.match.MockRestRequestMatchers.requestTo
import org.springframework.test.web.client.response.MockRestResponseCreators.withSuccess
import org.springframework.web.client.RestClient

class DataConnectServiceTest {
    private lateinit var server: MockRestServiceServer
    private lateinit var service: DataConnectService

    @BeforeEach
    fun setUp() {
        val builder = RestClient.builder().baseUrl("https://gw.ext.prod-sandbox.api.enedis.fr")
        server = MockRestServiceServer.bindTo(builder).build()

        val tokenService = mockk<TokenService>()
        every { tokenService.accessToken } returns "access-token"

        service = DataConnectService(
            builder.build(),
            tokenService,
            EnergyProperties(
                baseUrl = "https://gw.ext.prod-sandbox.api.enedis.fr",
                clientId = "client-id",
                duration = "P12M",
                secret = "secret",
                oauthPath = "/oauth2/v3/token",
                authorizeUrl = "https://example.com/authorize",
                subscribedServicesPath = "/subscribed_services/v1",
                meteringPath = "/mesure_synchrone_auto/v2",
                applicationName = "ENERGY"
            )
        )
    }

    @Test
    fun `should call the consumption load curve of the Mesures v2 API`() {
        expectMeteringRequest("courbe_de_charge_consommation")
        service.getConsumptionLoadCurve(START, END, PRM)
        server.verify()
    }

    @Test
    fun `should call the production load curve of the Mesures v2 API`() {
        expectMeteringRequest("courbe_de_charge_production")
        service.getProductionLoadCurve(START, END, PRM)
        server.verify()
    }

    @Test
    fun `should call the daily consumption of the Mesures v2 API`() {
        expectMeteringRequest("consommation_quotidienne")
        service.getDailyConsumption(START, END, PRM)
        server.verify()
    }

    @Test
    fun `should call the daily production of the Mesures v2 API`() {
        expectMeteringRequest("production_quotidienne")
        service.getDailyProduction(START, END, PRM)
        server.verify()
    }

    @Test
    fun `should call the consumption index of the Mesures v2 API`() {
        expectMeteringRequest("index_consumption")
        service.getIndexConsumption(START, END, PRM)
        server.verify()
    }

    @Test
    fun `should call the production index of the Mesures v2 API`() {
        expectMeteringRequest("index_production")
        service.getIndexProduction(START, END, PRM)
        server.verify()
    }

    @Test
    fun `should convert the Mesures v2 answer to a meter reading`() {
        server.expect(requestTo(meteringUrl("courbe_de_charge_consommation")))
            .andRespond(
                withSuccess(
                    """
                    {"idPrm":"$PRM","etapeMetier":"BRUT","periode":{"dateDebut":"2019-05-06","dateFin":"2019-05-12"},
                     "modeCalcul":"MESURE","grandeur":[{"grandeurMetier":"CONS","grandeurPhysique":"PA","unite":"W",
                     "points":[{"v":"120","d":"2019-05-06 00:30:00","ec":"0","iv":"0","n":"B","p":"PT30M"},
                               {"v":"80","d":"2019-05-06 01:00:00","ec":"0","iv":"0","n":"B","p":"PT30M"}],
                     "calendrier":[]}],"contexte":[]}
                    """.trimIndent(),
                    MediaType.APPLICATION_JSON
                )
            )

        val reading = service.getConsumptionLoadCurve(START, END, PRM)?.meterReading

        server.verify()
        assertThat(reading?.usagePointId).isEqualTo(PRM)
        assertThat(reading?.start).isEqualTo("2019-05-06")
        assertThat(reading?.end).isEqualTo("2019-05-12")
        assertThat(reading?.quality).isEqualTo("BRUT")
        assertThat(reading?.readingType?.unit).isEqualTo("W")
        assertThat(reading?.readingType?.measuringPeriod).isEqualTo("PT30M")
        assertThat(reading?.intervalReading).containsExactly(
            MeterReadingResponse.IntervalReading(value = "120", date = "2019-05-06 00:30:00", intervalLength = "PT30M", measureType = "B"),
            MeterReadingResponse.IntervalReading(value = "80", date = "2019-05-06 01:00:00", intervalLength = "PT30M", measureType = "B")
        )
    }

    private fun meteringUrl(resource: String) =
        "https://gw.ext.prod-sandbox.api.enedis.fr/mesure_synchrone_auto/v2/$resource" +
            "?pointId=$PRM&dateDebut=2019-05-06&dateFin=2019-05-12"

    private fun expectMeteringRequest(resource: String) = expectLoadCurveRequest(meteringUrl(resource))

    private fun expectLoadCurveRequest(url: String) {
        server.expect(requestTo(url))
            .andExpect(method(HttpMethod.GET))
            .andExpect(header(HttpHeaders.ACCEPT, MediaType.APPLICATION_JSON_VALUE))
            .andExpect(header(HttpHeaders.AUTHORIZATION, "Bearer access-token"))
            .andRespond(withSuccess("""{"idPrm":"$PRM","grandeur":[]}""", MediaType.APPLICATION_JSON))
    }

    private companion object {
        const val PRM = "16401220101758"
        val START: LocalDate = LocalDate.of(2019, 5, 6)
        val END: LocalDate = LocalDate.of(2019, 5, 12)
    }
}
