package com.ifpr.backend.service;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import static org.hamcrest.Matchers.containsString;
import static org.hamcrest.Matchers.is;

import static org.springframework.test.web.client.match.MockRestRequestMatchers.header;
import static org.springframework.test.web.client.match.MockRestRequestMatchers.jsonPath;
import static org.springframework.test.web.client.match.MockRestRequestMatchers.method;
import static org.springframework.test.web.client.match.MockRestRequestMatchers.requestTo;
import static org.springframework.test.web.client.response.MockRestResponseCreators.withStatus;
import static org.springframework.test.web.client.response.MockRestResponseCreators.withSuccess;

import java.math.BigDecimal;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.http.HttpMethod;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.test.web.client.MockRestServiceServer;
import org.springframework.web.client.RestClient;

import com.ifpr.backend.dto.WalletSummaryResponseDTO;

class OpenAiFinancialAnalysisClientTest {

    private static final String API_URL = 
            "https://api.openai.com/v1/responses";

    private RestClient.Builder restClientBuilder;
    private MockRestServiceServer mockServer;

    private OpenAiFinancialAnalysisClient client;

    @BeforeEach
    void setUp() {

        restClientBuilder = RestClient.builder();

        mockServer = MockRestServiceServer
                .bindTo(restClientBuilder)
                .build();

        client = new OpenAiFinancialAnalysisClient(
                restClientBuilder,
                "test-api-key",
                "gpt-5.4-mini"
        );
    }

    @Test
    void shouldSendFinancialSummaryToOpenAi()
            throws Exception {

        mockServer.expect(requestTo(API_URL))
                .andExpect(method(HttpMethod.POST))
                .andExpect(header(
                        "Authorization",
                        "Bearer test-api-key"
                ))
                .andExpect(jsonPath(
                        "$.model",
                        is("gpt-5.4-mini")
                ))
                .andExpect(jsonPath(
                        "$.store",
                        is(false)
                ))
                .andExpect(jsonPath(
                        "$.input",
                        containsString("1500.00")
                ))
                .andExpect(jsonPath(
                        "$.input",
                        containsString("1100.00")
                ))
                .andExpect(jsonPath(
                        "$.input",
                        containsString("400.00")
                ))
                .andRespond(withSuccess(
                        """
                        {
                          "status": "completed",
                          "output": [
                            {
                              "type": "message",
                              "content": [
                                {
                                  "type": "output_text",
                                  "text": "Seu saldo está positivo."
                                }
                              ]
                            }
                          ]
                        }
                        """,
                        MediaType.APPLICATION_JSON
                ));

        String analysis = client.analyze(summary());

        assertEquals(
                "Seu saldo está positivo.",
                analysis
        );

        mockServer.verify();
    }

    @Test
    void shouldRejectMissingApiKey() {

        OpenAiFinancialAnalysisClient unconfiguredClient =
                new OpenAiFinancialAnalysisClient(
                        restClientBuilder,
                        "",
                        "gpt-5.4-mini"
                );

        IllegalStateException exception = assertThrows(
                IllegalStateException.class,
                () -> unconfiguredClient.analyze(summary())
        );

        assertEquals(
                "A integração com IA não está configurada",
                exception.getMessage()
        );

        mockServer.verify();
    }

    @Test
    void shouldHandleProviderFailureWithoutExposingDetails() {

        mockServer.expect(requestTo(API_URL))
                .andRespond(
                        withStatus(HttpStatus.TOO_MANY_REQUESTS)
                                .contentType(MediaType.APPLICATION_JSON)
                                .body("""
                                        {
                                          "error": {
                                            "message": "Provider internal details"
                                          }
                                        }
                                        """)
                );

        IllegalStateException exception = assertThrows(
                IllegalStateException.class,
                () -> client.analyze(summary())
        );

        assertEquals(
                "Não foi possível consultar o serviço de IA",
                exception.getMessage()
        );

        assertFalse(
                exception.getMessage()
                        .contains("Provider internal details")
        );

        mockServer.verify();
    }

    @Test
    void shouldRejectEmptyAnalysis() {

        mockServer.expect(requestTo(API_URL))
                .andRespond(withSuccess(
                        """
                        {
                          "status": "completed",
                          "output": []
                        }
                        """,
                        MediaType.APPLICATION_JSON
                ));

        IllegalStateException exception = assertThrows(
                IllegalStateException.class,
                () -> client.analyze(summary())
        );

        assertTrue(
                exception.getMessage()
                        .contains("análise vazia")
        );

        mockServer.verify();
    }

    private WalletSummaryResponseDTO summary() {

        return new WalletSummaryResponseDTO(
                42L,
                new BigDecimal("1500.00"),
                new BigDecimal("1100.00"),
                new BigDecimal("400.00")
        );
    }
}
