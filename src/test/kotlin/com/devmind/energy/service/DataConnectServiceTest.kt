package com.devmind.energy.service

import com.devmind.energy.EnergyProperties
import io.mockk.every
import io.mockk.mockk
import java.time.LocalDate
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

    private fun expectMeteringRequest(resource: String) =
        expectLoadCurveRequest(
            "https://gw.ext.prod-sandbox.api.enedis.fr/mesure_synchrone_auto/v2/$resource" +
                "?pointId=$PRM&dateDebut=2019-05-06&dateFin=2019-05-12"
        )

    private fun expectLoadCurveRequest(url: String) {
        server.expect(requestTo(url))
            .andExpect(method(HttpMethod.GET))
            .andExpect(header(HttpHeaders.ACCEPT, MediaType.APPLICATION_JSON_VALUE))
            .andExpect(header(HttpHeaders.AUTHORIZATION, "Bearer access-token"))
            .andRespond(withSuccess("""{"meter_reading":{}}""", MediaType.APPLICATION_JSON))
    }

    private companion object {
        const val PRM = "16401220101758"
        val START: LocalDate = LocalDate.of(2019, 5, 6)
        val END: LocalDate = LocalDate.of(2019, 5, 12)
    }
}
